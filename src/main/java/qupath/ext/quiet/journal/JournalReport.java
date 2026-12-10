package qupath.ext.quiet.journal;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The journal check as lines of plain ASCII text for the export record.
 */
public final class JournalReport {

    private JournalReport() {
        // Utility class
    }

    /**
     * Describe the rules used and the result of every check.
     *
     * @param selection the journal and column type
     * @param dpi       the figure's resolution; 0 or less means not set
     * @param widthPx   figure width in pixels as exported
     * @param heightPx  figure height in pixels as exported
     * @param texts     the text QuIET drew
     * @return the lines, starting with a heading
     */
    public static List<String> recordLines(JournalSelection selection, double dpi,
                                           double widthPx, double heightPx,
                                           List<TextSize> texts) {
        return recordLines(selection, dpi, widthPx, heightPx, texts, false);
    }

    /**
     * As {@link #recordLines(JournalSelection, double, double, double, List)}, saying when
     * the recipe draws text in the cells that was not measured.
     *
     * @param unmeasuredText true if object names or annotation text are drawn in the cells
     */
    public static List<String> recordLines(JournalSelection selection, double dpi,
                                           double widthPx, double heightPx,
                                           List<TextSize> texts, boolean unmeasuredText) {
        var rules = selection.rules();
        var column = selection.column();
        var lines = new ArrayList<String>();
        lines.add("Journal Figure Check (advisory)");
        lines.add("-------------------------------");
        lines.add("Journal: " + rules.name()
                + (column != null && rules.columns().size() > 1 ? " - " + column.label() : ""));
        lines.add("Rules used: " + rulesText(rules, column));
        List<String> missing = rules.notStated(column);
        if (!missing.isEmpty()) {
            lines.add("Not stated by the journal (not checked): " + String.join(", ", missing));
        }
        lines.add("Guidelines: " + (rules.url() != null ? rules.url()
                : "none (values typed by the user)"));
        lines.add("Accessed: " + (rules.accessed() != null ? rules.accessed() : "not applicable")
                + " (journals change their rules; the guidelines page is the authority)");
        if (dpi > 0) {
            lines.add("Figure resolution set in QuIET: " + num(dpi) + " dpi"
                    + " (QuIET does not write this into the image file)");
            lines.add("Figure size at that resolution: "
                    + num1(JournalCheck.mmAtDpi(widthPx, dpi)) + " x "
                    + num1(JournalCheck.mmAtDpi(heightPx, dpi)) + " mm ("
                    + Math.round(widthPx) + " x " + Math.round(heightPx) + " px)");
        } else {
            lines.add("Figure resolution set in QuIET: not set; size, text and resolution"
                    + " were not checked");
        }
        lines.add("Checks:");
        for (var r : JournalCheck.evaluate(selection, dpi, widthPx, heightPx, texts)) {
            lines.add("  " + describe(r));
        }
        if (unmeasuredText) {
            lines.add("Not measured: object names and annotation text drawn inside the cells"
                    + " by the recipe");
        }
        return lines;
    }

    /** The limits of a journal as one line. */
    static String rulesText(JournalRules rules, JournalRules.ColumnType column) {
        var parts = new ArrayList<String>();
        if (column != null && column.minWidthMm() != null) {
            parts.add("width >= " + num(column.minWidthMm()) + " mm");
        }
        if (column != null && column.maxWidthMm() != null) {
            parts.add("width <= " + num(column.maxWidthMm()) + " mm");
        }
        if (rules.maxHeightMm() != null) {
            parts.add("height <= " + num(rules.maxHeightMm()) + " mm");
        }
        if (rules.minFontPt() != null) {
            parts.add("text >= " + num(rules.minFontPt()) + " pt");
        }
        if (rules.minDpi() != null) {
            parts.add("resolution >= " + num(rules.minDpi()) + " dpi");
        }
        return parts.isEmpty() ? "none stated" : String.join("; ", parts);
    }

    private static String describe(JournalCheck.Result r) {
        String name = switch (r.rule()) {
            case MIN_WIDTH -> "Minimum width";
            case MAX_WIDTH -> "Maximum width";
            case MAX_HEIGHT -> "Maximum height";
            case MIN_TEXT -> "Smallest " + (r.kind() != null ? r.kind().description() : "text");
            case MIN_RESOLUTION -> "Resolution";
        };
        String unit = switch (r.rule()) {
            case MIN_TEXT -> " pt";
            case MIN_RESOLUTION -> " dpi";
            default -> " mm";
        };
        return name + ": " + switch (r.status()) {
            case PASS -> "pass (" + actual(r) + unit + ", limit " + num(r.limit())
                    + unit + ")";
            case FAIL -> "FAIL (" + actual(r) + unit + ", limit " + num(r.limit()) + unit
                    + "; " + fix(r) + ")";
            case NOT_STATED -> "not stated by the journal, not checked";
            case NEEDS_DPI -> "not checked, no figure resolution set";
            case NOT_APPLICABLE -> "no text drawn by QuIET";
        };
    }

    private static String actual(JournalCheck.Result r) {
        return r.rule() == JournalCheck.Rule.MIN_RESOLUTION ? num(r.actual()) : num1(r.actual());
    }

    /** What value would pass, as short text. */
    static String fix(JournalCheck.Result r) {
        return switch (r.rule()) {
            case MIN_WIDTH -> "needs at least " + Math.round(r.needed()) + " px";
            case MAX_WIDTH, MAX_HEIGHT -> "needs at most " + Math.round(r.needed()) + " px";
            case MIN_TEXT -> "needs a font of at least " + Math.round(r.needed()) + " px";
            case MIN_RESOLUTION -> "needs at least " + num(r.needed()) + " dpi";
        };
    }

    private static String num(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : String.format(Locale.ROOT, "%.2f", v);
    }

    private static String num1(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
