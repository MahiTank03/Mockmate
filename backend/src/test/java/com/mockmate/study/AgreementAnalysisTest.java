package com.mockmate.study;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class AgreementAnalysisTest {
    private static AgreementAnalysis.AiItem ai(String id, int score, String model) {
        return new AgreementAnalysis.AiItem(id, "technical", score, score, score, score, model, "evaluate-v1", "rubric-v1");
    }

    private static List<AgreementAnalysis.AiItem> items(int count) {
        List<AgreementAnalysis.AiItem> list = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            list.add(ai(String.format("Q%03d", i), i, "model-x"));
        }
        return list;
    }

    private static AgreementAnalysis.Rater rater(String name, List<AgreementAnalysis.AiItem> items, int shift) {
        Map<String, AgreementAnalysis.Rating> ratings = new LinkedHashMap<>();
        for (AgreementAnalysis.AiItem item : items) {
            int score = (int) Math.max(0, Math.min(10, item.correctness() + shift));
            ratings.put(item.id(), new AgreementAnalysis.Rating(score, score, score));
        }
        return new AgreementAnalysis.Rater(name, ratings);
    }

    private static AgreementAnalysis.Output run(AgreementAnalysis.Input input) {
        return AgreementAnalysis.analyse(input, 200, 1L);
    }

    @Test
    void whenTheAiAndTheRatersAgreeExactlyEverythingIsPerfect() {
        List<AgreementAnalysis.AiItem> items = items(10);
        AgreementAnalysis.Input input = new AgreementAnalysis.Input(items,
                List.of(rater("Rater A", items, 0), rater("Rater B", items, 0)), List.of(), false);

        String md = run(input).markdown();

        assertThat(md).contains("1.00 [1.00, 1.00]");
        assertThat(md).contains("100%");
        assertThat(md).contains("No answer has a gap of 3 points or more.");
        assertThat(md).contains("No problems found in the files.");
        assertThat(md).doesNotContain("SYNTHETIC");
    }

    @Test
    void aSyntheticRunIsClearlyMarked() {
        List<AgreementAnalysis.AiItem> items = items(10);
        AgreementAnalysis.Input input = new AgreementAnalysis.Input(items,
                List.of(rater("Rater A", items, 0)), List.of(), true);

        assertThat(run(input).markdown()).contains("SYNTHETIC DATA").contains("must not be quoted");
    }

    @Test
    void oneRaterIsNotEnoughToCompareHumansWithHumans() {
        List<AgreementAnalysis.AiItem> items = items(10);
        AgreementAnalysis.Input input = new AgreementAnalysis.Input(items,
                List.of(rater("Rater A", items, 0)), List.of(), false);

        assertThat(run(input).markdown()).contains("This needs at least two raters.");
    }

    @Test
    void aBigGapBetweenTheAiAndTheHumansIsListedByItemId() {
        List<AgreementAnalysis.AiItem> items = new ArrayList<>(items(10));
        items.set(4, ai("Q005", 9, "model-x")); // the AI gives 9, the raters give 5
        AgreementAnalysis.Input input = new AgreementAnalysis.Input(items,
                List.of(rater("Rater A", items(10), 0), rater("Rater B", items(10), 0)), List.of(), false);

        String md = run(input).markdown();

        assertThat(md).contains("| Q005 |").contains("+4.00");
    }

    @Test
    void aMixOfModelsIsFlagged() {
        List<AgreementAnalysis.AiItem> items = new ArrayList<>(items(10));
        items.set(0, ai("Q001", 1, "model-y"));
        AgreementAnalysis.Input input = new AgreementAnalysis.Input(items,
                List.of(rater("Rater A", items, 0)), List.of(), false);

        assertThat(run(input).markdown()).contains("more than one model");
    }

    @Test
    void fileWarningsAreShownUnderDataChecks() {
        List<AgreementAnalysis.AiItem> items = items(10);
        AgreementAnalysis.Input input = new AgreementAnalysis.Input(items,
                List.of(rater("Rater A", items, 0)), List.of("Rater file 1: Q099 is not in the key file."), false);

        String md = run(input).markdown();

        assertThat(md).contains("## Data checks").contains("Q099 is not in the key file.");
        assertThat(md).doesNotContain("No problems found");
    }

    @Test
    void fewAnswersGetAnHonestWarning() {
        List<AgreementAnalysis.AiItem> items = items(10);
        AgreementAnalysis.Input input = new AgreementAnalysis.Input(items,
                List.of(rater("Rater A", items, 0), rater("Rater B", items, 1)), List.of(), false);

        assertThat(run(input).markdown()).contains("Fewer than 30 answers were compared");
    }

    @Test
    void theReportAndTheItemsFileHoldNoNamesAndNoAnswerText() {
        List<AgreementAnalysis.AiItem> items = items(10);
        AgreementAnalysis.Input input = new AgreementAnalysis.Input(items,
                List.of(rater("Rater A", items, 0)), List.of(), false);

        AgreementAnalysis.Output output = run(input);

        assertThat(AgreementAnalysis.label(0)).isEqualTo("Rater A");
        assertThat(AgreementAnalysis.label(2)).isEqualTo("Rater C");
        String[] lines = output.itemsCsv().split("\n");
        assertThat(lines).hasSize(11);
        assertThat(lines[0]).startsWith("item_id,round,ai_correctness");
        assertThat(lines[1]).startsWith("Q001,technical,1.00");
        assertThat(output.itemsCsv()).doesNotContain("answer").doesNotContain("question");
    }

    @Test
    void answersNobodyRatedLeaveTheirHumanColumnsEmpty() {
        List<AgreementAnalysis.AiItem> items = items(3);
        Map<String, AgreementAnalysis.Rating> only = new LinkedHashMap<>();
        only.put("Q001", new AgreementAnalysis.Rating(1, 1, 1));
        AgreementAnalysis.Input input = new AgreementAnalysis.Input(items,
                List.of(new AgreementAnalysis.Rater("Rater A", only)), List.of(), false);

        String[] lines = run(input).itemsCsv().split("\n");

        assertThat(lines[3]).isEqualTo("Q003,technical,3.00,3.00,3.00,3.00,0,,,,,");
    }
}