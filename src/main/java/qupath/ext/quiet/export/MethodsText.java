package qupath.ext.quiet.export;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import qupath.lib.display.settings.ImageDisplaySettings;

/**
 * Builds the "Suggested methods text" block of an export's info file. Every sentence comes
 * from a value QuIET set or read during the export; a sentence whose fact is unknown is
 * left out.
 */
public final class MethodsText {

    /** Heading of the block. */
    static final String HEADING = "Suggested methods text";

    /** Last line of the block: what the text leaves to the author. */
    static final String NOT_COVERED = "This text does not cover image acquisition, sample"
            + " preparation, analysis, or any later editing of the exported files; those are"
            + " the author's to add (imaging details: QUAREP-LiMi checklist item IA-5).";

    private MethodsText() {}

    /**
     * What the export knew beyond its configuration and records.
     *
     * @param qupathVersion the QuPath version; null or blank if unknown
     * @param quietVersion  the QuIET version; null or blank if unknown
     * @param viewerGamma   the QuPath viewer gamma at export time; NaN if unknown
     */
    public record Context(String qupathVersion, String quietVersion, double viewerGamma) {}

    /**
     * The block for a Rendered export.
     *
     * @param config  the configuration the export used (with any resolved ranges)
     * @param entries the manifest entries of the files written
     * @param ctx     versions and viewer gamma
     * @return the lines of the block, starting with the heading
     */
    public static List<String> forRendered(RenderedExportConfig config,
                                           List<ExportManifest.Entry> entries, Context ctx) {
        return forRendered(config, entries, ctx, null);
    }

    /**
     * The block for a Rendered export, with a sentence on how the images were chosen.
     *
     * @param selection the sentence from {@link #selectionSentence}; null for none
     * @return the lines of the block, starting with the heading
     */
    public static List<String> forRendered(RenderedExportConfig config,
                                           List<ExportManifest.Entry> entries, Context ctx,
                                           String selection) {
        return block(withSentence(renderedParagraph(config, entries, ctx), selection));
    }

    /**
     * The block for a Panel / Montage export.
     *
     * @param config       the panel configuration
     * @param entries      one manifest entry per composed cell
     * @param ctx          versions and viewer gamma
     * @param commonScale  microns per figure pixel shared by every cell; NaN if cells do not share one
     * @return the lines of the block, starting with the heading
     */
    public static List<String> forPanel(PanelExportConfig config,
                                        List<ExportManifest.Entry> entries, Context ctx,
                                        double commonScale) {
        return forPanel(config, entries, ctx, commonScale, null);
    }

    /**
     * The block for a Panel / Montage export, with a sentence on how the images were chosen.
     *
     * @param selection the sentence from {@link #selectionSentence}; null for none
     * @return the lines of the block, starting with the heading
     */
    public static List<String> forPanel(PanelExportConfig config,
                                        List<ExportManifest.Entry> entries, Context ctx,
                                        double commonScale, String selection) {
        return block(withSentence(panelParagraph(config, entries, ctx, commonScale), selection));
    }

    private static String withSentence(String paragraph, String sentence) {
        return blank(sentence) ? paragraph : paragraph + " " + sentence;
    }

    /**
     * The sentence on how the exported images were chosen, when a representative-image
     * suggestion was applied: the rule when exactly the suggested images were exported, the
     * author's choice with the ranking as a guide when the selection was changed.
     *
     * @param applied  the applied suggestion; null if none was applied
     * @param handed   IDs of the images the export was asked to write
     * @param exported IDs of the images it wrote
     * @return the sentence, or null when no suggestion was applied
     */
    public static String selectionSentence(RepresentativeRanking.Applied applied,
                                           Set<String> handed, Set<String> exported) {
        if (applied == null) {
            return null;
        }
        var result = applied.result();
        var suggested = applied.suggestedIds();
        String detail = "groups by the image metadata \"" + result.groupKey() + "\"; for each"
                + " image, the " + (result.measurements().size() == 1 ? "mean" : "means")
                + " of the " + result.type().singular() + " measurement"
                + (result.measurements().size() == 1 ? " " : "s ")
                + RepresentativeRanking.quoted(result.measurements()) + " over its "
                + result.type().plural() + "; distance: " + result.distanceRule();
        int n = applied.topN();
        String rule = n == 1 ? "the image closest to its group mean in each group"
                : "the " + n + " images closest to their group mean in each group";
        if (exported != null && exported.equals(suggested)) {
            return "The images were chosen as " + rule + " (" + detail + "); the ranking is"
                    + " listed in " + RepresentativeRanking.FILE_NAME + ".";
        }
        if (handed != null && handed.equals(suggested)) {
            long written = exported == null ? 0
                    : suggested.stream().filter(exported::contains).count();
            return "The images were selected as " + rule + " (" + detail + "). Of the "
                    + suggested.size() + " suggested images, " + written
                    + (written == 1 ? " was" : " were") + " exported; "
                    + RepresentativeRanking.FILE_NAME + " lists which.";
        }
        return "The images were chosen by the author, with a ranking of the images by closeness"
                + " to their group mean (" + detail + ") in " + RepresentativeRanking.FILE_NAME
                + " as a guide.";
    }

    private static List<String> block(String paragraph) {
        var lines = new ArrayList<String>();
        lines.add(HEADING);
        lines.add("-".repeat(HEADING.length()));
        lines.add(paragraph);
        lines.add("");
        lines.add(NOT_COVERED);
        lines.add("");
        return lines;
    }

    /** The paragraph for a Rendered export. */
    static String renderedParagraph(RenderedExportConfig config,
                                    List<ExportManifest.Entry> entries, Context ctx) {
        var s = new ArrayList<String>();
        s.add("Images were exported from " + versions(ctx) + pixelPart(entries) + ".");
        if (config.splitChannel().enabled() || config.splitStains().enabled()
                || config.getRegionType() == RenderedExportConfig.RegionType.WHOLE_IMAGE) {
            s.add("Each file shows the whole image.");
        } else {
            s.add("Each file shows one annotation" + classList(config)
                    + ", cropped to its bounding box" + padding(config) + ".");
        }
        if (config.splitStains().enabled()) {
            s.add("Each stain was separated by color deconvolution and written to its own"
                    + (config.splitStains().grayscale() ? " grayscale" : "") + " file"
                    + (config.splitStains().includeResidual() ? ", including the residual" : "")
                    + "; no display range was applied to the stain images.");
        } else {
            s.addAll(displaySentences(config, entries, ctx));
            s.addAll(channelSentences(entries, config.getDisplaySettingsMode()));
        }
        s.addAll(overlaySentences(config, entries));
        String bars = scaleBarSentence(entries);
        if (bars != null) {
            s.add(bars);
        }
        if (config.splitChannel().enabled()) {
            s.add("Each channel was also written to its own"
                    + (config.splitChannel().grayscale() ? " grayscale" : " colored")
                    + " file beside the merged image.");
        }
        String format = formatSentence(config.getFormat());
        if (format != null) {
            s.add(format);
        }
        return String.join(" ", s);
    }

    /** The paragraph for a Panel / Montage export. */
    static String panelParagraph(PanelExportConfig config, List<ExportManifest.Entry> entries,
                                 Context ctx, double commonScale) {
        var s = new ArrayList<String>();
        int n = entries.size();
        s.add("The figure was composed with " + versionsQuietFirst(ctx) + " from "
                + n + " image" + (n == 1 ? "" : "s") + " in a " + config.getRows() + " x "
                + config.getCols() + " grid.");
        s.add("One " + config.getRecipeCategory().getDisplayName() + " recipe was applied to"
                + " every cell" + renderPart(entries) + ".");
        if (config.getRecipeConfig() instanceof RenderedExportConfig rc) {
            s.add(rc.getRegionType() == RenderedExportConfig.RegionType.ALL_ANNOTATIONS
                    ? "Each cell shows the bounding box of the image's annotations" + classList(rc)
                            + padding(rc) + "."
                    : "Each cell shows the whole image.");
            s.addAll(displaySentences(rc, entries, ctx));
            s.addAll(channelSentences(entries, rc.getDisplaySettingsMode()));
            s.addAll(overlaySentences(rc, entries));
        }
        if (config.isMatchScale() && commonScale > 0) {
            s.add("Every cell was drawn at one common scale of " + num(commonScale)
                    + " um per figure pixel.");
        } else if (config.isMatchScale()) {
            long missing = entries.stream()
                    .filter(e -> !(e.source().pixelSizeMicrons() > 0)).count();
            if (missing > 0) {
                s.add("Cells do not share a scale: the same scale was not applied because "
                        + missing + " image" + (missing == 1 ? " has" : "s have")
                        + " no pixel size.");
            }
        } else {
            s.add("Each image was fitted to its cell separately, so cells do not share a scale.");
        }
        String bars = scaleBarSentence(entries);
        if (bars != null) {
            s.add(bars);
        }
        String format = formatSentence(config.getFormat());
        if (format != null) {
            s.add(format.replace("Files were written as", "The figure was written as"));
        }
        return String.join(" ", s);
    }

    // ------------------------------------------------------------------
    // Sentences
    // ------------------------------------------------------------------

    private static String versions(Context ctx) {
        String qp = blank(ctx.qupathVersion()) ? "QuPath" : "QuPath " + ctx.qupathVersion();
        String qt = blank(ctx.quietVersion()) ? "QuIET" : "QuIET " + ctx.quietVersion();
        return qp + " with " + qt;
    }

    private static String versionsQuietFirst(Context ctx) {
        String qp = blank(ctx.qupathVersion()) ? "QuPath" : "QuPath " + ctx.qupathVersion();
        String qt = blank(ctx.quietVersion()) ? "QuIET" : "QuIET " + ctx.quietVersion();
        return qt + " in " + qp;
    }

    /** " at 0.5 um/px (2x downsample of 0.25 um/px)", or as much of it as is known. */
    private static String pixelPart(List<ExportManifest.Entry> entries) {
        Set<Double> px = distinct(entries, e -> e.source().pixelSizeMicrons());
        Set<Double> ds = distinct(entries, ExportManifest.Entry::downsample);
        boolean unknownPx = entries.stream().anyMatch(e -> !(e.source().pixelSizeMicrons() > 0));
        if (entries.isEmpty() || ds.size() != 1) {
            return px.isEmpty() ? "" : " at the pixel sizes listed in export_manifest.csv";
        }
        double d = ds.iterator().next();
        if (px.size() == 1 && !unknownPx) {
            double p = px.iterator().next();
            return d == 1.0
                    ? " at " + num(p) + " um/px (full resolution)"
                    : " at " + num(p * d) + " um/px (" + num(d) + "x downsample of " + num(p) + " um/px)";
        }
        if (px.isEmpty()) {
            return d == 1.0 ? " at full resolution" : " at " + num(d) + "x downsample";
        }
        return " at " + num(d) + "x downsample; the pixel size of each image is listed in"
                + " export_manifest.csv";
    }

    /** ", rendering each image at ..." for a panel. */
    private static String renderPart(List<ExportManifest.Entry> entries) {
        String part = pixelPart(entries);
        return part.isEmpty() ? "" : ", rendering each image" + part;
    }

    private static String classList(RenderedExportConfig config) {
        var classes = config.getSelectedClassifications();
        if (classes == null || classes.isEmpty()) {
            return "";
        }
        return " of class " + String.join(", ", classes);
    }

    private static String padding(RenderedExportConfig config) {
        int p = config.getPaddingPixels();
        return p > 0 ? " plus " + p + " px of padding (full-resolution pixels)" : "";
    }

    /** Display range, scaling and gamma sentences. */
    static List<String> displaySentences(RenderedExportConfig config,
                                         List<ExportManifest.Entry> entries, Context ctx) {
        var s = new ArrayList<String>();
        var mode = config.getDisplaySettingsMode();
        if (mode == RenderedExportConfig.DisplaySettingsMode.RAW) {
            s.add("No display range was applied (raw pixel values).");
            return s;
        }
        long rawImages = entries.stream()
                .filter(e -> e.scaling().startsWith("none"))
                .map(e -> e.source().key() + "|" + e.source().imageName())
                .distinct().count();
        Map<String, List<ExportManifest.Channel>> perImage = rangesPerImage(entries);
        if (mode == RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED) {
            if (!perImage.isEmpty()) {
                s.add("Each image was displayed with its own saved display range, with linear"
                        + " scaling; the range used for each image and channel is listed in"
                        + " export_manifest.csv.");
            }
        } else if (!perImage.isEmpty()) {
            var signatures = new LinkedHashSet<String>();
            for (var rows : perImage.values()) {
                signatures.add(signature(rows));
            }
            boolean allRanged = perImage.values().stream()
                    .allMatch(rows -> !rows.isEmpty() && rows.stream().allMatch(ExportManifest.Channel::hasRange));
            String where = switch (mode) {
                case CURRENT_VIEWER -> " from the QuPath viewer";
                case SAVED_PRESET -> blank(config.getDisplayPresetName()) ? " from a saved preset"
                        : " from the saved preset \"" + config.getDisplayPresetName() + "\"";
                default -> "";
            };
            if (signatures.size() == 1 && allRanged) {
                String ranges = rangeList(perImage.values().iterator().next());
                int images = perImage.size();
                s.add(images == 1
                        ? "Display ranges were set" + where + " with linear scaling (" + ranges + ")."
                        : "Display ranges were set once per channel" + where + " and applied to all "
                                + images + " images with linear scaling (" + ranges + ").");
            } else if (mode == RenderedExportConfig.DisplaySettingsMode.GLOBAL_MATCHED) {
                s.add("Display ranges were set once per channel for each kind of image (pixel type"
                        + " and channel names; " + signatures.size() + " kinds) and applied with"
                        + " linear scaling to every image of that kind; the ranges are listed in"
                        + " export_manifest.csv.");
            } else {
                s.add("Display ranges differed between images (" + signatures.size()
                        + " different sets) and were applied with linear scaling; the range used for"
                        + " each image and channel is listed in export_manifest.csv.");
            }
            if (mode == RenderedExportConfig.DisplaySettingsMode.GLOBAL_MATCHED) {
                s.add("The ranges were computed from the pixel values of the exported images, read"
                        + " at 1/32 size, leaving out " + num(config.getMatchedDisplayPercentile())
                        + "% of the values at each end.");
            }
        }
        if (rawImages > 0) {
            s.add(rawImages + " image" + (rawImages == 1 ? " was" : "s were")
                    + " drawn from raw pixel values because no display could be applied.");
        }
        double vg = ctx.viewerGamma();
        if (gammaSet(vg)) {
            s.add("The QuPath viewer showed gamma " + num(vg) + "; the export did not apply it.");
        }
        if (mode == RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER
                || mode == RenderedExportConfig.DisplaySettingsMode.SAVED_PRESET) {
            ImageDisplaySettings captured = config.getCapturedDisplaySettings();
            if (captured != null && gammaSet(captured.getGamma())
                    && !(gammaSet(vg) && captured.getGamma() == vg)) {
                s.add("The captured display settings record gamma " + num(captured.getGamma())
                        + "; the export did not apply it.");
            }
        }
        return s;
    }

    /** Channel colors (fluorescence) or stain vectors (brightfield). */
    static List<String> channelSentences(List<ExportManifest.Entry> entries,
                                         RenderedExportConfig.DisplaySettingsMode mode) {
        var s = new ArrayList<String>();
        var colorSets = new LinkedHashSet<String>();
        List<ExportManifest.Channel> first = null;
        var stainSets = new LinkedHashSet<String>();
        boolean anyFluorescence = false;
        boolean anyBrightfield = false;
        for (var e : widestPerImage(entries).values()) {
            if (e.channels().isEmpty()) {
                continue;
            }
            if (ExportManifest.NOT_APPLICABLE.equals(e.channels().get(0).color())) {
                // RGB
                if (e.source().brightfield()) {
                    anyBrightfield = true;
                    stainSets.add(Objects.toString(e.source().stains(), ""));
                }
                continue;
            }
            anyFluorescence = true;
            var sb = new StringBuilder();
            for (var ch : e.channels()) {
                sb.append(ch.name()).append('\t').append(ch.color()).append('\n');
            }
            colorSets.add(sb.toString());
            if (first == null) {
                first = e.channels();
            }
        }
        if (anyFluorescence) {
            if (colorSets.size() == 1 && first != null) {
                var parts = new ArrayList<String>();
                for (var ch : first) {
                    parts.add(ch.name() + " " + ch.color());
                }
                s.add((mode == RenderedExportConfig.DisplaySettingsMode.RAW
                        ? "The channels were " : "Channels were shown in these colors: ")
                        + String.join(", ", parts) + ".");
            } else {
                s.add("Channel names and colors are listed per image in export_manifest.csv.");
            }
        }
        if (anyBrightfield && stainSets.size() == 1) {
            String stains = stainSets.iterator().next();
            if (!stains.isEmpty()) {
                s.add("The brightfield images' stain vectors were " + stains + ".");
            }
        }
        return s;
    }

    /** Classifier, map and object overlay sentences. */
    static List<String> overlaySentences(RenderedExportConfig config,
                                         List<ExportManifest.Entry> entries) {
        var s = new ArrayList<String>();
        var o = config.overlays();
        double opacity = config.getOverlayOpacity();
        switch (config.getRenderMode()) {
            case CLASSIFIER_OVERLAY -> {
                if (opacity > 0) {
                    s.add("The pixel classifier "
                            + (blank(o.classifierName()) ? "" : "\"" + o.classifierName() + "\" ")
                            + "was drawn over the image at " + num(opacity) + " opacity.");
                }
            }
            case DENSITY_MAP_OVERLAY -> {
                if (opacity > 0) {
                    s.add(mapSentence(config));
                    if (config.mapOverlay().hideAtOrBelowMin()) {
                        s.add("Map values at or below the range's minimum were left transparent.");
                    }
                }
            }
            default -> { }
        }
        var classes = new LinkedHashSet<String>();
        for (var e : entries) {
            classes.addAll(e.objectClasses());
        }
        if (!classes.isEmpty()) {
            String what = o.includeAnnotations() && o.includeDetections() ? "Annotations and detections"
                    : o.includeAnnotations() ? "Annotations" : "Detections";
            String how = o.includeAnnotations() && o.fillAnnotations()
                    ? " (annotations filled)" : "";
            s.add(what + " were drawn" + how + "; object classes drawn: "
                    + String.join(", ", classes) + ".");
        }
        return s;
    }

    private static String mapSentence(RenderedExportConfig config) {
        var map = config.mapOverlay();
        String source = map.source() == RenderedExportConfig.MapSource.IMAGE_FILE
                ? "A map read from the files matching \"" + map.filePattern() + "\" ("
                        + (blank(map.channel()) ? "first channel" : "channel " + map.channel()) + ")"
                : "The project density map"
                        + (blank(config.overlays().densityMapName()) ? ""
                                : " \"" + config.overlays().densityMapName() + "\"");
        String range = switch (map.rangeMode()) {
            case PER_IMAGE -> ", each image's map stretched to its own minimum and maximum";
            case FIXED -> " over a fixed range of " + exact(map.rangeMin()) + " to "
                    + exact(map.rangeMax()) + " for every image";
            case SHARED -> map.rangeResolved()
                    ? " over a range of " + exact(map.rangeMin()) + " to " + exact(map.rangeMax())
                            + " shared by all images (the " + num(map.lowPercentile()) + " to "
                            + num(map.highPercentile()) + " percentile of their values)"
                    : ", each image's map stretched to its own " + num(map.lowPercentile())
                            + " to " + num(map.highPercentile()) + " percentile";
        };
        String colormap = blank(config.overlays().colormapName()) ? ""
                : " with the " + config.overlays().colormapName() + " color map";
        return source + " was drawn" + colormap + range + ", at "
                + num(config.getOverlayOpacity()) + " opacity.";
    }

    /** "Scale bars represent 100 um.", or a pointer to the manifest; null if none drawn. */
    static String scaleBarSentence(List<ExportManifest.Entry> entries) {
        Set<Double> lengths = distinct(entries, ExportManifest.Entry::scaleBarMicrons);
        if (lengths.isEmpty()) {
            return null;
        }
        if (lengths.size() == 1) {
            return "Scale bars represent " + length(lengths.iterator().next()) + ".";
        }
        return "Scale bar lengths differ between files and are listed in export_manifest.csv.";
    }

    /** The output format and whether it is lossy; null if not stated. */
    static String formatSentence(OutputFormat format) {
        if (format == null) {
            return null;
        }
        return switch (format) {
            case PNG -> "Files were written as PNG (lossless).";
            case JPEG -> "Files were written as JPEG (lossy compression).";
            case TIFF -> "Files were written as TIFF (lossless).";
            case OME_TIFF -> "Files were written as OME-TIFF (lossless).";
            case OME_TIFF_PYRAMID -> "Files were written as pyramidal OME-TIFF.";
            case SVG -> "Files were written as SVG with the image embedded as PNG (lossless).";
        };
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /** For each source image, the entry with the most channel rows (the merged file). */
    private static Map<String, ExportManifest.Entry> widestPerImage(List<ExportManifest.Entry> entries) {
        var map = new LinkedHashMap<String, ExportManifest.Entry>();
        for (var e : entries) {
            String key = e.source().key() + "|" + e.source().imageName()
                    + (e.panelCell() > 0 ? "|" + e.panelCell() : "");
            var prev = map.get(key);
            if (prev == null || e.channels().size() > prev.channels().size()) {
                map.put(key, e);
            }
        }
        return map;
    }

    /** For each source image displayed through a range, its channel rows. */
    private static Map<String, List<ExportManifest.Channel>> rangesPerImage(
            List<ExportManifest.Entry> entries) {
        var map = new LinkedHashMap<String, List<ExportManifest.Channel>>();
        for (var e : widestPerImage(entries).entrySet()) {
            if (e.getValue().scaling().startsWith("none")) {
                continue;
            }
            map.put(e.getKey(), e.getValue().channels());
        }
        return map;
    }

    private static String signature(List<ExportManifest.Channel> rows) {
        var sb = new StringBuilder();
        for (var ch : rows) {
            sb.append(ch.name()).append('\t').append(ch.displayMin()).append('\t')
                    .append(ch.displayMax()).append('\n');
        }
        return sb.toString();
    }

    private static String rangeList(List<ExportManifest.Channel> rows) {
        var parts = new ArrayList<String>();
        for (var ch : rows) {
            String sep = ch.displayMin() < 0 || ch.displayMax() < 0 ? " to " : "-";
            parts.add(ch.name() + " " + exact(ch.displayMin()) + sep + exact(ch.displayMax()));
        }
        return String.join(", ", parts);
    }

    private static Set<Double> distinct(List<ExportManifest.Entry> entries,
                                        java.util.function.ToDoubleFunction<ExportManifest.Entry> f) {
        var set = new TreeSet<Double>();
        for (var e : entries) {
            double v = f.applyAsDouble(e);
            if (Double.isFinite(v) && v > 0) {
                set.add(v);
            }
        }
        return set;
    }

    private static boolean gammaSet(double gamma) {
        return Double.isFinite(gamma) && gamma > 0 && gamma != 1.0;
    }

    private static String length(double microns) {
        return microns >= 1000 ? num(microns / 1000) + " mm" : num(microns) + " um";
    }

    /** A number with at most four decimals, trailing zeros removed. */
    static String num(double value) {
        if (value == Math.rint(value) && Math.abs(value) < 1e15) {
            return String.valueOf((long) value);
        }
        String s = String.format(Locale.ROOT, "%.4f", value);
        s = s.replaceAll("0+$", "");
        return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
    }

    private static String exact(double value) {
        return ExportMetadataWriter.formatExact(value);
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
