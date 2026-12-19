package com.mockmate.engine;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mockmate.auth.User;
import com.mockmate.auth.UserRepository;
import com.mockmate.common.ApiException;
import com.mockmate.resume.Resume;
import com.mockmate.resume.ResumeRepository;

@Service
public class SessionService {
    static final int DAILY_LIMIT = 3;
    static final int MAX_FOCUS = 5;
    static final int MAX_FOCUS_LENGTH = 200;
    static final String USED_TODAY =
            "SELECT coalesce(max(sessions_created), 0) FROM session_usage WHERE user_id = ? AND local_date = ?";
    static final String COUNT_UP =
            "INSERT INTO session_usage (user_id, local_date, sessions_created) VALUES (?, ?, 1) "
                    + "ON CONFLICT (user_id, local_date) "
                    + "DO UPDATE SET sessions_created = session_usage.sessions_created + 1";
    static final String AI_CALLS_24H =
            "SELECT count(*) FROM ai_calls WHERE provider = 'hosted' AND created_at > now() - interval '24 hours'";
    private static final int TURN_CAP = 16;
    private static final Set<String> ROUNDS = Set.of("hr", "technical", "project", "dsa");
    private static final Set<String> LEVELS = Set.of("beginner", "intermediate", "advanced");

    public record Today(int used, int limit, boolean resumeReady, String difficulty) {}

    public record Created(UUID id, int remaining) {}

    private final UserRepository users;
    private final ResumeRepository resumes;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final long dailyCallBudget;

    /** dailyCallBudget of 0 means no limit. It protects a free AI plan that allows only so many calls a day. */
    public SessionService(UserRepository users, ResumeRepository resumes, JdbcTemplate jdbc, Clock clock,
                          @Value("${mockmate.ai.daily-call-budget:${AI_DAILY_CALL_BUDGET:0}}") long dailyCallBudget) {
        this.users = users;
        this.resumes = resumes;
        this.jdbc = jdbc;
        this.clock = clock;
        this.dailyCallBudget = dailyCallBudget;
    }

    static LocalDate localDate(Instant now, String timezone) {
        return LocalDate.ofInstant(now, ZoneId.of(timezone));
    }

    public Today today(UUID userId) {
        User user = user(userId);
        boolean ready = resumes.findFirstByUserIdOrderByCreatedAtDesc(userId).map(Resume::isConfirmed).orElse(false);
        return new Today(used(userId, localDate(clock.instant(), user.getTimezone())), DAILY_LIMIT, ready,
                user.getDifficulty());
    }

    @Transactional
    public Created create(UUID userId, String round, String difficulty) {
        return create(userId, round, difficulty, List.of());
    }

    /** focus names the skills or claims to ask about first. It may be empty or null. */
    @Transactional
    public Created create(UUID userId, String round, String difficulty, List<String> focus) {
        if (round == null || !ROUNDS.contains(round)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation_error", "Choose a round.", "roundType");
        }
        if (difficulty == null || !LEVELS.contains(difficulty)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation_error", "Choose a difficulty.", "difficulty");
        }
        User user = user(userId);
        Resume resume = resumes.findFirstByUserIdOrderByCreatedAtDesc(userId)
                .filter(Resume::isConfirmed)
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "resume_not_confirmed",
                        "Confirm your resume first."));

        // Locks this user's row, so two clicks at once cannot both take the last try.
        jdbc.queryForList("SELECT id FROM users WHERE id = ? FOR UPDATE", userId);
        LocalDate day = localDate(clock.instant(), user.getTimezone());
        int used = used(userId, day);
        if (used >= DAILY_LIMIT) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "daily_limit",
                    "You've used today's 3 sessions. Come back tomorrow.");
        }
        if (aiBudgetUsedUp()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ai_budget",
                    "MockMate has used up today's free AI allowance. Please try again tomorrow.");
        }
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO sessions (id, user_id, resume_id, round_type, difficulty, turn_cap, local_date, focus) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, CAST(? AS text[]))",
                id, userId, resume.getId(), round, difficulty, TURN_CAP, java.sql.Date.valueOf(day),
                arrayLiteral(cleanFocus(focus)));
        jdbc.update(COUNT_UP, userId, java.sql.Date.valueOf(day));
        // Every claim starts as untested. The database copies the claim text, so the report
        // can still show it after the resume changes.
        jdbc.update("INSERT INTO claim_status (session_id, claim_id, status) "
                + "SELECT ?, c.id, 'untested' FROM claims c WHERE c.resume_id = ?", id, resume.getId());
        return new Created(id, DAILY_LIMIT - used - 1);
    }

    /** At most 5 short names, with markup and control characters removed and no repeats. */
    static List<String> cleanFocus(List<String> raw) {
        if (raw == null) {
            return List.of();
        }
        Map<String, String> found = new LinkedHashMap<>();
        for (String item : raw) {
            if (item == null) {
                continue;
            }
            String text = item.replaceAll("[\\p{Cntrl}<>]", " ").replaceAll("\\s+", " ").strip();
            if (text.length() > MAX_FOCUS_LENGTH) {
                text = text.substring(0, MAX_FOCUS_LENGTH).strip();
            }
            if (!text.isEmpty()) {
                found.putIfAbsent(text.toLowerCase(Locale.ROOT), text);
            }
            if (found.size() == MAX_FOCUS) {
                break;
            }
        }
        return List.copyOf(found.values());
    }

    /** A PostgreSQL text array written as text, for example {"Kafka","C++, \"x\""}. */
    static String arrayLiteral(List<String> items) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('"').append(items.get(i).replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
        }
        return sb.append('}').toString();
    }

    private boolean aiBudgetUsedUp() {
        if (dailyCallBudget <= 0) {
            return false;
        }
        Long calls = jdbc.queryForObject(AI_CALLS_24H, Long.class);
        return calls != null && calls >= dailyCallBudget;
    }

    private int used(UUID userId, LocalDate day) {
        Integer count = jdbc.queryForObject(USED_TODAY, Integer.class, userId, java.sql.Date.valueOf(day));
        return count == null ? 0 : count;
    }

    private User user(UUID userId) {
        return users.findById(userId).orElseThrow(ApiException::notFound);
    }
}