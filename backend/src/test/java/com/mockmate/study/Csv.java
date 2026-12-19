package com.mockmate.study;

/** Writes CSV cells that are safe to open in Excel or Google Sheets. */
final class Csv {
    private Csv() {}

    static String cell(String value) {
        if (value == null) {
            return "";
        }
        String text = value;
        // A cell that starts with these characters can be run as a formula by a spreadsheet.
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        boolean quote = text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r");
        text = text.replace("\"", "\"\"");
        return quote ? "\"" + text + "\"" : text;
    }

    static String row(Object... cells) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(cell(cells[i] == null ? "" : String.valueOf(cells[i])));
        }
        return line.append('\n').toString();
    }
}