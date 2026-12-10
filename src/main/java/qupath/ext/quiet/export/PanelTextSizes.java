package qupath.ext.quiet.export;

import java.util.ArrayList;
import java.util.List;

import qupath.ext.quiet.journal.TextSize;

/**
 * The font sizes, in figure pixels, of the text a panel figure draws.
 */
public final class PanelTextSizes {

    private PanelTextSizes() {
        // Utility class
    }

    /**
     * The text sizes of a panel figure.
     *
     * @param config        the panel settings
     * @param cellWidth     cell width in figure pixels
     * @param cellHeight    cell height in figure pixels
     * @param placements    where each placed image sits in its cell
     * @param legendDrawn   true if a shared legend is drawn beside the grid
     * @return the sizes of the text kinds that are drawn; empty if none
     */
    public static List<TextSize> of(PanelExportConfig config, int cellWidth, int cellHeight,
                                    List<PanelCellGeometry.Placement> placements,
                                    boolean legendDrawn) {
        var out = new ArrayList<TextSize>();
        boolean caption = config.hasCaption();
        if (caption || legendDrawn) {
            var kind = caption && legendDrawn ? TextSize.Kind.CAPTION_AND_LEGEND
                    : caption ? TextSize.Kind.CAPTION : TextSize.Kind.LEGEND;
            out.add(new TextSize(kind, config.getCaptionFontSize()));
        }
        if (config.hasPanelLabel()) {
            out.add(new TextSize(TextSize.Kind.PANEL_LABEL,
                    PanelLabelRenderer.effectiveFontSize(config.getPanelLabelFontSize(),
                            cellWidth, cellHeight)));
        }
        double smallest = Double.POSITIVE_INFINITY;
        int cellCount = Math.min(placements.size(), config.getRows() * config.getCols());
        for (int i = 0; i < cellCount; i++) {
            var p = placements.get(i);
            if (!PanelComposer.showsScaleBar(config, i, cellCount) || !(p.micronsPerPixel() > 0)) {
                continue;
            }
            int[] v = p.visible(cellWidth, cellHeight);
            if (v[2] <= 0 || v[3] <= 0) {
                continue;
            }
            smallest = Math.min(smallest, TextRenderUtils.resolveFontSize(
                    config.getScaleBarFontSize(), Math.min(v[2], v[3])));
        }
        if (smallest < Double.POSITIVE_INFINITY) {
            out.add(new TextSize(TextSize.Kind.SCALE_BAR, smallest));
        }
        return out;
    }

    /**
     * True if a shared legend is drawn beside the grid: the legend is drawn once and the
     * Rendered recipe draws a channel legend, an object legend or a map's color scale.
     *
     * @param config the panel settings
     */
    public static boolean sharedLegendDrawn(PanelExportConfig config) {
        return sharedLegendDrawn(config.getLegendMode(), config.getRecipeConfig());
    }

    /**
     * As {@link #sharedLegendDrawn(PanelExportConfig)}, from the legend mode and the recipe.
     *
     * @param mode   the panel's legend mode; null counts as no shared legend
     * @param recipe the recipe's single-image config object, or null
     */
    public static boolean sharedLegendDrawn(PanelExportConfig.LegendMode mode, Object recipe) {
        return mode != null && mode.isOnce()
                && recipe instanceof RenderedExportConfig rc
                && (RenderedImageExporter.wantChannelLegend(rc) || rc.isShowObjectLegend()
                    || (rc.getRenderMode() == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY
                        && rc.colorScaleBar().show()));
    }

    /**
     * True if the recipe draws text inside each cell that this class does not measure:
     * object names ("Show names") or "Draw as text only" annotation text.
     */
    public static boolean recipeDrawsUnmeasuredText(PanelExportConfig config) {
        return config.getRecipeConfig() instanceof RenderedExportConfig rc
                && (rc.overlays().showNames() || rc.annotationText().enabled());
    }
}
