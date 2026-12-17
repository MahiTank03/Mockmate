package com.mockmate.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.mockmate.common.ApiException;

@Service
public class HistoryService {
    static final int PAGE_SIZE = 10;
    private static final Set<String> ROUNDS = Set.of("hr", "technical", "project", "dsa");
    private static final Set<Integer> WINDOWS = Set.of(0, 7, 30, 90);

    public record Item(UUID id, String round, String difficulty, String status, String startedAt, String endedAt,
                       Double overall, int answered, int claimsDefended, int claimsTested) {}

    public record Result(int total, int page, int pageSize, List<Item> sessions) {}

    public record ActiveSession(UUID id, String round, String difficulty, String startedAt) {}

    public record Active(ActiveSession session) {}

    private final JdbcTemplate jdbc;

    public HistoryService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    static void validate(String round, Integer days) {
        if (round != null && !round.isBlank() && !ROUNDS.contains(round)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation_error", "Choose a valid round.", "round");
        }
        if (days != null && !WINDOWS.contains(days)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation_error", "Choose a valid time range.", "days");
        }
    }

    static int offset(int page) {
        return (Math.max(1, page) - 1) * PAGE_SIZE;
    }

    public Result history(UUID userId, String round, Integer days, int page) {
        validate(round, days);
        int current = Math.max(1, page);

        // Only fixed text is joined into the SQL. Every value is a bound parameter.
        StringBuilder where = new StringBuilder("s.user_id = ? AND s.status <> 'active'");
        List<Object> args = new ArrayList<>();
        args.add(userId);
        if (round != null && !round.isBlank()) {
            where.append(" AND s.round_type = ?");
            args.add(round);
        }
        if (days != null && days > 0) {
            where.append(" AND s.started_at >= now() - make_interval(days => ?)");
            args.add(days);
        }

        Integer total = jdbc.queryForObject("SELECT count(*) FROM sessions s WHERE " + where, Integer.class,
                args.toArray());

        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(PAGE_SIZE);
        pageArgs.add(offset(current));
        List<Item> items = jdbc.query(
                "SELECT s.id, s.round_type, s.difficulty, s.status, s.started_at, s.ended_at, s.overall_score, "
                        + "(SELECT count(*) FROM turns t WHERE t.session_id = s.id AND t.eval_status = 'scored' AND t.retry_of IS NULL) AS answered, "
                        + "(SELECT count(*) FROM claim_status c WHERE c.session_id = s.id AND c.status = 'supported') AS defended, "
                        + "(SELECT count(*) FROM claim_status c WHERE c.session_id = s.id AND c.status <> 'untested') AS tested "
                        + "FROM sessions s WHERE " + where + " ORDER BY s.started_at DESC LIMIT ? OFFSET ?",
                (rs, n) -> new Item(rs.getObject("id", UUID.class), rs.getString("round_type"),
                        rs.getString("difficulty"), rs.getString("status"),
                        rs.getTimestamp("started_at").toInstant().toString(),
                        rs.getTimestamp("ended_at") == null ? null : rs.getTimestamp("ended_at").toInstant().toString(),
                        rs.getBigDecimal("overall_score") == null ? null : rs.getBigDecimal("overall_score").doubleValue(),
                        rs.getInt("answered"), rs.getInt("defended"), rs.getInt("tested")),
                pageArgs.toArray());

        return new Result(total == null ? 0 : total, current, PAGE_SIZE, items);
    }

    /** The newest interview that is still running, if there is one. */
    public Active active(UUID userId) {
        List<ActiveSession> found = jdbc.query(
                "SELECT id, round_type, difficulty, started_at FROM sessions "
                        + "WHERE user_id = ? AND status = 'active' ORDER BY started_at DESC LIMIT 1",
                (rs, n) -> new ActiveSession(rs.getObject("id", UUID.class), rs.getString("round_type"),
                        rs.getString("difficulty"), rs.getTimestamp("started_at").toInstant().toString()),
                userId);
        return new Active(found.isEmpty() ? null : found.get(0));
    }
}