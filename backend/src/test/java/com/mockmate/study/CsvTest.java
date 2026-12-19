package com.mockmate.study;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CsvTest {
    @Test
    void quotesCellsWithCommasQuotesAndNewlines() {
        assertThat(Csv.cell("plain")).isEqualTo("plain");
        assertThat(Csv.cell("a, b")).isEqualTo("\"a, b\"");
        assertThat(Csv.cell("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(Csv.cell("line1\nline2")).isEqualTo("\"line1\nline2\"");
    }

    @Test
    void stopsAnAnswerFromRunningAsASpreadsheetFormula() {
        assertThat(Csv.cell("=HYPERLINK(\"http://evil\")")).startsWith("\"'=HYPERLINK");
        assertThat(Csv.cell("+1")).isEqualTo("'+1");
        assertThat(Csv.cell("@SUM(A1)")).isEqualTo("'@SUM(A1)");
        assertThat(Csv.cell("-5")).isEqualTo("'-5");
    }

    @Test
    void buildsARowEndingWithANewline() {
        assertThat(Csv.row("a", 2, null, "x,y")).isEqualTo("a,2,,\"x,y\"\n");
    }
}