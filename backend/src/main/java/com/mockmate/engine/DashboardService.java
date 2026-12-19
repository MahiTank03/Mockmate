package com.mockmate.engine;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {
    static final int EARLY_LIMIT = 3;
    static final int TREND_POINTS = 10;
    private static final int MAX_TOPICS = 8;

    public record Point(String label, String date, double overall) {}

    public record Readiness(String label, String headline, String text, int sessions) {}

    public record Dashboard(int sessionsCompleted, int sessionsThisWeek, Double averageScore, String averageNote,
                            int claimsDefended, int claimsTested, String lastSessionAt, List<Point> trend,
                            List<ReportService.Topic> topics, Readiness readiness,
                            List<ReportService.Step> nextSteps, Double retryImprovement, int retriedQuestions) {}

    private record Done(double overall, Instant started, Instant ended) {}

    private record LatestClaim(String text, String status, String better) {}

    private record RetryStats(int count, Double gain) {}

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public DashboardService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public Dashboard dashboard(UUID userId) {
        List<Done> done = jdbc.query("SELECT overall_score, started_at, ended_at FROM sessions "
                        + "WHERE user_id = ? AND status = 'completed' AND overall_score IS NOT NULL "
                        + "ORDER BY started_at ASC",
                (rs, n) -> new Done(rs.getBigDecimal("overall_score").doubleValue(),
                        rs.getTimestamp("started_at").toInstant(),
                        rs.getTimestamp("ended_at") == null ? null : rs.getTimestamp("ended_at").toInstant()),
                userId);
        List<Double> scores = done.stream().map(Done::overall).toList();

        Instant weekAgo = clock.instant().minus(7, ChronoUnit.DAYS);
        int thisWeek = (int) done.stream().filter(d -> d.started().isAfter(weekAgo)).count();
        String lastEnded = done.stream().map(Done::ended).filter(e -> e != null).max(Instant::compareTo)
                .map(Instant::toString).orElse(null);

        List<Point> trend = new ArrayList<>();
        for (int i = Math.max(0, done.size() - TREND_POINTS); i < done.size(); i++) {
            trend.add(new Point("S" + (i + 1), done.get(i).started().toString(), round1(done.get(i).overall())));
        }

        List<LatestClaim> claims = latestClaims(userId);
        int defended = (int) claims.stream().filter(c -> "supported".equals(c.status())).count();

        List<ReportService.Topic> topics = topics(userId);
        RetryStats retry = retryStats(userId);

        return new Dashboard(done.size(), thisWeek, scores.isEmpty() ? null : round1(mean(scores)),
                scores.isEmpty() ? null : averageNote(scores), defended, claims.size(), lastEnded, trend, topics,
                readiness(scores), nextSteps(claims, topics),
                retry.gain() == null ? null : round1(retry.gain()), retry.count());
    }

    private static String avgOf(String alias) {
        return "((" + alias + ".scores->>'correctness')::numeric + (" + alias + ".scores->>'depth')::numeric + ("
                + alias + ".scores->>'clarity')::numeric) / 3";
    }

    /** Average gain from first try to second try, over every retried question in finished sessions. */
    private RetryStats retryStats(UUID userId) {
        return jdbc.queryForObject("SELECT count(*) AS n, avg(" + avgOf("r") + " - " + avgOf("o") + ") AS gain "
                        + "FROM turns r JOIN turns o ON o.id = r.retry_of JOIN sessions s ON s.id = r.session_id "
                        + "WHERE s.user_id = ? AND s.status = 'completed' "
                        + "AND r.eval_status = 'scored' AND o.eval_status = 'scored'",
                (rs, n) -> new RetryStats(rs.getInt("n"),
                        rs.getBigDecimal("gain") == null ? null : rs.getBigDecimal("gain").doubleValue()),
                userId);
    }

    /** The newest result for each tested claim, so a claim you fixed is not counted against you twice. */
    private List<LatestClaim> latestClaims(UUID userId) {
        return jdbc.query("SELECT claim_text, status, better_explanation FROM ("
                        + "SELECT DISTINCT ON (lower(cs.claim_text)) cs.claim_text, cs.status, cs.better_explanation "
                        + "FROM claim_status cs JOIN sessions s ON s.id = cs.session_id "
                        + "WHERE s.user_id = ? AND s.status = 'completed' AND cs.status <> 'untested' "
                        + "ORDER BY lower(cs.claim_text), s.started_at DESC) latest",
                (rs, n) -> new LatestClaim(rs.getString("claim_text"), rs.getString("status"),
                        rs.getString("better_explanation")),
                userId);
    }

    private List<ReportService.Topic> topics(UUID userId) {
        Map<String, List<Double>> byTopic = new LinkedHashMap<>();
        jdbc.query("SELECT coalesce(t.topic_tags[1], 'Other') AS topic, CAST(t.scores AS text) AS scores, "
                        + "t.reason AS reason, CAST(t.feedback AS text) AS feedback "
                        + "FROM turns t JOIN sessions s ON s.id = t.session_id "
                        + "WHERE s.user_id = ? AND s.status = 'completed' AND t.eval_status = 'scored' "
                        + "AND t.retry_of IS NULL",
                (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    InterviewView.Feedback f = EngineJson.readFeedback(rs.getString("scores"),
                            rs.getString("reason"), rs.getString("feedback"));
                    if (f == null) {
                        return;
                    }
                    String topic = rs.getString("topic");
                    byTopic.computeIfAbsent(topic == null || topic.isBlank() ? "Other" : topic, k -> new ArrayList<>())
                            .add((f.correctness() + f.depth() + f.clarity()) / 3.0);
                },
                userId);
        List<ReportService.Topic> all = new ArrayList<>(ReportService.topics(byTopic));
        // Topics with a number first (best to worst), then the ones without enough data.
        all.sort(Comparator.comparing((ReportService.Topic t) -> t.average() == null)
                .thenComparing(t -> t.average() == null ? 0.0 : -t.average()));
        return all.size() > MAX_TOPICS ? all.subList(0, MAX_TOPICS) : all;
    }

    static double mean(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
    }

    static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** Compares your average with your average before the latest session. */
    static String averageNote(List<Double> scores) {
        if (scores.size() < 2) {
            return "From your first session";
        }
        double now = round1(mean(scores));
        double before = round1(mean(scores.subList(0, scores.size() - 1)));
        if (Math.abs(now - before) < 0.05) {
            return "Same as before";
        }
        return (now > before ? "Up from " : "Down from ") + fmt(before);
    }

    /** Under 3 sessions we show "Early data", not a precise-looking verdict. */
    static Readiness readiness(List<Double> scores) {
        int n = scores.size();
        if (n < EARLY_LIMIT) {
            String text = n == 0
                    ? "Finish your first interview to start."
                    : "Based on " + n + (n == 1 ? " session" : " sessions") + ". Complete " + (EARLY_LIMIT - n)
                            + " more to see a trend instead of a guess.";
            return new Readiness("Early data", "Building up", text, n);
        }
        List<Double> recent = scores.subList(n - 3, n);
        List<Double> earlier = scores.subList(0, n - 3);
        double delta = earlier.isEmpty() ? recent.get(2) - recent.get(0) : mean(recent) - mean(earlier);
        String label = delta >= 0.5 ? "Improving" : delta <= -0.5 ? "Slipping" : "Steady";
        String compare = delta >= 0.5 ? "higher than" : delta <= -0.5 ? "lower than" : "about the same as";
        return new Readiness(label, label, "Based on " + n + " sessions. Your latest scores are " + compare
                + " your earlier ones.", n);
    }

    private static List<ReportService.Step> nextSteps(List<LatestClaim> claims, List<ReportService.Topic> topics) {
        List<ReportService.Step> steps = new ArrayList<>();
        claims.stream()
                .filter(c -> ReportService.isWeak(c.status()))
                .sorted(Comparator.comparing((LatestClaim c) -> !"contradicted".equals(c.status())))
                .limit(2)
                .forEach(c -> steps.add(new ReportService.Step("Explain: " + shorten(c.text()),
                        c.better() != null && !c.better().isBlank()
                                ? "Try: " + c.better()
                                : "Practise a short, specific answer with one real example.", "project", c.text())));
        topics.stream()
                .filter(t -> t.average() != null && t.average() < 7)
                .min(Comparator.comparingDouble(ReportService.Topic::average))
                .ifPresent(t -> steps.add(new ReportService.Step("Revisit " + t.name(),
                        "Your average here is " + t.average() + " out of 10.", ReportService.roundForTopic(t.name()), null)));
        return steps;
    }

    private static String shorten(String text) {
        return text.length() <= 60 ? text : text.substring(0, 57) + "...";
    }
}