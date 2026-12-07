package ch.wisv.events.admin.utils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Builds semicolon-separated CSV files that open safely in spreadsheet programs.
 */
public final class Csv {

    private Csv() {
    }

    /**
     * One CSV line (without line break) of the given values.
     *
     * @param values cell values; null becomes an empty cell
     * @return the line
     */
    public static String line(List<?> values) {
        return values.stream().map(Csv::cell).collect(Collectors.joining(";"));
    }

    /**
     * A single cell: always quoted, quotes doubled, and a leading =, +, -, @, tab or carriage return neutralised with
     * an apostrophe, so a name like "=HYPERLINK(...)" is shown as text instead of run as a formula.
     *
     * @param value cell value, may be null
     * @return quoted cell
     */
    public static String cell(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return '"' + text.replace("\"", "\"\"") + '"';
    }

    /**
     * A file name made of letters, digits, dots, dashes and underscores only, for a Content-Disposition header.
     *
     * @param name   base name, e.g. an event title
     * @param suffix appended after an underscore, e.g. "not_checked_in.csv"
     * @return safe file name
     */
    public static String fileName(String name, String suffix) {
        String base = name == null ? "" : name.replaceAll("[^A-Za-z0-9._-]+", "_").replaceAll("^_+|_+$", "");
        return (base.isEmpty() ? "export" : base) + "_" + suffix;
    }
}
