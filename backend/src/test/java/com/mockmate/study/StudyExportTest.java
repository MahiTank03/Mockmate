package com.mockmate.study;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.json.JsonParserFactory;

/**
 * Writes an anonymised sheet for human raters, and a private key with the AI's scores. Run with -Dexport=true.
 * Settings: -DmaxItems=60 -DperUser=3 -Dseed=1234 -Dmodel=the-model-name (only answers scored by that model).
 * The database login comes from POSTGRES_* in the environment. Nothing personal is printed to the screen.
 */
@EnabledIfSystemProperty(named = "export", matches = "true")
class StudyExportTest {
    private record Row(UUID turnId, UUID userId, String name, String email, String round, String model, String prompt,
                       String rubric, String topic, String question, String answer, double correctness, double depth,
                       double clarity, String parsed) {}

    private static final String SQL = "SELECT t.id AS turn_id, u.id AS user_id, u.display_name, u.email, "
            + "s.round_type, s.model, s.prompt_version, s.rubric_version, coalesce(t.topic_tags[1], 'Other') AS topic, "
            + "t.question, t.answer, (t.scores->>'correctness')::numeric AS c, (t.scores->>'depth')::numeric AS d, "
            + "(t.scores->>'clarity')::numeric AS cl, CAST(r.parsed AS text) AS parsed "
            + "FROM turns t JOIN sessions s ON s.id = t.session_id JOIN users u ON u.id = s.user_id "
            + "LEFT JOIN resumes r ON r.id = s.resume_id "
            + "WHERE t.retry_of IS NULL AND t.eval_status = 'scored' AND t.answer IS NOT NULL "
            + "AND length(trim(t.answer)) > 0 AND s.status = 'completed' AND u.research_consent = true "
            + "AND u.role = 'student'";

    @Test
    void exportAnonymisedAnswers() throws Exception {
        int maxItems = Integer.getInteger("maxItems", 60);
        int perUser = Integer.getInteger("perUser", 3);
        long seed = Long.getLong("seed", 1234L);
        String model = System.getProperty("model", "");

        List<String> extras = readExtras();
        List<Row> eligible = load(model);
        List<Row> picked = ExportSelection.pick(eligible, Row::userId, perUser, maxItems, seed);

        StringBuilder sheet = new StringBuilder(Csv.row("item_id", "round", "topic", "question", "answer",
                "correctness", "depth", "clarity", "notes"));
        StringBuilder key = new StringBuilder(Csv.row("item_id", "turn_id", "round", "topic", "model", "prompt_version",
                "rubric_version", "ai_correctness", "ai_depth", "ai_clarity", "ai_overall"));
        StringBuilder check = new StringBuilder(Csv.row("item_id", "changes_made"));
        Map<String, Integer> byModel = new TreeMap<>();
        Set<UUID> users = new HashSet<>();
        int rowsWithChanges = 0;

        for (int i = 0; i < picked.size(); i++) {
            Row r = picked.get(i);
            String id = String.format(Locale.ROOT, "Q%03d", i + 1);
            List<Anonymizer.Term> terms = Anonymizer.termsFor(r.name(), r.email(), collegeOf(r.parsed()), extras);
            Anonymizer.Result question = Anonymizer.redact(r.question(), terms);
            Anonymizer.Result answer = Anonymizer.redact(r.answer(), terms);
            int changes = question.replacements() + answer.replacements();
            if (changes > 0) {
                rowsWithChanges++;
            }
            double overall = Math.round((r.correctness() + r.depth() + r.clarity()) / 3.0 * 10) / 10.0;

            sheet.append(Csv.row(id, r.round(), r.topic(), question.text(), answer.text(), "", "", "", ""));
            key.append(Csv.row(id, r.turnId(), r.round(), r.topic(), r.model(), r.prompt(), r.rubric(),
                    r.correctness(), r.depth(), r.clarity(), overall));
            check.append(Csv.row(id, changes));
            byModel.merge(r.model() == null ? "unknown" : r.model(), 1, Integer::sum);
            users.add(r.userId());
        }

        Path folder = Path.of(System.getProperty("exportFolder", "../eval/export"));
        Files.createDirectories(folder);
        writeCsv(folder.resolve("rater-sheet.csv"), sheet);
        writeCsv(folder.resolve("key-PRIVATE.csv"), key);
        writeCsv(folder.resolve("redaction-check.csv"), check);
        Files.writeString(folder.resolve("INSTRUCTIONS-FOR-RATERS.md"), raterInstructions(), StandardCharsets.UTF_8);

        String summary = "Eligible answers (students who agreed to research use): " + eligible.size() + "\n"
                + "Answers exported: " + picked.size() + " from " + users.size() + " students\n"
                + "By model: " + byModel + "\n"
                + "Rows where something was hidden: " + rowsWithChanges + "\n"
                + "Saved in " + folder.toAbsolutePath().normalize() + "\n";
        Files.writeString(folder.resolve("summary.txt"), summary, StandardCharsets.UTF_8);
        System.out.println(summary);

        assertThat(picked).as("Nothing to export. Testers must finish a session and switch on "
                + "'Share anonymised answers for research' in Settings.").isNotEmpty();
    }

    private static List<Row> load(String model) throws Exception {
        String sql = model.isBlank() ? SQL : SQL + " AND s.model = ?";
        String url = "jdbc:postgresql://" + env("POSTGRES_HOST", "localhost") + ":" + env("POSTGRES_PORT", "5432")
                + "/" + env("POSTGRES_DB", "mockmate");
        List<Row> rows = new ArrayList<>();
        try (Connection con = DriverManager.getConnection(url, env("POSTGRES_USER", "mockmate"),
                env("POSTGRES_PASSWORD", ""));
             PreparedStatement ps = con.prepareStatement(sql)) {
            if (!model.isBlank()) {
                ps.setString(1, model);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new Row(rs.getObject("turn_id", UUID.class), rs.getObject("user_id", UUID.class),
                            rs.getString("display_name"), rs.getString("email"), rs.getString("round_type"),
                            rs.getString("model"), rs.getString("prompt_version"), rs.getString("rubric_version"),
                            rs.getString("topic"), rs.getString("question"), rs.getString("answer"),
                            rs.getDouble("c"), rs.getDouble("d"), rs.getDouble("cl"), rs.getString("parsed")));
                }
            }
        }
        return rows;
    }

    /** One name, company or place per line in eval/redact-extra.txt. Lines starting with # are notes. */
    private static List<String> readExtras() throws Exception {
        Path file = Path.of(System.getProperty("redactExtra", "../eval/redact-extra.txt"));
        if (!Files.exists(file)) {
            return List.of();
        }
        return Files.readAllLines(file, StandardCharsets.UTF_8).stream()
                .map(line -> line.replace("\uFEFF", "").strip())
                .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                .toList();
    }

    private static String collegeOf(String parsed) {
        if (parsed == null || parsed.isBlank()) {
            return "";
        }
        try {
            Map<String, Object> root = JsonParserFactory.getJsonParser().parseMap(parsed);
            if (root.get("education") instanceof Map<?, ?> education && education.get("college") instanceof String s) {
                return s;
            }
        } catch (RuntimeException e) {
            // A resume we cannot read just means no college name to hide.
        }
        return "";
    }

    /** A byte order mark at the start makes Excel read the file as UTF-8. */
    private static void writeCsv(Path path, StringBuilder content) throws Exception {
        Files.writeString(path, "\uFEFF" + content, StandardCharsets.UTF_8);
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    private static String raterInstructions() {
        return """
                # How to score these answers

                You will see interview answers from students, with the question that was asked.
                Please give each answer three scores from 0 to 10. Write them in the columns
                `correctness`, `depth` and `clarity`. The `notes` column is optional.

                - **Correctness:** Is what the student said right? Wrong facts lower this score.
                - **Depth:** Did they go beyond the surface? Reasons, trade-offs, a real example, what could fail.
                - **Clarity:** Is it easy to follow, specific and well organised?

                **Scale for a student at this level:** 0-2 missing or wrong, 3-4 weak, 5-6 partly good,
                7-8 good, 9-10 excellent.

                Rules:
                1. Score only what is written. A short answer can be correct but shallow.
                2. Work alone. Do not discuss your scores with the other raters until everyone has finished.
                3. You will not see the AI's scores, on purpose.
                4. Names and contact details were hidden. If you recognise someone, do not tell anyone, and do not
                   try to find out who wrote an answer.
                5. These answers are private. Do not copy them anywhere else, and delete the file when you are done.

                Thank you for helping.
                """;
    }
}