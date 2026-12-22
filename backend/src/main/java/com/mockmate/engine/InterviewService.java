package com.mockmate.engine;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

import com.mockmate.ai.LlmProvider;
import com.mockmate.common.ApiException;
import static com.mockmate.engine.InterviewState.ASKING;
import static com.mockmate.engine.InterviewState.AWAITING_ANSWER;
import static com.mockmate.engine.InterviewState.CREATED;
import static com.mockmate.engine.InterviewState.EVALUATING;
import static com.mockmate.engine.InterviewState.PLANNED;
import com.mockmate.resume.Claim;
import com.mockmate.resume.ClaimRepository;
import com.mockmate.resume.ParsedResume;
import com.mockmate.resume.ResumeData;
import com.mockmate.resume.ResumeRepository;

@Service
public class InterviewService {
    private static final int MAX_ANSWER = 2000;
    /** An answer at or above this score moves on. Extra questions are for weaker answers. */
    private static final double GOOD_ANSWER = 7.0;

    private final InterviewRepository repo;
    private final ResumeRepository resumes;
    private final ClaimRepository claims;
    private final QuestionWriter writer;
    private final AnswerEvaluator evaluator;
    private final LlmProvider llm;
    private final TransactionOperations tx;

    public InterviewService(InterviewRepository repo, ResumeRepository resumes, ClaimRepository claims,
                            QuestionWriter writer, AnswerEvaluator evaluator, LlmProvider llm,
                            TransactionOperations tx) {
        this.repo = repo;
        this.resumes = resumes;
        this.claims = claims;
        this.writer = writer;
        this.evaluator = evaluator;
        this.llm = llm;
        this.tx = tx;
    }

    public InterviewView view(UUID userId, UUID sessionId) {
        InterviewRepository.SessionRow s = owned(userId, sessionId);
        List<InterviewRepository.TurnRow> turns = repo.turns(sessionId);
        Map<UUID, InterviewRepository.ClaimRow> statuses = repo.statuses(sessionId);
        int number = turns.isEmpty() ? 0 : turns.get(turns.size() - 1).planIndex() + 1;
        return new InterviewView(s.id(), s.round(), s.difficulty(), s.state(), s.status(), number,
                EngineJson.readPlan(s.planJson()).size(),
                turns.stream().map(t -> new InterviewView.Turn(t.id(), t.seq(), t.question(), t.answer(),
                        t.followUp(), t.evalStatus(),
                        "scored".equals(t.evalStatus())
                                ? EngineJson.readFeedback(t.scoresJson(), t.reason(), t.feedbackJson())
                                : null)).toList(),
                claimsOf(s).stream().map(c -> new InterviewView.ClaimState(c.getId(), c.getText(),
                        statuses.containsKey(c.getId())
                                ? statuses.get(c.getId()).status().name().toLowerCase(Locale.ROOT)
                                : "untested")).toList());
    }

    /** Builds the plan and asks the first question. Safe to call twice. */
    public InterviewView begin(UUID userId, UUID sessionId) {
        InterviewRepository.SessionRow s = active(userId, sessionId);
        if (!repo.move(sessionId, CREATED, PLANNED)) {
            return view(userId, sessionId);
        }
        try {
            if (s.resumeId() == null) {
                throw conflict("resume_changed", "Your resume changed. Start a new session.");
            }
            ParsedResume resume = ResumeData.fromStored(
                    resumes.findParsedJson(s.resumeId(), userId).orElse(null));
            List<PlannedTopic> plan = QuestionPlanner.plan(s.round(), s.difficulty(), resume, claimsOf(s), repo.focus(sessionId));
            String question = writer.write(plan.get(0), s.difficulty(), List.of());
            tx.executeWithoutResult(status -> {
                if (repo.move(sessionId, PLANNED, ASKING)) {
                    repo.move(sessionId, ASKING, AWAITING_ANSWER);
                    repo.savePlan(sessionId, EngineJson.writePlan(plan), llm.model(),
                            QuestionWriter.PROMPT_VERSION + "+" + AnswerEvaluator.PROMPT_VERSION,
                            AnswerEvaluator.RUBRIC_VERSION);
                    repo.insertTurn(sessionId, 1, 0, question, false, plan.get(0).tag());
                }
            });
        } catch (RuntimeException e) {
            repo.release(sessionId, PLANNED, CREATED);
            throw e;
        }
        return view(userId, sessionId);
    }

    public InterviewView answer(UUID userId, UUID sessionId, String answer, UUID clientTurnId) {
        InterviewRepository.SessionRow s = active(userId, sessionId);
        String text = answer == null ? "" : answer.strip();
        if (text.isEmpty() || text.length() > MAX_ANSWER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation_error",
                    "Write an answer of up to " + MAX_ANSWER + " characters.", "answer");
        }
        boolean alreadySent = clientTurnId != null && repo.turns(sessionId).stream()
                .anyMatch(t -> clientTurnId.equals(t.clientTurnId()) && !"failed".equals(t.evalStatus()));
        if (alreadySent) {
            return view(userId, sessionId);
        }
        take(sessionId);
        InterviewRepository.TurnRow current = null;
        try {
            List<InterviewRepository.TurnRow> turns = repo.turns(sessionId);
            current = turns.get(turns.size() - 1);
            repo.saveAnswer(current.id(), text, clientTurnId);
            review(s, turns, current, text);
        } catch (RuntimeException e) {
            if (current != null) {
                repo.setEvalStatus(current.id(), "failed");
            }
            repo.release(sessionId, EVALUATING, AWAITING_ANSWER);
            throw e;
        }
        return view(userId, sessionId);
    }

    public InterviewView skip(UUID userId, UUID sessionId) {
        InterviewRepository.SessionRow s = active(userId, sessionId);
        take(sessionId);
        try {
            List<InterviewRepository.TurnRow> turns = repo.turns(sessionId);
            InterviewRepository.TurnRow current = turns.get(turns.size() - 1);
            List<PlannedTopic> plan = EngineJson.readPlan(s.planJson());
            NextStep next = NextStep.decide("next_topic", current.planIndex(), plan.size(), 0,
                    turns.size(), s.turnCap());
            String question = next.type() == NextStep.Type.NEXT_TOPIC
                    ? writer.write(plan.get(next.planIndex()), s.difficulty(), questions(turns))
                    : null;
            tx.executeWithoutResult(status -> {
                if (repo.move(sessionId, EVALUATING, AWAITING_ANSWER)) {
                    repo.setEvalStatus(current.id(), "skipped");
                    advance(sessionId, turns.size(), next, question, plan);
                }
            });
        } catch (RuntimeException e) {
            repo.release(sessionId, EVALUATING, AWAITING_ANSWER);
            throw e;
        }
        return view(userId, sessionId);
    }

    public InterviewView finish(UUID userId, UUID sessionId) {
        owned(userId, sessionId);
        repo.finish(sessionId);
        return view(userId, sessionId);
    }

    /** The AI calls happen outside the transaction. Everything they produce is saved together. */
    private void review(InterviewRepository.SessionRow s, List<InterviewRepository.TurnRow> turns,
                        InterviewRepository.TurnRow current, String answer) {
        List<PlannedTopic> plan = EngineJson.readPlan(s.planJson());
        PlannedTopic topic = plan.get(current.planIndex());
        Map<UUID, InterviewRepository.ClaimRow> statuses = repo.statuses(s.id());

        List<AnswerEvaluator.ClaimRef> refs = claimsOf(s).stream()
                .filter(c -> "project".equals(s.round()) || c.getId().equals(topic.claimId()))
                .map(c -> {
                    InterviewRepository.ClaimRow row = statuses.get(c.getId());
                    List<String> earlier = row == null || row.evidence() == null
                            ? List.of() : List.of(row.evidence());
                    return new AnswerEvaluator.ClaimRef(c.getId(), c.getText(), earlier);
                })
                .toList();

        Evaluation result = evaluator.evaluate(
                new AnswerEvaluator.Input(s.difficulty(), current.question(), answer, refs)).orElse(null);
        if (result == null) {
            tx.executeWithoutResult(status -> {
                repo.setEvalStatus(current.id(), "failed");
                repo.move(s.id(), EVALUATING, AWAITING_ANSWER);
            });
            return;
        }

        int followUps = (int) turns.stream()
                .filter(t -> t.planIndex() == current.planIndex() && t.followUp())
                .count();
        NextStep next = NextStep.decide(suggestion(result), current.planIndex(), plan.size(), followUps,
                turns.size(), s.turnCap());
        String question = switch (next.type()) {
            case FOLLOW_UP, HINT -> result.followUpQuestion();
            case NEXT_TOPIC -> writer.write(plan.get(next.planIndex()), s.difficulty(), questions(turns));
            case FINISH -> null;
        };

        tx.executeWithoutResult(status -> {
            if (!repo.move(s.id(), EVALUATING, AWAITING_ANSWER)) {
                return; // the student ended the session meanwhile
            }
            repo.saveScores(current.id(), EngineJson.writeScores(result), result.reason(),
                    EngineJson.writeFeedback(result), result.nextAction());
            for (Evaluation.ClaimUpdate update : result.claimUpdates()) {
                InterviewRepository.ClaimRow old = statuses.get(update.claimId());
                ClaimStatus before = old == null ? ClaimStatus.UNTESTED : old.status();
                if (before.merge(update.status()) == update.status()) {
                    repo.saveStatus(s.id(), update.claimId(), update.status(), update.evidence(),
                            update.betterExplanation());
                }
            }
            advance(s.id(), turns.size(), next, question, plan);
        });
    }

    private static String suggestion(Evaluation result) {
        return result.overall() >= GOOD_ANSWER ? "next_topic" : result.nextAction();
    }

    private void advance(UUID sessionId, int asked, NextStep next, String question, List<PlannedTopic> plan) {
        if (next.type() == NextStep.Type.FINISH) {
            repo.finish(sessionId);
            return;
        }
        boolean followUp = next.type() != NextStep.Type.NEXT_TOPIC;
        repo.insertTurn(sessionId, asked + 1, next.planIndex(), question, followUp,
                plan.get(next.planIndex()).tag());
    }

    private void take(UUID sessionId) {
        if (!repo.move(sessionId, AWAITING_ANSWER, EVALUATING)) {
            throw conflict("not_waiting", "There is no question waiting for an answer.");
        }
    }

    private InterviewRepository.SessionRow owned(UUID userId, UUID sessionId) {
        return repo.find(sessionId, userId).orElseThrow(ApiException::notFound);
    }

    private InterviewRepository.SessionRow active(UUID userId, UUID sessionId) {
        InterviewRepository.SessionRow s = owned(userId, sessionId);
        if (!"active".equals(s.status())) {
            throw conflict("session_ended", "This session has ended.");
        }
        return s;
    }

    private List<Claim> claimsOf(InterviewRepository.SessionRow s) {
        return s.resumeId() == null ? List.of() : claims.findByResumeIdOrderByCreatedAt(s.resumeId());
    }

    private static List<String> questions(List<InterviewRepository.TurnRow> turns) {
        return turns.stream().map(InterviewRepository.TurnRow::question).toList();
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}