package com.mockmate.engine;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.mockmate.common.ApiException;

@Repository
public class InterviewRepository {
    public record SessionRow(UUID id, UUID userId, UUID resumeId, String round, String difficulty,
                             String status, String state, int turnCap, String planJson) {}

    public record TurnRow(UUID id, int seq, int planIndex, String question, String answer, UUID clientTurnId,
                          boolean followUp, String evalStatus, String scoresJson, String reason,
                          String feedbackJson) {}

    public record ClaimRow(UUID claimId, ClaimStatus status, String evidence) {}

    /** The second attempt at a question. originalId is the turn that was retried. */
    public record RetryRow(UUID id, UUID originalId, String answer, String evalStatus, String scoresJson,
                           String reason, String feedbackJson) {}

    /** Retry turns get seq = original seq + this, so they never clash with the normal turn numbers. */
    static final int RETRY_SEQ_OFFSET = 100;

    private final JdbcTemplate jdbc;

    public InterviewRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Always by id AND owner. */
    public Optional<SessionRow> find(UUID id, UUID userId) {
        return jdbc.query("SELECT id, user_id, resume_id, round_type, difficulty, status, state, turn_cap, "
                        + "CAST(plan AS text) AS plan FROM sessions WHERE id = ? AND user_id = ?",
                (rs, n) -> new SessionRow(rs.getObject("id", UUID.class), rs.getObject("user_id", UUID.class),
                        rs.getObject("resume_id", UUID.class), rs.getString("round_type"),
                        rs.getString("difficulty"), rs.getString("status"), rs.getString("state"),
                        rs.getInt("turn_cap"), rs.getString("plan")),
                id, userId).stream().findFirst();
    }

    /** True only for the one request that made the change. */
    public boolean move(UUID id, InterviewState from, InterviewState to) {
        from.moveTo(to);
        return release(id, from, to);
    }

    /** Like move, but also used to undo a step after an error. */
    public boolean release(UUID id, InterviewState from, InterviewState to) {
        return jdbc.update("UPDATE sessions SET state = ? WHERE id = ? AND state = ? AND status = 'active'",
                to.name(), id, from.name()) == 1;
    }

    /** The skills or claims this session was started to practise. Empty for a normal session. */
    public List<String> focus(UUID sessionId) {
        return jdbc.query("SELECT unnest(focus) FROM sessions WHERE id = ?", (rs, n) -> rs.getString(1), sessionId);
    }

    public void savePlan(UUID id, String planJson, String model, String promptVersion, String rubricVersion) {
        jdbc.update("UPDATE sessions SET plan = CAST(? AS jsonb), model = ?, prompt_version = ?, "
                + "rubric_version = ? WHERE id = ?", planJson, model, promptVersion, rubricVersion, id);
    }

    /** The interview itself. Retries are kept out of this list on purpose. */
    public List<TurnRow> turns(UUID sessionId) {
        return jdbc.query("SELECT id, seq, plan_index, question, answer, client_turn_id, is_followup, eval_status, "
                        + "CAST(scores AS text) AS scores, reason, CAST(feedback AS text) AS feedback "
                        + "FROM turns WHERE session_id = ? AND retry_of IS NULL ORDER BY seq",
                (rs, n) -> new TurnRow(rs.getObject("id", UUID.class), rs.getInt("seq"), rs.getInt("plan_index"),
                        rs.getString("question"), rs.getString("answer"),
                        rs.getObject("client_turn_id", UUID.class), rs.getBoolean("is_followup"),
                        rs.getString("eval_status"), rs.getString("scores"), rs.getString("reason"),
                        rs.getString("feedback")),
                sessionId);
    }

    public List<RetryRow> retries(UUID sessionId) {
        return jdbc.query("SELECT id, retry_of, answer, eval_status, CAST(scores AS text) AS scores, reason, "
                        + "CAST(feedback AS text) AS feedback FROM turns "
                        + "WHERE session_id = ? AND retry_of IS NOT NULL ORDER BY seq",
                (rs, n) -> new RetryRow(rs.getObject("id", UUID.class), rs.getObject("retry_of", UUID.class),
                        rs.getString("answer"), rs.getString("eval_status"), rs.getString("scores"),
                        rs.getString("reason"), rs.getString("feedback")),
                sessionId);
    }

    /** Copies the question of the original turn into a new retry turn that waits for its review. */
    public UUID insertRetry(UUID sessionId, UUID originalId, String answer, UUID clientTurnId) {
        UUID id = UUID.randomUUID();
        int rows = jdbc.update("INSERT INTO turns (id, session_id, seq, plan_index, question, answer, "
                        + "client_turn_id, is_followup, retry_of, attempt_no, eval_status, topic_tags) "
                        + "SELECT CAST(? AS uuid), session_id, seq + " + RETRY_SEQ_OFFSET + ", plan_index, question, "
                        + "CAST(? AS text), CAST(? AS uuid), is_followup, id, 2, 'pending', topic_tags "
                        + "FROM turns WHERE id = ? AND session_id = ? AND retry_of IS NULL",
                id, answer, clientTurnId, originalId, sessionId);
        if (rows != 1) {
            throw ApiException.notFound();
        }
        return id;
    }

    public void deleteTurn(UUID turnId) {
        jdbc.update("DELETE FROM turns WHERE id = ?", turnId);
    }

    public void insertTurn(UUID sessionId, int seq, int planIndex, String question, boolean followUp, String tag) {
        jdbc.update("INSERT INTO turns (session_id, seq, plan_index, question, is_followup, topic_tags) "
                + "VALUES (?, ?, ?, ?, ?, ARRAY[?]::text[])", sessionId, seq, planIndex, question, followUp, tag);
    }

    public void saveAnswer(UUID turnId, String answer, UUID clientTurnId) {
        jdbc.update("UPDATE turns SET answer = ?, client_turn_id = ?, eval_status = 'pending' WHERE id = ?",
                answer, clientTurnId, turnId);
    }

    public void saveScores(UUID turnId, String scoresJson, String reason, String feedbackJson, String nextAction) {
        jdbc.update("UPDATE turns SET scores = CAST(? AS jsonb), reason = ?, feedback = CAST(? AS jsonb), "
                        + "next_action = ?, eval_status = 'scored' WHERE id = ?",
                scoresJson, reason, feedbackJson, nextAction, turnId);
    }

    public void setEvalStatus(UUID turnId, String status) {
        jdbc.update("UPDATE turns SET eval_status = ? WHERE id = ?", status, turnId);
    }

    public Map<UUID, ClaimRow> statuses(UUID sessionId) {
        return jdbc.query("SELECT claim_id, status, evidence FROM claim_status "
                                + "WHERE session_id = ? AND claim_id IS NOT NULL",
                        (rs, n) -> new ClaimRow(rs.getObject("claim_id", UUID.class),
                                ClaimStatus.valueOf(rs.getString("status").toUpperCase(Locale.ROOT)),
                                rs.getString("evidence")),
                        sessionId).stream()
                .collect(Collectors.toMap(ClaimRow::claimId, row -> row));
    }

    public void saveStatus(UUID sessionId, UUID claimId, ClaimStatus status, String evidence, String better) {
        jdbc.update("INSERT INTO claim_status (session_id, claim_id, status, evidence, better_explanation) "
                        + "VALUES (?, ?, ?, ?, ?) ON CONFLICT (session_id, claim_id) DO UPDATE SET "
                        + "status = EXCLUDED.status, evidence = EXCLUDED.evidence, "
                        + "better_explanation = EXCLUDED.better_explanation, updated_at = now()",
                sessionId, claimId, status.name().toLowerCase(Locale.ROOT), evidence, better);
    }

    /** A session with no reviewed answer counts as abandoned. The overall score uses first attempts only. */
    public void finish(UUID id) {
        jdbc.update("UPDATE sessions SET state = 'COMPLETED', ended_at = now(), "
                + "status = CASE WHEN EXISTS (SELECT 1 FROM turns WHERE session_id = sessions.id "
                + "AND eval_status = 'scored' AND retry_of IS NULL) THEN 'completed' ELSE 'abandoned' END, "
                + "overall_score = (SELECT round(avg(((scores->>'correctness')::numeric "
                + "+ (scores->>'depth')::numeric + (scores->>'clarity')::numeric) / 3), 1) "
                + "FROM turns WHERE session_id = sessions.id AND eval_status = 'scored' AND retry_of IS NULL) "
                + "WHERE id = ? AND status = 'active'", id);
    }

    /** If the server stopped in the middle of an AI call, let the student continue. */
    @EventListener(ApplicationReadyEvent.class)
    public void recover() {
        // A retry that never finished is removed, so the student can retry again.
        jdbc.update("DELETE FROM turns WHERE retry_of IS NOT NULL AND eval_status <> 'scored'");
        jdbc.update("UPDATE turns SET eval_status = 'failed' WHERE eval_status = 'pending' AND answer IS NOT NULL "
                + "AND session_id IN (SELECT id FROM sessions WHERE state = 'EVALUATING')");
        jdbc.update("UPDATE sessions SET state = 'AWAITING_ANSWER' WHERE state = 'EVALUATING'");
        jdbc.update("UPDATE sessions SET state = 'CREATED' WHERE state = 'PLANNED'");
    }
}