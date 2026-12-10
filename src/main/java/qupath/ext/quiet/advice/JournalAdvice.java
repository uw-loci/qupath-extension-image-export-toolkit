package qupath.ext.quiet.advice;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import qupath.ext.quiet.export.ExportCategory;
import qupath.ext.quiet.export.PanelCellGeometry;
import qupath.ext.quiet.export.PanelComposer;
import qupath.ext.quiet.export.PanelExportConfig;
import qupath.ext.quiet.export.PanelTextSizes;
import qupath.ext.quiet.journal.JournalCheck;
import qupath.ext.quiet.journal.JournalCheck.Result;
import qupath.ext.quiet.journal.JournalCheck.Status;
import qupath.ext.quiet.journal.JournalSelection;
import qupath.ext.quiet.journal.TextSize;

/**
 * Turns the journal check of a Panel / Montage figure into advice items.
 */
final class JournalAdvice {

    private static final ResourceBundle resources =
            ResourceBundle.getBundle("qupath.ext.quiet.ui.strings");

    private JournalAdvice() {
        // Utility class
    }

    /**
     * Check the figure as the layout will export it.
     *
     * @param config     the panel settings, with a journal chosen
     * @param cellWidth  cell width in figure pixels
     * @param cellHeight cell height in figure pixels
     * @param placements where each placed image sits in its cell
     * @param maxLines   the most caption lines on any cell
     * @return advice items; empty when no journal is chosen
     */
    static List<AdviceItem> items(PanelExportConfig config, int cellWidth, int cellHeight,
                                  List<PanelCellGeometry.Placement> placements, int maxLines) {
        JournalSelection selection = config.getJournal();
        if (selection == null) {
            return List.of();
        }
        long[] size = PanelComposer.computeFigureSize(config, cellWidth, cellHeight, maxLines);
        boolean legendPossible = config.getLegendMode().isOnce()
                && config.getRecipeCategory() == ExportCategory.RENDERED;
        var texts = PanelTextSizes.of(config, cellWidth, cellHeight, placements, legendPossible);
        var items = new ArrayList<>(items(selection, config.getFigureDpi(), size[0], size[1], texts,
                legendPossible));
        if (PanelTextSizes.recipeDrawsUnmeasuredText(config)) {
            items.add(new AdviceItem(AdviceSeverity.INFO,
                    resources.getString("advice.journal.unmeasuredText.title"),
                    resources.getString("advice.journal.unmeasuredText.description"),
                    null, resources.getString("advice.journal.unmeasuredText.action"), null));
        }
        return items;
    }

    /**
     * The advice items for known figure facts.
     *
     * @param legendNote true to say the legend band is not part of the size
     */
    static List<AdviceItem> items(JournalSelection selection, double dpi, double widthPx,
                                  double heightPx, List<TextSize> texts, boolean legendNote) {
        var results = JournalCheck.evaluate(selection, dpi, widthPx, heightPx, texts);
        String journal = journalName(selection);
        String dpiText = number(dpi);
        String note = legendNote ? " " + resources.getString("advice.journal.legendNote") : "";
        var items = new ArrayList<AdviceItem>();
        boolean needsDpi = false;
        for (Result r : results) {
            if (r.status() == Status.NEEDS_DPI) {
                needsDpi = true;
            } else if (r.status() == Status.FAIL) {
                items.add(failure(r, journal, dpiText, note));
            }
        }
        if (needsDpi) {
            items.add(new AdviceItem(AdviceSeverity.INFO,
                    resources.getString("advice.journal.needsDpi.title"),
                    String.format(resources.getString("advice.journal.needsDpi.description"),
                            journal),
                    null, resources.getString("advice.journal.needsDpi.action"), null));
        } else if (items.isEmpty()) {
            double smallest = Double.NaN;
            for (var t : texts) {
                double pt = JournalCheck.pointsAtDpi(t.px(), dpi);
                smallest = Double.isNaN(smallest) ? pt : Math.min(smallest, pt);
            }
            var missing = selection.rules().notStated(selection.column());
            items.add(new AdviceItem(AdviceSeverity.INFO,
                    resources.getString("advice.journal.ok.title"),
                    String.format(resources.getString("advice.journal.ok.description"),
                            dpiText, number1(JournalCheck.mmAtDpi(widthPx, dpi)),
                            number1(JournalCheck.mmAtDpi(heightPx, dpi)),
                            Double.isNaN(smallest) ? "-" : number1(smallest), journal,
                            missing.isEmpty() ? "-" : String.join(", ", missing)) + note,
                    null, "", null));
        }
        return items;
    }

    private static AdviceItem failure(Result r, String journal, String dpi, String note) {
        String key = switch (r.rule()) {
            case MIN_WIDTH -> "advice.journal.minWidth";
            case MAX_WIDTH -> "advice.journal.maxWidth";
            case MAX_HEIGHT -> "advice.journal.maxHeight";
            case MIN_TEXT -> "advice.journal.minText";
            case MIN_RESOLUTION -> "advice.journal.minResolution";
        };
        String description;
        String action;
        switch (r.rule()) {
            case MIN_TEXT -> {
                description = String.format(resources.getString(key + ".description"), dpi,
                        kindText(r.kind()), number1(r.actual()), journal,
                        number(r.limit()));
                action = String.format(resources.getString(key + ".action"),
                        control(r.kind()), number(r.needed()));
            }
            case MIN_RESOLUTION -> {
                description = String.format(resources.getString(key + ".description"), dpi,
                        journal, number(r.limit()));
                action = String.format(resources.getString(key + ".action"),
                        number(r.needed()));
            }
            default -> {
                description = String.format(resources.getString(key + ".description"), dpi,
                        number1(r.actual()), journal, number(r.limit())) + note;
                action = String.format(resources.getString(key + ".action"),
                        number(r.needed()));
            }
        }
        return new AdviceItem(AdviceSeverity.WARNING, resources.getString(key + ".title"),
                description, null, action, null);
    }

    /** Plain-language name of a text kind; a legend alone may not exist in this figure. */
    private static String kindText(TextSize.Kind kind) {
        return kind == TextSize.Kind.LEGEND
                ? kind.description() + " (if the figure has a legend)" : kind.description();
    }

    private static String control(TextSize.Kind kind) {
        return resources.getString(switch (kind) {
            case CAPTION -> "advice.journal.minText.control.caption";
            case CAPTION_AND_LEGEND, LEGEND -> "advice.journal.minText.control.legend";
            case PANEL_LABEL -> "advice.journal.minText.control.panelLabel";
            case SCALE_BAR -> "advice.journal.minText.control.scaleBar";
        });
    }

    private static String journalName(JournalSelection s) {
        var column = s.column();
        return s.rules().name() + (column != null && s.rules().columns().size() > 1
                ? " (" + column.label() + ")" : "");
    }

    private static String number(double v) {
        return v == Math.rint(v) ? Long.toString((long) v) : String.format(Locale.ROOT, "%.2f", v);
    }

    private static String number1(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
