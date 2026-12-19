package com.mockmate.jd;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.mockmate.common.ApiException;
import com.mockmate.resume.ParsedResume;
import com.mockmate.resume.Resume;
import com.mockmate.resume.ResumeData;
import com.mockmate.resume.ResumeRepository;

@Service
public class JdMatchService {
    static final int MIN_TEXT = 50;
    static final int MAX_TEXT = 6000;
    static final int MAX_PER_HOUR = 5;
    static final String AI_CALLS_24H =
            "SELECT count(*) FROM ai_calls WHERE provider = 'hosted' AND created_at > now() - interval '24 hours'";
    /** The newest result of each tested claim, with the round it was tested in. */
    static final String LATEST_EVIDENCE = "SELECT claim_text, status, round_type FROM ("
            + "SELECT DISTINCT ON (lower(cs.claim_text)) cs.claim_text, cs.status, s.round_type "
            + "FROM claim_status cs JOIN sessions s ON s.id = cs.session_id "
            + "WHERE s.user_id = ? AND s.status = 'completed' AND cs.status <> 'untested' "
            + "ORDER BY lower(cs.claim_text), s.started_at DESC) latest";

    private final ResumeRepository resumes;
    private final JdSkillExtractor extractor;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final long dailyCallBudget;
    private final RecentCalls recent = new RecentCalls(MAX_PER_HOUR, Duration.ofHours(1));

    public JdMatchService(ResumeRepository resumes, JdSkillExtractor extractor, JdbcTemplate jdbc, Clock clock,
                          @Value("${mockmate.ai.daily-call-budget:${AI_DAILY_CALL_BUDGET:0}}") long dailyCallBudget) {
        this.resumes = resumes;
        this.extractor = extractor;
        this.jdbc = jdbc;
        this.clock = clock;
        this.dailyCallBudget = dailyCallBudget;
    }

    public JdMatcher.Result match(UUID userId, String rawText) {
        String text = rawText == null ? "" : rawText.strip();
        if (text.length() < MIN_TEXT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation_error",
                    "Paste the full job description, at least a few lines.", "text");
        }
        if (text.length() > MAX_TEXT) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation_error",
                    "The job description can be up to " + MAX_TEXT + " characters.", "text");
        }
        Resume resume = resumes.findFirstByUserIdOrderByCreatedAtDesc(userId)
                .filter(Resume::isConfirmed)
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, "resume_not_confirmed",
                        "Confirm your resume first."));
        if (!recent.tryAcquire(userId, clock.instant())) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "rate_limited",
                    "You can match " + MAX_PER_HOUR + " job descriptions per hour. Try again later.");
        }
        if (aiBudgetUsedUp()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ai_budget",
                    "MockMate has used up today's free AI allowance. Please try again tomorrow.");
        }

        List<String> jobSkills = extractor.extract(text).orElseThrow(() -> new ApiException(
                HttpStatus.SERVICE_UNAVAILABLE, "ai_failed", "We couldn't read the job description. Try again."));
        if (jobSkills.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation_error",
                    "We couldn't find any skills in that text. Paste the full job description.", "text");
        }

        ParsedResume parsed = ResumeData.fromStored(resumes.findParsedJson(resume.getId(), userId).orElse(null));
        List<JdMatcher.Evidence> evidence = jdbc.query(LATEST_EVIDENCE,
                (rs, n) -> new JdMatcher.Evidence(rs.getString("claim_text"), rs.getString("status"),
                        rs.getString("round_type")),
                userId);
        return JdMatcher.match(jobSkills, parsed, evidence);
    }

    private boolean aiBudgetUsedUp() {
        if (dailyCallBudget <= 0) {
            return false;
        }
        Long calls = jdbc.queryForObject(AI_CALLS_24H, Long.class);
        return calls != null && calls >= dailyCallBudget;
    }
}