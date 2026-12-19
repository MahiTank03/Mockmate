package com.mockmate.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.json.JsonParserFactory;

import com.mockmate.ai.HostedProvider;
import com.mockmate.ai.LlmProvider;
import com.mockmate.ai.OllamaProvider;
import com.mockmate.resume.ResumeTextMasker;

/**
 * Scores the same made-up answers many times with the real evaluator and prompt, and reports how much the
 * scores move. It only runs with -Deval=true. Settings: -Druns=5 (runs per answer), -Dlimit=12 (first N answers).
 * Provider: AI_PROVIDER=ollama (default) or hosted, with the same variables as the app.
 */
@EnabledIfSystemProperty(named = "eval", matches = "true")
class ConsistencyEvalTest {
    private record Sample(String id, String band, String difficulty, String question, String answer, String claim) {}

    @Test
    void measureHowMuchScoresMove() throws IOException {
        int runs = Integer.getInteger("runs", 5);
        int limit = Integer.getInteger("limit", Integer.MAX_VALUE);
        LlmProvider llm = provider();
        AnswerEvaluator evaluator = new AnswerEvaluator(llm, new ResumeTextMasker());
        List<Sample> samples = loadSamples().stream().limit(limit).toList();

        StringBuilder csv = new StringBuilder("sample,band,run,correctness,depth,clarity,overall,claim_status,seconds\n");
        List<ConsistencyStats.Summary> summaries = new ArrayList<>();
        Map<String, List<Double>> scoresByBand = new LinkedHashMap<>();
        int ok = 0;

        for (int i = 0; i < samples.size(); i++) {
            Sample s = samples.get(i);
            List<Double> overalls = new ArrayList<>();
            List<String> claimStatuses = new ArrayList<>();
            int failed = 0;
            List<AnswerEvaluator.ClaimRef> claims = s.claim() == null
                    ? List.of()
                    : List.of(new AnswerEvaluator.ClaimRef(
                            UUID.nameUUIDFromBytes(s.id().getBytes(StandardCharsets.UTF_8)), s.claim(), List.of()));

            for (int run = 1; run <= runs; run++) {
                java.util.concurrent.locks.LockSupport.parkNanos(Long.getLong("pauseSeconds", 0L) * 1_000_000_000L);
                long started = System.nanoTime();
                Optional<Evaluation> result = evaluator.evaluate(
                        new AnswerEvaluator.Input(s.difficulty(), s.question(), s.answer(), claims));
                long seconds = (System.nanoTime() - started) / 1_000_000_000L;
                if (result.isEmpty()) {
                    failed++;
                    csv.append(s.id()).append(',').append(s.band()).append(',').append(run).append(",,,,,failed,")
                            .append(seconds).append('\n');
                    System.out.printf(Locale.ROOT, "[%d/%d] %s run %d/%d -> no usable review (%ds)%n",
                            i + 1, samples.size(), s.id(), run, runs, seconds);
                    continue;
                }
                Evaluation e = result.get();
                String claimStatus = s.claim() == null ? null
                        : e.claimUpdates().stream().findFirst()
                                .map(u -> u.status().name().toLowerCase(Locale.ROOT)).orElse("none");
                overalls.add(e.overall());
                if (claimStatus != null) {
                    claimStatuses.add(claimStatus);
                }
                ok++;
                csv.append(s.id()).append(',').append(s.band()).append(',').append(run).append(',')
                        .append(e.correctness()).append(',').append(e.depth()).append(',').append(e.clarity())
                        .append(',').append(e.overall()).append(',').append(claimStatus == null ? "" : claimStatus)
                        .append(',').append(seconds).append('\n');
                System.out.printf(Locale.ROOT, "[%d/%d] %s run %d/%d -> %.1f (%ds)%n",
                        i + 1, samples.size(), s.id(), run, runs, e.overall(), seconds);
            }
            summaries.add(ConsistencyStats.summarize(s.id(), s.band(), overalls, failed, claimStatuses));
            scoresByBand.computeIfAbsent(s.band(), k -> new ArrayList<>()).addAll(overalls);
        }

        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"));
        Path folder = Path.of(System.getProperty("evalResults", "../eval/results"));
        Files.createDirectories(folder);
        Files.writeString(folder.resolve("consistency-" + stamp + ".csv"), csv.toString(), StandardCharsets.UTF_8);
        String report = report(llm, runs, summaries, ConsistencyStats.separation(scoresByBand));
        Files.writeString(folder.resolve("consistency-" + stamp + ".md"), report, StandardCharsets.UTF_8);
        System.out.println(report);
        System.out.println("Saved in " + folder.toAbsolutePath().normalize());

        assertThat(ok).as("The model gave no usable review at all. Is Ollama running?").isGreaterThan(0);
    }

    private static String report(LlmProvider llm, int runs, List<ConsistencyStats.Summary> summaries,
                                 ConsistencyStats.Separation separation) {
        StringBuilder md = new StringBuilder("# Consistency report\n\n");
        md.append("- Date: ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy HH:mm"))).append('\n');
        md.append("- Provider and model: ").append(llm.name()).append(" / ").append(llm.model()).append('\n');
        md.append("- Prompt and rubric: ").append(AnswerEvaluator.PROMPT_VERSION).append(" / ")
                .append(AnswerEvaluator.RUBRIC_VERSION).append('\n');
        md.append("- Runs per answer: ").append(runs).append(", answers: ").append(summaries.size()).append("\n\n");
        md.append("| Answer | Band | Runs ok | Mean | Min-Max | SD | Within 1 | Claim status |\n");
        md.append("|---|---|---|---|---|---|---|---|\n");

        double sdTotal = 0;
        int sdCount = 0;
        int unstable = 0;
        for (ConsistencyStats.Summary s : summaries) {
            md.append("| ").append(s.id()).append(" | ").append(s.band()).append(" | ")
                    .append(s.runs()).append('/').append(s.runs() + s.failed()).append(" | ")
                    .append(num(s.mean())).append(" | ").append(num(s.min())).append('-').append(num(s.max()))
                    .append(" | ").append(num(s.sd())).append(" | ")
                    .append(Double.isNaN(s.withinOne()) ? "n/a" : Math.round(s.withinOne() * 100) + "%").append(" | ")
                    .append(s.claimMode() == null ? "-" : s.claimMode() + " " + Math.round(s.claimAgreement() * 100) + "%")
                    .append(" |\n");
            if (!Double.isNaN(s.sd()) && s.runs() > 1) {
                sdTotal += s.sd();
                sdCount++;
            }
            if (s.unstable()) {
                unstable++;
            }
        }
        md.append("\n## Summary\n\n");
        md.append("- Average spread (SD) of the overall score: ").append(sdCount == 0 ? "n/a" : num(sdTotal / sdCount)).append('\n');
        md.append("- Answers whose score moved by 2 points or more: ").append(unstable).append(" of ").append(summaries.size()).append('\n');
        md.append("- Average score per band: ").append(separation.bandMeans()).append('\n');
        md.append("- Weak < average < strong: ").append(separation.ordered() ? "yes" : "NO").append('\n');
        md.append("- Every strong run above every weak run: ").append(separation.clean() ? "yes" : "NO").append("\n\n");
        md.append("How to read this: SD is how much one answer's score wobbles between runs (smaller is better). ")
                .append("'Within 1' is the share of runs within 1 point of the middle score. ")
                .append("All answers are made up, so this report holds no student data.\n");
        return md.toString();
    }

    private static String num(double value) {
        return Double.isNaN(value) ? "n/a" : String.format(Locale.ROOT, "%.1f", value);
    }

    private static List<Sample> loadSamples() throws IOException {
        Path path = Path.of(System.getProperty("evalSamples", "../eval/samples.json"));
        Map<String, Object> root = JsonParserFactory.getJsonParser().parseMap(Files.readString(path, StandardCharsets.UTF_8));
        List<Sample> samples = new ArrayList<>();
        for (Object item : (List<?>) root.get("samples")) {
            Map<?, ?> m = (Map<?, ?>) item;
            samples.add(new Sample(text(m, "id"), text(m, "band"), text(m, "difficulty"), text(m, "question"),
                    text(m, "answer"), m.get("claim") == null ? null : text(m, "claim")));
        }
        return samples;
    }

    private static String text(Map<?, ?> m, String key) {
        return String.valueOf(m.get(key));
    }

    private static LlmProvider provider() {
        if ("hosted".equalsIgnoreCase(env("AI_PROVIDER", "ollama"))) {
            return new HostedProvider(env("HOSTED_BASE_URL", ""), env("HOSTED_API_KEY", ""), env("HOSTED_MODEL", ""),
                    Boolean.parseBoolean(env("HOSTED_JSON_MODE", "true")), 120, 2000);
        }
        return new OllamaProvider(env("OLLAMA_BASE_URL", "http://localhost:11434"), env("OLLAMA_MODEL", "llama3.2:3b"), 300);
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}