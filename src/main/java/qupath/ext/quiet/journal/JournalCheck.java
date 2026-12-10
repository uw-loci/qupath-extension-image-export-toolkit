package qupath.ext.quiet.journal;

import java.util.ArrayList;
import java.util.List;

/**
 * Compares a figure's physical size, text size and resolution with a journal's rules.
 * Pure arithmetic; a rule the journal does not state is skipped, never failed.
 */
public final class JournalCheck {

    /** Tolerance for floating-point error at a limit. */
    static final double EPS = 1e-6;

    private static final double MM_PER_INCH = 25.4;
    private static final double POINTS_PER_INCH = 72.0;

    private JournalCheck() {
        // Utility class
    }

    /** What one result is about. */
    public enum Rule {
        MIN_WIDTH, MAX_WIDTH, MAX_HEIGHT, MIN_TEXT, MIN_RESOLUTION
    }

    /** Outcome of one check. */
    public enum Status {
        PASS, FAIL, NOT_STATED, NEEDS_DPI, NOT_APPLICABLE
    }

    /**
     * One check result.
     *
     * @param rule    the rule checked
     * @param status  the outcome
     * @param kind    the text kind for {@link Rule#MIN_TEXT}, else null
     * @param actual  the figure's value in the rule's unit (mm, pt or dpi); NaN if unknown
     * @param limit   the journal's value; NaN if not stated
     * @param needed  a value that would pass: figure pixels for widths and heights, font
     *                pixels for text, dpi for resolution; NaN if none
     */
    public record Result(Rule rule, Status status, TextSize.Kind kind, double actual,
                         double limit, double needed) {
    }

    /**
     * Millimeters covered by pixels at a resolution.
     *
     * @param px  length in pixels
     * @param dpi pixels per inch
     * @return length in mm
     */
    public static double mmAtDpi(double px, double dpi) {
        return px / dpi * MM_PER_INCH;
    }

    /**
     * Points covered by pixels at a resolution.
     *
     * @param px  length in pixels
     * @param dpi pixels per inch
     * @return length in points (1/72 inch)
     */
    public static double pointsAtDpi(double px, double dpi) {
        return px / dpi * POINTS_PER_INCH;
    }

    /**
     * Pixels covered by millimeters at a resolution.
     *
     * @param mm  length in mm
     * @param dpi pixels per inch
     * @return length in pixels
     */
    public static double pixelsForMm(double mm, double dpi) {
        return mm / MM_PER_INCH * dpi;
    }

    /**
     * Pixels covered by points at a resolution.
     *
     * @param pt  length in points
     * @param dpi pixels per inch
     * @return length in pixels
     */
    public static double pixelsForPoints(double pt, double dpi) {
        return pt / POINTS_PER_INCH * dpi;
    }

    /**
     * Run every check.
     *
     * @param selection the journal and column type
     * @param dpi       the figure's resolution; 0 or less means not set
     * @param widthPx   figure width in pixels
     * @param heightPx  figure height in pixels
     * @param texts     the text QuIET draws, may be empty
     * @return one result per rule (one per text kind for the text rule), in a fixed order
     */
    public static List<Result> evaluate(JournalSelection selection, double dpi, double widthPx,
                                        double heightPx, List<TextSize> texts) {
        var rules = selection.rules();
        var column = selection.column();
        boolean hasDpi = dpi > 0;
        var out = new ArrayList<Result>();

        Double minW = column == null ? null : column.minWidthMm();
        Double maxW = column == null ? null : column.maxWidthMm();
        double widthMm = hasDpi ? mmAtDpi(widthPx, dpi) : Double.NaN;
        double heightMm = hasDpi ? mmAtDpi(heightPx, dpi) : Double.NaN;

        out.add(minLimit(Rule.MIN_WIDTH, minW, widthMm, hasDpi, dpi));
        out.add(maxLimit(Rule.MAX_WIDTH, maxW, widthMm, hasDpi, dpi));
        out.add(maxLimit(Rule.MAX_HEIGHT, rules.maxHeightMm(), heightMm, hasDpi, dpi));

        Double minPt = rules.minFontPt();
        if (minPt == null) {
            out.add(new Result(Rule.MIN_TEXT, Status.NOT_STATED, null, Double.NaN,
                    Double.NaN, Double.NaN));
        } else if (texts.isEmpty()) {
            out.add(new Result(Rule.MIN_TEXT, Status.NOT_APPLICABLE, null, Double.NaN,
                    minPt, Double.NaN));
        } else {
            for (var t : texts) {
                if (!hasDpi) {
                    out.add(new Result(Rule.MIN_TEXT, Status.NEEDS_DPI, t.kind(), Double.NaN,
                            minPt, Double.NaN));
                    continue;
                }
                double pt = pointsAtDpi(t.px(), dpi);
                boolean ok = pt >= minPt - EPS;
                out.add(new Result(Rule.MIN_TEXT, ok ? Status.PASS : Status.FAIL, t.kind(), pt,
                        minPt, ok ? Double.NaN : Math.ceil(pixelsForPoints(minPt, dpi) - EPS)));
            }
        }

        Double minDpi = rules.minDpi();
        if (minDpi == null) {
            out.add(new Result(Rule.MIN_RESOLUTION, Status.NOT_STATED, null, Double.NaN,
                    Double.NaN, Double.NaN));
        } else if (!hasDpi) {
            out.add(new Result(Rule.MIN_RESOLUTION, Status.NEEDS_DPI, null, Double.NaN,
                    minDpi, Double.NaN));
        } else {
            boolean ok = dpi >= minDpi - EPS;
            out.add(new Result(Rule.MIN_RESOLUTION, ok ? Status.PASS : Status.FAIL, null, dpi,
                    minDpi, ok ? Double.NaN : minDpi));
        }
        return out;
    }

    private static Result maxLimit(Rule rule, Double limit, double actualMm, boolean hasDpi,
                                   double dpi) {
        if (limit == null) {
            return new Result(rule, Status.NOT_STATED, null, Double.NaN, Double.NaN, Double.NaN);
        }
        if (!hasDpi) {
            return new Result(rule, Status.NEEDS_DPI, null, Double.NaN, limit, Double.NaN);
        }
        boolean ok = actualMm <= limit + EPS;
        return new Result(rule, ok ? Status.PASS : Status.FAIL, null, actualMm, limit,
                ok ? Double.NaN : Math.floor(pixelsForMm(limit, dpi) + EPS));
    }

    private static Result minLimit(Rule rule, Double limit, double actualMm, boolean hasDpi,
                                   double dpi) {
        if (limit == null) {
            return new Result(rule, Status.NOT_STATED, null, Double.NaN, Double.NaN, Double.NaN);
        }
        if (!hasDpi) {
            return new Result(rule, Status.NEEDS_DPI, null, Double.NaN, limit, Double.NaN);
        }
        boolean ok = actualMm >= limit - EPS;
        return new Result(rule, ok ? Status.PASS : Status.FAIL, null, actualMm, limit,
                ok ? Double.NaN : Math.ceil(pixelsForMm(limit, dpi) - EPS));
    }
}
