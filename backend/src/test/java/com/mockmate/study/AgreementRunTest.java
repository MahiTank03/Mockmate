package com.mockmate.study;

import static org.assertj.core.api.Assertions.assertThat;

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
import java.util.Random;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * Writes the agreement report. Real data: -Dagreement=true (reads the key and rater files in eval/export).
 * To try the tool on made-up scores: -Dagreement=demo. The folder can be changed with -DagreementFolder=...
 */
@EnabledIfSystemProperty(named = "agreement", matches = "true|demo")
class AgreementRunTest {
    @Test
    void writeAgreementReport() throws Exception {
        boolean demo = "demo".equals(System.getProperty("agreement"));
        List<String> console = new ArrayList<>();
        AgreementAnalysis.Input input = demo
                ? demoInput()
                : loadInput(Path.of(System.getProperty("agreementFolder", "../eval/export")), console);
        AgreementAnalysis.Output output = AgreementAnalysis.analyse(input, 2000, 42L);

        Path results = Path.of(System.getProperty("resultsFolder", "../eval/results"));
        Files.createDirectories(results);
        String base = (demo ? "agreement-DEMO-" : "agreement-")
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"));
        Files.writeString(results.resolve(base + ".md"), output.markdown(), StandardCharsets.UTF_8);
        Files.writeString(results.resolve(base + "-items.csv"), output.itemsCsv(), StandardCharsets.UTF_8);

        System.out.println("Answers scored by the AI: " + input.items().size());
        System.out.println("Raters used: " + input.raters().size());
        console.forEach(System.out::println);
        input.warnings().forEach(w -> System.out.println("Warning: " + w));
        System.out.println("Report saved: " + results.resolve(base + ".md").toAbsolutePath().normalize());

        assertThat(input.raters())
                .as("No usable rater files. Save each rater's sheet as eval/export/rater-<name>.csv")
                .isNotEmpty();
    }

    private static AgreementAnalysis.Input loadInput(Path folder, List<String> console) throws Exception {
        Path keyFile = folder.resolve("key-PRIVATE.csv");
        assertThat(keyFile).as("key-PRIVATE.csv was not found in " + folder.toAbsolutePath().normalize()).exists();
        CsvReader.Table key = CsvReader.read(Files.readString(keyFile, StandardCharsets.UTF_8));
        int id = need(key, "item_id");
        int round = key.column("round");
        int model = key.column("model");
        int prompt = key.column("prompt_version");
        int rubric = key.column("rubric_version");
        int correctness = need(key, "ai_correctness");
        int depth = need(key, "ai_depth");
        int clarity = need(key, "ai_clarity");
        int overall = need(key, "ai_overall");

        List<AgreementAnalysis.AiItem> items = new ArrayList<>();
        Map<String, AgreementAnalysis.AiItem> byId = new LinkedHashMap<>();
        for (List<String> row : key.rows()) {
            String itemId = CsvReader.Table.cell(row, id).strip();
            if (itemId.isEmpty()) {
                continue;
            }
            AgreementAnalysis.AiItem item = new AgreementAnalysis.AiItem(itemId,
                    CsvReader.Table.cell(row, round).strip(),
                    Double.parseDouble(CsvReader.Table.cell(row, correctness).strip()),
                    Double.parseDouble(CsvReader.Table.cell(row, depth).strip()),
                    Double.parseDouble(CsvReader.Table.cell(row, clarity).strip()),
                    Double.parseDouble(CsvReader.Table.cell(row, overall).strip()),
                    CsvReader.Table.cell(row, model).strip(), CsvReader.Table.cell(row, prompt).strip(),
                    CsvReader.Table.cell(row, rubric).strip());
            items.add(item);
            byId.put(itemId, item);
        }

        List<Path> files;
        try (Stream<Path> list = Files.list(folder)) {
            files = list
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).matches("rater-.+\\.csv"))
                    .filter(p -> !p.getFileName().toString().equalsIgnoreCase("rater-sheet.csv"))
                    .sorted()
                    .toList();
        }

        List<AgreementAnalysis.Rater> raters = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        for (int f = 0; f < files.size(); f++) {
            String fileLabel = "Rater file " + (f + 1);
            CsvReader.Table sheet = CsvReader.read(Files.readString(files.get(f), StandardCharsets.UTF_8));
            int idCol = sheet.column("item_id");
            int cCol = sheet.column("correctness");
            int dCol = sheet.column("depth");
            int clCol = sheet.column("clarity");
            if (idCol < 0 || cCol < 0 || dCol < 0 || clCol < 0) {
                warnings.add(fileLabel + " is missing one of the columns item_id, correctness, depth, clarity, "
                        + "so it was left out.");
                continue;
            }
            Map<String, AgreementAnalysis.Rating> ratings = new LinkedHashMap<>();
            for (List<String> row : sheet.rows()) {
                String itemId = CsvReader.Table.cell(row, idCol).strip();
                if (itemId.isEmpty()) {
                    continue;
                }
                if (!byId.containsKey(itemId)) {
                    warnings.add(fileLabel + ": " + itemId + " is not in the key file, so it was ignored.");
                    continue;
                }
                String rawC = CsvReader.Table.cell(row, cCol);
                String rawD = CsvReader.Table.cell(row, dCol);
                String rawCl = CsvReader.Table.cell(row, clCol);
                if (rawC.isBlank() && rawD.isBlank() && rawCl.isBlank()) {
                    continue; // not rated
                }
                try {
                    Double c = score(rawC);
                    Double d = score(rawD);
                    Double cl = score(rawCl);
                    if (c == null || d == null || cl == null) {
                        warnings.add(fileLabel + ": " + itemId + " has some scores missing, so it was skipped.");
                    } else if (outOfRange(c) || outOfRange(d) || outOfRange(cl)) {
                        warnings.add(fileLabel + ": " + itemId + " has a score outside 0 to 10, so it was skipped.");
                    } else {
                        ratings.put(itemId, new AgreementAnalysis.Rating(c, d, cl));
                    }
                } catch (NumberFormatException e) {
                    warnings.add(fileLabel + ": " + itemId + " has a score that is not a number, so it was skipped.");
                }
            }
            if (ratings.isEmpty()) {
                warnings.add(fileLabel + " has no scores, so it was left out.");
                continue;
            }
            String label = AgreementAnalysis.label(raters.size());
            console.add(label + " = " + files.get(f).getFileName() + " (" + ratings.size() + " answers)");
            raters.add(new AgreementAnalysis.Rater(label, ratings));
        }
        return new AgreementAnalysis.Input(items, raters, warnings, false);
    }

    private static int need(CsvReader.Table table, String column) {
        int index = table.column(column);
        if (index < 0) {
            throw new IllegalStateException("The key file has no column called " + column);
        }
        return index;
    }

    private static Double score(String raw) {
        String text = raw.strip();
        return text.isEmpty() ? null : Double.valueOf(text.replace(',', '.'));
    }

    private static boolean outOfRange(double value) {
        return value < 0 || value > 10;
    }

    /** 48 made-up answers and 3 made-up raters, to try the tool. Clearly marked synthetic in the report. */
    private static AgreementAnalysis.Input demoInput() {
        Random random = new Random(7);
        List<AgreementAnalysis.AiItem> items = new ArrayList<>();
        double[] bias = {-0.3, 0.0, 0.3};
        List<Map<String, AgreementAnalysis.Rating>> byRater = new ArrayList<>();
        for (int r = 0; r < 3; r++) {
            byRater.add(new LinkedHashMap<>());
        }
        for (int i = 0; i < 48; i++) {
            String itemId = String.format(Locale.ROOT, "Q%03d", i + 1);
            double quality = 2 + random.nextDouble() * 7;
            int c = clip(quality + random.nextGaussian());
            int d = clip(quality + random.nextGaussian());
            int cl = clip(quality + random.nextGaussian());
            double overall = Math.round((c + d + cl) * 10 / 3.0) / 10.0;
            items.add(new AgreementAnalysis.AiItem(itemId, "technical", c, d, cl, overall, "demo-model",
                    "demo-prompt", "demo-rubric"));
            for (int r = 0; r < 3; r++) {
                if (random.nextDouble() < 0.08) {
                    continue; // this rater skipped the answer
                }
                byRater.get(r).put(itemId, new AgreementAnalysis.Rating(
                        clip(quality + bias[r] + random.nextGaussian() * 1.2),
                        clip(quality + bias[r] + random.nextGaussian() * 1.2),
                        clip(quality + bias[r] + random.nextGaussian() * 1.2)));
            }
        }
        List<AgreementAnalysis.Rater> raters = new ArrayList<>();
        for (int r = 0; r < 3; r++) {
            raters.add(new AgreementAnalysis.Rater(AgreementAnalysis.label(r), byRater.get(r)));
        }
        return new AgreementAnalysis.Input(items, raters, List.of(), true);
    }

    private static int clip(double value) {
        return (int) Math.max(0L, Math.min(10L, Math.round(value)));
    }
}