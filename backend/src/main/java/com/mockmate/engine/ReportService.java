package com.mockmate.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;

import com.mockmate.common.ApiException;

@Service
public class ReportService {
    /** A topic needs at least this many scored answers before we show a number. */
    static final int MIN_ANSWERS = 2;
    private static final String[] NUMBER_WORDS = {"no", "one", "two", "three", "four", "five"};

    public record ClaimResult(String text, String kind, String status, String evidence, String better) {}

    public record Topic(String name, int answers, Double average) {}

    /** round and focus are set when the step can be practised as a session. focus is a claim to explain. */
    public record Step(String title, String text, String round, String focus) {
        public Step(String title, String text) {
            this(title, text, null, null);
        }
    }

    /** One question that was retried. first and second are the average of the three scores. */
    public record RetryResult(String question, double first, double second, double change) {}

    public record Report(UUID id, String round, String difficulty, String status, String endedAt, int asked,
                         int answered, Double overall, String headline, String summary, int claimsTotal,
                         int claimsDefended, List<ClaimResult> claims, List<Topic> topics,
                         List<String> strengths, List<String> weaknesses, List<Step> nextSteps,
                         List<RetryResult> retries) {}

    private record Head(Double overall, String endedAt) {}

    private record Scored(String topic, double average, InterviewView.Feedback feedback) {}

    private final InterviewRepository repo;
    private final JdbcTemplate jdbc;

    public ReportService(InterviewRepository repo, JdbcTemplate jdbc) {
        this.repo = repo;
        this.jdbc = jdbc;
    }

    public Report report(UUID userId, UUID sessionId) {
        InterviewRepository.SessionRow s = repo.find(sessionId, userId).orElseThrow(ApiException::notFound);
        if ("active".equals(s.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "session_active", "Finish this session to see its report.");
        }
        Head head = jdbc.query("SELECT overall_score, ended_at FROM sessions WHERE id = ? AND user_id = ?",
                (rs, n) -> new Head(
                        rs.getBigDecimal("overall_score") == null ? null : rs.getBigDecimal("overall_score").doubleValue(),
                        rs.getTimestamp("ended_at") == null ? null : rs.getTimestamp("ended_at").toInstant().toString()),
                sessionId, userId).stream().findFirst().orElseThrow(ApiException::notFound);

        Map<UUID, String> tags = new HashMap<>();
        jdbc.query("SELECT id, topic_tags[1] AS topic FROM turns WHERE session_id = ?",
                (RowCallbackHandler) rs -> tags.put(rs.getObject("id", UUID.class), rs.getString("topic")),
                sessionId);

        // repo.turns() leaves retries out, so every number below is about first attempts.
        List<InterviewRepository.TurnRow> turns = repo.turns(sessionId);
        List<Scored> scored = new ArrayList<>();
        for (InterviewRepository.TurnRow t : turns) {
            if (!"scored".equals(t.evalStatus())) {
                continue;
            }
            InterviewView.Feedback f = EngineJson.readFeedback(t.scoresJson(), t.reason(), t.feedbackJson());
            if (f == null) {
                continue;
            }
            String topic = tags.get(t.id());
            scored.add(new Scored(topic == null || topic.isBlank() ? "Other" : topic,
                    (f.correctness() + f.depth() + f.clarity()) / 3.0, f));
        }

        List<ClaimResult> claims = jdbc.query("SELECT claim_text, claim_kind, status, evidence, better_explanation "
                        + "FROM claim_status WHERE session_id = ? ORDER BY CASE status WHEN 'contradicted' THEN 0 "
                        + "WHEN 'vague' THEN 1 WHEN 'supported' THEN 2 ELSE 3 END, claim_text",
                (rs, n) -> new ClaimResult(rs.getString("claim_text"), rs.getString("claim_kind"),
                        rs.getString("status"), rs.getString("evidence"), rs.getString("better_explanation")),
                sessionId);
        int toFix = (int) claims.stream().filter(c -> isWeak(c.status())).count();
        int defended = (int) claims.stream().filter(c -> "supported".equals(c.status())).count();

        Map<String, List<Double>> byTopic = new LinkedHashMap<>();
        double sumC = 0;
        double sumD = 0;
        double sumL = 0;
        for (Scored sc : scored) {
            byTopic.computeIfAbsent(sc.topic(), k -> new ArrayList<>()).add(sc.average());
            sumC += sc.feedback().correctness();
            sumD += sc.feedback().depth();
            sumL += sc.feedback().clarity();
        }
        List<Topic> topics = topics(byTopic);
        int n = scored.size();

        return new Report(s.id(), s.round(), s.difficulty(), s.status(), head.endedAt(), turns.size(), n,
                head.overall(), headline(head.overall(), toFix),
                n == 0 ? "No answers were reviewed in this session." : summary(sumC / n, sumD / n, sumL / n),
                claims.size(), defended, claims, topics,
                strengths(scored), weaknesses(scored), nextSteps(claims, topics), retries(sessionId));
    }

    /** Questions that were retried in this session, with the first and second attempt scores. */
    private List<RetryResult> retries(UUID sessionId) {
        return jdbc.query("SELECT o.question AS question, "
                        + "((o.scores->>'correctness')::numeric + (o.scores->>'depth')::numeric "
                        + "+ (o.scores->>'clarity')::numeric) / 3 AS first_try, "
                        + "((r.scores->>'correctness')::numeric + (r.scores->>'depth')::numeric "
                        + "+ (r.scores->>'clarity')::numeric) / 3 AS second_try "
                        + "FROM turns r JOIN turns o ON o.id = r.retry_of "
                        + "WHERE r.session_id = ? AND r.eval_status = 'scored' AND o.eval_status = 'scored' "
                        + "ORDER BY o.seq",
                (rs, n) -> {
                    double first = rs.getBigDecimal("first_try").doubleValue();
                    double second = rs.getBigDecimal("second_try").doubleValue();
                    return new RetryResult(rs.getString("question"), round1(first), round1(second),
                            round1(second - first));
                },
                sessionId);
    }

    private static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }

    static boolean isWeak(String status) {
        return "vague".equals(status) || "contradicted".equals(status);
    }

    static String headline(Double overall, int toFix) {
        if (overall == null) {
            return "No answers to review";
        }
        String base = overall >= 8 ? "Strong session"
                : overall >= 7 ? "Solid foundation"
                : overall >= 4 ? "Good start, room to grow"
                : "Early days, keep practising";
        if (toFix == 0) {
            return base;
        }
        String count = toFix < NUMBER_WORDS.length ? NUMBER_WORDS[toFix] : String.valueOf(toFix);
        return base + ", " + count + (toFix == 1 ? " claim" : " claims") + " to fix";
    }

    static String summary(double correctness, double depth, double clarity) {
        String[] names = {"correctness", "depth", "clarity"};
        double[] values = {correctness, depth, clarity};
        int hi = 0;
        int lo = 0;
        for (int i = 1; i < values.length; i++) {
            if (values[i] > values[hi]) {
                hi = i;
            }
            if (values[i] < values[lo]) {
                lo = i;
            }
        }
        if (values[hi] - values[lo] < 0.5) {
            return "Your correctness, depth and clarity were about level.";
        }
        return "Your " + names[hi] + " was strongest. Your " + names[lo] + " has the most room to grow.";
    }

    static List<Topic> topics(Map<String, List<Double>> byTopic) {
        List<Topic> out = new ArrayList<>();
        byTopic.forEach((name, values) -> {
            Double average = null;
            if (values.size() >= MIN_ANSWERS) {
                double avg = values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
                average = Math.round(avg * 10) / 10.0;
            }
            out.add(new Topic(name, values.size(), average));
        });
        return out;
    }

    private static List<String> strengths(List<Scored> scored) {
        List<Scored> best = new ArrayList<>(scored);
        best.sort(Comparator.comparingDouble(Scored::average).reversed());
        return firstLines(best, true);
    }

    private static List<String> weaknesses(List<Scored> scored) {
        List<Scored> worst = new ArrayList<>(scored);
        worst.sort(Comparator.comparingDouble(Scored::average));
        return firstLines(worst, false);
    }

    private static List<String> firstLines(List<Scored> ordered, boolean wentWell) {
        List<String> out = new ArrayList<>();
        for (Scored sc : ordered) {
            List<String> lines = wentWell ? sc.feedback().wentWell() : sc.feedback().improve();
            if (lines != null && !lines.isEmpty() && lines.get(0) != null && !lines.get(0).isBlank()
                    && !out.contains(lines.get(0))) {
                out.add(lines.get(0));
            }
            if (out.size() == 2) {
                break;
            }
        }
        return out;
    }

    private static List<Step> nextSteps(List<ClaimResult> claims, List<Topic> topics) {
        List<Step> steps = new ArrayList<>();
        for (ClaimResult c : claims) {
            if (steps.size() == 2) {
                break;
            }
            if (isWeak(c.status())) {
                String text = c.better() != null && !c.better().isBlank()
                        ? "Try: " + c.better()
                        : "Practise a short, specific answer with one real example.";
                steps.add(new Step("Explain: " + shorten(c.text()), text, "project", c.text()));
            }
        }
        topics.stream()
                .filter(t -> t.average() != null && t.average() < 7)
                .min(Comparator.comparingDouble(Topic::average))
                .ifPresent(t -> steps.add(new Step("Revisit " + t.name(),
                        "Your average here was " + t.average() + " out of 10.", roundForTopic(t.name()), null)));
        return steps;
    }

    /** The round that practises a topic of the report. */
    static String roundForTopic(String topic) {
        return switch (topic == null ? "" : topic) {
            case "Communication" -> "hr";
            case "DSA" -> "dsa";
            case "Project" -> "project";
            default -> "technical";
        };
    }

    private static String shorten(String text) {
        return text.length() <= 60 ? text : text.substring(0, 57) + "...";
    }
}