package qupath.ext.quiet.export;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Predicate;

import qupath.lib.images.ImageData;
import qupath.lib.objects.DefaultPathObjectComparator;
import qupath.lib.objects.PathObject;
import qupath.lib.regions.ImageRegion;

/**
 * Draws object names in the readable-text style (Text background and Text color): the
 * annotations of one class as their names only, centered on each annotation's bounding box,
 * and, for Show names, every drawn object's name above it. The generated scripts carry a copy,
 * {@code quietDrawAnnotationText} and {@code quietDrawObjectNames}.
 */
public final class AnnotationTextRenderer {

    private AnnotationTextRenderer() {}

    /**
     * The annotations drawn as text instead of a shape.
     *
     * @param config the annotation text setting
     * @return a predicate matching those annotations; matches nothing when the setting is off
     */
    public static Predicate<PathObject> drawnAsText(RenderedExportConfig.AnnotationTextConfig config) {
        if (config == null || !config.enabled()) {
            return o -> false;
        }
        var cls = ClassNames.predicate(List.of(config.className()));
        return o -> o.isAnnotation() && cls.test(o);
    }

    /**
     * Font size for annotation text: the setting, or the info label's automatic size.
     *
     * @param requested the setting; 0 or less for auto
     * @param outW      output width
     * @param outH      output height
     * @return the size in pixels
     */
    static int fontSize(int requested, int outW, int outH) {
        int minDim = Math.min(outW, outH);
        return requested <= 0 ? Math.max(12, minDim / 40)
                : TextRenderUtils.resolveFontSize(requested, minDim);
    }

    /**
     * Draw the name of every annotation of the chosen class in a region.
     *
     * @param x          region left, full-resolution pixels
     * @param y          region top
     * @param w          region width
     * @param h          region height
     * @param outW       output width
     * @param outH       output height
     * @param downsample output downsample
     * @param fixedText  text color, or null for Auto
     * @param background how the text is kept readable
     * @param backdrop   the image under the text, or null
     * @return the number of names drawn
     */
    public static int draw(Graphics2D g2d, ImageData<BufferedImage> imageData,
                           RenderedExportConfig.AnnotationTextConfig config,
                           int x, int y, int w, int h, int outW, int outH, double downsample,
                           Color fixedText, TextBackground background, TextRenderUtils.Backdrop backdrop) {
        if (config == null || !config.enabled() || imageData == null) {
            return 0;
        }
        var match = drawnAsText(config);
        var region = ImageRegion.createInstance(x, y, w, h, 0, 0);
        List<PathObject> labels = imageData.getHierarchy().getAnnotationsForRegion(region, null).stream()
                .filter(PathObject::hasROI)
                .filter(match)
                .sorted(DefaultPathObjectComparator.getInstance())
                .toList();
        int size = fontSize(config.fontSize(), outW, outH);
        int drawn = 0;
        for (PathObject label : labels) {
            String text = label.getName();
            if (text == null || text.isBlank()) {
                continue;
            }
            var roi = label.getROI();
            double cx = (roi.getBoundsX() + roi.getBoundsWidth() / 2.0 - x) / downsample;
            double cy = (roi.getBoundsY() + roi.getBoundsHeight() / 2.0 - y) / downsample;
            if (cx < 0 || cy < 0 || cx >= outW || cy >= outH) {
                continue;
            }
            drawCentered(g2d, text, cx, cy, size, outW, outH, fixedText, background, backdrop);
            drawn++;
        }
        return drawn;
    }

    /** Space in pixels between an object's top and the box of its name. */
    static final int NAME_GAP = 2;

    /**
     * Draw the name of every drawn object that has one, just above the middle of its bounding
     * box, keeping its shape. Detection names are drawn only at full resolution (downsample 1
     * or less), as QuPath's viewer shows them only then. Annotations drawn as text and hidden
     * classes are left out.
     *
     * @param text          the annotation text setting: its class is left out, its size is used
     * @param hiddenClasses classes not drawn as objects
     * @param annotations   true if annotations are drawn
     * @param detections    true if detections are drawn
     * @return the number of names drawn
     */
    public static int drawNames(Graphics2D g2d, ImageData<BufferedImage> imageData,
                                RenderedExportConfig.AnnotationTextConfig text, List<String> hiddenClasses,
                                boolean annotations, boolean detections,
                                int x, int y, int w, int h, int outW, int outH, double downsample,
                                Color fixedText, TextBackground background, TextRenderUtils.Backdrop backdrop) {
        if (imageData == null) {
            return 0;
        }
        var asText = drawnAsText(text);
        Predicate<PathObject> hidden = hiddenClasses == null || hiddenClasses.isEmpty()
                ? o -> false : ClassNames.predicate(hiddenClasses);
        var region = ImageRegion.createInstance(x, y, w, h, 0, 0);
        var hierarchy = imageData.getHierarchy();
        var named = new java.util.ArrayList<PathObject>();
        if (annotations) {
            named.addAll(sortedNamed(hierarchy.getAnnotationsForRegion(region, null)));
        }
        if (detections && downsample <= 1.0) {
            named.addAll(sortedNamed(hierarchy.getAllDetectionsForRegion(region, null)));
        }
        int size = fontSize(text == null ? 0 : text.fontSize(), outW, outH);
        int drawn = 0;
        for (PathObject o : named) {
            if (asText.test(o) || (o.isAnnotation() && hidden.test(o))) {
                continue;
            }
            var roi = o.getROI();
            double cx = (roi.getBoundsX() + roi.getBoundsWidth() / 2.0 - x) / downsample;
            double top = (roi.getBoundsY() - y) / downsample;
            double bottom = (roi.getBoundsY() + roi.getBoundsHeight() - y) / downsample;
            if (cx < 0 || cx >= outW || top >= outH || bottom < 0) {
                continue;
            }
            drawText(g2d, o.getName(), cx, top, true, size, outW, outH, fixedText, background, backdrop);
            drawn++;
        }
        return drawn;
    }

    /** Objects with a ROI and a name, in QuPath's fixed object order. */
    private static List<PathObject> sortedNamed(java.util.Collection<PathObject> objects) {
        return objects.stream()
                .filter(PathObject::hasROI)
                .filter(o -> o.getName() != null && !o.getName().isBlank())
                .sorted(DefaultPathObjectComparator.getInstance())
                .toList();
    }

    /**
     * Draw one line of plain text centered on a point, moved inward where it would cross the
     * image edge.
     *
     * @param cx       center x, output pixels
     * @param cy       center y, output pixels
     * @param fontSize font size in pixels
     */
    static void drawCentered(Graphics2D g2d, String text, double cx, double cy, int fontSize,
                             int outW, int outH, Color fixedText, TextBackground background,
                             TextRenderUtils.Backdrop backdrop) {
        drawText(g2d, text, cx, cy, false, fontSize, outW, outH, fixedText, background, backdrop);
    }

    /**
     * Draw one line of plain text centered horizontally on {@code cx}, either centered
     * vertically on {@code y} or with its box ending {@link #NAME_GAP} above {@code y}, moved
     * inward where it would cross the image edge.
     *
     * @param above true to place the text above {@code y}
     */
    private static void drawText(Graphics2D g2d, String text, double cx, double y, boolean above,
                                 int fontSize, int outW, int outH, Color fixedText,
                                 TextBackground background, TextRenderUtils.Backdrop backdrop) {
        Composite savedComposite = g2d.getComposite();
        Object savedAA = g2d.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING);
        Font savedFont = g2d.getFont();
        Color savedColor = g2d.getColor();
        try {
            g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f));
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2d.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, fontSize));
            FontMetrics fm = g2d.getFontMetrics();
            int textWidth = fm.stringWidth(text);
            int ascent = fm.getAscent();
            int descent = fm.getDescent();
            int pad = TextRenderUtils.boxPad(fontSize);
            int textX = (int) Math.round(cx - textWidth / 2.0);
            int textY = above
                    ? (int) Math.round(y) - NAME_GAP - pad - descent
                    : (int) Math.round(y + (ascent - descent) / 2.0);
            textX = Math.max(pad, Math.min(textX, outW - pad - textWidth));
            textY = Math.max(ascent + pad, Math.min(textY, outH - pad - descent));
            int boxX = textX - pad;
            int boxY = textY - ascent - pad;
            int boxW = textWidth + 2 * pad;
            int boxH = ascent + descent + 2 * pad;
            var ink = TextRenderUtils.resolveInk(background, fixedText, backdrop, boxX, boxY, boxW, boxH);
            TextRenderUtils.fillBox(g2d, ink, boxX, boxY, boxW, boxH, outW, outH, pad);
            TextRenderUtils.drawText(g2d, text, textX, textY, ink);
        } finally {
            g2d.setComposite(savedComposite);
            if (savedAA != null) {
                g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, savedAA);
            }
            g2d.setFont(savedFont);
            g2d.setColor(savedColor);
        }
    }
}
