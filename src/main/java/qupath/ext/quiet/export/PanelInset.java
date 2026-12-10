package qupath.ext.quiet.export;

import java.awt.Color;

/**
 * One magnified inset per Panel / Montage cell.
 *
 * @param show          true to draw an inset in every cell
 * @param source        where each cell's source region comes from
 * @param sourceClass   for {@link Source#ANNOTATION}, the class of the annotation marking it
 * @param sourceX       for {@link Source#FRACTIONS}, left edge as a fraction of the cell image width
 * @param sourceY       top edge as a fraction of the cell image height
 * @param sourceW       width as a fraction of the cell image width
 * @param sourceH       height as a fraction of the cell image height
 * @param magnification integer magnification, 2 to 16
 * @param position      the corner tried first
 * @param frameColor    color of the frames on the source region and around the inset
 * @param frameWidth    frame width in pixels; 0 for auto
 */
public record PanelInset(boolean show, Source source, String sourceClass,
                         double sourceX, double sourceY, double sourceW, double sourceH,
                         int magnification, ScaleBarRenderer.Position position,
                         Color frameColor, int frameWidth) {

    /** Where a cell's inset source region comes from. */
    public enum Source {
        /** The same fractions of every cell image. */
        FRACTIONS,
        /** The bounding box of an annotation of a chosen class in each image. */
        ANNOTATION
    }

    /** No inset. */
    public static final PanelInset OFF = new PanelInset(false, Source.FRACTIONS, "",
            0.4, 0.4, 0.15, 0.15, 4, ScaleBarRenderer.Position.UPPER_RIGHT, Color.YELLOW, 0);

    /** Clamps every value to its range and replaces nulls with the defaults. */
    public PanelInset {
        source = source != null ? source : Source.FRACTIONS;
        sourceClass = sourceClass != null ? sourceClass.trim() : "";
        sourceX = clip(sourceX, 0.0, 1.0, 0.4);
        sourceY = clip(sourceY, 0.0, 1.0, 0.4);
        sourceW = clip(sourceW, 0.01, 1.0, 0.15);
        sourceH = clip(sourceH, 0.01, 1.0, 0.15);
        magnification = Math.max(2, Math.min(magnification, 16));
        position = position != null ? position : ScaleBarRenderer.Position.UPPER_RIGHT;
        frameColor = frameColor != null ? frameColor : Color.YELLOW;
        frameWidth = Math.max(0, Math.min(frameWidth, 50));
    }

    private static double clip(double v, double min, double max, double fallback) {
        if (Double.isNaN(v)) {
            return fallback;
        }
        return Math.max(min, Math.min(v, max));
    }

    /** True when the inset is on and its source is an annotation class. */
    public boolean usesAnnotation() {
        return show && source == Source.ANNOTATION && !sourceClass.isEmpty();
    }
}
