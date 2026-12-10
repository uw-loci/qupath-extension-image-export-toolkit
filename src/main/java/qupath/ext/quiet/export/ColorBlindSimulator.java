package qupath.ext.quiet.export;

import java.awt.image.BufferedImage;

/** Simulates dichromat color vision on a copy of an image. */
public final class ColorBlindSimulator {

    /** The kinds of simulation; NORMAL leaves the colors as they are. */
    public enum Type {
        NORMAL,
        PROTANOPIA,
        DEUTERANOPIA,
        TRITANOPIA
    }

    private static final double[] PROTANOPIA = {
        0.152286, 1.052583, -0.204868,
        0.114503, 0.786281, 0.099216,
        -0.003882, -0.048116, 1.051998
    };
    private static final double[] DEUTERANOPIA = {
        0.367322, 0.860646, -0.227968,
        0.280085, 0.672501, 0.047413,
        -0.011820, 0.042940, 0.968881
    };
    private static final double[] TRITANOPIA = {
        1.255528, -0.076749, -0.178779,
        -0.078411, 0.930809, 0.147602,
        0.004733, 0.691367, 0.303900
    };

    private static final int ENCODE_STEPS = 4096;
    private static final double[] TO_LINEAR = new double[256];
    private static final int[] TO_SRGB = new int[ENCODE_STEPS + 1];

    static {
        for (int i = 0; i < 256; i++) {
            double c = i / 255.0;
            TO_LINEAR[i] = c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
        }
        for (int i = 0; i <= ENCODE_STEPS; i++) {
            double l = (double) i / ENCODE_STEPS;
            double c = l <= 0.0031308 ? 12.92 * l : 1.055 * Math.pow(l, 1.0 / 2.4) - 0.055;
            TO_SRGB[i] = (int) Math.round(c * 255.0);
        }
    }

    private ColorBlindSimulator() {}

    /**
     * Simulate a color vision deficiency.
     *
     * @param src the image to simulate; never modified
     * @param type the deficiency to simulate
     * @return a new ARGB image
     */
    public static BufferedImage simulate(BufferedImage src, Type type) {
        int w = src.getWidth();
        int h = src.getHeight();
        var out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        double[] m = matrix(type);
        int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            src.getRGB(0, y, w, 1, row, 0, w);
            if (m != null) {
                for (int x = 0; x < w; x++) {
                    row[x] = transform(row[x], m);
                }
            }
            out.setRGB(0, y, w, 1, row, 0, w);
        }
        return out;
    }

    private static double[] matrix(Type type) {
        return switch (type) {
            case PROTANOPIA -> PROTANOPIA;
            case DEUTERANOPIA -> DEUTERANOPIA;
            case TRITANOPIA -> TRITANOPIA;
            case NORMAL -> null;
        };
    }

    private static int transform(int argb, double[] m) {
        double r = TO_LINEAR[(argb >> 16) & 0xFF];
        double g = TO_LINEAR[(argb >> 8) & 0xFF];
        double b = TO_LINEAR[argb & 0xFF];
        int nr = encode(m[0] * r + m[1] * g + m[2] * b);
        int ng = encode(m[3] * r + m[4] * g + m[5] * b);
        int nb = encode(m[6] * r + m[7] * g + m[8] * b);
        return (argb & 0xFF000000) | (nr << 16) | (ng << 8) | nb;
    }

    private static int encode(double linear) {
        double v = Math.min(1.0, Math.max(0.0, linear));
        return TO_SRGB[(int) Math.round(v * ENCODE_STEPS)];
    }
}
