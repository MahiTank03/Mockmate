package com.mockmate.engine;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.mockmate.ai.AiOutputException;
import com.mockmate.ai.Json;
import com.mockmate.ai.LlmException;
import com.mockmate.ai.LlmProvider;
import com.mockmate.resume.ResumeTextMasker;

@Service
public class AnswerEvaluator {
    public static final String PROMPT_VERSION = "evaluate-v1";
    public static final String RUBRIC_VERSION = "rubric-v1";

    private static final Logger log = LoggerFactory.getLogger(AnswerEvaluator.class);
    private static final int MAX_REPAIRS = 2;
    private static final int MAX_ANSWER = 2000;

    public record ClaimRef(UUID id, String text, List<String> earlierAnswers) {}

    public record Input(String difficulty, String question, String answer, List<ClaimRef> claims) {}

    private final LlmProvider llm;
    private final ResumeTextMasker masker;
    private final String system;

    public AnswerEvaluator(LlmProvider llm, ResumeTextMasker masker) {
        this.llm = llm;
        this.masker = masker;
        this.system = loadPrompt(PROMPT_VERSION);
    }

    /** Empty means "we couldn't review that answer". */
    public Optional<Evaluation> evaluate(Input input) {
        String answer = safe(input.answer(), MAX_ANSWER);
        String prompt = userPrompt(input, answer);
        String problem = null;
        for (int attempt = 0; attempt <= MAX_REPAIRS; attempt++) {
            String sent = problem == null ? prompt
                    : prompt + "\n\nYour previous reply was rejected: " + problem + "\nReply with corrected JSON only.";
            try {
                String reply = llm.generate(new LlmProvider.Request(system, sent, 0.1, 900, "evaluate", PROMPT_VERSION)).text();
                return Optional.of(check(Json.parseModelObject(reply), input.claims(), answer));
            } catch (LlmException e) {
                log.warn("Evaluation AI call failed: {}", e.getMessage());
                return Optional.empty();
            } catch (AiOutputException e) {
                problem = e.getMessage();
                log.warn("Evaluation reply rejected on attempt {}: {}", attempt + 1, problem);
            }
        }
        return Optional.empty();
    }

    private String userPrompt(Input input, String answer) {
        StringBuilder sb = new StringBuilder("Difficulty: ").append(input.difficulty())
                .append("\n\n<<<QUESTION\n").append(safe(input.question(), 300)).append("\nQUESTION>>>\n");
        if (input.claims().isEmpty()) {
            sb.append("\nNo claims to judge. Use an empty claim_updates list.\n");
        }
        for (int i = 0; i < input.claims().size(); i++) {
            ClaimRef claim = input.claims().get(i);
            sb.append("\nClaim c").append(i + 1).append(":\n<<<CLAIM\n")
                    .append(safe(claim.text(), 200)).append("\nCLAIM>>>\n");
            for (String earlier : claim.earlierAnswers()) {
                sb.append("Earlier answer about c").append(i + 1).append(":\n<<<EARLIER\n")
                        .append(safe(earlier, 300)).append("\nEARLIER>>>\n");
            }
        }
        return sb.append("\n<<<ANSWER\n").append(answer).append("\nANSWER>>>").toString();
    }

    /** Masks contacts and stops the text from closing our markers. */
    private String safe(String text, int max) {
        String result = masker.mask(text).replaceAll("<{3,}", "<<").replaceAll(">{3,}", ">>");
        return result.length() > max ? result.substring(0, max) : result;
    }

    private static Evaluation check(Map<String, Object> root, List<ClaimRef> claims, String answer) {
        if (!(root.get("scores") instanceof Map<?, ?> scores)) {
            throw new AiOutputException("scores must be an object.");
        }
        int correctness = score(scores, "correctness");
        int depth = score(scores, "depth");
        int clarity = score(scores, "clarity");
        String reason = clean(root.get("reason"), 600);
        if (reason.isEmpty()) {
            throw new AiOutputException("reason must be a short sentence.");
        }
        String followUp = clean(root.get("follow_up_question"), 300);
        if (followUp.length() < 10 || followUp.contains("_OR_NULL")) {
            followUp = null;
        }
        String action = followUp == null ? "next_topic" : action(root.get("next_action"));
        if (action.equals("next_topic")) {
            followUp = null;
        }
        return new Evaluation(correctness, depth, clarity, reason, points(root.get("went_well")),
                points(root.get("improve")), clean(root.get("better_answer_outline"), 600),
                claimUpdates(root.get("claim_updates"), claims, answer), action, followUp);
    }

    /** Small models write this in many ways. It is only a suggestion, so never reject a review for it. */
    private static String action(Object value) {
        String said = clean(value, 40).toLowerCase(Locale.ROOT);
        if (said.contains("hint")) {
            return "hint";
        }
        if (said.contains("next")) {
            return "next_topic";
        }
        return "follow_up";
    }

    private static int score(Map<?, ?> scores, String name) {
        if (scores.get(name) instanceof Number n && n.doubleValue() == Math.rint(n.doubleValue())
                && n.intValue() >= 0 && n.intValue() <= 10) {
            return n.intValue();
        }
        throw new AiOutputException(name + " must be a whole number from 0 to 10.");
    }

    private static List<String> points(Object value) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().map(item -> clean(item, 200)).filter(s -> !s.isEmpty()).limit(3).toList();
    }

    /** Updates for claims we did not ask about are dropped. */
    private static List<Evaluation.ClaimUpdate> claimUpdates(Object value, List<ClaimRef> claims, String answer) {
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        Map<UUID, Evaluation.ClaimUpdate> found = new LinkedHashMap<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m)) {
                continue;
            }
            String ref = clean(m.get("claim_id"), 10);
            ClaimStatus status = switch (clean(m.get("status"), 20).toLowerCase(Locale.ROOT)) {
                case "supported" -> ClaimStatus.SUPPORTED;
                case "vague" -> ClaimStatus.VAGUE;
                case "contradicted" -> ClaimStatus.CONTRADICTED;
                default -> null;
            };
            for (int i = 0; i < claims.size(); i++) {
                if (status != null && ref.equalsIgnoreCase("c" + (i + 1))) {
                    UUID id = claims.get(i).id();
                    found.put(id, new Evaluation.ClaimUpdate(id, status, excerpt(m.get("evidence"), answer),
                            clean(m.get("better"), 300)));
                }
            }
        }
        return List.copyOf(found.values());
    }

    /** Evidence must be the student's real words, never something the AI made up. */
    private static String excerpt(Object quoted, String answer) {
        String flat = clean(answer, MAX_ANSWER);
        String quote = clean(quoted, 200);
        if (!quote.isEmpty() && flat.toLowerCase(Locale.ROOT).contains(quote.toLowerCase(Locale.ROOT))) {
            return quote;
        }
        return flat.length() > 160 ? flat.substring(0, 160) : flat;
    }

    static String clean(Object value, int max) {
        if (!(value instanceof String s)) {
            return "";
        }
        String result = s.replaceAll("\\s+", " ").strip();
        return result.length() > max ? result.substring(0, max) : result;
    }

    static String loadPrompt(String name) {
        try (InputStream in = new ClassPathResource("prompts/" + name + ".txt").getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load the prompt " + name, e);
        }
    }
}
