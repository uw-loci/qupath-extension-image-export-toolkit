package qupath.ext.quiet.advice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;

import qupath.ext.quiet.advice.DuplicateImageChecker.Candidate;

class DuplicateImageCheckerTest {

    /** An asymmetric image of random gray shapes. */
    private static BufferedImage pattern(long seed) {
        var img = new BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        var rnd = new Random(seed);
        g.setColor(new Color(120, 120, 120));
        g.fillRect(0, 0, 120, 80);
        for (int i = 0; i < 25; i++) {
            int v = rnd.nextInt(256);
            g.setColor(new Color(v, v, v));
            g.fillOval(rnd.nextInt(100), rnd.nextInt(60), 8 + rnd.nextInt(30), 6 + rnd.nextInt(20));
        }
        g.dispose();
        return img;
    }

    private static BufferedImage mirror(BufferedImage src) {
        var out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                out.setRGB(src.getWidth() - 1 - x, y, src.getRGB(x, y));
            }
        }
        return out;
    }

    private static BufferedImage rotate90(BufferedImage src) {
        var out = new BufferedImage(src.getHeight(), src.getWidth(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                out.setRGB(src.getHeight() - 1 - y, x, src.getRGB(x, y));
            }
        }
        return out;
    }

    private static BufferedImage invert(BufferedImage src) {
        var out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                out.setRGB(x, y, ~src.getRGB(x, y) & 0xFFFFFF);
            }
        }
        return out;
    }

    private static Candidate cand(String name, BufferedImage img) {
        return new Candidate(name, name, DuplicateImageChecker.gridOf(img));
    }

    private static List<AdviceItem> check(Candidate... c) {
        return DuplicateImageChecker.check(List.of(c));
    }

    private static AdviceItem near(List<AdviceItem> items) {
        return items.stream().filter(i -> i.title().contains("look alike")).findFirst().orElse(null);
    }

    @Test
    void identicalImagesAreFlaggedAsSame() {
        var items = check(cand("A", pattern(1)), cand("B", pattern(1)));
        var item = near(items);
        assertNotNull(item, "expected a near-duplicate item, got " + items);
        assertEquals(AdviceSeverity.INFO, item.severity());
        assertTrue(item.description().contains("A and B (same orientation)"), item.description());
    }

    @Test
    void mirroredImageIsFlagged() {
        var item = near(check(cand("A", pattern(2)), cand("B", mirror(pattern(2)))));
        assertNotNull(item);
        assertTrue(item.description().contains("A and B (mirrored)"), item.description());
    }

    @Test
    void rotatedImageIsFlagged() {
        var item = near(check(cand("A", pattern(3)), cand("B", rotate90(pattern(3)))));
        assertNotNull(item);
        assertTrue(item.description().contains("quarter turn"), item.description());
    }

    @Test
    void invertedImageIsFlagged() {
        var item = near(check(cand("A", pattern(4)), cand("B", invert(pattern(4)))));
        assertNotNull(item);
        assertTrue(item.description().contains("contrast inverted"), item.description());
    }

    @Test
    void differentImagesAreNotFlagged() {
        assertNull(near(check(cand("A", pattern(5)), cand("B", pattern(6)))));
    }

    @Test
    void blankImagesDoNotMatch() {
        var a = new BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB);
        var b = new BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB);
        assertNull(DuplicateImageChecker.gridOf(a));
        assertTrue(check(cand("A", a), cand("B", b)).isEmpty());
    }

    @Test
    void sameSourceAndRegionIsAWarningNamingBoth() {
        var items = check(new Candidate("A", "file1|whole", DuplicateImageChecker.gridOf(pattern(7))),
                new Candidate("B", "file1|whole", DuplicateImageChecker.gridOf(pattern(7))));
        assertEquals(1, items.size(), items.toString());
        assertEquals(AdviceSeverity.WARNING, items.get(0).severity());
        assertTrue(items.get(0).description().contains("A") && items.get(0).description().contains("B"));
    }

    @Test
    void capLimitsTheComparisonAndSaysSo() {
        var list = new ArrayList<Candidate>();
        list.add(cand("first", pattern(100)));
        for (int i = 1; i < DuplicateImageChecker.MAX_IMAGES; i++) {
            list.add(cand("img" + i, pattern(100L + i)));
        }
        list.add(cand("beyondCap", pattern(100))); // a copy of "first", past the cap
        var items = DuplicateImageChecker.check(list);
        assertNull(near(items), "the image past the cap must not be compared");
        var cap = items.stream().filter(i -> i.title().contains("only part")).findFirst().orElse(null);
        assertNotNull(cap, items.toString());
        assertTrue(cap.description().contains(String.valueOf(list.size())), cap.description());
    }
}
