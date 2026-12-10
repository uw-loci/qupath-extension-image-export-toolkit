package qupath.ext.quiet.advice;

import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import qupath.lib.images.ImageData;
import qupath.lib.regions.RegionRequest;

/**
 * Advisory check for images selected twice and for near-duplicates among different images.
 * <p>
 * Each image is reduced to a 32 x 32 grid of mean brightness; a difference hash of the grid
 * (is each cell brighter than its right neighbor) is compared between every pair, with
 * the eight rotations and mirror images of one grid and with inverted contrast. Nothing
 * is written into an image and nothing blocks an export.
 */
public final class DuplicateImageChecker {

    private static final ResourceBundle resources =
            ResourceBundle.getBundle("qupath.ext.quiet.ui.strings");

    /** Most images compared in one check; later ones are left out. */
    public static final int MAX_IMAGES = 50;

    /** Side of the brightness grid. */
    static final int GRID = 32;

    /** Difference between neighboring cells, as a fraction of the grid range, below which the pair is not used. */
    private static final float FLAT = 0.02f;

    /** Smallest share of informative bits an image needs to be compared. */
    private static final double MIN_INFORMATIVE = 0.15;

    /** Largest share of disagreeing bits, among bits informative in both, still called a match. */
    private static final double MAX_MISMATCH = 0.12;

    private static final int MAX_NAMES = 5;

    private static final int BITS = (GRID - 1) * GRID;
    private static final int WORDS = (BITS + 63) / 64;

    private DuplicateImageChecker() {
        // Utility class
    }

    /**
     * One image as the check sees it.
     *
     * @param name      image name shown in the advice
     * @param sourceKey identifies source file and region, or null if the region is not
     *                  known to be the whole image; equal keys mean the same data
     * @param grid      brightness grid from {@link #gridOf}, or null if the image is blank or unreadable
     */
    public record Candidate(String name, String sourceKey, float[] grid) {
    }

    /**
     * Read an opened image at a reduced size (at most 512 px on the long side). Call off the FX thread.
     *
     * @param name      image name
     * @param imageData the opened image
     * @return the candidate; its grid is null if the pixels could not be read
     */
    public static Candidate read(String name, ImageData<BufferedImage> imageData) {
        var server = imageData.getServer();
        String key = server.getPath() + "|whole image";
        try {
            double downsample = Math.max(1.0, Math.max(server.getWidth(), server.getHeight())
                    / (double) ImageContextReader.EMPTY_SCAN_SIDE);
            var request = RegionRequest.createInstance(server.getPath(), downsample,
                    0, 0, server.getWidth(), server.getHeight());
            return new Candidate(name, key, gridOf(server.readRegion(request)));
        } catch (Exception e) {
            return new Candidate(name, key, null);
        }
    }

    /**
     * Reduce an image to a GRID x GRID brightness grid scaled to 0..1.
     *
     * @param image the image, any sample type
     * @return the grid in row order, or null if every sample is the same value
     */
    public static float[] gridOf(BufferedImage image) {
        Raster raster = image.getRaster();
        int w = raster.getWidth();
        int h = raster.getHeight();
        int bands = raster.getNumBands();
        double[] sum = new double[GRID * GRID];
        for (int b = 0; b < bands; b++) {
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    double v = raster.getSampleDouble(x, y, b);
                    if (!Double.isNaN(v)) {
                        min = Math.min(min, v);
                        max = Math.max(max, v);
                    }
                }
            }
            if (!(max > min)) {
                continue;
            }
            for (int gy = 0; gy < GRID; gy++) {
                int y0 = gy * h / GRID;
                int y1 = Math.max(y0 + 1, (gy + 1) * h / GRID);
                for (int gx = 0; gx < GRID; gx++) {
                    int x0 = gx * w / GRID;
                    int x1 = Math.max(x0 + 1, (gx + 1) * w / GRID);
                    double acc = 0;
                    int n = 0;
                    for (int y = y0; y < Math.min(y1, h); y++) {
                        for (int x = x0; x < Math.min(x1, w); x++) {
                            double v = raster.getSampleDouble(x, y, b);
                            if (!Double.isNaN(v)) {
                                acc += (v - min) / (max - min);
                                n++;
                            }
                        }
                    }
                    sum[gy * GRID + gx] += n > 0 ? acc / n : 0;
                }
            }
        }
        double lo = Double.POSITIVE_INFINITY;
        double hi = Double.NEGATIVE_INFINITY;
        for (double v : sum) {
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
        }
        if (!(hi > lo)) {
            return null;
        }
        float[] grid = new float[GRID * GRID];
        for (int i = 0; i < grid.length; i++) {
            grid[i] = (float) ((sum[i] - lo) / (hi - lo));
        }
        return grid;
    }

    /**
     * Run the checks on the selected images.
     *
     * @param candidates the images in selection order; only the first {@link #MAX_IMAGES} are compared
     * @return advice items, empty if nothing was found
     */
    public static List<AdviceItem> check(List<Candidate> candidates) {
        var items = new ArrayList<AdviceItem>();
        var used = candidates.size() > MAX_IMAGES ? candidates.subList(0, MAX_IMAGES) : candidates;
        var sameKey = checkSameSource(used, items);
        checkNearDuplicates(used, sameKey, items);
        if (candidates.size() > MAX_IMAGES) {
            items.add(new AdviceItem(AdviceSeverity.INFO,
                    resources.getString("advice.duplicateCap.title"),
                    String.format(Locale.ROOT, resources.getString("advice.duplicateCap.description"),
                            MAX_IMAGES, MAX_IMAGES, candidates.size()),
                    null, resources.getString("advice.duplicateCap.action"), null));
        }
        return items;
    }

    /** Warn about images sharing a source key; returns the index pairs already reported. */
    private static Set<Long> checkSameSource(List<Candidate> used, List<AdviceItem> items) {
        var groups = new LinkedHashMap<String, List<Integer>>();
        for (int i = 0; i < used.size(); i++) {
            String key = used.get(i).sourceKey();
            if (key != null) {
                groups.computeIfAbsent(key, k -> new ArrayList<>()).add(i);
            }
        }
        var pairs = new HashSet<Long>();
        var texts = new ArrayList<String>();
        for (var group : groups.values()) {
            if (group.size() < 2) {
                continue;
            }
            var names = new ArrayList<String>();
            for (int i : group) {
                names.add(used.get(i).name());
                for (int j : group) {
                    pairs.add(pairKey(i, j));
                }
            }
            texts.add(String.join(" = ", names));
        }
        if (!texts.isEmpty()) {
            items.add(new AdviceItem(AdviceSeverity.WARNING,
                    resources.getString("advice.duplicateSame.title"),
                    String.format(Locale.ROOT, resources.getString("advice.duplicateSame.description"),
                            capList(texts)),
                    null, resources.getString("advice.duplicateSame.action"), null));
        }
        return pairs;
    }

    private static long pairKey(int i, int j) {
        return ((long) Math.min(i, j) << 32) | Math.max(i, j);
    }

    /** One hash of a grid: the sign bits and which bits carry information. */
    private record Hash(long[] sign, long[] known, int knownCount) {
    }

    private static void checkNearDuplicates(List<Candidate> used, Set<Long> skip,
                                            List<AdviceItem> items) {
        int n = used.size();
        // variants[i][v]: v = 0..7 dihedral transform; 8..15 the same on inverted contrast
        Hash[][] variants = new Hash[n][];
        for (int i = 0; i < n; i++) {
            float[] grid = used.get(i).grid();
            if (grid == null) {
                continue;
            }
            var all = new Hash[16];
            for (int t = 0; t < 8; t++) {
                float[] g = transform(grid, t);
                all[t] = hash(g, false);
                all[8 + t] = hash(g, true);
            }
            if (all[0].knownCount() >= MIN_INFORMATIVE * BITS) {
                variants[i] = all;
            }
        }
        var texts = new ArrayList<String>();
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                if (variants[i] == null || variants[j] == null || skip.contains(pairKey(i, j))) {
                    continue;
                }
                int best = -1;
                double bestMismatch = 2.0;
                for (int v = 0; v < 16; v++) {
                    double m = mismatch(variants[i][0], variants[j][v]);
                    if (m <= MAX_MISMATCH && m < bestMismatch) {
                        bestMismatch = m;
                        best = v;
                    }
                }
                if (best >= 0) {
                    texts.add(String.format(Locale.ROOT, resources.getString("advice.duplicateNear.pair"),
                            used.get(i).name(), used.get(j).name(), describe(best)));
                }
            }
        }
        if (!texts.isEmpty()) {
            items.add(new AdviceItem(AdviceSeverity.INFO,
                    resources.getString("advice.duplicateNear.title"),
                    String.format(Locale.ROOT, resources.getString("advice.duplicateNear.description"),
                            capList(texts)),
                    null, resources.getString("advice.duplicateNear.action"), null));
        }
    }

    /** Share of disagreeing bits among those informative in both; 1 if too few are shared. */
    private static double mismatch(Hash a, Hash b) {
        int common = 0;
        int diff = 0;
        for (int w = 0; w < WORDS; w++) {
            long both = a.known()[w] & b.known()[w];
            common += Long.bitCount(both);
            diff += Long.bitCount(both & (a.sign()[w] ^ b.sign()[w]));
        }
        int need = (int) Math.max(1, MIN_INFORMATIVE * BITS);
        if (common < need || common < 0.5 * Math.min(a.knownCount(), b.knownCount())) {
            return 1.0;
        }
        return diff / (double) common;
    }

    private static String describe(int variant) {
        int t = variant & 7;
        int rot = t & 3;
        boolean flip = t >= 4;
        String key;
        if (flip) {
            key = rot % 2 == 0 ? "mirrored" : "mirroredRotated90";
        } else {
            key = rot == 0 ? "same" : rot == 2 ? "rotated180" : "rotated90";
        }
        String text = resources.getString("advice.duplicateNear." + key);
        return variant >= 8
                ? String.format(Locale.ROOT, resources.getString("advice.duplicateNear.inverted"), text)
                : text;
    }

    /** Mirror left-right if t >= 4, then rotate a quarter turn (t mod 4) times. */
    static float[] transform(float[] grid, int t) {
        float[] cur = grid;
        if (t >= 4) {
            float[] out = new float[cur.length];
            for (int y = 0; y < GRID; y++) {
                for (int x = 0; x < GRID; x++) {
                    out[y * GRID + x] = cur[y * GRID + (GRID - 1 - x)];
                }
            }
            cur = out;
        }
        for (int r = 0; r < (t & 3); r++) {
            float[] out = new float[cur.length];
            for (int y = 0; y < GRID; y++) {
                for (int x = 0; x < GRID; x++) {
                    out[y * GRID + x] = cur[(GRID - 1 - x) * GRID + y];
                }
            }
            cur = out;
        }
        return cur;
    }

    private static Hash hash(float[] g, boolean inverted) {
        long[] sign = new long[WORDS];
        long[] known = new long[WORDS];
        int count = 0;
        int bit = 0;
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID - 1; x++, bit++) {
                float d = g[y * GRID + x + 1] - g[y * GRID + x];
                if (inverted) {
                    d = -d;
                }
                if (Math.abs(d) > FLAT) {
                    known[bit >> 6] |= 1L << (bit & 63);
                    count++;
                    if (d > 0) {
                        sign[bit >> 6] |= 1L << (bit & 63);
                    }
                }
            }
        }
        return new Hash(sign, known, count);
    }

    private static String capList(List<String> texts) {
        if (texts.size() <= MAX_NAMES) {
            return String.join("; ", texts);
        }
        return String.join("; ", texts.subList(0, MAX_NAMES)) + "; "
                + String.format(Locale.ROOT, resources.getString("advice.more"),
                        texts.size() - MAX_NAMES);
    }
}
