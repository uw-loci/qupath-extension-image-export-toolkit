package qupath.ext.quiet.export;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import qupath.lib.images.ImageData;
import qupath.lib.objects.PathObject;

/**
 * Draws a Panel / Montage cell's inset: finds its source region (fixed fractions of the cell,
 * or an annotation of a chosen class), picks a corner that the cell's scale bar, labels and
 * legend do not use and that does not cover the source, and records what it did.
 */
final class PanelInsetRenderer {

    /** Corners tried after the preferred one, in this order. */
    private static final List<ScaleBarRenderer.Position> CORNER_ORDER = List.of(
            ScaleBarRenderer.Position.UPPER_RIGHT, ScaleBarRenderer.Position.UPPER_LEFT,
            ScaleBarRenderer.Position.LOWER_RIGHT, ScaleBarRenderer.Position.LOWER_LEFT);

    private PanelInsetRenderer() {}

    /**
     * A chosen corner.
     *
     * @param layout where the inset goes; null if it cannot be drawn
     * @param note   why the corner is not the preferred one or what it overlaps; empty if neither
     */
    record Choice(InsetRenderer.Layout layout, String note) {}

    /**
     * What one cell's inset was.
     *
     * @param name          image name
     * @param imageRegion   source region in full-resolution image pixels {x, y, w, h}; null for no inset
     * @param magnification magnification used
     * @param corner        corner used; null for no inset
     * @param note          why there is no inset, or a note on the corner; may be empty
     */
    record Placed(String name, int[] imageRegion, int magnification, ScaleBarRenderer.Position corner,
                  String note) {
        /** One line for panel_figure_info.txt. */
        String recordLine() {
            if (imageRegion == null) {
                return name + ": " + note;
            }
            return String.format(Locale.ROOT, "%s: source x=%d, y=%d, w=%d, h=%d (image pixels); %dx; %s%s",
                    name, imageRegion[0], imageRegion[1], imageRegion[2], imageRegion[3],
                    magnification, corner.name(), note.isEmpty() ? "" : " (" + note + ")");
        }
    }

    /**
     * The corners each cell already uses: the panel's scale bar and letters, and the recipe's
     * scale bar, labels and legends. Legends are counted whenever they are on, because a
     * legend that differs between cells is drawn on each cell after the inset.
     *
     * @return what is in each used corner
     */
    static Map<ScaleBarRenderer.Position, String> keptClear(PanelExportConfig config) {
        var clear = new EnumMap<ScaleBarRenderer.Position, String>(ScaleBarRenderer.Position.class);
        if (config.hasScaleBar()) {
            add(clear, config.getScaleBarPosition(), "panel scale bar");
        }
        if (config.hasPanelLabel()) {
            add(clear, config.getPanelLabelPosition(), "panel letter");
        }
        if (config.getRecipeConfig() instanceof RenderedExportConfig rc) {
            if (rc.scaleBar().show() && !config.hasScaleBar()) {
                add(clear, rc.scaleBar().position(), "scale bar");
            }
            if (rc.panelLabel().show()) {
                add(clear, rc.panelLabel().position(), "panel label");
            }
            if (rc.infoLabel().show()) {
                add(clear, rc.infoLabel().position(), "info label");
            }
            if (RenderedImageExporter.wantChannelLegend(rc) || rc.isShowObjectLegend()) {
                add(clear, rc.splitChannel().enabled()
                        ? rc.splitChannel().colorLegendPosition() : rc.getLegendPosition(), "legend");
            }
            if (rc.getRenderMode() == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY
                    && rc.colorScaleBar().show()) {
                add(clear, rc.colorScaleBar().position(), "color scale bar");
            }
        }
        return clear;
    }

    private static void add(Map<ScaleBarRenderer.Position, String> clear, ScaleBarRenderer.Position corner,
                            String what) {
        if (corner != null) {
            clear.merge(corner, what, (a, b) -> a.equals(b) ? a : a + " and " + b);
        }
    }

    /**
     * Pick the inset's corner: the preferred one unless the cell uses it or the inset would
     * cover its source, then the others in a fixed order.
     *
     * @return the choice; its layout is null when the inset cannot be drawn
     */
    static Choice chooseCorner(int cellW, int cellH, int sx, int sy, int sw, int sh, int magnification,
                               ScaleBarRenderer.Position preferred, int frameWidth,
                               Map<ScaleBarRenderer.Position, String> keptClear) {
        var order = new ArrayList<ScaleBarRenderer.Position>();
        order.add(preferred);
        for (var corner : CORNER_ORDER) {
            if (corner != preferred) {
                order.add(corner);
            }
        }
        var free = order.stream().filter(c -> !keptClear.containsKey(c)).toList();
        if (free.isEmpty()) {
            var layout = InsetRenderer.layout(cellW, cellH, sx, sy, sw, sh, magnification, preferred,
                    frameWidth, true);
            return new Choice(layout, "overlaps the " + keptClear.get(preferred)
                    + "; every corner is in use");
        }
        InsetRenderer.Layout first = null;
        for (var corner : free) {
            var layout = InsetRenderer.layout(cellW, cellH, sx, sy, sw, sh, magnification, corner,
                    frameWidth, true);
            if (layout == null) {
                return new Choice(null, "");
            }
            if (first == null) {
                first = layout;
            }
            var source = new Rectangle(layout.sourceX(), layout.sourceY(), layout.sourceW(), layout.sourceH());
            source.grow(layout.frameWidth(), layout.frameWidth());
            var inset = new Rectangle(layout.insetX(), layout.insetY(), layout.insetW(), layout.insetH());
            if (!inset.intersects(source)) {
                String note = "";
                if (corner != preferred) {
                    note = keptClear.containsKey(preferred)
                            ? preferred.name() + " has the " + keptClear.get(preferred)
                            : "in " + preferred.name() + " it would cover its source";
                }
                return new Choice(layout, note);
            }
        }
        return new Choice(first, "covers its source in every free corner");
    }

    /**
     * The annotation marking a cell's inset: of the chosen class, the top-most, then left-most.
     *
     * @return the annotation, or null if the image has none
     */
    static PathObject sourceAnnotation(ImageData<BufferedImage> imageData, String className) {
        var match = ClassNames.predicate(List.of(className));
        return imageData.getHierarchy().getAnnotationObjects().stream()
                .filter(PathObject::hasROI)
                .filter(match)
                .min(Comparator.comparingDouble((PathObject o) -> o.getROI().getBoundsY())
                        .thenComparingDouble(o -> o.getROI().getBoundsX()))
                .orElse(null);
    }

    /**
     * The inset's source region in cell pixels.
     *
     * @param cellW      cell image width
     * @param cellH      cell image height
     * @param region     the image region the cell shows {x, y, w, h}; null for the whole image
     * @param downsample the cell's downsample
     * @return {x, y, w, h} in cell pixels, or null if there is no source in the cell
     */
    static int[] sourceInCell(PanelInset inset, ImageData<BufferedImage> imageData, int cellW, int cellH,
                              int[] region, double downsample) {
        if (inset.source() == PanelInset.Source.FRACTIONS) {
            return new int[]{(int) Math.round(inset.sourceX() * cellW), (int) Math.round(inset.sourceY() * cellH),
                    (int) Math.round(inset.sourceW() * cellW), (int) Math.round(inset.sourceH() * cellH)};
        }
        if (inset.sourceClass().isEmpty()) {
            return null;
        }
        var annotation = sourceAnnotation(imageData, inset.sourceClass());
        if (annotation == null) {
            return null;
        }
        var roi = annotation.getROI();
        double rx = region != null ? region[0] : 0;
        double ry = region != null ? region[1] : 0;
        int x0 = Math.max(0, (int) Math.floor((roi.getBoundsX() - rx) / downsample));
        int y0 = Math.max(0, (int) Math.floor((roi.getBoundsY() - ry) / downsample));
        int x1 = Math.min(cellW, (int) Math.ceil((roi.getBoundsX() + roi.getBoundsWidth() - rx) / downsample));
        int y1 = Math.min(cellH, (int) Math.ceil((roi.getBoundsY() + roi.getBoundsHeight() - ry) / downsample));
        if (x1 <= x0 || y1 <= y0) {
            return null;
        }
        return new int[]{x0, y0, x1 - x0, y1 - y0};
    }

    /**
     * Draw one cell's inset onto its image.
     *
     * @param cell       the rendered cell image, drawn on
     * @param region     the image region the cell shows; null for the whole image
     * @param downsample the cell's downsample
     * @param name       image name, for the record
     * @return what was drawn
     */
    static Placed apply(BufferedImage cell, ImageData<BufferedImage> imageData, int[] region, double downsample,
                        PanelInset inset, Map<ScaleBarRenderer.Position, String> keptClear, String name) {
        int w = cell.getWidth();
        int h = cell.getHeight();
        if (inset.source() == PanelInset.Source.ANNOTATION && inset.sourceClass().isEmpty()) {
            return new Placed(name, null, 0, null, "no inset class chosen; no inset");
        }
        int[] src = sourceInCell(inset, imageData, w, h, region, downsample);
        if (src == null) {
            return new Placed(name, null, 0, null,
                    "no annotation of class \"" + inset.sourceClass() + "\" in the cell; no inset");
        }
        var choice = chooseCorner(w, h, src[0], src[1], src[2], src[3], inset.magnification(),
                inset.position(), inset.frameWidth(), keptClear);
        var layout = choice.layout();
        if (layout == null) {
            return new Placed(name, null, 0, null, String.format(Locale.ROOT,
                    "source region %d x %d cell pixels is under 10 px or too large for a 2x inset"
                            + " within half the cell; no inset", src[2], src[3]));
        }
        Graphics2D g = cell.createGraphics();
        try {
            InsetRenderer.drawInset(g, cell, layout, inset.frameColor(), false);
        } finally {
            g.dispose();
        }
        double rx = region != null ? region[0] : 0;
        double ry = region != null ? region[1] : 0;
        int[] image = {(int) Math.round(rx + layout.sourceX() * downsample),
                (int) Math.round(ry + layout.sourceY() * downsample),
                (int) Math.round(layout.sourceW() * downsample),
                (int) Math.round(layout.sourceH() * downsample)};
        String note = choice.note();
        if (layout.magnification() < inset.magnification()) {
            note = (note.isEmpty() ? "" : note + "; ") + "magnification lowered to fit half the cell";
        }
        return new Placed(name, image, layout.magnification(), cornerOf(layout, w, h), note);
    }

    private static ScaleBarRenderer.Position cornerOf(InsetRenderer.Layout layout, int w, int h) {
        boolean left = layout.insetX() + layout.insetW() / 2 < w / 2;
        boolean top = layout.insetY() + layout.insetH() / 2 < h / 2;
        if (top) {
            return left ? ScaleBarRenderer.Position.UPPER_LEFT : ScaleBarRenderer.Position.UPPER_RIGHT;
        }
        return left ? ScaleBarRenderer.Position.LOWER_LEFT : ScaleBarRenderer.Position.LOWER_RIGHT;
    }

    /**
     * Lines for panel_figure_info.txt: the inset settings and each cell's source region.
     *
     * @param category the recipe category; insets are drawn on Rendered recipes only
     * @param placed   one entry per rendered cell
     * @return the lines, ending with a blank line; empty when the inset is off
     */
    static List<String> recordLines(PanelInset inset, ExportCategory category,
                                    Map<ScaleBarRenderer.Position, String> keptClear, List<Placed> placed) {
        if (inset == null || !inset.show()) {
            return List.of();
        }
        var lines = new ArrayList<String>();
        lines.add("Insets");
        lines.add("------");
        if (category != ExportCategory.RENDERED) {
            lines.add("Inset: not drawn -- insets need a Rendered recipe");
            lines.add("");
            return lines;
        }
        lines.add("Inset: one per cell, cut from the rendered cell");
        if (inset.source() == PanelInset.Source.ANNOTATION) {
            lines.add("Source: the annotation of class \"" + inset.sourceClass() + "\" in each image"
                    + " (the top-most, then left-most, when there are several)");
            lines.add("Annotations of class \"" + inset.sourceClass() + "\" are not drawn as objects"
                    + " or listed in the legend");
        } else {
            lines.add(String.format(Locale.ROOT,
                    "Source: x=%.3f, y=%.3f, w=%.3f, h=%.3f of each cell image (fractions)",
                    inset.sourceX(), inset.sourceY(), inset.sourceW(), inset.sourceH()));
        }
        lines.add("Magnification: " + inset.magnification() + "x, nearest neighbor (lowered where a cell"
                + " needs it, so the inset stays within half the cell)");
        var clear = new ArrayList<String>();
        keptClear.forEach((corner, what) -> clear.add(corner.name() + " (" + what + ")"));
        lines.add("Corner: " + inset.position().name() + " preferred; kept clear: "
                + (clear.isEmpty() ? "none" : String.join(", ", clear)));
        var c = inset.frameColor();
        lines.add(String.format(Locale.ROOT, "Frame: #%02X%02X%02X, width %s; no connecting lines",
                c.getRed(), c.getGreen(), c.getBlue(),
                inset.frameWidth() > 0 ? inset.frameWidth() + " px" : "auto"));
        lines.add("Per cell:");
        for (var p : placed) {
            lines.add("  " + p.recordLine());
        }
        lines.add("");
        return lines;
    }
}
