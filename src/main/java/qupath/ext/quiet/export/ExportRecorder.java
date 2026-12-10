package qupath.ext.quiet.export;

import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import qupath.lib.color.ColorDeconvolutionStains;
import qupath.lib.display.ChannelDisplayInfo;
import qupath.lib.display.ImageDisplay;
import qupath.lib.display.SingleChannelDisplayInfo;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServer;
import qupath.lib.images.servers.PixelCalibration;
import qupath.lib.objects.PathObject;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.regions.ImageRegion;
import qupath.lib.regions.RegionRequest;

/**
 * Builds {@link ExportManifest} entries from an open image and the configuration it was
 * rendered with, using the same display, region and file-name rules as the renderers.
 */
final class ExportRecorder {

    private static final Logger logger = LoggerFactory.getLogger(ExportRecorder.class);

    /** Largest number of pixels read to measure the clipped fractions of one region. */
    static final long MAX_CLIP_PIXELS = 4_000_000L;

    /** Slack allowed between the export's start and a written file's modified time. */
    private static final long MODIFIED_SLACK_MS = 2000;

    private ExportRecorder() {}

    /**
     * The source facts of an image.
     *
     * @param imageData the open image
     * @param imageName the project image name
     * @return the source
     */
    static ExportManifest.Source source(ImageData<BufferedImage> imageData, String imageName) {
        var server = imageData.getServer();
        var files = new ArrayList<String>();
        var local = new ArrayList<Path>();
        var sizes = new ArrayList<String>();
        var modified = new ArrayList<String>();
        try {
            for (URI uri : server.getURIs()) {
                files.add(uri.toString());
                Path p = localPath(uri);
                if (p != null && Files.isRegularFile(p)) {
                    local.add(p);
                    sizes.add(String.valueOf(Files.size(p)));
                    modified.add(Files.getLastModifiedTime(p).toInstant().toString());
                } else {
                    sizes.add(ExportManifest.NOT_AVAILABLE);
                    modified.add(ExportManifest.NOT_AVAILABLE);
                }
            }
        } catch (Exception e) {
            logger.debug("Could not read the source files of {}: {}", imageName, e.getMessage());
        }
        var cal = server.getPixelCalibration();
        double px = cal.hasPixelSizeMicrons() ? cal.getAveragedPixelSizeMicrons() : Double.NaN;
        var type = imageData.getImageType();
        boolean brightfield = type == ImageData.ImageType.BRIGHTFIELD_H_E
                || type == ImageData.ImageType.BRIGHTFIELD_H_DAB
                || type == ImageData.ImageType.BRIGHTFIELD_OTHER;
        return new ExportManifest.Source(imageName, files, local,
                sizes.isEmpty() ? ExportManifest.NOT_AVAILABLE : String.join(";", sizes),
                modified.isEmpty() ? ExportManifest.NOT_AVAILABLE : String.join(";", modified),
                px, pixelSizeOrigin(server), brightfield,
                brightfield ? stainText(imageData.getColorDeconvolutionStains()) : null);
    }

    /** A local file for a {@code file:} URI, or null. */
    private static Path localPath(URI uri) {
        try {
            if (uri != null && "file".equalsIgnoreCase(uri.getScheme())) {
                return Path.of(uri);
            }
        } catch (Exception e) {
            // not a local path
        }
        return null;
    }

    /**
     * Where the image's pixel size came from: the image file, or edited in QuPath, judged by
     * comparing the server's current metadata with the metadata it read on opening.
     *
     * @return a short phrase for the manifest
     */
    static String pixelSizeOrigin(ImageServer<BufferedImage> server) {
        try {
            var current = server.getPixelCalibration();
            var original = server.getOriginalMetadata() == null ? null
                    : server.getOriginalMetadata().getPixelCalibration();
            if (original == null) {
                return ExportManifest.NOT_AVAILABLE;
            }
            return pixelSizeOrigin(current, original);
        } catch (Exception e) {
            return ExportManifest.NOT_AVAILABLE;
        }
    }

    /**
     * @param current  the calibration in use
     * @param original the calibration read from the file
     * @return "image file", "edited in QuPath", or "no pixel size"
     */
    static String pixelSizeOrigin(PixelCalibration current, PixelCalibration original) {
        if (!current.hasPixelSizeMicrons()) {
            return original.hasPixelSizeMicrons() ? "removed in QuPath" : "no pixel size";
        }
        if (!original.hasPixelSizeMicrons()) {
            return "edited in QuPath (the file has none)";
        }
        if (current.getPixelWidthMicrons() == original.getPixelWidthMicrons()
                && current.getPixelHeightMicrons() == original.getPixelHeightMicrons()) {
            return "image file";
        }
        return "edited in QuPath (the file says "
                + ExportMetadataWriter.formatExact(original.getAveragedPixelSizeMicrons()) + " um)";
    }

    /** Stain vectors as text, or null if none. */
    static String stainText(ColorDeconvolutionStains stains) {
        if (stains == null) {
            return null;
        }
        var parts = new ArrayList<String>();
        for (int i = 1; i <= 3; i++) {
            var stain = stains.getStain(i);
            if (stain != null && !stain.isResidual()) {
                parts.add(String.format(Locale.ROOT, "%s (%.4f, %.4f, %.4f)", stain.getName(),
                        stain.getRed(), stain.getGreen(), stain.getBlue()));
            }
        }
        return parts.isEmpty() ? null : String.join(", ", parts);
    }

    /** The display mode's name as the wizard shows it. */
    static String displayModeName(RenderedExportConfig.DisplaySettingsMode mode) {
        if (mode == null) {
            return ExportManifest.NOT_APPLICABLE;
        }
        return switch (mode) {
            case PER_IMAGE_SAVED -> "Per-Image Saved Settings";
            case CURRENT_VIEWER -> "Current Viewer Settings";
            case SAVED_PRESET -> "Saved Preset";
            case GLOBAL_MATCHED -> "Global Matched";
            case RAW -> "Raw (No Adjustments)";
        };
    }

    /**
     * The scaling text for a row.
     *
     * @param displayed  true when a display range was applied
     * @param viewerGamma the viewer gamma at export time; NaN if unknown
     */
    static String scaling(boolean displayed, double viewerGamma) {
        if (!displayed) {
            return "none (raw pixel values)";
        }
        if (Double.isFinite(viewerGamma) && viewerGamma > 0 && viewerGamma != 1.0) {
            return "linear (viewer gamma " + ExportMetadataWriter.formatExact(viewerGamma)
                    + " not applied)";
        }
        return "linear";
    }

    /**
     * The display an image is rendered with, as the renderers resolve it.
     *
     * @return the display, or null when the render uses raw pixels
     */
    static ImageDisplay displayFor(ImageData<BufferedImage> imageData, RenderedExportConfig config) {
        var display = RenderedImageExporter.resolveImageDisplay(imageData, config);
        if (display == null || display.selectedChannels() == null
                || display.selectedChannels().isEmpty()) {
            return null;
        }
        return display;
    }

    /**
     * The displayed channels of an image, with the range applied to each.
     *
     * @param display the display from {@link #displayFor}; null for raw pixels
     * @return the channel rows (one for an RGB image)
     */
    static List<ExportManifest.Channel> channels(ImageData<BufferedImage> imageData,
                                                 ImageDisplay display) {
        var server = imageData.getServer();
        var rows = new ArrayList<ExportManifest.Channel>();
        String na = ExportManifest.NOT_APPLICABLE;
        if (server.isRGB()) {
            String name = "RGB";
            double min = Double.NaN;
            double max = Double.NaN;
            if (display != null) {
                var selected = display.selectedChannels();
                name = String.join(" + ", selected.stream().map(ChannelDisplayInfo::getName).toList());
                if (selected.size() == 1) {
                    min = exact(selected.get(0).getMinDisplay());
                    max = exact(selected.get(0).getMaxDisplay());
                }
            }
            rows.add(new ExportManifest.Channel(name, na, min, max,
                    display == null ? na : ExportManifest.NOT_AVAILABLE,
                    Double.NaN, Double.NaN, Double.NaN, na));
            return rows;
        }
        if (display == null) {
            for (int c = 0; c < server.nChannels(); c++) {
                var ch = server.getChannel(c);
                rows.add(new ExportManifest.Channel(ch.getName(), hex(ch.getColor()),
                        Double.NaN, Double.NaN, na, Double.NaN, Double.NaN, Double.NaN, na));
            }
            return rows;
        }
        for (var ch : display.selectedChannels()) {
            rows.add(new ExportManifest.Channel(
                    RenderedImageExporter.channelLegendName(ch, server),
                    hex(RenderedImageExporter.channelColor(ch)),
                    exact(ch.getMinDisplay()), exact(ch.getMaxDisplay()),
                    ExportManifest.NOT_AVAILABLE,
                    Double.NaN, Double.NaN, Double.NaN, ExportManifest.NOT_AVAILABLE));
        }
        return rows;
    }

    /**
     * Add the fraction of pixels below and above each channel's range, measured on the
     * region read at the export downsample or coarser.
     *
     * @param display    the display the channels came from
     * @param rows       rows from {@link #channels}, in the display's order
     * @param region     {x, y, width, height}
     * @param downsample the export downsample
     * @return the rows with fractions; unchanged for RGB or raw rows
     */
    static List<ExportManifest.Channel> withClipping(ImageData<BufferedImage> imageData,
                                                     ImageDisplay display,
                                                     List<ExportManifest.Channel> rows,
                                                     int[] region, double downsample) {
        var server = imageData.getServer();
        if (display == null || server.isRGB() || region == null) {
            return rows;
        }
        var selected = display.selectedChannels();
        if (selected.size() != rows.size()) {
            return rows;
        }
        double ds = measureDownsample(region[2], region[3], downsample);
        BufferedImage img;
        try {
            img = server.readRegion(RegionRequest.createInstance(server.getPath(), ds,
                    region[0], region[1], region[2], region[3]));
        } catch (Exception e) {
            logger.warn("Could not read {} to measure clipping: {}",
                    server.getMetadata().getName(), e.getMessage());
            return rows;
        }
        if (img == null) {
            return rows;
        }
        int n = img.getWidth() * img.getHeight();
        float[] values = new float[n];
        var out = new ArrayList<ExportManifest.Channel>(rows.size());
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            if (selected.get(i) instanceof SingleChannelDisplayInfo single && row.hasRange()) {
                try {
                    single.getValues(img, 0, 0, img.getWidth(), img.getHeight(), values);
                    double[] f = ExportManifest.clippingFractions(values, n,
                            row.displayMin(), row.displayMax());
                    out.add(row.withClipping(f[0], f[1], ds));
                    continue;
                } catch (Exception e) {
                    logger.debug("Clipping not measured for {}: {}", row.name(), e.getMessage());
                }
            }
            out.add(row);
        }
        return out;
    }

    /**
     * The downsample at which clipping is measured: the export downsample, or coarser so that
     * no more than {@link #MAX_CLIP_PIXELS} pixels are read.
     */
    static double measureDownsample(int width, int height, double downsample) {
        double needed = Math.sqrt((double) width * height / MAX_CLIP_PIXELS);
        return Math.max(downsample, needed);
    }

    /**
     * Whether a render draws its objects: the whole-image object and plain renders skip
     * them at zero opacity; classifier and map renders and region renders draw them.
     *
     * @param region true for an annotation-region render
     */
    static boolean objectsDrawn(RenderedExportConfig config, boolean region) {
        var o = config.overlays();
        if (!o.includeAnnotations() && !o.includeDetections()) {
            return false;
        }
        var mode = config.getRenderMode();
        boolean plain = mode == RenderedExportConfig.RenderMode.OBJECT_OVERLAY
                || mode == RenderedExportConfig.RenderMode.NONE;
        return region || !plain || config.getOverlayOpacity() > 0;
    }

    /**
     * The classes of the objects drawn in a region, chosen as the object legend chooses them,
     * "Unclassified" for objects without one. Hidden annotation classes, such as the panel
     * inset's source class, are left out.
     *
     * @return the class names in drawing order; empty when no object is drawn
     */
    static List<String> objectClasses(ImageData<BufferedImage> imageData,
                                      RenderedExportConfig config, int[] region,
                                      boolean isRegion) {
        if (region == null || !objectsDrawn(config, isRegion)) {
            return List.of();
        }
        boolean annotations = config.overlays().includeAnnotations();
        boolean detections = config.overlays().includeDetections();
        var bounds = ImageRegion.createInstance(region[0], region[1], region[2], region[3], 0, 0);
        var hidden = config.getHiddenAnnotationClasses().isEmpty() ? null
                : ClassNames.predicate(config.getHiddenAnnotationClasses());
        var names = new LinkedHashSet<String>();
        for (PathObject o : imageData.getHierarchy().getObjectsForRegion(null, bounds, null)) {
            if (!o.hasROI() || (o.isAnnotation() ? !annotations : !(detections && o.isDetection()))) {
                continue;
            }
            if (hidden != null && o.isAnnotation() && hidden.test(o)) {
                continue;
            }
            names.add(o.getPathClass() == null || o.getPathClass() == PathClass.NULL_CLASS
                    ? "Unclassified" : o.getPathClass().toString());
        }
        return List.copyOf(names);
    }

    /**
     * Output size of a region read at a downsample, as QuPath's readers size it.
     *
     * @return {width, height}
     */
    static int[] outputSize(int width, int height, double downsample) {
        return new int[]{
                (int) Math.max(1, Math.round(width / downsample)),
                (int) Math.max(1, Math.round(height / downsample))};
    }

    /**
     * Length of the scale bar a rendered file carries.
     *
     * @param barDownsample the downsample the renderer passes for the bar's pixel size
     * @return microns; NaN when no bar is drawn
     */
    static double scaleBarMicrons(RenderedExportConfig config, double pixelSizeMicrons,
                                  int outWidth, int outHeight, double barDownsample) {
        if (!config.scaleBar().show() || !(pixelSizeMicrons > 0)) {
            return Double.NaN;
        }
        return ScaleBarRenderer.resolveLengthMicrons(outWidth, outHeight,
                pixelSizeMicrons * barDownsample, 0);
    }

    /**
     * The manifest entries for one image of a Rendered export: one per file written.
     * Files that do not exist, or were not written by this export, are left out.
     *
     * @param imageData   the open image
     * @param config      the configuration this image was rendered with
     * @param entryName   the output base name
     * @param imageName   the project image name
     * @param viewerGamma the viewer gamma at export time
     * @param measure     true to measure the clipped fractions
     * @param sinceMillis the export's start time; older files are left out
     * @return the entries
     */
    static List<ExportManifest.Entry> renderedEntries(ImageData<BufferedImage> imageData,
                                                      RenderedExportConfig config,
                                                      String entryName, String imageName,
                                                      double viewerGamma, boolean measure,
                                                      long sinceMillis) {
        var entries = new ArrayList<ExportManifest.Entry>();
        var server = imageData.getServer();
        var source = source(imageData, imageName);
        double px = source.pixelSizeMicrons();
        double ds = PanelImageExporter.recipeDownsample(config, px);
        double outPx = px > 0 ? px * ds : Double.NaN;
        String mode = displayModeName(config.getDisplaySettingsMode());
        File dir = config.getOutputDirectory();
        int[] whole = {0, 0, server.getWidth(), server.getHeight()};
        int[] wholeOut = outputSize(whole[2], whole[3], ds);

        if (config.splitChannel().enabled()) {
            var display = RenderedImageExporter.resolveImageDisplay(imageData, config);
            if (display == null || display.selectedChannels().isEmpty()) {
                return entries;
            }
            var rows = channels(imageData, display);
            if (measure) {
                rows = withClipping(imageData, display, rows, whole, ds);
            }
            String scaling = scaling(true, viewerGamma);
            var classes = objectClasses(imageData, config, whole, false);
            addIfWritten(entries, dir, config.buildMergeFilename(entryName), sinceMillis,
                    source, whole, ds, outPx, mode, scaling,
                    scaleBarMicrons(config, px, wholeOut[0], wholeOut[1], ds), rows, classes);
            var selected = display.selectedChannels();
            for (int ch = 0; ch < selected.size() && ch < rows.size(); ch++) {
                String file = config.buildSplitChannelFilename(entryName, ch, selected.get(ch).getName());
                addIfWritten(entries, dir, file, sinceMillis, source, whole, ds, outPx, mode,
                        scaling, scaleBarMicrons(config, px, wholeOut[0], wholeOut[1], ds),
                        List.of(rows.get(ch)), List.of());
            }
            return entries;
        }

        if (config.splitStains().enabled()) {
            var stains = imageData.getColorDeconvolutionStains();
            if (stains == null) {
                return entries;
            }
            for (int i = 1; i <= 3; i++) {
                var stain = stains.getStain(i);
                if (stain == null || (stain.isResidual() && !config.splitStains().includeResidual())) {
                    continue;
                }
                var row = new ExportManifest.Channel(stain.getName(), hex(stain.getColor()),
                        Double.NaN, Double.NaN, ExportManifest.NOT_APPLICABLE,
                        Double.NaN, Double.NaN, Double.NaN, ExportManifest.NOT_APPLICABLE);
                addIfWritten(entries, dir, config.buildSplitStainFilename(entryName, i, stain.getName()),
                        sinceMillis, source, whole, ds, outPx, mode,
                        "stain image drawn as read (no display range)",
                        scaleBarMicrons(config, px, wholeOut[0], wholeOut[1], ds),
                        List.of(row), List.of());
            }
            return entries;
        }

        var display = displayFor(imageData, config);
        String scaling = scaling(display != null, viewerGamma);
        if (config.getRegionType() == RenderedExportConfig.RegionType.ALL_ANNOTATIONS) {
            for (var region : AnnotationRegions.list(imageData, config)) {
                int[] r = {region.x(), region.y(), region.width(), region.height()};
                var rows = channels(imageData, display);
                if (measure) {
                    rows = withClipping(imageData, display, rows, r, ds);
                }
                int[] out = outputSize(r[2], r[3], ds);
                addIfWritten(entries, dir, config.buildOutputFilename(entryName, region.suffix()),
                        sinceMillis, source, r, ds, outPx, mode, scaling,
                        scaleBarMicrons(config, px, out[0], out[1], ds), rows,
                        objectClasses(imageData, config, r, true));
            }
            return entries;
        }

        var rows = channels(imageData, display);
        if (measure) {
            rows = withClipping(imageData, display, rows, whole, ds);
        }
        addIfWritten(entries, dir, config.buildOutputFilename(entryName), sinceMillis,
                source, whole, ds, outPx, mode, scaling,
                scaleBarMicrons(config, px, wholeOut[0], wholeOut[1], ds), rows,
                objectClasses(imageData, config, whole, false));
        return entries;
    }

    /**
     * The manifest entry of one panel cell, before composition: its pixel size in the figure
     * and its scale bar are added by {@link #withPanelScale}.
     *
     * @param imageData   the open image
     * @param recipe      the recipe configuration the cell was rendered with
     * @param figureFile  the figure's file name
     * @param imageName   the project image name
     * @param cell        1-based cell position
     * @param viewerGamma the viewer gamma at export time
     * @return the entry
     */
    static ExportManifest.Entry panelCellEntry(ImageData<BufferedImage> imageData, Object recipe,
                                               String figureFile, String imageName, int cell,
                                               double viewerGamma) throws java.io.IOException {
        var source = source(imageData, imageName);
        double px = source.pixelSizeMicrons();
        double ds = PanelImageExporter.recipeDownsample(recipe, px);
        String na = ExportManifest.NOT_APPLICABLE;
        if (!(recipe instanceof RenderedExportConfig rc)) {
            var row = new ExportManifest.Channel(na, na, Double.NaN, Double.NaN, na,
                    Double.NaN, Double.NaN, Double.NaN, na);
            return new ExportManifest.Entry(figureFile, cell, source, null, ds, Double.NaN, na,
                    ExportManifest.NOT_AVAILABLE, Double.NaN, List.of(row), List.of());
        }
        var server = imageData.getServer();
        int[] region = {0, 0, server.getWidth(), server.getHeight()};
        boolean isRegion = rc.getRegionType() == RenderedExportConfig.RegionType.ALL_ANNOTATIONS;
        if (isRegion) {
            var annotations = imageData.getHierarchy().getAnnotationObjects().stream()
                    .map(p -> (PathObject) p).toList();
            var selected = rc.getSelectedClassifications();
            if (selected != null) {
                annotations = annotations.stream().filter(ClassNames.predicate(selected)).toList();
            }
            region = CellRegion.bounds(annotations, rc.getPaddingPixels(),
                    server.getWidth(), server.getHeight(), imageName);
        }
        var display = displayFor(imageData, rc);
        var rows = withClipping(imageData, display, channels(imageData, display), region, ds);
        return new ExportManifest.Entry(figureFile, cell, source, region, ds, Double.NaN,
                displayModeName(rc.getDisplaySettingsMode()), scaling(display != null, viewerGamma),
                Double.NaN, rows, objectClasses(imageData, rc, region, isRegion));
    }

    /**
     * A panel cell entry with its pixel size in the figure and the scale bar drawn on it,
     * computed as {@link PanelComposer} places the cell and draws its bar.
     *
     * @param entry       the entry from {@link #panelCellEntry}
     * @param config      the panel configuration
     * @param index       0-based cell index
     * @param cellCount   number of cells placed
     * @param cellWidth   cell width in figure pixels
     * @param cellHeight  cell height in figure pixels
     * @param imageWidth  rendered cell image width
     * @param imageHeight rendered cell image height
     * @param imageMicrons microns per rendered cell pixel; NaN if unknown
     * @param common      microns per figure pixel shared by every cell; NaN if none
     * @return the completed entry
     */
    static ExportManifest.Entry withPanelScale(ExportManifest.Entry entry, PanelExportConfig config,
                                               int index, int cellCount, int cellWidth,
                                               int cellHeight, int imageWidth, int imageHeight,
                                               double imageMicrons, double common) {
        var placement = PanelCellGeometry.place(config.getCellFitMode(), cellWidth, cellHeight,
                imageWidth, imageHeight, imageMicrons, common);
        double um = placement.micronsPerPixel();
        double bar = Double.NaN;
        if (config.hasScaleBar()) {
            if (um > 0 && PanelComposer.showsScaleBar(config, index, cellCount)) {
                double shared = common > 0
                        ? ScaleBarRenderer.resolveLengthMicrons(cellWidth, cellHeight, common,
                                config.getScaleBarLengthMicrons())
                        : config.getScaleBarLengthMicrons();
                int[] v = placement.visible(cellWidth, cellHeight);
                if (v[2] > 0 && v[3] > 0) {
                    bar = ScaleBarRenderer.resolveLengthMicrons(v[2], v[3], um,
                            shared > 0 ? shared : 0);
                }
            }
        } else if (config.getRecipeConfig() instanceof RenderedExportConfig rc
                && entry.source().pixelSizeMicrons() > 0) {
            bar = scaleBarMicrons(rc, entry.source().pixelSizeMicrons(), imageWidth, imageHeight,
                    entry.downsample());
        }
        return entry.withPanelScale(um > 0 ? um : Double.NaN, bar);
    }

    /** The QuPath viewer gamma preference, or NaN if it cannot be read. */
    static double readViewerGamma() {
        try {
            return qupath.lib.gui.prefs.PathPrefs.viewerGammaProperty().get();
        } catch (Throwable e) {
            return Double.NaN;
        }
    }

    private static void addIfWritten(List<ExportManifest.Entry> entries, File dir, String file,
                                     long sinceMillis, ExportManifest.Source source, int[] region,
                                     double ds, double outPx, String mode, String scaling,
                                     double scaleBar, List<ExportManifest.Channel> rows,
                                     List<String> classes) {
        File f = new File(dir, file);
        if (!f.isFile() || f.lastModified() < sinceMillis - MODIFIED_SLACK_MS) {
            return;
        }
        entries.add(new ExportManifest.Entry(file, 0, source, region, ds, outPx, mode, scaling,
                scaleBar, rows, classes));
    }

    /** Packed RGB as #RRGGBB; "not available" for null. */
    static String hex(Integer rgb) {
        if (rgb == null) {
            return ExportManifest.NOT_AVAILABLE;
        }
        int v = rgb & 0xFFFFFF;
        return String.format(Locale.ROOT, "#%06X", v);
    }

    /** A float display value as the double its decimal text names. */
    private static double exact(float value) {
        return Float.isFinite(value) ? Double.parseDouble(Float.toString(value)) : Double.NaN;
    }
}
