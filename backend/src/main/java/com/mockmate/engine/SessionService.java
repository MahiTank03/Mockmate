package com.mockmate.engine;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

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
    private static final int TURN_CAP = 16;
    private static final Set<String> ROUNDS = Set.of("hr", "technical", "project", "dsa");
    private static final Set<String> LEVELS = Set.of("beginner", "intermediate", "advanced");

    public record Today(int used, int limit, boolean resumeReady, String difficulty) {}

    public record Created(UUID id, int remaining) {}

    private final UserRepository users;
    private final ResumeRepository resumes;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public SessionService(UserRepository users, ResumeRepository resumes, JdbcTemplate jdbc, Clock clock) {
        this.users = users;
        this.resumes = resumes;
        this.jdbc = jdbc;
        this.clock = clock;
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

        jdbc.queryForList("SELECT id FROM users WHERE id = ? FOR UPDATE", userId);
        LocalDate day = localDate(clock.instant(), user.getTimezone());
        int used = used(userId, day);
        if (used >= DAILY_LIMIT) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "daily_limit",
                    "You've used today's 3 sessions. Come back tomorrow.");
        }
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO sessions (id, user_id, resume_id, round_type, difficulty, turn_cap, local_date) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                id, userId, resume.getId(), round, difficulty, TURN_CAP, java.sql.Date.valueOf(day));
        // Every claim starts as untested. The database copies the claim text, so the report
        // can still show it after the resume changes.
        jdbc.update("INSERT INTO claim_status (session_id, claim_id, status) "
                + "SELECT ?, c.id, 'untested' FROM claims c WHERE c.resume_id = ?", id, resume.getId());
        return new Created(id, DAILY_LIMIT - used - 1);
    }

    private int used(UUID userId, LocalDate day) {
        Integer count = jdbc.queryForObject("SELECT count(*) FROM sessions WHERE user_id = ? AND local_date = ?",
                Integer.class, userId, java.sql.Date.valueOf(day));
        return count == null ? 0 : count;
    }

    private User user(UUID userId) {
        return users.findById(userId).orElseThrow(ApiException::notFound);
    }
}