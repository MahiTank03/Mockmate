package com.mockmate.study;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Reads a CSV file saved by Excel or Google Sheets: quotes, commas or semicolons, and line breaks inside cells. */
final class CsvReader {
    record Table(List<String> header, List<List<String>> rows) {
        /** The position of a column, ignoring capital letters and spaces, or -1 when it is missing. */
        int column(String name) {
            String wanted = name.strip().toLowerCase(Locale.ROOT);
            for (int i = 0; i < header.size(); i++) {
                if (header.get(i).strip().toLowerCase(Locale.ROOT).equals(wanted)) {
                    return i;
                }
            }
            return -1;
        }

        /** A cell of a row, or an empty text when the row is too short or the column is missing. */
        static String cell(List<String> row, int column) {
            return column >= 0 && column < row.size() ? row.get(column) : "";
        }
    }

    private CsvReader() {}

    static Table read(String text) {
        String clean = text.startsWith("\uFEFF") ? text.substring(1) : text;
        char delimiter = delimiterOf(clean);
        List<List<String>> records = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < clean.length(); i++) {
            char c = clean.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < clean.length() && clean.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    cell.append(c);
                }
            } else if (c == '"' && cell.length() == 0) {
                quoted = true;
            } else if (c == delimiter) {
                row.add(cell.toString());
                cell.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < clean.length() && clean.charAt(i + 1) == '\n') {
                    i++;
                }
                row.add(cell.toString());
                cell.setLength(0);
                addRecord(records, row);
                row = new ArrayList<>();
            } else {
                cell.append(c);
            }
        }
        if (cell.length() > 0 || !row.isEmpty()) {
            row.add(cell.toString());
            addRecord(records, row);
        }
        if (records.isEmpty()) {
            return new Table(List.of(), List.of());
        }
        return new Table(records.get(0), records.subList(1, records.size()));
    }

    /** Rows with nothing in them are left out. */
    private static void addRecord(List<List<String>> records, List<String> row) {
        if (row.stream().anyMatch(cell -> !cell.isBlank())) {
            records.add(row);
        }
    }

    /** Excel in some countries saves with semicolons or tabs. The header line shows which one. */
    private static char delimiterOf(String text) {
        int end = 0;
        while (end < text.length() && text.charAt(end) != '\n' && text.charAt(end) != '\r') {
            end++;
        }
        String first = text.substring(0, end);
        long commas = first.chars().filter(ch -> ch == ',').count();
        long semicolons = first.chars().filter(ch -> ch == ';').count();
        long tabs = first.chars().filter(ch -> ch == '\t').count();
        if (tabs > commas && tabs > semicolons) {
            return '\t';
        }
        return semicolons > commas ? ';' : ',';
    }
}