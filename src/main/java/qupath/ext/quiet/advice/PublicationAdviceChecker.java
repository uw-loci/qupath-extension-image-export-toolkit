package qupath.ext.quiet.advice;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import qupath.ext.quiet.export.ExportCategory;
import qupath.ext.quiet.export.MaskExportConfig;
import qupath.ext.quiet.export.OutputFormat;
import qupath.ext.quiet.export.PanelCellGeometry;
import qupath.ext.quiet.export.PanelComposer;
import qupath.ext.quiet.export.PanelExportConfig;
import qupath.ext.quiet.export.ScaleBarRenderer;
import qupath.ext.quiet.export.RenderedExportConfig;
import qupath.ext.quiet.export.TiledExportConfig;
import qupath.lib.common.ColorTools;

/**
 * Checks export configurations against QUAREP-LiMi publication guidelines
 * and returns advisory items.
 * <p>
 * This class is stateless -- all checks are pure functions of the inputs.
 * It never blocks an export; it only provides informational advice.
 *
 * @see <a href="https://doi.org/10.1038/s41592-023-01987-9">
 *      Schmied et al., 2023, Nature Methods</a>
 */
public class PublicationAdviceChecker {

    private static final ResourceBundle resources =
            ResourceBundle.getBundle("qupath.ext.quiet.ui.strings");

    /** Config section identifiers used by UI to highlight relevant controls. */
    public static final String SECTION_SCALE_BAR = "scaleBar";
    public static final String SECTION_FORMAT = "format";
    public static final String SECTION_DISPLAY_SETTINGS = "displaySettings";
    public static final String SECTION_SPLIT_CHANNEL = "splitChannel";
    public static final String SECTION_TILED_LABELS = "tiledLabels";

    private PublicationAdviceChecker() {
        // Utility class
    }

    /** At most this many selected images are read for the per-image checks. */
    public static final int MAX_IMAGES = DuplicateImageChecker.MAX_IMAGES;

    /**
     * Run all applicable checks for a selection, saying when only part of it was read.
     *
     * @param category      the export category
     * @param config        the category-specific config object, or null
     * @param images        metadata for the first {@link #MAX_IMAGES} selected images
     * @param selectedCount how many images are selected
     * @return list of advice items (may be empty if no issues found)
     */
    public static List<AdviceItem> check(ExportCategory category, Object config,
                                         List<ImageContext> images, int selectedCount) {
        var items = check(category, config, images);
        if (selectedCount > MAX_IMAGES) {
            items.add(new AdviceItem(AdviceSeverity.INFO,
                    resources.getString("advice.imageCap.title"),
                    String.format(Locale.ROOT, resources.getString("advice.imageCap.description"),
                            MAX_IMAGES, MAX_IMAGES, selectedCount),
                    null, resources.getString("advice.imageCap.action"), null));
        }
        return items;
    }

    /**
     * Run all applicable checks for the given export category and configuration.
     *
     * @param category the export category
     * @param config   the category-specific config object (RenderedExportConfig,
     *                 MaskExportConfig, TiledExportConfig, etc.), or null
     * @param images   metadata for selected images (may be empty)
     * @return list of advice items (may be empty if no issues found)
     */
    public static List<AdviceItem> check(ExportCategory category, Object config,
                                         List<ImageContext> images) {
        var items = new ArrayList<AdviceItem>();

        if (category == ExportCategory.RENDERED && config instanceof RenderedExportConfig rc) {
            checkRendered(rc, images, items);
        } else if (category == ExportCategory.MASK && config instanceof MaskExportConfig mc) {
            checkMask(mc, items);
        } else if (category == ExportCategory.TILED && config instanceof TiledExportConfig tc) {
            checkTiled(tc, items);
        }

        // Cross-category checks
        checkCalibrationAcrossAll(images, items);
        checkEditedPixelSize(images, items);

        return items;
    }

    /**
     * Run the checks that compare the cells of a Panel / Montage figure.
     *
     * @param config     the panel settings (fit mode, same-scale option, scale bar)
     * @param cellWidth  cell width in figure pixels
     * @param cellHeight cell height in figure pixels
     * @param cells      the placed cells in order, with their rendered size
     * @return advice items (may be empty)
     */
    public static List<AdviceItem> checkPanel(PanelExportConfig config, int cellWidth,
                                              int cellHeight, List<PanelCell> cells) {
        var items = new ArrayList<AdviceItem>();
        var placements = placePanelCells(config, cellWidth, cellHeight, cells);
        checkPanelScaleConsistency(config, cells, placements, items);
        checkPanelScaleBarLength(config, cellWidth, cellHeight, cells, placements, items);
        items.addAll(JournalAdvice.items(config, cellWidth, cellHeight, placements,
                (config.isShowFilenameCaption() ? 1 : 0) + config.getMetadataFields().size()));
        return items;
    }

    /**
     * One placed panel cell as the checks see it.
     *
     * @param name            image name
     * @param width           rendered width in figure pixels before fitting
     * @param height          rendered height in figure pixels before fitting
     * @param micronsPerPixel microns per rendered pixel, NaN if the image has no pixel size
     */
    public record PanelCell(String name, double width, double height, double micronsPerPixel) {
    }

    // ---- Rendered checks ----

    private static void checkRendered(RenderedExportConfig config,
                                       List<ImageContext> images,
                                       List<AdviceItem> items) {
        boolean anyCalibrated = images.stream().anyMatch(ImageContext::hasPixelCalibration);
        boolean anyUncalibrated = images.stream().anyMatch(i -> !i.hasPixelCalibration());

        // Check 1: No scale bar when image has calibration
        if (!config.scaleBar().show() && anyCalibrated) {
            items.add(new AdviceItem(
                    AdviceSeverity.WARNING,
                    resources.getString("advice.scaleBar.title"),
                    resources.getString("advice.scaleBar.description"),
                    "IA-1",
                    resources.getString("advice.scaleBar.action"),
                    SECTION_SCALE_BAR));
        }

        // Check 2: No pixel calibration (scale bar impossible)
        if (config.scaleBar().show() && anyUncalibrated) {
            items.add(new AdviceItem(
                    AdviceSeverity.INFO,
                    resources.getString("advice.noCalibration.title"),
                    resources.getString("advice.noCalibration.description"),
                    "IA-1",
                    resources.getString("advice.noCalibration.action"),
                    SECTION_SCALE_BAR));
        }

        // Check 3 & 4: Scale bar color contrast
        if (config.scaleBar().show()) {
            checkScaleBarColor(config.scaleBar().colorHex(), images, items);
        }

        // Check 5: Display settings = RAW
        if (config.getDisplaySettingsMode() == RenderedExportConfig.DisplaySettingsMode.RAW) {
            items.add(new AdviceItem(
                    AdviceSeverity.WARNING,
                    resources.getString("advice.rawDisplay.title"),
                    resources.getString("advice.rawDisplay.description"),
                    "IC-2",
                    resources.getString("advice.rawDisplay.action"),
                    SECTION_DISPLAY_SETTINGS));
        }

        // Check 6: PER_IMAGE_SAVED with multiple images
        if (config.getDisplaySettingsMode()
                == RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED
                && images.size() > 1) {
            items.add(new AdviceItem(
                    AdviceSeverity.INFO,
                    resources.getString("advice.perImageDisplay.title"),
                    resources.getString("advice.perImageDisplay.description"),
                    "IC-3",
                    resources.getString("advice.perImageDisplay.action"),
                    SECTION_DISPLAY_SETTINGS));
        }

        // Check 7: JPEG format
        if (config.getFormat() == OutputFormat.JPEG) {
            items.add(new AdviceItem(
                    AdviceSeverity.WARNING,
                    resources.getString("advice.jpegRendered.title"),
                    resources.getString("advice.jpegRendered.description"),
                    "ID-1",
                    resources.getString("advice.jpegRendered.action"),
                    SECTION_FORMAT));
        }

        // Check 8: Red-green channel combination
        checkRedGreenChannels(images, items);

        // Check 9: Multi-channel without split-channel export
        boolean anyMultiChannel = images.stream()
                .anyMatch(i -> i.isFluorescence() && i.nChannels() > 1);
        if (anyMultiChannel && !config.splitChannel().enabled()) {
            items.add(new AdviceItem(
                    AdviceSeverity.INFO,
                    resources.getString("advice.noSplitChannel.title"),
                    resources.getString("advice.noSplitChannel.description"),
                    "IC-5",
                    resources.getString("advice.noSplitChannel.action"),
                    SECTION_SPLIT_CHANNEL));
        }

        // Check 10: Split channels in pseudocolor (not grayscale)
        if (config.splitChannel().enabled() && !config.splitChannel().grayscale()) {
            items.add(new AdviceItem(
                    AdviceSeverity.INFO,
                    resources.getString("advice.splitPseudocolor.title"),
                    resources.getString("advice.splitPseudocolor.description"),
                    "IC-4",
                    resources.getString("advice.splitPseudocolor.action"),
                    SECTION_SPLIT_CHANNEL));
        }

        // Check 11: Non-unity gamma in display settings
        checkGamma(config, items);

        // Check 14-16: channel color clashes, empty channels, mixed pixel sizes
        checkSameColorChannels(images, items);
        checkEmptyChannels(images, items);
        checkMixedPixelSizes(config, images, items);
    }

    // ---- Mask checks ----

    private static void checkMask(MaskExportConfig config, List<AdviceItem> items) {
        // Check 11: JPEG format for masks
        if (config.getFormat() == OutputFormat.JPEG) {
            items.add(new AdviceItem(
                    AdviceSeverity.ERROR,
                    resources.getString("advice.jpegMask.title"),
                    resources.getString("advice.jpegMask.description"),
                    null,
                    resources.getString("advice.jpegMask.action"),
                    SECTION_FORMAT));
        }
    }

    // ---- Tiled checks ----

    private static void checkTiled(TiledExportConfig config, List<AdviceItem> items) {
        // Check 12: No label masks for tiled ML export
        if (config.getLabeledServerConfig() == null) {
            items.add(new AdviceItem(
                    AdviceSeverity.INFO,
                    resources.getString("advice.noTiledLabels.title"),
                    resources.getString("advice.noTiledLabels.description"),
                    null,
                    resources.getString("advice.noTiledLabels.action"),
                    SECTION_TILED_LABELS));
        }
    }

    // ---- Cross-category checks ----

    /** Check 13: No pixel calibration across any category. */
    private static void checkCalibrationAcrossAll(List<ImageContext> images,
                                                   List<AdviceItem> items) {
        if (!images.isEmpty() && images.stream().noneMatch(ImageContext::hasPixelCalibration)) {
            items.add(new AdviceItem(
                    AdviceSeverity.INFO,
                    resources.getString("advice.allUncalibrated.title"),
                    resources.getString("advice.allUncalibrated.description"),
                    "IA-1",
                    resources.getString("advice.allUncalibrated.action"),
                    null));
        }
    }

    // ---- Scale, color and metadata checks ----

    /** Longest list of names written into one advice text. */
    private static final int MAX_NAMES = 5;

    /** Relative difference from the median scale above which a cell is named. */
    private static final double SCALE_TOLERANCE = 0.05;

    /** A scale bar shorter than this fraction of the image width is hard to see. */
    private static final double MIN_BAR_FRACTION = 0.05;

    /** Fraction of the image width a suggested scale bar length aims for. */
    private static final double TARGET_BAR_FRACTION = 0.15;

    private static List<PanelCellGeometry.Placement> placePanelCells(
            PanelExportConfig config, int cellWidth, int cellHeight, List<PanelCell> cells) {
        int n = cells.size();
        double[] w = new double[n];
        double[] h = new double[n];
        double[] um = new double[n];
        for (int i = 0; i < n; i++) {
            w[i] = cells.get(i).width();
            h[i] = cells.get(i).height();
            um[i] = cells.get(i).micronsPerPixel();
        }
        double common = config.isMatchScale()
                ? PanelCellGeometry.commonMicronsPerPixel(config.getCellFitMode(),
                        cellWidth, cellHeight, w, h, um)
                : Double.NaN;
        var placements = new ArrayList<PanelCellGeometry.Placement>();
        for (int i = 0; i < n; i++) {
            placements.add(PanelCellGeometry.place(config.getCellFitMode(), cellWidth,
                    cellHeight, w[i], h[i], um[i], common));
        }
        return placements;
    }

    /** Check 17: cells drawn at different microns per figure pixel. */
    private static void checkPanelScaleConsistency(PanelExportConfig config,
            List<PanelCell> cells, List<PanelCellGeometry.Placement> placements,
            List<AdviceItem> items) {
        var known = new ArrayList<Double>();
        var unknownNames = new ArrayList<String>();
        for (int i = 0; i < placements.size(); i++) {
            double scale = placements.get(i).micronsPerPixel();
            if (scale > 0 && !Double.isInfinite(scale)) {
                known.add(scale);
            } else {
                unknownNames.add(cells.get(i).name());
            }
        }
        if (known.isEmpty()) {
            return;
        }
        double median = median(known);
        var differing = new ArrayList<String>();
        for (int i = 0; i < placements.size(); i++) {
            double scale = placements.get(i).micronsPerPixel();
            if (scale > 0 && !Double.isInfinite(scale)
                    && Math.abs(scale / median - 1.0) > SCALE_TOLERANCE) {
                differing.add(String.format(Locale.ROOT, "%s (%+.0f %%)",
                        cells.get(i).name(), 100.0 * (scale / median - 1.0)));
            }
        }
        if (differing.isEmpty() && unknownNames.isEmpty()) {
            return;
        }
        var text = new StringBuilder(config.isMatchScale()
                ? resources.getString("advice.panelScale.reasonNoSize")
                : resources.getString("advice.panelScale.reasonOff"));
        if (!differing.isEmpty()) {
            text.append(' ').append(String.format(
                    resources.getString("advice.panelScale.description"),
                    String.format(Locale.ROOT, "%.3g", median), capList(differing, MAX_NAMES)));
        }
        if (!unknownNames.isEmpty()) {
            text.append(' ').append(String.format(
                    resources.getString("advice.panelScale.noSize"),
                    capList(unknownNames, MAX_NAMES)));
        }
        items.add(new AdviceItem(
                AdviceSeverity.WARNING,
                resources.getString("advice.panelScale.title"),
                text.toString(),
                null,
                resources.getString("advice.panelScale.action"),
                null));
    }

    /** Check 18: a fixed scale bar length that is too short to see. */
    private static void checkPanelScaleBarLength(PanelExportConfig config, int cellWidth,
            int cellHeight, List<PanelCell> cells,
            List<PanelCellGeometry.Placement> placements, List<AdviceItem> items) {
        double length = config.getScaleBarLengthMicrons();
        if (config.getScaleBarMode() == PanelExportConfig.ScaleBarMode.NONE || !(length > 0)) {
            return;
        }
        int cellCount = Math.min(cells.size(), config.getRows() * config.getCols());
        var shortNames = new ArrayList<String>();
        var suggestions = new ArrayList<Double>();
        for (int i = 0; i < cellCount; i++) {
            if (!PanelComposer.showsScaleBar(config, i, cellCount)) {
                continue;
            }
            var placement = placements.get(i);
            double um = placement.micronsPerPixel();
            int visibleWidth = placement.visible(cellWidth, cellHeight)[2];
            if (!(um > 0) || visibleWidth <= 0) {
                continue;
            }
            if (length / um < MIN_BAR_FRACTION * visibleWidth) {
                shortNames.add(cells.get(i).name());
                suggestions.add(TARGET_BAR_FRACTION * visibleWidth * um);
            }
        }
        if (shortNames.isEmpty()) {
            return;
        }
        items.add(new AdviceItem(
                AdviceSeverity.WARNING,
                resources.getString("advice.panelBarShort.title"),
                String.format(resources.getString("advice.panelBarShort.description"),
                        ScaleBarRenderer.formatLabel(length), capList(shortNames, MAX_NAMES),
                        ScaleBarRenderer.formatLabel(
                                ScaleBarRenderer.pickNiceLength(median(suggestions)))),
                "IA-3",
                resources.getString("advice.panelBarShort.action"),
                null));
    }

    /** Check 14: several visible channels drawn in one color. */
    private static void checkSameColorChannels(List<ImageContext> images,
                                               List<AdviceItem> items) {
        var entries = new ArrayList<String>();
        for (int i = 0; i < images.size(); i++) {
            var visible = images.get(i).visibleChannels();
            if (visible == null) continue;
            var byColor = new java.util.LinkedHashMap<Integer, List<String>>();
            for (var ch : visible) {
                if (ch.color() == null) continue;
                byColor.computeIfAbsent(ch.color() & 0xFFFFFF, k -> new ArrayList<>())
                        .add(ch.name());
            }
            for (var e : byColor.entrySet()) {
                if (e.getValue().size() >= 2) {
                    entries.add(String.format(Locale.ROOT, "%s: %s (#%06X)",
                            imageLabel(images.get(i), i), String.join(" + ", e.getValue()),
                            e.getKey()));
                }
            }
        }
        if (entries.isEmpty()) {
            return;
        }
        items.add(new AdviceItem(
                AdviceSeverity.WARNING,
                resources.getString("advice.sameColor.title"),
                String.format(resources.getString("advice.sameColor.description"),
                        capList(entries, MAX_NAMES)),
                null,
                resources.getString("advice.sameColor.action"),
                SECTION_DISPLAY_SETTINGS));
    }

    /** Check 15: visible channels that look empty on a reduced-size read. */
    private static void checkEmptyChannels(List<ImageContext> images, List<AdviceItem> items) {
        var entries = new ArrayList<String>();
        for (int i = 0; i < images.size(); i++) {
            var empty = images.get(i).emptyVisibleChannels();
            if (empty != null && !empty.isEmpty()) {
                entries.add(imageLabel(images.get(i), i) + ": " + String.join(", ", empty));
            }
        }
        if (entries.isEmpty()) {
            return;
        }
        items.add(new AdviceItem(
                AdviceSeverity.INFO,
                resources.getString("advice.emptyChannel.title"),
                String.format(resources.getString("advice.emptyChannel.description"),
                        capList(entries, MAX_NAMES)),
                null,
                resources.getString("advice.emptyChannel.action"),
                SECTION_DISPLAY_SETTINGS));
    }

    /** Check 16: rendered batch whose images have different pixel sizes. */
    private static void checkMixedPixelSizes(RenderedExportConfig config,
                                             List<ImageContext> images, List<AdviceItem> items) {
        if (config.getTargetDpi() > 0) {
            return; // each image gets its own downsample
        }
        var namesByValue = new java.util.TreeMap<Double, List<String>>();
        var textByValue = new java.util.HashMap<Double, String>();
        for (int i = 0; i < images.size(); i++) {
            double um = images.get(i).pixelSizeMicrons();
            if (!(um > 0) || Double.isInfinite(um)) continue;
            var rounded = new BigDecimal(um).round(new MathContext(4)).stripTrailingZeros();
            namesByValue.computeIfAbsent(rounded.doubleValue(), k -> new ArrayList<>())
                    .add(imageLabel(images.get(i), i));
            textByValue.putIfAbsent(rounded.doubleValue(), rounded.toPlainString());
        }
        if (namesByValue.size() < 2) {
            return;
        }
        var entries = new ArrayList<String>();
        for (var e : namesByValue.entrySet()) {
            entries.add(textByValue.get(e.getKey()) + " (" + capList(e.getValue(), 3) + ")");
        }
        items.add(new AdviceItem(
                AdviceSeverity.INFO,
                resources.getString("advice.mixedPixelSizes.title"),
                String.format(resources.getString("advice.mixedPixelSizes.description"),
                        String.join("; ", entries)),
                null,
                resources.getString("advice.mixedPixelSizes.action"),
                null));
    }

    /** Check 19: pixel size edited in QuPath. */
    private static void checkEditedPixelSize(List<ImageContext> images, List<AdviceItem> items) {
        var entries = new ArrayList<String>();
        for (int i = 0; i < images.size(); i++) {
            var img = images.get(i);
            if (img.pixelSizeEdited()) {
                entries.add(String.format(Locale.ROOT, "%s (now %s, file %s)",
                        imageLabel(img, i), micronsText(img.pixelSizeMicrons()),
                        micronsText(img.originalPixelSizeMicrons())));
            }
        }
        if (entries.isEmpty()) {
            return;
        }
        items.add(new AdviceItem(
                AdviceSeverity.INFO,
                resources.getString("advice.editedPixelSize.title"),
                String.format(resources.getString("advice.editedPixelSize.description"),
                        capList(entries, MAX_NAMES)),
                null,
                resources.getString("advice.editedPixelSize.action"),
                null));
    }

    /** A pixel size for display: four significant digits plus unit, or "none". */
    private static String micronsText(double um) {
        if (!(um > 0) || Double.isInfinite(um)) {
            return "none";
        }
        return new BigDecimal(um).round(new MathContext(4)).stripTrailingZeros()
                .toPlainString() + " \u00B5m";
    }

    private static String imageLabel(ImageContext image, int index) {
        return image.name() != null && !image.name().isBlank()
                ? image.name() : "image " + (index + 1);
    }

    /** The first {@code limit} names joined by commas, then how many more there are. */
    private static String capList(List<String> names, int limit) {
        if (names.size() <= limit) {
            return String.join(", ", names);
        }
        return String.join(", ", names.subList(0, limit)) + " "
                + String.format(resources.getString("advice.more"), names.size() - limit);
    }

    private static double median(List<Double> values) {
        var sorted = new ArrayList<>(values);
        java.util.Collections.sort(sorted);
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0;
    }

    // ---- Helper methods ----

    /**
     * Check scale bar color visibility against likely image backgrounds.
     * Brightfield images have light backgrounds; fluorescence images have dark backgrounds.
     */
    private static void checkScaleBarColor(String colorHex, List<ImageContext> images,
                                            List<AdviceItem> items) {
        double luminance = hexLuminance(colorHex);
        boolean isLight = luminance > 180;
        boolean isDark = luminance <= 180;

        boolean anyBrightfield = images.stream().anyMatch(ImageContext::isBrightfield);
        boolean anyFluorescence = images.stream().anyMatch(ImageContext::isFluorescence);

        // Check 3: Light scale bar color on brightfield (white background)
        if (isLight && anyBrightfield) {
            items.add(new AdviceItem(
                    AdviceSeverity.WARNING,
                    resources.getString("advice.scaleBarLightOnBF.title"),
                    resources.getString("advice.scaleBarLightOnBF.description"),
                    "IA-1",
                    resources.getString("advice.scaleBarLightOnBF.action"),
                    SECTION_SCALE_BAR));
        }

        // Check 4: Dark scale bar color on fluorescence (black background)
        if (isDark && anyFluorescence) {
            items.add(new AdviceItem(
                    AdviceSeverity.WARNING,
                    resources.getString("advice.scaleBarDarkOnFL.title"),
                    resources.getString("advice.scaleBarDarkOnFL.description"),
                    "IA-1",
                    resources.getString("advice.scaleBarDarkOnFL.action"),
                    SECTION_SCALE_BAR));
        }
    }

    /**
     * Check for red-green channel combinations that are not colorblind-accessible.
     * Only applies to fluorescence images with 2+ channels.
     */
    private static void checkRedGreenChannels(List<ImageContext> images,
                                               List<AdviceItem> items) {
        for (var img : images) {
            if (!img.isFluorescence() || img.nChannels() < 2) continue;
            // At >=7 channels the conventional palette runs out anyway; QuPath
            // has to assign some pair of channels to red+green by default, so
            // flagging it as a colorblind issue is unhelpful and produces a
            // false-positive warning on every high-plex multiplex image.
            if (img.nChannels() >= 7) continue;
            if (img.channelColors() == null) continue;

            boolean hasRed = false;
            boolean hasGreen = false;

            for (int color : img.channelColors()) {
                int r = ColorTools.red(color);
                int g = ColorTools.green(color);
                int b = ColorTools.blue(color);

                if (r > 180 && g < 80 && b < 80) hasRed = true;
                if (r < 80 && g > 180 && b < 80) hasGreen = true;
            }

            if (hasRed && hasGreen) {
                items.add(new AdviceItem(
                        AdviceSeverity.WARNING,
                        resources.getString("advice.redGreen.title"),
                        resources.getString("advice.redGreen.description"),
                        "IC-6",
                        resources.getString("advice.redGreen.action"),
                        null));
                return; // Only warn once
            }
        }
    }

    /**
     * Check if the captured display settings or viewer gamma is not 1.0.
     * Non-unity gamma is a non-linear adjustment that should be reported.
     * Note: QuIET does not currently apply gamma during export, so
     * the exported image will NOT match the viewer if gamma != 1.0.
     */
    private static void checkGamma(RenderedExportConfig config,
                                    List<AdviceItem> items) {
        // Check captured display settings (CURRENT_VIEWER, SAVED_PRESET modes)
        var settings = config.getCapturedDisplaySettings();
        if (settings != null) {
            double gamma = settings.getGamma();
            if (gamma != 1.0 && Double.isFinite(gamma) && gamma > 0) {
                items.add(new AdviceItem(
                        AdviceSeverity.WARNING,
                        resources.getString("advice.gamma.title"),
                        String.format(resources.getString("advice.gamma.description"),
                                gamma),
                        "IC-9",
                        resources.getString("advice.gamma.action"),
                        SECTION_DISPLAY_SETTINGS));
                return;
            }
        }
        // Also check the global viewer gamma preference
        try {
            double viewerGamma = qupath.lib.gui.prefs.PathPrefs.viewerGammaProperty().get();
            if (viewerGamma != 1.0 && Double.isFinite(viewerGamma) && viewerGamma > 0) {
                items.add(new AdviceItem(
                        AdviceSeverity.WARNING,
                        resources.getString("advice.gamma.title"),
                        String.format(resources.getString("advice.gamma.description"),
                                viewerGamma),
                        "IC-9",
                        resources.getString("advice.gamma.action"),
                        SECTION_DISPLAY_SETTINGS));
            }
        } catch (Exception e) {
            // PathPrefs not available -- skip
        }
    }

    /**
     * Compute ITU-R BT.709 luminance from a hex color string.
     *
     * @param hex color in "#RRGGBB" format
     * @return luminance in 0-255 range, or 128 if parsing fails
     */
    static double hexLuminance(String hex) {
        if (hex == null || hex.length() < 7) return 128;
        try {
            java.awt.Color c = java.awt.Color.decode(hex);
            return 0.2126 * c.getRed() + 0.7152 * c.getGreen() + 0.0722 * c.getBlue();
        } catch (NumberFormatException e) {
            return 128;
        }
    }
}
