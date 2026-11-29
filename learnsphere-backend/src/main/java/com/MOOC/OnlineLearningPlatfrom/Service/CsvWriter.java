package com.MOOC.OnlineLearningPlatfrom.Service;

import java.util.List;

/**
 * W8-07: RFC 4180 CSV with spreadsheet formula-injection protection: a cell starting with
 * {@code = + - @}, tab or carriage return is prefixed with {@code '} and quoted.
 */
public final class CsvWriter {

    private final StringBuilder out = new StringBuilder();

    public CsvWriter row(List<?> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) out.append(',');
            out.append(cell(cells.get(i)));
        }
        out.append("\r\n");
        return this;
    }

    public String build() {
        return out.toString();
    }

    static String cell(Object value) {
        if (value == null) return "";
        String s = value.toString();
        boolean formula = !s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0 && !(value instanceof Number);
        if (formula) s = "'" + s;
        if (formula || s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
