package com.mockmate.engine;

import static com.mockmate.engine.InterviewState.AWAITING_ANSWER;
import static com.mockmate.engine.InterviewState.EVALUATING;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

import com.mockmate.common.ApiException;

@Service
public class RetryService {
    private static final int MAX_ANSWER = 2000;

    /** The second attempt for one question. turnId is the original turn. */
    public record Attempt(UUID turnId, String answer, InterviewView.Feedback feedback) {}

    public record Retries(List<Attempt> retries) {}

    private final InterviewRepository repo;
    private final AnswerEvaluator evaluator;
    private final TransactionOperations tx;

    public RetryService(InterviewRepository repo, AnswerEvaluator evaluator, TransactionOperations tx) {
        this.repo = repo;
        this.evaluator = evaluator;
        this.tx = tx;
    }

    public Retries list(UUID userId, UUID sessionId) {
        repo.find(sessionId, userId).orElseThrow(ApiException::notFound);
        return new Retries(attempts(sessionId));
    }

    public Attempt retry(UUID userId, UUID sessionId, UUID turnId, String answer, UUID clientTurnId) {
        InterviewRepository.SessionRow s = repo.find(sessionId, userId).orElseThrow(ApiException::notFound);
        if (!"active".equals(s.status())) {
            throw conflict("session_ended", "This session has ended.");
        }
        String text = answer == null ? "" : answer.strip();
        if (text.isEmpty() || text.length() > MAX_ANSWER) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation_error",
                    "Write an answer of up to " + MAX_ANSWER + " characters.", "answer");
        }
        InterviewRepository.TurnRow original = repo.turns(sessionId).stream()
                .filter(t -> t.id().equals(turnId)).findFirst().orElseThrow(ApiException::notFound);
        ensureRetryable(original, repo.retries(sessionId).stream().anyMatch(r -> r.originalId().equals(turnId)));

        if (!repo.move(sessionId, AWAITING_ANSWER, EVALUATING)) {
            throw conflict("not_waiting", "Wait for the current step to finish, then try again.");
        }
        UUID retryId = null;
        try {
            retryId = repo.insertRetry(sessionId, turnId, text, clientTurnId);
            // No claims are passed in, so a retry can never change a claim result.
            Evaluation result = evaluator.evaluate(
                    new AnswerEvaluator.Input(s.difficulty(), original.question(), text, List.of())).orElse(null);
            if (result == null) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ai_failed",
                        "We couldn't review that answer. Try again.");
            }
            UUID saved = retryId;
            tx.executeWithoutResult(status -> {
                repo.saveScores(saved, EngineJson.writeScores(result), result.reason(),
                        EngineJson.writeFeedback(result), result.nextAction());
                repo.move(sessionId, EVALUATING, AWAITING_ANSWER); // false if the student ended the session meanwhile
            });
        } catch (RuntimeException e) {
            if (retryId != null) {
                repo.deleteTurn(retryId);
            }
            repo.release(sessionId, EVALUATING, AWAITING_ANSWER);
            throw e;
        }
        return attempts(sessionId).stream().filter(a -> a.turnId().equals(turnId)).findFirst()
                .orElseThrow(ApiException::notFound);
    }

    static void ensureRetryable(InterviewRepository.TurnRow original, boolean alreadyRetried) {
        if (!"scored".equals(original.evalStatus())) {
            throw conflict("not_retryable", "Only a reviewed question can be retried.");
        }
        if (alreadyRetried) {
            throw conflict("already_retried", "You already retried this question.");
        }
    }

    private List<Attempt> attempts(UUID sessionId) {
        return repo.retries(sessionId).stream()
                .filter(r -> "scored".equals(r.evalStatus()))
                .map(r -> new Attempt(r.originalId(), r.answer(),
                        EngineJson.readFeedback(r.scoresJson(), r.reason(), r.feedbackJson())))
                .toList();
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}