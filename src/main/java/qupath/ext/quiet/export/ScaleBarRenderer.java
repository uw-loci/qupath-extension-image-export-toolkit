package qupath.ext.quiet.export;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Standalone Java2D utility for rendering scale bars onto exported images.
 * <p>
 * No JavaFX or QuPath viewer dependency -- works with any {@link Graphics2D}.
 * The caller is responsible for providing the correct pixel size (accounting
 * for any downsample applied during export).
 */
public class ScaleBarRenderer {

    /**
     * Corner position for the scale bar.
     */
    public enum Position {
        LOWER_RIGHT,
        LOWER_LEFT,
        UPPER_RIGHT,
        UPPER_LEFT
    }

    // "Nice" bar lengths in microns, targeting ~15% of image width
    private static final double[] NICE_LENGTHS = {
            0.1, 0.25, 0.5, 1, 2, 5, 10, 20, 50, 100,
            200, 250, 500, 1000, 2000, 5000, 10000, 20000, 50000
    };

    private ScaleBarRenderer() {
        // Utility class
    }

    /**
     * Draw a scale bar with text label onto the given graphics context.
     * <p>
     * Saves and restores the graphics state (composite, hints, font, color)
     * so the caller's state is not affected.
     *
     * @param g2d              the graphics context to draw on
     * @param imageWidth       width of the output image in pixels
     * @param imageHeight      height of the output image in pixels
     * @param pixelSizeMicrons physical size of one pixel in microns
     *                         (must already account for downsample)
     * @param position         which corner to place the bar in
     * @param barColor         primary color of the bar and text (any Color)
     * @param fontSize         font size in pixels; 0 = auto-compute from image dimensions
     * @param boldText         true for bold text, false for plain
     * @param backgroundBox    true to draw a semi-transparent contrasting box behind the
     *                         scale bar and label for guaranteed visibility on busy backgrounds
     */
    public static void drawScaleBar(Graphics2D g2d, int imageWidth, int imageHeight,
                                     double pixelSizeMicrons, Position position,
                                     Color barColor, int fontSize, boolean boldText,
                                     boolean backgroundBox) {
        drawScaleBar(g2d, imageWidth, imageHeight, pixelSizeMicrons, position,
                barColor, fontSize, boldText, backgroundBox, 0);
    }

    /**
     * As {@link #drawScaleBar(Graphics2D, int, int, double, Position, Color, int, boolean, boolean)},
     * with a requested bar length.
     *
     * @param lengthMicrons bar length in microns; 0 = pick a "nice" length (~15% of the width).
     *                      Shortened if it does not fit.
     */
    public static void drawScaleBar(Graphics2D g2d, int imageWidth, int imageHeight,
                                     double pixelSizeMicrons, Position position,
                                     Color barColor, int fontSize, boolean boldText,
                                     boolean backgroundBox, double lengthMicrons) {
        drawScaleBar(g2d, imageWidth, imageHeight, pixelSizeMicrons, position, barColor,
                fontSize, boldText, backgroundBox ? TextBackground.BOX : TextBackground.OUTLINE,
                null, lengthMicrons);
    }

    /**
     * Draw a scale bar in the readable-text style.
     *
     * @param background how the label is kept readable; the box covers bar and label
     * @param backdrop   the image under the bar, or null
     * @param lengthMicrons bar length in microns; 0 = pick a "nice" length
     */
    public static void drawScaleBar(Graphics2D g2d, int imageWidth, int imageHeight,
                                     double pixelSizeMicrons, Position position,
                                     Color barColor, int fontSize, boolean boldText,
                                     TextBackground background, TextRenderUtils.Backdrop backdrop,
                                     double lengthMicrons) {
        if (pixelSizeMicrons <= 0 || imageWidth <= 0 || imageHeight <= 0) {
            return;
        }

        // Save graphics state
        Composite savedComposite = g2d.getComposite();
        Object savedAA = g2d.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING);
        Font savedFont = g2d.getFont();
        Color savedColor = g2d.getColor();

        try {
            g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f));
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            double barLengthMicrons = resolveLengthMicrons(
                    imageWidth, imageHeight, pixelSizeMicrons, lengthMicrons);
            if (!(barLengthMicrons > 0)) {
                return; // too small to draw
            }
            int barLengthPx = (int) Math.round(barLengthMicrons / pixelSizeMicrons);

            // Sizing
            int barHeight = barHeight(imageHeight);
            int minDim = Math.min(imageWidth, imageHeight);
            int effectiveFontSize = TextRenderUtils.resolveFontSize(fontSize, minDim);
            int margin = margin(imageWidth, imageHeight);

            // Format label: >=1000 um -> mm, else um (ASCII-only)
            String label = formatLabel(barLengthMicrons);

            // Font setup
            int fontStyle = boldText ? Font.BOLD : Font.PLAIN;
            Font font = new Font(Font.SANS_SERIF, fontStyle, effectiveFontSize);
            g2d.setFont(font);
            FontMetrics fm = g2d.getFontMetrics();
            int textWidth = fm.stringWidth(label);
            int textHeight = fm.getAscent();

            // Compute bar position
            int barX, barY;
            switch (position) {
                case LOWER_LEFT:
                    barX = margin;
                    barY = imageHeight - margin - barHeight;
                    break;
                case UPPER_RIGHT:
                    barX = imageWidth - margin - barLengthPx;
                    barY = margin + textHeight + 4;
                    break;
                case UPPER_LEFT:
                    barX = margin;
                    barY = margin + textHeight + 4;
                    break;
                case LOWER_RIGHT:
                default:
                    barX = imageWidth - margin - barLengthPx;
                    barY = imageHeight - margin - barHeight;
                    break;
            }

            // Text centered above bar, then clamped to the image so a long
            // label (e.g. "1000 um" on a right-aligned bar) doesn't extend
            // past the edge.
            int textX = barX + (barLengthPx - textWidth) / 2;
            textX = Math.max(margin, Math.min(textX, imageWidth - textWidth - margin));
            int textY = barY - 4;

            Color primary = barColor != null ? barColor : Color.WHITE;

            int boxPad = Math.max(6, margin / 4);
            int boxLeft = Math.min(barX, textX) - boxPad;
            int boxTop = textY - textHeight - boxPad;
            int boxRight = Math.max(barX + barLengthPx, textX + textWidth) + boxPad;
            int boxBottom = barY + barHeight + boxPad;
            TextRenderUtils.Ink ink = TextRenderUtils.resolveInk(background, primary, backdrop,
                    boxLeft, boxTop, boxRight - boxLeft, boxBottom - boxTop);
            Color outline = ink.outline();
            TextRenderUtils.fillBox(g2d, ink, boxLeft, boxTop, boxRight - boxLeft,
                    boxBottom - boxTop, imageWidth, imageHeight, boxPad);

            // Draw bar with contrast outline
            g2d.setColor(outline);
            g2d.fillRect(barX - 1, barY - 1, barLengthPx + 2, barHeight + 2);
            g2d.setColor(primary);
            g2d.fillRect(barX, barY, barLengthPx, barHeight);

            // Draw text with 8-direction outline for visibility on any background
            TextRenderUtils.drawOutlinedText(g2d, label, textX, textY, primary, outline);

        } finally {
            // Restore graphics state
            g2d.setComposite(savedComposite);
            if (savedAA != null) {
                g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, savedAA);
            }
            g2d.setFont(savedFont);
            g2d.setColor(savedColor);
        }
    }

    /**
     * The bar length that {@link #drawScaleBar} draws for an image.
     *
     * @param lengthMicrons requested length; 0 = a "nice" length near 15% of the width
     * @return the length in microns, shortened to fit inside the margins, or NaN if the
     *         bar would be under 2 pixels
     */
    public static double resolveLengthMicrons(int imageWidth, int imageHeight,
                                              double pixelSizeMicrons, double lengthMicrons) {
        if (pixelSizeMicrons <= 0 || imageWidth <= 0 || imageHeight <= 0) {
            return Double.NaN;
        }
        double barLengthMicrons = lengthMicrons > 0
                ? lengthMicrons
                : pickNiceLength(imageWidth * pixelSizeMicrons * 0.15);
        int barLengthPx = (int) Math.round(barLengthMicrons / pixelSizeMicrons);
        if (barLengthPx < 2) {
            return Double.NaN;
        }
        // If the chosen bar length plus a left+right margin exceeds the
        // image width, step the "nice" length down until it fits. This
        // protects against tiny exported regions (e.g. a small annotation
        // crop) where the 15%-of-width default lands outside the image.
        int maxBarPx = Math.max(2, imageWidth - 2 * margin(imageWidth, imageHeight));
        while (barLengthPx > maxBarPx) {
            double shrunkMicrons = pickShorterNiceLength(barLengthMicrons);
            if (!(shrunkMicrons < barLengthMicrons)) {
                return maxBarPx * pixelSizeMicrons;
            }
            barLengthMicrons = shrunkMicrons;
            barLengthPx = (int) Math.round(barLengthMicrons / pixelSizeMicrons);
            if (barLengthPx < 2) {
                return Double.NaN;
            }
        }
        return barLengthMicrons;
    }

    /** Distance of the bar from the image edges, in pixels. */
    public static int margin(int imageWidth, int imageHeight) {
        return Math.max(10, Math.min(imageWidth, imageHeight) / 40);
    }

    /** Bar thickness in pixels. */
    public static int barHeight(int imageHeight) {
        return Math.max(4, imageHeight / 150);
    }

    /**
     * Pick the closest "nice" bar length to the target.
     *
     * @param targetMicrons wanted length in microns
     * @return the nearest of the round lengths the renderer uses, in microns
     */
    public static double pickNiceLength(double targetMicrons) {
        double best = NICE_LENGTHS[0];
        double bestDiff = Math.abs(targetMicrons - best);
        for (double candidate : NICE_LENGTHS) {
            double diff = Math.abs(targetMicrons - candidate);
            if (diff < bestDiff) {
                best = candidate;
                bestDiff = diff;
            }
        }
        return best;
    }

    /**
     * Return the next-shorter "nice" length below {@code currentMicrons}, or
     * {@code currentMicrons} unchanged if it is already the smallest. Used to
     * iteratively shrink the bar until it fits inside the image width.
     */
    private static double pickShorterNiceLength(double currentMicrons) {
        double best = NICE_LENGTHS[0];
        for (double candidate : NICE_LENGTHS) {
            if (candidate < currentMicrons && candidate > best) {
                best = candidate;
            }
        }
        return best < currentMicrons ? best : currentMicrons;
    }

    /**
     * Format the bar length as a human-readable label.
     * Uses mm for lengths >= 1000 um, otherwise the micro sign (U+00B5, in every
     * platform's sans-serif font and in cp1252), written as an escape to keep the source ASCII.
     */
    public static String formatLabel(double microns) {
        if (microns >= 1000) {
            double mm = microns / 1000.0;
            if (isWholeNumber(mm)) {
                return String.format("%d mm", (int) mm);
            }
            return String.format("%.1f mm", mm);
        }
        if (isWholeNumber(microns)) {
            return String.format("%d \u00B5m", (int) microns);
        }
        if (microns >= 1) {
            return String.format("%.1f \u00B5m", microns);
        }
        return String.format("%.2f \u00B5m", microns);
    }

    private static boolean isWholeNumber(double value) {
        return Math.abs(value - Math.floor(value)) < 1e-9;
    }

}
