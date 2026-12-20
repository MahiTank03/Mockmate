package com.mockmate.study;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class CsvReaderTest {
    @Test
    void readsQuotedCellsWithCommasQuotesAndLineBreaks() {
        String text = "item_id,answer,correctness\n"
                + "Q001,\"I used JWT, and \"\"stateless\"\" sessions\",7\n"
                + "Q002,\"line one\nline two\",5\n";

        CsvReader.Table table = CsvReader.read(text);

        assertThat(table.header()).containsExactly("item_id", "answer", "correctness");
        assertThat(table.rows()).hasSize(2);
        assertThat(table.rows().get(0).get(1)).isEqualTo("I used JWT, and \"stateless\" sessions");
        assertThat(table.rows().get(1).get(1)).isEqualTo("line one\nline two");
        assertThat(table.rows().get(1).get(2)).isEqualTo("5");
    }

    @Test
    void removesTheByteOrderMarkAndHandlesWindowsLineEndings() {
        CsvReader.Table table = CsvReader.read("\uFEFFitem_id,depth\r\nQ001,6\r\nQ002,8\r\n");

        assertThat(table.column("item_id")).isZero();
        assertThat(table.rows()).hasSize(2);
        assertThat(table.rows().get(1)).containsExactly("Q002", "8");
    }

    @Test
    void understandsSemicolonsFromExcelInSomeCountries() {
        CsvReader.Table table = CsvReader.read("item_id;correctness;depth\nQ001;7,5;6\n");

        assertThat(table.header()).containsExactly("item_id", "correctness", "depth");
        assertThat(table.rows().get(0)).containsExactly("Q001", "7,5", "6");
    }

    @Test
    void findsColumnsWhateverTheCapitalLettersAndSpaces() {
        CsvReader.Table table = CsvReader.read(" Item_ID , Correctness \nQ1,3\n");

        assertThat(table.column("item_id")).isZero();
        assertThat(table.column("correctness")).isEqualTo(1);
        assertThat(table.column("missing")).isEqualTo(-1);
    }

    @Test
    void skipsEmptyRowsAndTreatsShortRowsAsHavingEmptyCells() {
        CsvReader.Table table = CsvReader.read("a,b,c\n\n,,\nx,y\n");

        assertThat(table.rows()).hasSize(1);
        List<String> row = table.rows().get(0);
        assertThat(CsvReader.Table.cell(row, 1)).isEqualTo("y");
        assertThat(CsvReader.Table.cell(row, 2)).isEmpty();
        assertThat(CsvReader.Table.cell(row, 9)).isEmpty();
    }

    @Test
    void anEmptyFileGivesAnEmptyTable() {
        CsvReader.Table table = CsvReader.read("");

        assertThat(table.header()).isEmpty();
        assertThat(table.rows()).isEmpty();
    }
}