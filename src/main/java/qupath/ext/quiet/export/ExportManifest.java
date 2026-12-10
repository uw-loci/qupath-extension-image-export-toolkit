package qupath.ext.quiet.export;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The per-file record of an export, written as {@code export_manifest.csv}: one row per
 * output file and displayed channel, with the source file, region, pixel sizes and the
 * display range actually used.
 */
public final class ExportManifest {

    private static final Logger logger = LoggerFactory.getLogger(ExportManifest.class);

    /** File name of the manifest, written beside the export's info file. */
    public static final String FILE_NAME = "export_manifest.csv";

    /** Written where a value exists but could not be read or measured. */
    public static final String NOT_AVAILABLE = "not available";

    /** Written where a field has no meaning for the row. */
    public static final String NOT_APPLICABLE = "not applicable";

    /** Columns of the manifest, in order. */
    static final List<String> COLUMNS = List.of(
            "output_file", "panel_cell", "source_image", "source_file",
            "source_size_bytes", "source_modified", "source_sha256",
            "region_x", "region_y", "region_width", "region_height",
            "downsample", "source_pixel_size_um", "output_pixel_size_um", "pixel_size_source",
            "display_mode", "channel", "channel_color", "display_min", "display_max",
            "fraction_below_min", "fraction_above_max", "clipping_measured_at_downsample",
            "scaling", "scale_bar_um");

    private ExportManifest() {}

    /**
     * The source image of an output file.
     *
     * @param imageName        the project image name
     * @param files            the image's file URIs or paths as QuPath reports them
     * @param localFiles       the files among them that are local and readable; empty if none
     * @param sizeBytes        each local file's size, joined with ";", or "not available"
     * @param modified         each local file's last-modified time (ISO-8601 UTC), or "not available"
     * @param pixelSizeMicrons averaged pixel size in microns; NaN if the image has none
     * @param pixelSizeOrigin  where the pixel size came from ("image file", "edited in QuPath", ...)
     * @param brightfield      true for a brightfield image type
     * @param stains           the image's stain vectors as text; null if it has none
     */
    public record Source(String imageName, List<String> files, List<Path> localFiles,
                         String sizeBytes, String modified, double pixelSizeMicrons,
                         String pixelSizeOrigin, boolean brightfield, String stains) {

        /** Key identifying the source, for hashing each file once. */
        public String key() {
            return String.join(";", files);
        }
    }

    /**
     * One displayed channel of an output file.
     *
     * @param name          channel name (for an RGB image, the displayed channels joined with " + ")
     * @param color         channel color as #RRGGBB, or "not applicable" for RGB
     * @param displayMin    display minimum used; NaN when absent (see rangeAbsent)
     * @param displayMax    display maximum used; NaN when absent
     * @param rangeAbsent   text written for an absent range
     * @param fractionBelow fraction of pixels below the minimum; NaN when absent (see clipAbsent)
     * @param fractionAbove fraction of pixels above the maximum; NaN when absent
     * @param measuredAt    downsample the fractions were measured at; NaN when absent
     * @param clipAbsent    text written for absent fractions
     */
    public record Channel(String name, String color, double displayMin, double displayMax,
                          String rangeAbsent, double fractionBelow, double fractionAbove,
                          double measuredAt, String clipAbsent) {

        /** True when the row holds a display range. */
        public boolean hasRange() {
            return Double.isFinite(displayMin) && Double.isFinite(displayMax);
        }

        /** A copy with clipping fractions. */
        public Channel withClipping(double below, double above, double atDownsample) {
            return new Channel(name, color, displayMin, displayMax, rangeAbsent,
                    below, above, atDownsample, clipAbsent);
        }
    }

    /**
     * One output file, or one panel cell, and what was drawn from which source.
     *
     * @param outputFile       output file name
     * @param panelCell        1-based panel cell position; 0 for a single-image export
     * @param source           the source image
     * @param region           {x, y, width, height} in full-resolution pixels; null if not available
     * @param downsample       downsample the region was read at; NaN if not available
     * @param outputPixelSize  microns per output pixel; NaN if not available
     * @param displayMode      display mode name, or "not applicable"
     * @param scaling          how values were mapped to the output ("linear", ...)
     * @param scaleBarMicrons  length of the scale bar drawn; NaN if none was drawn
     * @param channels         displayed channels (at least one row is written)
     * @param objectClasses    classes of the objects drawn on the file; empty if none
     */
    public record Entry(String outputFile, int panelCell, Source source, int[] region,
                        double downsample, double outputPixelSize, String displayMode,
                        String scaling, double scaleBarMicrons, List<Channel> channels,
                        List<String> objectClasses) {

        /** A copy with the output pixel size and scale bar length of a composed panel cell. */
        public Entry withPanelScale(double pixelSize, double scaleBar) {
            return new Entry(outputFile, panelCell, source, region, downsample, pixelSize,
                    displayMode, scaling, scaleBar, channels, objectClasses);
        }
    }

    /**
     * Write the manifest.
     *
     * @param file    the file to write
     * @param entries the entries, in output order
     * @param hashes  SHA-256 by {@link Source#key()}; a source missing from the map is
     *                written as "not available"
     * @throws IOException if the file cannot be written
     */
    public static void write(File file, List<Entry> entries, Map<String, String> hashes)
            throws IOException {
        try (var pw = new PrintWriter(file, StandardCharsets.UTF_8)) {
            for (String line : lines(entries, hashes)) {
                pw.print(line);
                pw.print("\r\n");
            }
        }
        logger.info("Wrote export manifest: {}", file.getAbsolutePath());
    }

    /**
     * The manifest's lines: a header, then one line per entry and channel.
     *
     * @param hashes SHA-256 by source key
     * @return the CSV lines without line endings
     */
    static List<String> lines(List<Entry> entries, Map<String, String> hashes) {
        var lines = new ArrayList<String>();
        lines.add(String.join(",", COLUMNS));
        for (var e : entries) {
            var channels = e.channels().isEmpty()
                    ? List.of(new Channel(NOT_AVAILABLE, NOT_AVAILABLE, Double.NaN, Double.NaN,
                            NOT_AVAILABLE, Double.NaN, Double.NaN, Double.NaN, NOT_AVAILABLE))
                    : e.channels();
            for (var ch : channels) {
                var s = e.source();
                String hash = hashes == null ? null : hashes.get(s.key());
                var row = new ArrayList<String>();
                row.add(e.outputFile());
                row.add(e.panelCell() > 0 ? String.valueOf(e.panelCell()) : NOT_APPLICABLE);
                row.add(s.imageName());
                row.add(s.files().isEmpty() ? NOT_AVAILABLE : String.join(";", s.files()));
                row.add(s.sizeBytes());
                row.add(s.modified());
                row.add(hash == null ? NOT_AVAILABLE : hash);
                int[] r = e.region();
                for (int i = 0; i < 4; i++) {
                    row.add(r == null ? NOT_AVAILABLE : String.valueOf(r[i]));
                }
                row.add(number(e.downsample(), NOT_AVAILABLE));
                row.add(number(s.pixelSizeMicrons(), NOT_AVAILABLE));
                row.add(number(e.outputPixelSize(), NOT_AVAILABLE));
                row.add(s.pixelSizeOrigin());
                row.add(e.displayMode());
                row.add(ch.name());
                row.add(ch.color());
                row.add(number(ch.displayMin(), ch.rangeAbsent()));
                row.add(number(ch.displayMax(), ch.rangeAbsent()));
                row.add(number(ch.fractionBelow(), ch.clipAbsent()));
                row.add(number(ch.fractionAbove(), ch.clipAbsent()));
                row.add(number(ch.measuredAt(), ch.clipAbsent()));
                row.add(e.scaling());
                row.add(number(e.scaleBarMicrons(), NOT_APPLICABLE));
                lines.add(String.join(",", row.stream().map(ExportManifest::csv).toList()));
            }
        }
        return lines;
    }

    /**
     * Quote a CSV field when it holds a comma, quote or line break.
     *
     * @param value the field, may be null
     * @return the field as written
     */
    static String csv(String value) {
        if (value == null) {
            return NOT_AVAILABLE;
        }
        if (value.indexOf(',') < 0 && value.indexOf('"') < 0
                && value.indexOf('\n') < 0 && value.indexOf('\r') < 0) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    /**
     * A number written exactly, with a point; {@code absent} when NaN.
     */
    static String number(double value, String absent) {
        if (!Double.isFinite(value)) {
            return absent;
        }
        return ExportMetadataWriter.formatExact(value);
    }

    /**
     * Fractions of {@code values} below {@code min} and above {@code max}, ignoring NaN.
     *
     * @return {below, above}; NaN for both if no value counted
     */
    static double[] clippingFractions(float[] values, int count, double min, double max) {
        long below = 0;
        long above = 0;
        long n = 0;
        for (int i = 0; i < count; i++) {
            float v = values[i];
            if (Float.isNaN(v)) {
                continue;
            }
            n++;
            if (v < min) {
                below++;
            } else if (v > max) {
                above++;
            }
        }
        if (n == 0) {
            return new double[]{Double.NaN, Double.NaN};
        }
        return new double[]{(double) below / n, (double) above / n};
    }

    /**
     * Progress of hashing one file.
     */
    public interface HashProgress {
        /**
         * @param bytesDone bytes read so far
         * @param bytesTotal file size in bytes
         */
        void onProgress(long bytesDone, long bytesTotal);
    }

    /**
     * SHA-256 of a file, as lowercase hex.
     *
     * @param file     the file
     * @param progress progress callback, may be null
     * @param cancel   returns true to stop, may be null
     * @return the hash, or null if cancelled
     * @throws IOException if the file cannot be read
     */
    public static String sha256(Path file, HashProgress progress, BooleanSupplier cancel)
            throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 is not available", e);
        }
        long total = Files.size(file);
        long done = 0;
        long lastReport = 0;
        byte[] buffer = new byte[1 << 20];
        try (InputStream in = Files.newInputStream(file)) {
            int n;
            while ((n = in.read(buffer)) > 0) {
                if (cancel != null && cancel.getAsBoolean()) {
                    return null;
                }
                digest.update(buffer, 0, n);
                done += n;
                if (progress != null && done - lastReport >= (64L << 20)) {
                    progress.onProgress(done, total);
                    lastReport = done;
                }
            }
        }
        if (progress != null) {
            progress.onProgress(done, total);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    /**
     * Hash every local source file of the entries once.
     *
     * @param entries  the manifest entries
     * @param message  receives a status line per file and progress step, may be null
     * @param cancel   returns true to stop, may be null
     * @return SHA-256 by source key, for sources whose every file is local and was hashed
     */
    public static Map<String, String> hashSources(List<Entry> entries,
                                                  java.util.function.Consumer<String> message,
                                                  BooleanSupplier cancel) {
        var sources = new java.util.LinkedHashMap<String, Source>();
        for (var e : entries) {
            sources.putIfAbsent(e.source().key(), e.source());
        }
        var hashes = new java.util.HashMap<String, String>();
        int index = 0;
        int total = sources.size();
        for (var source : sources.values()) {
            index++;
            if (cancel != null && cancel.getAsBoolean()) {
                break;
            }
            if (source.localFiles().isEmpty() || source.localFiles().size() != source.files().size()) {
                continue;
            }
            var parts = new ArrayList<String>();
            try {
                for (Path p : source.localFiles()) {
                    final int k = index;
                    String name = p.getFileName() == null ? p.toString() : p.getFileName().toString();
                    String hash = sha256(p, (done, size) -> {
                        if (message != null) {
                            message.accept(String.format(Locale.ROOT,
                                    "Hashing source %d of %d: %s (%d%%)", k, total, name,
                                    size > 0 ? Math.round(100.0 * done / size) : 100));
                        }
                    }, cancel);
                    if (hash == null) {
                        parts = null;
                        break;
                    }
                    parts.add(hash);
                }
            } catch (IOException e) {
                logger.warn("Could not hash {}: {}", source.imageName(), e.getMessage());
                parts = null;
            }
            if (parts != null) {
                hashes.put(source.key(), String.join(";", parts));
            }
        }
        return hashes;
    }

    /**
     * Whether source files are hashed for an export. Simple mode hides the box but keeps
     * its value, as for every other Advanced control.
     *
     * @param available  true for a category that writes an export manifest
     * @param simpleMode true when the wizard is in Simple mode
     * @param ticked     the state of the source-checksum box
     * @return true when the checksums are recorded
     */
    public static boolean hashSourcesApplies(boolean available, boolean simpleMode, boolean ticked) {
        return available && ticked;
    }
}
