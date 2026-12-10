package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;
import qupath.ext.quiet.export.ColorBlindSimulator.Type;

class ColorBlindSimulatorTest {

    private static final Type[] DEFICIENT = {Type.PROTANOPIA, Type.DEUTERANOPIA, Type.TRITANOPIA};

    private static BufferedImage onePixel(int argb) {
        var img = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, argb);
        return img;
    }

    private static int[] rgb(int argb) {
        return new int[] {(argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF};
    }

    private static double distance(int[] a, int[] b) {
        double s = 0;
        for (int i = 0; i < 3; i++) s += (a[i] - b[i]) * (a[i] - b[i]);
        return Math.sqrt(s);
    }

    @Test
    void grayStaysGray() {
        for (Type t : DEFICIENT) {
            for (int v : new int[] {0, 1, 40, 128, 200, 254, 255}) {
                int[] out = rgb(ColorBlindSimulator.simulate(onePixel(0xFF000000 | v << 16 | v << 8 | v), t)
                        .getRGB(0, 0));
                for (int c : out) {
                    assertEquals(v, c, 2, t + " gray " + v);
                }
            }
        }
    }

    @Test
    void matchedLuminanceRedAndGreenMoveCloser() {
        // sRGB (255,0,0) and (0,148,0) have the same relative luminance
        int[] red = {255, 0, 0};
        int[] green = {0, 148, 0};
        double before = distance(red, green);
        for (Type t : new Type[] {Type.PROTANOPIA, Type.DEUTERANOPIA}) {
            int[] r = rgb(ColorBlindSimulator.simulate(onePixel(0xFFFF0000), t).getRGB(0, 0));
            int[] g = rgb(ColorBlindSimulator.simulate(onePixel(0xFF009400), t).getRGB(0, 0));
            assertTrue(distance(r, g) < 0.25 * before, t + " distance " + distance(r, g));
        }
    }

    @Test
    void protanopiaMatchesPublishedMatrixOnLinearRgb() {
        int[] r = rgb(ColorBlindSimulator.simulate(onePixel(0xFFFF0000), Type.PROTANOPIA).getRGB(0, 0));
        // linear (0.152286, 0.114503, 0) re-encoded to sRGB
        assertEquals(109, r[0], 1);
        assertEquals(95, r[1], 1);
        assertEquals(0, r[2], 1);
    }

    @Test
    void alphaIsPreserved() {
        for (Type t : DEFICIENT) {
            for (int a : new int[] {0, 77, 255}) {
                int out = ColorBlindSimulator.simulate(onePixel(a << 24 | 0x00C03020), t)
                        .getRGB(0, 0);
                assertEquals(a, out >>> 24, t + " alpha " + a);
            }
        }
    }

    @Test
    void inputIsNotModifiedAndOutputIsNewImage() {
        var src = new BufferedImage(2, 1, BufferedImage.TYPE_INT_RGB);
        src.setRGB(0, 0, 0xFFFF0000);
        src.setRGB(1, 0, 0xFF00FF00);
        for (Type t : Type.values()) {
            var out = ColorBlindSimulator.simulate(src, t);
            assertNotSame(src, out);
            assertEquals(2, out.getWidth());
            assertEquals(1, out.getHeight());
            assertEquals(0xFFFF0000, src.getRGB(0, 0));
            assertEquals(0xFF00FF00, src.getRGB(1, 0));
        }
    }

    @Test
    void normalReturnsSameColors() {
        int out = ColorBlindSimulator.simulate(onePixel(0x80336699), Type.NORMAL).getRGB(0, 0);
        assertEquals(0x80336699, out);
    }
}
