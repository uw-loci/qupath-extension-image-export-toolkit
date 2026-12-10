package qupath.ext.quiet.export;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import org.jfree.svg.SVGGraphics2D;
import org.jfree.svg.SVGHints;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import qupath.lib.classifiers.pixel.PixelClassificationImageServer;
import qupath.lib.classifiers.pixel.PixelClassifier;
import qupath.lib.color.ColorDeconvolutionStains;
import qupath.lib.color.ColorMaps;
import qupath.lib.color.StainVector;
import qupath.lib.common.GeneralTools;
import qupath.lib.display.ChannelDisplayInfo;
import qupath.lib.display.ChannelDisplayMode;
import qupath.lib.display.DirectServerChannelInfo;
import qupath.lib.display.ImageDisplay;
import qupath.lib.display.settings.DisplaySettingUtils;
import qupath.lib.gui.images.servers.ChannelDisplayTransformServer;
import qupath.lib.gui.prefs.PathPrefs;
import qupath.lib.gui.viewer.OverlayOptions;
import qupath.lib.gui.viewer.PathObjectPainter;
import qupath.lib.gui.viewer.overlays.HierarchyOverlay;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServer;
import qupath.lib.images.servers.TransformedServerBuilder;
import qupath.lib.images.writers.ImageWriterTools;
import qupath.lib.objects.PathAnnotationObject;
import qupath.lib.objects.PathObject;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.regions.ImageRegion;
import qupath.lib.regions.RegionRequest;
import qupath.lib.roi.LineROI;
import qupath.lib.roi.interfaces.ROI;

/**
 * Exports a single image with overlays rendered on top.
 * <p>
 * Supports three modes:
 * <ul>
 *   <li>Classifier overlay: composites a pixel classifier result onto the base image</li>
 *   <li>Object overlay: renders annotations and/or detections onto the base image</li>
 *   <li>Density map overlay: renders a colorized density map with optional color scale bar</li>
 * </ul>
 * Uses direct compositing for performance: reads the base image and overlay
 * as single downsampled BufferedImages and composites with Java2D AlphaComposite.
 */
public class RenderedImageExporter {

    private static final Logger logger = LoggerFactory.getLogger(RenderedImageExporter.class);

    private RenderedImageExporter() {
        // Utility class
    }

    /**
     * Exports a single image with a pixel classifier overlay rendered on top.
     *
     * @param imageData  the image data to export (caller is responsible for closing)
     * @param classifier the pixel classifier to apply as overlay
     * @param config     rendered export configuration
     * @param entryName  the image entry name (used for filename generation)
     * @param panelIndex zero-based index for auto-incrementing panel labels
     * @throws IOException if the export fails
     * @throws IllegalArgumentException if the classifier does not support this image
     */
    public static void exportWithClassifier(ImageData<BufferedImage> imageData,
                                            PixelClassifier classifier,
                                            RenderedExportConfig config,
                                            String entryName,
                                            int panelIndex) throws IOException {

        if (!classifier.supportsImage(imageData)) {
            throw new IllegalArgumentException(
                    "Classifier does not support image: " + entryName);
        }

        ImageServer<BufferedImage> baseServer = imageData.getServer();
        PixelClassificationImageServer classificationServer = null;
        ImageServer<BufferedImage> displayServer = null;

        try {
            classificationServer = new PixelClassificationImageServer(imageData, classifier);
            displayServer = resolveDisplayServer(imageData, baseServer, config);

            String panelLabel = resolvePanelLabel(config, panelIndex);
            String filename = config.buildOutputFilename(entryName);
            File outputFile = new File(config.getOutputDirectory(), filename);

            if (config.getFormat() == OutputFormat.SVG) {
                String svg = renderRegionToSvg(imageData, baseServer,
                        classificationServer, null, displayServer, config,
                        0, 0, baseServer.getWidth(), baseServer.getHeight(), panelLabel);
                writeSvg(svg, outputFile);
            } else {
                BufferedImage result = renderClassifierComposite(
                        imageData, baseServer, classificationServer, displayServer,
                        config, panelLabel, entryName);
                ImageWriterTools.writeImage(result, outputFile.getAbsolutePath());
            }

            logger.info("Exported: {}", outputFile.getAbsolutePath());

        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Failed to export image: " + entryName, e);
        } finally {
            closeQuietly(displayServer, entryName);
            closeQuietly(classificationServer, entryName);
        }
    }

    /**
     * Exports a single image with object overlays (annotations and/or detections)
     * rendered on top, without requiring a pixel classifier.
     *
     * @param imageData  the image data to export (caller is responsible for closing)
     * @param config     rendered export configuration
     * @param entryName  the image entry name (used for filename generation)
     * @param panelIndex zero-based index for auto-incrementing panel labels
     * @throws IOException if the export fails
     */
    public static void exportWithObjectOverlay(ImageData<BufferedImage> imageData,
                                               RenderedExportConfig config,
                                               String entryName,
                                               int panelIndex) throws IOException {

        ImageServer<BufferedImage> baseServer = imageData.getServer();
        ImageServer<BufferedImage> displayServer = null;

        try {
            displayServer = resolveDisplayServer(imageData, baseServer, config);

            String panelLabel = resolvePanelLabel(config, panelIndex);
            String filename = config.buildOutputFilename(entryName);
            File outputFile = new File(config.getOutputDirectory(), filename);

            if (config.getFormat() == OutputFormat.SVG) {
                String svg = renderRegionToSvg(imageData, baseServer,
                        null, null, displayServer, config,
                        0, 0, baseServer.getWidth(), baseServer.getHeight(), panelLabel);
                writeSvg(svg, outputFile);
            } else {
                BufferedImage result = renderObjectComposite(
                        imageData, baseServer, displayServer, config, panelLabel, entryName);
                ImageWriterTools.writeImage(result, outputFile.getAbsolutePath());
            }

            logger.info("Exported: {}", outputFile.getAbsolutePath());

        } catch (Exception e) {
            throw new IOException("Failed to export image: " + entryName, e);
        } finally {
            closeQuietly(displayServer, entryName);
        }
    }

    /**
     * Exports a single image with a density map overlay colorized by a LUT.
     *
     * @param imageData      the image data to export (caller is responsible for closing)
     * @param mapSource      the map overlay source
     * @param config         rendered export configuration
     * @param entryName      the image entry name (used for filename generation)
     * @param panelIndex     zero-based index for auto-incrementing panel labels
     * @throws IOException if the export fails
     */
    public static void exportWithDensityMap(ImageData<BufferedImage> imageData,
                                             MapOverlaySource mapSource,
                                             RenderedExportConfig config,
                                             String entryName,
                                             int panelIndex) throws IOException {

        ImageServer<BufferedImage> baseServer = imageData.getServer();
        ImageServer<BufferedImage> displayServer = null;
        MapLayer mapLayer = null;

        try {
            mapLayer = mapSource.open(imageData);
            displayServer = resolveDisplayServer(imageData, baseServer, config);

            String panelLabel = resolvePanelLabel(config, panelIndex);
            String filename = config.buildOutputFilename(entryName);
            File outputFile = new File(config.getOutputDirectory(), filename);

            if (config.getFormat() == OutputFormat.SVG) {
                String svg = renderRegionToSvg(imageData, baseServer,
                        null, mapLayer, displayServer, config,
                        0, 0, baseServer.getWidth(), baseServer.getHeight(), panelLabel);
                writeSvg(svg, outputFile);
            } else {
                BufferedImage result = renderDensityMapComposite(
                        imageData, baseServer, mapLayer, displayServer,
                        config, panelLabel, entryName);
                ImageWriterTools.writeImage(result, outputFile.getAbsolutePath());
            }

            logger.info("Exported: {}", outputFile.getAbsolutePath());

        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Failed to export density map image: " + entryName, e);
        } finally {
            closeQuietly(displayServer, entryName);
            closeQuietly(mapLayer, entryName);
        }
    }

    /**
     * Exports one cropped rendered image per annotation in the image hierarchy.
     * Annotations can be filtered by classification. All three render modes
     * (classifier, object overlay, density map) are supported.
     *
     * @param imageData      the image data to export (caller is responsible for closing)
     * @param classifier     the pixel classifier (null for non-CLASSIFIER modes)
     * @param mapSource      the map overlay source (null for non-DENSITY_MAP modes)
     * @param config         rendered export configuration (must have regionType ALL_ANNOTATIONS)
     * @param entryName      the image entry name (used for filename generation)
     * @param panelIndex     zero-based starting index for auto-incrementing panel labels
     * @return the number of annotation regions successfully exported
     * @throws IOException if the export fails
     */
    public static int exportPerAnnotation(ImageData<BufferedImage> imageData,
                                           PixelClassifier classifier,
                                           MapOverlaySource mapSource,
                                           RenderedExportConfig config,
                                           String entryName,
                                           int panelIndex) throws IOException {

        ImageServer<BufferedImage> baseServer = imageData.getServer();
        int serverW = baseServer.getWidth();
        int serverH = baseServer.getHeight();

        // Collect annotations and filter by classification
        Collection<PathObject> annotations = imageData.getHierarchy()
                .getAnnotationObjects().stream()
                .map(p -> (PathObject) p)
                .toList();

        var selectedClasses = config.getSelectedClassifications();
        if (selectedClasses != null) {
            var wanted = ClassNames.predicate(selectedClasses);
            annotations = annotations.stream().filter(wanted).toList();
        }

        if (annotations.isEmpty()) {
            logger.warn("No matching annotations found for: {}", entryName);
            return 0;
        }

        // Set up servers for the render mode
        PixelClassificationImageServer classificationServer = null;
        ImageServer<BufferedImage> displayServer = null;
        MapLayer mapLayer = null;

        try {
            displayServer = resolveDisplayServer(imageData, baseServer, config);

            if (config.getRenderMode() == RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY
                    && classifier != null) {
                if (!classifier.supportsImage(imageData)) {
                    throw new IllegalArgumentException(
                            "Classifier does not support image: " + entryName);
                }
                classificationServer = new PixelClassificationImageServer(imageData, classifier);
            } else if (config.getRenderMode() == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY
                    && mapSource != null) {
                mapLayer = mapSource.open(imageData);
            }

            // Per-class index counters for filename suffixes
            Map<String, AtomicInteger> classCounters = new LinkedHashMap<>();
            int padding = config.getPaddingPixels();
            int exported = 0;
            int annotationIndex = 0;

            for (PathObject annotation : annotations) {
                ROI roi = annotation.getROI();
                if (roi == null) continue;

                int x = (int) roi.getBoundsX();
                int y = (int) roi.getBoundsY();
                int w = (int) Math.ceil(roi.getBoundsWidth());
                int h = (int) Math.ceil(roi.getBoundsHeight());

                // Apply padding
                if (padding > 0) {
                    x -= padding;
                    y -= padding;
                    w += 2 * padding;
                    h += 2 * padding;
                }

                // Clamp to image bounds
                x = Math.max(0, x);
                y = Math.max(0, y);
                w = Math.min(w, serverW - x);
                h = Math.min(h, serverH - y);

                if (w <= 0 || h <= 0) continue;

                try {
                    String panelLabel = resolvePanelLabel(config, panelIndex + annotationIndex);

                    // Build classification-based filename suffix
                    PathClass pc = annotation.getPathClass();
                    String className = (pc == null || pc == PathClass.NULL_CLASS)
                            ? "Unclassified" : pc.toString();
                    String safeName = GeneralTools.stripInvalidFilenameChars(className);
                    if (safeName == null || safeName.isBlank()) safeName = "Unknown";

                    int idx = classCounters.computeIfAbsent(safeName,
                            k -> new AtomicInteger(0)).getAndIncrement();
                    String suffix = "_" + safeName + "_" + idx;

                    String filename = config.buildOutputFilename(entryName, suffix);
                    File outputFile = new File(config.getOutputDirectory(), filename);

                    if (config.getFormat() == OutputFormat.SVG) {
                        String svg = renderRegionToSvg(imageData, baseServer,
                                classificationServer, mapLayer, displayServer,
                                config, x, y, w, h, panelLabel);
                        writeSvg(svg, outputFile);
                    } else {
                        BufferedImage regionImage = renderRegion(
                                imageData, baseServer,
                                classificationServer, mapLayer, displayServer,
                                config, x, y, w, h, panelLabel);
                        ImageWriterTools.writeImage(regionImage, outputFile.getAbsolutePath());
                    }

                    logger.debug("Exported annotation region: {}", outputFile.getAbsolutePath());
                    exported++;
                    annotationIndex++;

                } catch (Exception e) {
                    logger.warn("Failed to export annotation for {}: {}",
                            entryName, e.getMessage());
                }
            }

            logger.info("Exported {} annotation regions for: {}", exported, entryName);
            return exported;

        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Failed to export per-annotation images: " + entryName, e);
        } finally {
            closeQuietly(displayServer, entryName);
            closeQuietly(classificationServer, entryName);
            closeQuietly(mapLayer, entryName);
        }
    }

    /**
     * Render the image with overlays to an in-memory {@link BufferedImage},
     * without writing any file. Used by the Panel / Montage export to obtain a
     * single composed cell image for a recipe.
     * <p>
     * Dispatches to the same composite methods as {@code exportWith*} and so
     * inherits all render-mode behaviour. With region ALL_ANNOTATIONS the cell
     * is the bounding box of the matching annotations ({@link CellRegion}),
     * rendered as a per-annotation export renders one region; an image with no
     * matching annotation throws. Split-channel mode is not single-image and is
     * flattened to one render.
     *
     * @param imageData      the image data (caller is responsible for closing)
     * @param classifier     the pixel classifier (null for non-CLASSIFIER modes)
     * @param mapSource      the map overlay source (null for non-DENSITY_MAP modes)
     * @param config         rendered export configuration
     * @param entryName      the image entry name (for info-label resolution)
     * @return the rendered whole-image BufferedImage
     * @throws IOException if rendering fails
     */
    public static BufferedImage renderToImage(ImageData<BufferedImage> imageData,
                                              PixelClassifier classifier,
                                              MapOverlaySource mapSource,
                                              RenderedExportConfig config,
                                              String entryName) throws IOException {
        return renderCell(imageData, classifier, mapSource, config, null, entryName).image();
    }

    /**
     * A panel cell: the rendered image, and what its legends would say.
     *
     * @param image      the rendered image
     * @param legend     the legend content under the legend configuration; null if not asked for
     * @param region     the image region rendered {x, y, w, h}, full-resolution pixels; null if not recorded
     * @param downsample the downsample it was rendered at; NaN if not recorded
     */
    public record CellRender(BufferedImage image, LegendContent legend, int[] region, double downsample) {
        /** A cell with no region or downsample recorded. */
        public CellRender(BufferedImage image, LegendContent legend) {
            this(image, legend, null, Double.NaN);
        }
    }

    /**
     * As {@link #renderToImage}, and also the legend content the image would carry under
     * {@code legendConfig}: a panel renders its cells without legends and draws one beside
     * the grid when every cell's legend is the same.
     *
     * @param legendConfig the configuration whose legend settings apply; null to skip
     */
    public static CellRender renderCell(ImageData<BufferedImage> imageData,
                                        PixelClassifier classifier,
                                        MapOverlaySource mapSource,
                                        RenderedExportConfig config,
                                        RenderedExportConfig legendConfig,
                                        String entryName) throws IOException {
        ImageServer<BufferedImage> baseServer = imageData.getServer();
        ImageServer<BufferedImage> displayServer = null;
        PixelClassificationImageServer classificationServer = null;
        MapLayer mapLayer = null;
        try {
            int[] region = null;
            if (config.getRegionType() == RenderedExportConfig.RegionType.ALL_ANNOTATIONS) {
                Collection<PathObject> annotations = imageData.getHierarchy()
                        .getAnnotationObjects().stream().map(p -> (PathObject) p).toList();
                var selectedClasses = config.getSelectedClassifications();
                if (selectedClasses != null) {
                    annotations = annotations.stream()
                            .filter(ClassNames.predicate(selectedClasses)).toList();
                }
                region = CellRegion.bounds(annotations, config.getPaddingPixels(),
                        baseServer.getWidth(), baseServer.getHeight(), entryName);
            }
            displayServer = resolveDisplayServer(imageData, baseServer, config);
            String panelLabel = resolvePanelLabel(config, 0);

            BufferedImage image;
            boolean objectsDrawn = true;
            if (region != null) {
                if (config.getRenderMode() == RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY
                        && classifier != null && classifier.supportsImage(imageData)) {
                    classificationServer = new PixelClassificationImageServer(imageData, classifier);
                } else if (config.getRenderMode() == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY
                        && mapSource != null) {
                    mapLayer = mapSource.open(imageData);
                }
                image = renderRegion(imageData, baseServer, classificationServer, mapLayer,
                        displayServer, config, region[0], region[1], region[2], region[3],
                        panelLabel, entryName);
            } else if (config.getRenderMode() == RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY
                    && classifier != null && classifier.supportsImage(imageData)) {
                classificationServer = new PixelClassificationImageServer(imageData, classifier);
                image = renderClassifierComposite(imageData, baseServer,
                        classificationServer, displayServer, config, panelLabel, entryName);
            } else if (config.getRenderMode() == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY
                    && mapSource != null) {
                mapLayer = mapSource.open(imageData);
                image = renderDensityMapComposite(imageData, baseServer,
                        mapLayer, displayServer, config, panelLabel, entryName);
            } else {
                image = renderObjectComposite(imageData, baseServer,
                        displayServer, config, panelLabel, entryName);
                objectsDrawn = config.getOverlayOpacity() > 0;
            }
            LegendContent legend = null;
            int[] r = region != null ? region
                    : new int[]{0, 0, baseServer.getWidth(), baseServer.getHeight()};
            double downsample = resolveEffectiveDownsample(config, baseServer);
            if (legendConfig != null) {
                legend = legendContent(imageData, mapLayer, legendConfig, r[0], r[1], r[2], r[3],
                        downsample, objectsDrawn);
            }
            return new CellRender(image, legend, r, downsample);
        } catch (IOException | IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Failed to render image: " + entryName, e);
        } finally {
            closeQuietly(displayServer, entryName);
            closeQuietly(classificationServer, entryName);
            closeQuietly(mapLayer, entryName);
        }
    }

    /**
     * Render the raster layers (base image + classifier/density overlay) for a region.
     * Does NOT draw vector overlays (objects, scale bar, panel label).
     */
    private static BufferedImage renderRasterLayers(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            PixelClassificationImageServer classificationServer,
            MapLayer mapLayer,
            ImageServer<BufferedImage> displayServer,
            RenderedExportConfig config,
            int x, int y, int w, int h) throws Exception {

        double downsample = resolveEffectiveDownsample(config, baseServer);

        // Read raw from baseServer and colorize via ImageDisplay.applyTransforms.
        BufferedImage baseImage = readForRender(
                imageData, baseServer, displayServer, config,
                x, y, w, h, downsample);

        BufferedImage result = new BufferedImage(
                baseImage.getWidth(), baseImage.getHeight(),
                BufferedImage.TYPE_INT_RGB);

        Graphics2D g2d = result.createGraphics();
        g2d.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        g2d.drawImage(baseImage, 0, 0, null);

        float opacity = (float) config.getOverlayOpacity();

        // Composite classifier or density map overlay
        if (classificationServer != null && opacity > 0) {
            RegionRequest classRequest = RegionRequest.createInstance(
                    classificationServer.getPath(), downsample, x, y, w, h);
            BufferedImage classImage = classificationServer.readRegion(classRequest);
            if (classImage != null) {
                g2d.setComposite(AlphaComposite.getInstance(
                        AlphaComposite.SRC_OVER, opacity));
                g2d.drawImage(classImage,
                        0, 0, baseImage.getWidth(), baseImage.getHeight(), null);
            }
        } else if (mapLayer != null && opacity > 0) {
            BufferedImage colorized = paintMap(mapLayer, config, x, y, w, h, downsample,
                    baseImage.getWidth(), baseImage.getHeight());
            g2d.setComposite(AlphaComposite.getInstance(
                    AlphaComposite.SRC_OVER, opacity));
            g2d.drawImage(colorized, 0, 0, null);
        }

        g2d.dispose();
        return result;
    }

    /**
     * Draw all vector-appropriate overlays onto a Graphics2D context.
     *
     * @param skipObjectPainting if true, skip painting objects (used when SVG vector
     *                           objects are painted separately via paintObjectsAsSvg)
     * @param resolvedInfoLabel  pre-resolved info label text (null if not applicable)
     * @param entryName          image entry name for info label template resolution
     * @param backdrop           the image under the text, for Auto text styles; may be null
     */
    private static void drawVectorOverlays(
            Graphics2D g2d,
            ImageData<BufferedImage> imageData,
            MapLayer mapLayer,
            RenderedExportConfig config,
            int regionX, int regionY, int regionW, int regionH,
            int imageWidth, int imageHeight,
            String panelLabel,
            double downsample,
            boolean skipObjectPainting,
            String resolvedInfoLabel,
            String entryName,
            TextRenderUtils.Backdrop backdrop) throws Exception {

        // Paint object overlays with region offset (skip when done via SVG vector path)
        if (!skipObjectPainting && (config.overlays().includeAnnotations() || config.overlays().includeDetections())) {
            g2d.setComposite(AlphaComposite.getInstance(
                    AlphaComposite.SRC_OVER, 1.0f));
            paintObjectsInRegion(g2d, imageData, downsample,
                    regionX, regionY, regionW, regionH,
                    config.overlays().includeAnnotations(), config.overlays().includeDetections(),
                    config.overlays().fillAnnotations(), config.overlays().showNames(),
                    notDrawnAsShape(config));
        }

        // Info label (resolve template if not pre-resolved)
        String infoText = resolvedInfoLabel;
        if (infoText == null && config.infoLabel().show()) {
            infoText = resolveInfoLabelTemplate(
                    config.infoLabel().text(), entryName, imageData, config);
        }
        // The raster pass read this region at this downsample; the map layer returns it cached
        drawTextOverlays(g2d, imageData, mapLayer, config,
                regionX, regionY, regionW, regionH, imageWidth, imageHeight, downsample,
                panelLabel, infoText, backdrop, true);
    }

    /**
     * Draw the text elements in their fixed order: annotation text, scale bar, map scale,
     * panel label, channel and object legend, info label.
     *
     * @param x            region left, full-resolution pixels
     * @param y            region top
     * @param w            region width
     * @param h            region height
     * @param outW         output image width
     * @param outH         output image height
     * @param objectsDrawn false when the object overlay was skipped (zero opacity)
     */
    private static void drawTextOverlays(Graphics2D g2d, ImageData<BufferedImage> imageData,
                                         MapLayer mapLayer, RenderedExportConfig config,
                                         int x, int y, int w, int h, int outW, int outH,
                                         double downsample, String panelLabel, String infoText,
                                         TextRenderUtils.Backdrop backdrop,
                                         boolean objectsDrawn) throws IOException {
        AnnotationTextRenderer.draw(g2d, imageData, config.annotationText(), x, y, w, h, outW, outH,
                downsample, config.textStyle().colorOrNull(), config.textStyle().background(), backdrop);
        maybeDrawScaleBar(g2d, imageData, config, outW, outH, downsample, backdrop);
        LegendContent legend = legendContent(imageData, mapLayer, config,
                x, y, w, h, downsample, objectsDrawn);
        drawMapScale(g2d, config, legend.map(), outW, outH, backdrop);
        maybeDrawPanelLabel(g2d, config, panelLabel, outW, outH, backdrop);
        drawLegendRows(g2d, config, legend.rows(), outW, outH, backdrop);
        maybeDrawInfoLabel(g2d, config, infoText, outW, outH, backdrop);
    }

    /**
     * What the legends of one image say, for the export's settings.
     *
     * @param objectsDrawn false when the object overlay was skipped (zero opacity)
     */
    static LegendContent legendContent(ImageData<BufferedImage> imageData, MapLayer mapLayer,
                                       RenderedExportConfig config, int x, int y, int w, int h,
                                       double downsample, boolean objectsDrawn) throws IOException {
        List<LegendRenderer.Entry> channels = wantChannelLegend(config)
                ? channelEntries(imageData, config) : List.of();
        List<LegendRenderer.Entry> objects = config.isShowObjectLegend() && objectsDrawn
                ? LegendContent.objectEntries(imageData, x, y, w, h,
                        config.overlays().includeAnnotations(),
                        config.overlays().includeDetections(),
                        config.overlays().fillAnnotations(),
                        notDrawnAsShape(config))
                : List.of();
        LegendContent.MapScale map = null;
        if (mapLayer != null && config.colorScaleBar().show()) {
            if (mapLayer.isClassChannel()) {
                var classes = new ArrayList<LegendRenderer.Entry>();
                var names = mapLayer.classNames();
                var colors = mapLayer.classColors();
                for (int i = 0; i < names.size(); i++) {
                    classes.add(new LegendRenderer.Entry(names.get(i), colors[i] & 0xFFFFFF,
                            LegendRenderer.SwatchKind.FILL));
                }
                map = new LegendContent.MapScale(null, 0, 0, null, classes);
            } else {
                double[] minMax = mapLayer.range(x, y, w, h, downsample, config.mapOverlay());
                map = new LegendContent.MapScale(config.overlays().colormapName(),
                        minMax[0], minMax[1], config.mapOverlay().label(), List.of());
            }
        }
        return new LegendContent(channels, objects, map);
    }

    /**
     * Draw the legends of {@code legend}: the map scale in the color scale bar's corner,
     * then the channel and object rows in the legend's corner.
     */
    static void drawLegend(Graphics2D g2d, RenderedExportConfig config, LegendContent legend,
                           int w, int h, TextRenderUtils.Backdrop backdrop) {
        drawMapScale(g2d, config, legend.map(), w, h, backdrop);
        drawLegendRows(g2d, config, legend.rows(), w, h, backdrop);
    }

    /** Draw a map's color scale bar, or the classes of a class-index map. */
    private static void drawMapScale(Graphics2D g2d, RenderedExportConfig config,
                                     LegendContent.MapScale map, int w, int h,
                                     TextRenderUtils.Backdrop backdrop) {
        if (map == null) {
            return;
        }
        var style = config.textStyle();
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f));
        if (!map.classes().isEmpty()) {
            LegendRenderer.drawCornerLegend(g2d, map.classes(), config.colorScaleBar().position(),
                    w, h, style.background(), style.colorOrNull(), backdrop);
            return;
        }
        ColorScaleBarRenderer.drawColorScaleBar(g2d, w, h, resolveColorMap(map.colormapName()),
                map.min(), map.max(),
                config.colorScaleBar().position(),
                config.colorScaleBar().fontSize(),
                config.colorScaleBar().bold(),
                map.title(), style.background(), style.colorOrNull(), backdrop);
    }

    /** Draw the channel and object rows in the legend's corner. */
    private static void drawLegendRows(Graphics2D g2d, RenderedExportConfig config,
                                       List<LegendRenderer.Entry> rows, int w, int h,
                                       TextRenderUtils.Backdrop backdrop) {
        if (rows.isEmpty()) {
            return;
        }
        // With split channels on, the swatch corner is the source of truth, so the
        // per-channel swatches and the merge legend sit in the same corner
        ScaleBarRenderer.Position pos = config.splitChannel().enabled()
                ? config.splitChannel().colorLegendPosition()
                : config.getLegendPosition();
        var style = config.textStyle();
        LegendRenderer.drawCornerLegend(g2d, rows, pos, w, h,
                style.background(), style.colorOrNull(), backdrop);
    }

    /**
     * Render a specific region of the image with overlays composited on top.
     * Handles all three render modes (classifier, object overlay, density map).
     */
    private static BufferedImage renderRegion(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            PixelClassificationImageServer classificationServer,
            MapLayer mapLayer,
            ImageServer<BufferedImage> displayServer,
            RenderedExportConfig config,
            int x, int y, int w, int h,
            String panelLabel) throws Exception {
        return renderRegion(imageData, baseServer, classificationServer, mapLayer,
                displayServer, config, x, y, w, h, panelLabel, null);
    }

    private static BufferedImage renderRegion(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            PixelClassificationImageServer classificationServer,
            MapLayer mapLayer,
            ImageServer<BufferedImage> displayServer,
            RenderedExportConfig config,
            int x, int y, int w, int h,
            String panelLabel,
            String entryName) throws Exception {

        BufferedImage raster = renderRasterLayers(
                imageData, baseServer, classificationServer, mapLayer,
                displayServer, config, x, y, w, h);

        double effectiveDs = resolveEffectiveDownsample(config, baseServer);

        Graphics2D g2d = raster.createGraphics();
        g2d.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        drawVectorOverlays(g2d, imageData, mapLayer, config,
                x, y, w, h,
                raster.getWidth(), raster.getHeight(),
                panelLabel, effectiveDs,
                false, null, entryName, TextRenderUtils.Backdrop.of(raster));

        maybeDrawInset(g2d, raster, config);

        g2d.dispose();
        return raster;
    }

    /**
     * Render a region as an SVG document with raster base embedded as PNG
     * and vector overlays (annotations, scale bar, labels) as native SVG elements.
     * <p>
     * Object overlays are rendered as true SVG path elements (via
     * {@link #paintObjectsAsSvg}) rather than rasterized through HierarchyOverlay,
     * making them individually selectable and editable in vector editors
     * (Illustrator, Inkscape).
     */
    private static String renderRegionToSvg(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            PixelClassificationImageServer classificationServer,
            MapLayer mapLayer,
            ImageServer<BufferedImage> displayServer,
            RenderedExportConfig config,
            int x, int y, int w, int h,
            String panelLabel) throws Exception {

        BufferedImage raster = renderRasterLayers(
                imageData, baseServer, classificationServer, mapLayer,
                displayServer, config, x, y, w, h);

        double effectiveDs = resolveEffectiveDownsample(config,
                displayServer != null ? displayServer : baseServer);

        // Decide whether detections become vector or get rasterized into the
        // base image. Annotations are ALWAYS vector. When detection count
        // exceeds the configured cap, detections are folded into the embedded
        // base image so the SVG document stays browser-viewable. See
        // RenderedExportConfig.getSvgMaxVectorDetections() for the contract.
        int cap = config.getSvgMaxVectorDetections();
        long detectionCount = 0;
        if (config.overlays().includeDetections() && cap > 0) {
            var hierarchy = imageData.getHierarchy();
            var region = ImageRegion.createInstance(x, y, w, h, 0, 0);
            detectionCount = hierarchy.getObjectsForRegion(null, region, null).stream()
                    .filter(PathObject::isDetection)
                    .filter(PathObject::hasROI)
                    .count();
        }
        boolean detectionsAsVector = !(cap > 0
                && config.overlays().includeDetections()
                && detectionCount > cap);
        if (config.overlays().includeDetections() && !detectionsAsVector) {
            logger.info("SVG export: {} detections in region exceed vector cap ({}); "
                    + "rasterizing detections into base image to keep the file viewable. "
                    + "Set cap to 0 to keep all detections as SVG vector paths.",
                    detectionCount, cap);
            Graphics2D rasterG2d = raster.createGraphics();
            try {
                rasterG2d.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                paintObjectsInRegion(rasterG2d, imageData, effectiveDs,
                        x, y, w, h,
                        false, true,  // annotations stay vector; rasterize ONLY detections
                        config.overlays().fillAnnotations(),
                        config.overlays().showNames(),
                        notDrawnAsShape(config));
            } finally {
                rasterG2d.dispose();
            }
        }

        SVGGraphics2D svgG2d = new SVGGraphics2D(raster.getWidth(), raster.getHeight());
        svgG2d.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        // Embed raster base as PNG inside SVG
        svgG2d.drawImage(raster, 0, 0, null);

        // Paint annotations (and, when under the cap, detections) as true SVG
        // vector path elements.
        boolean anyVectorObjects = config.overlays().includeAnnotations()
                || (config.overlays().includeDetections() && detectionsAsVector);
        if (anyVectorObjects) {
            paintObjectsAsSvg(svgG2d, imageData, config,
                    x, y, w, h, effectiveDs, detectionsAsVector);
        }

        // Draw remaining overlays (scale bar, color scale bar, panel label, info label)
        // but skip object painting since we already did it as SVG vectors
        drawVectorOverlays(svgG2d, imageData, mapLayer, config,
                x, y, w, h,
                raster.getWidth(), raster.getHeight(),
                panelLabel, effectiveDs,
                true, null, null,  // skipObjectPainting = true
                TextRenderUtils.Backdrop.of(raster));

        svgG2d.dispose();
        return svgG2d.getSVGDocument();
    }

    /**
     * Write an SVG document string to a file.
     */
    private static void writeSvg(String svgDocument, File outputFile) throws IOException {
        Files.writeString(outputFile.toPath(), svgDocument, StandardCharsets.UTF_8);
    }

    /**
     * Wrap a single {@link BufferedImage} as a minimal SVG document and write
     * it. Used by the split-channel / split-stains paths when the user has
     * chosen SVG as the output format: each per-channel / per-stain panel is
     * already a rendered raster (single-channel + decorations), so the SVG is
     * simply the embedded raster with no vector object overlays -- there are no
     * annotations to vectorize in a per-channel panel.
     */
    private static void writeImageAsSvg(BufferedImage image, File outputFile) throws IOException {
        SVGGraphics2D svgG2d = new SVGGraphics2D(image.getWidth(), image.getHeight());
        try {
            svgG2d.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            svgG2d.drawImage(image, 0, 0, null);
            Files.writeString(outputFile.toPath(),
                    svgG2d.getSVGDocument(), StandardCharsets.UTF_8);
        } finally {
            svgG2d.dispose();
        }
    }

    /**
     * Write a rendered panel image using the format chosen on the export config:
     * SVG goes through {@link #writeImageAsSvg}; everything else goes through
     * {@link ImageWriterTools#writeImage}. Centralises the dispatch so the
     * split-channel and split-stains paths cannot silently land on the wrong
     * writer when the user picks SVG.
     */
    private static void writePanelImage(BufferedImage image, File outputFile,
                                         RenderedExportConfig config) throws IOException {
        if (config.getFormat() == OutputFormat.SVG) {
            writeImageAsSvg(image, outputFile);
        } else {
            ImageWriterTools.writeImage(image, outputFile.getAbsolutePath());
        }
    }

    /**
     * Paint QuPath objects as native SVG vector elements using ROI shapes.
     * <p>
     * Each PathClass is grouped into an SVG {@code <g>} element via JFreeSVG
     * {@link SVGHints}. Individual objects become {@code <path>} elements with
     * proper fill/stroke attributes, making them individually selectable and
     * editable in vector editors (Illustrator, Inkscape).
     *
     * @param g2d       the SVGGraphics2D context
     * @param imageData the image data containing the object hierarchy
     * @param config    rendered export config (for annotation/detection inclusion)
     * @param regionX   left pixel coordinate of the region
     * @param regionY   top pixel coordinate of the region
     * @param regionW   width of the region in pixels
     * @param regionH   height of the region in pixels
     * @param downsample downsample factor
     */
    private static void paintObjectsAsSvg(SVGGraphics2D g2d,
                                            ImageData<BufferedImage> imageData,
                                            RenderedExportConfig config,
                                            int regionX, int regionY,
                                            int regionW, int regionH,
                                            double downsample,
                                            boolean detectionsAsVector) {
        try {
            var hierarchy = imageData.getHierarchy();
            var region = ImageRegion.createInstance(regionX, regionY, regionW, regionH, 0, 0);
            var allObjects = hierarchy.getObjectsForRegion(null, region, null);
            var drawnAsText = notDrawnAsShape(config);

            // Filter by annotation/detection inclusion settings. Detections are
            // dropped from the vector pass when the caller has chosen to rasterize
            // them (cap exceeded); annotations are always vector when included.
            var objects = allObjects.stream()
                    .filter(o -> o.hasROI())
                    .filter(o -> {
                        if (o.isAnnotation()) {
                            return config.overlays().includeAnnotations() && !drawnAsText.test(o);
                        }
                        if (o.isDetection()) {
                            return config.overlays().includeDetections() && detectionsAsVector;
                        }
                        return false;
                    })
                    .toList();

            if (objects.isEmpty()) return;

            // Group by PathClass
            Map<PathClass, List<PathObject>> byClass = objects.stream()
                    .collect(Collectors.groupingBy(
                            o -> o.getPathClass() != null ? o.getPathClass() : PathClass.NULL_CLASS,
                            LinkedHashMap::new, Collectors.toList()));

            AffineTransform tx = new AffineTransform();
            tx.scale(1.0 / downsample, 1.0 / downsample);
            tx.translate(-regionX, -regionY);

            for (var entry : byClass.entrySet()) {
                PathClass pathClass = entry.getKey();
                String className = pathClass == PathClass.NULL_CLASS
                        ? "Unclassified" : pathClass.getName();

                // Begin SVG group; always closed, or the document is malformed
                g2d.setRenderingHint(SVGHints.KEY_BEGIN_GROUP, className);
                g2d.setRenderingHint(SVGHints.KEY_ELEMENT_TITLE, className);
                try {
                    for (var obj : entry.getValue()) {
                        try {
                            paintObjectAsSvg(g2d, obj, className, tx, downsample, config);
                        } catch (RuntimeException e) {
                            logger.warn("Skipping object {} in SVG export: {}", obj.getID(), e.getMessage());
                        }
                    }
                } finally {
                    g2d.setRenderingHint(SVGHints.KEY_END_GROUP, "true");
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to paint SVG vector objects: {}", e.getMessage());
        }
    }

    /**
     * Paint one object as an SVG path. Point ROIs have no shape, so each point
     * becomes a filled circle of the QuPath point radius, in output pixels. An arrow gets
     * its heads as filled paths of their own.
     */
    private static void paintObjectAsSvg(SVGGraphics2D g2d, PathObject obj, String className,
                                          AffineTransform tx, double downsample,
                                          RenderedExportConfig config) {
        ROI roi = obj.getROI();
        Integer color = obj.getColor();
        if (color == null && obj.getPathClass() != null) {
            color = obj.getPathClass().getColor();
        }
        Color awtColor = (color != null) ? makeAwtColor(color) : Color.YELLOW;

        // Build the geometry BEFORE setting the ID hint, which attaches to the next element
        Shape transformed;
        if (roi.isPoint()) {
            double r = Math.max(1.0, PathPrefs.pointRadiusProperty().get());
            Path2D points = new Path2D.Double();
            for (var p : roi.getAllPoints()) {
                Point2D c = tx.transform(new Point2D.Double(p.getX(), p.getY()), null);
                points.append(new Ellipse2D.Double(c.getX() - r, c.getY() - r, 2 * r, 2 * r), false);
            }
            transformed = points;
        } else {
            transformed = tx.createTransformedShape(roi.getShape());
        }

        // Set element ID for individual selectability
        g2d.setRenderingHint(SVGHints.KEY_ELEMENT_ID, className + "_" + obj.getID());

        if (roi.isPoint()) {
            g2d.setColor(awtColor);
            g2d.fill(transformed);
            return;
        }
        if (obj.isAnnotation() && config.overlays().fillAnnotations()) {
            g2d.setColor(new Color(awtColor.getRed(), awtColor.getGreen(), awtColor.getBlue(), 64));
            g2d.fill(transformed);
        }
        g2d.setColor(awtColor);
        g2d.setStroke(new BasicStroke(1.5f));
        g2d.draw(transformed);
        if (obj.isAnnotation() && roi instanceof LineROI) {
            var heads = arrowheadShapes(roi, obj.getMetadata().get("arrowhead"), downsample,
                    PathPrefs.annotationStrokeThicknessProperty().get());
            for (int i = 0; i < heads.size(); i++) {
                Shape head = tx.createTransformedShape(heads.get(i));
                g2d.setRenderingHint(SVGHints.KEY_ELEMENT_ID,
                        className + "_" + obj.getID() + "_arrowhead" + (i == 0 ? "" : i + 1));
                g2d.fill(head);
            }
        }
    }

    /**
     * The arrowheads QuPath's viewer draws on a straight-line annotation, as triangles in
     * image coordinates: width 6 x stroke x downsample, length the smaller of the width and
     * a third of the line, tip at the line end. A copy of QuPath's PathObjectPainter rule.
     *
     * @param roi        the line ROI
     * @param arrowhead  the object's {@code arrowhead} metadata: "<" start, ">" end, "<>" both
     * @param downsample output downsample
     * @param stroke     annotation stroke thickness in output pixels
     * @return one triangle per head; empty for no head
     */
    static List<Shape> arrowheadShapes(ROI roi, String arrowhead, double downsample, double stroke) {
        var points = roi.getAllPoints();
        if (arrowhead == null || points.size() < 2) {
            return List.of();
        }
        var first = points.get(0);
        var second = points.get(1);
        var last = points.get(points.size() - 1);
        var heads = new ArrayList<Shape>();
        double width = stroke * downsample * 6;
        double length = Math.min(width, roi.getLength() / 3.0);
        if (arrowhead.contains("<")) {
            heads.add(triangle(first.getX(), first.getY(), width, length, Math.atan2(
                    first.getY() - second.getY(), first.getX() - second.getX()) + Math.PI / 2.0));
        }
        if (arrowhead.contains(">")) {
            heads.add(triangle(last.getX(), last.getY(), width, length, Math.atan2(
                    second.getY() - first.getY(), second.getX() - first.getX()) + Math.PI / 2.0));
        }
        return heads;
    }

    /** A triangle with its tip at (x, y), pointing up before rotation by {@code angle}. */
    private static Shape triangle(double x, double y, double width, double length, double angle) {
        var path = new Path2D.Double();
        path.moveTo(x, y);
        path.lineTo(x - width / 2.0, y + length);
        path.lineTo(x + width / 2.0, y + length);
        path.closePath();
        return AffineTransform.getRotateInstance(angle, x, y).createTransformedShape(path);
    }

    /**
     * Convert a QuPath packed ARGB integer color to a java.awt.Color.
     */
    private static Color makeAwtColor(int packedColor) {
        int a = (packedColor >> 24) & 0xFF;
        int r = (packedColor >> 16) & 0xFF;
        int g = (packedColor >> 8) & 0xFF;
        int b = packedColor & 0xFF;
        return new Color(r, g, b, a > 0 ? a : 255);
    }

    /**
     * Paint object overlays onto a graphics context for a specific region.
     * The graphics origin is translated so objects are drawn at the correct offset.
     */
    private static void paintObjectsInRegion(Graphics2D g2d,
                                              ImageData<BufferedImage> imageData,
                                              double downsample,
                                              int regionX, int regionY,
                                              int regionW, int regionH,
                                              boolean showAnnotations,
                                              boolean showDetections,
                                              boolean fillAnnotations,
                                              boolean showNames,
                                              Predicate<PathObject> drawnAsText) {
        // Walks the hierarchy directly and paints with PathObjectPainter, rather
        // than going through HierarchyOverlay. HierarchyOverlay drops detections
        // entirely when downsample > 1.0 unless a regionStore tile cache is
        // provided -- which we don't have in headless export. The viewer hides
        // that gap with its own tile cache; we'd otherwise silently lose every
        // detection at every downsample QuIET actually uses. (See GitHub #1.)
        try {
            var overlayOptions = new OverlayOptions();
            overlayOptions.setShowAnnotations(showAnnotations);
            overlayOptions.setShowDetections(showDetections);
            overlayOptions.setFillAnnotations(fillAnnotations);
            overlayOptions.setShowNames(showNames);

            var hierarchy = imageData.getHierarchy();
            var region = ImageRegion.createInstance(
                    regionX, regionY, regionW, regionH, 0, 0);
            var allObjects = hierarchy.getObjectsForRegion(null, region, null);
            var paintable = allObjects.stream()
                    .filter(PathObject::hasROI)
                    .filter(o -> {
                        if (o.isAnnotation()) return showAnnotations && !drawnAsText.test(o);
                        if (o.isDetection()) return showDetections;
                        return false;
                    })
                    .toList();
            if (paintable.isEmpty()) {
                return;
            }

            var gCopy = (Graphics2D) g2d.create();
            try {
                gCopy.scale(1.0 / downsample, 1.0 / downsample);
                gCopy.translate(-regionX, -regionY);
                PathObjectPainter.paintSpecifiedObjects(
                        gCopy, paintOrder(paintable), overlayOptions, null, downsample);
            } finally {
                gCopy.dispose();
            }
        } catch (Exception e) {
            logger.warn("Failed to paint objects in region: {}", e.getMessage());
        }
    }

    /**
     * Annotations not drawn as shapes or listed in the object legend: those drawn as text,
     * and the hidden classes.
     *
     * @return a predicate matching them; matches nothing by default
     */
    static Predicate<PathObject> notDrawnAsShape(RenderedExportConfig config) {
        var text = AnnotationTextRenderer.drawnAsText(config.annotationText());
        var hidden = config.getHiddenAnnotationClasses();
        if (hidden.isEmpty()) {
            return text;
        }
        var hiddenClass = ClassNames.predicate(hidden);
        return o -> text.test(o) || (o.isAnnotation() && hiddenClass.test(o));
    }

    /**
     * Objects in the order QuPath's viewer paints them: detections by level and position,
     * then annotations from the outermost and largest. The hierarchy's own order is not
     * fixed, so overlapping outlines would otherwise come out on top in either order.
     */
    static List<PathObject> paintOrder(Collection<PathObject> objects) {
        var base = qupath.lib.objects.DefaultPathObjectComparator.getInstance();
        var detections = objects.stream().filter(PathObject::isDetection)
                .sorted(Comparator.comparingInt(PathObject::getLevel).thenComparing(base))
                .toList();
        var others = objects.stream().filter(o -> !o.isDetection())
                .sorted(Comparator.comparingInt(PathObject::getLevel).reversed()
                        .thenComparing((PathObject o) -> -o.getROI().getArea()))
                .toList();
        var ordered = new ArrayList<PathObject>(detections);
        ordered.addAll(others);
        return ordered;
    }

    /**
     * Renders a preview of the current image with the given config.
     * Returns a BufferedImage sized to fit within {@code maxDimension} on its longest side.
     *
     * @param imageData      the image data to preview
     * @param classifier     the pixel classifier (null for non-CLASSIFIER modes)
     * @param mapSource      the map overlay source (null for non-DENSITY_MAP modes)
     * @param config         rendered export configuration
     * @param maxDimension   maximum pixel dimension for the longest side of the preview
     * @return the rendered preview image
     * @throws IOException if rendering fails
     */
    public static BufferedImage renderPreview(ImageData<BufferedImage> imageData,
                                              PixelClassifier classifier,
                                              MapOverlaySource mapSource,
                                              RenderedExportConfig config,
                                              int maxDimension) throws IOException {

        ImageServer<BufferedImage> baseServer = imageData.getServer();
        int serverW = baseServer.getWidth();
        int serverH = baseServer.getHeight();

        // Split-channel mode: preview the first visible channel as it would be
        // rendered into a per-channel file (grayscale conversion + colour
        // border + colour-legend swatch + scale bar), so toggling any of those
        // options visibly changes the preview. Without this branch the preview
        // showed the merge and the per-channel-only options had no effect.
        if (config.splitChannel().enabled()) {
            BufferedImage panel = renderSplitChannelPreview(
                    imageData, baseServer, config, maxDimension);
            if (panel != null) {
                return panel;
            }
            // Fall through to merge preview if no visible channels.
        }

        // For per-annotation mode, find the first matching annotation and preview its region
        if (config.getRegionType() == RenderedExportConfig.RegionType.ALL_ANNOTATIONS) {
            PathObject firstAnnotation = findFirstMatchingAnnotation(imageData, config);
            if (firstAnnotation != null && firstAnnotation.getROI() != null) {
                ROI roi = firstAnnotation.getROI();
                int x = (int) roi.getBoundsX();
                int y = (int) roi.getBoundsY();
                int w = (int) Math.ceil(roi.getBoundsWidth());
                int h = (int) Math.ceil(roi.getBoundsHeight());
                int padding = config.getPaddingPixels();
                if (padding > 0) {
                    x -= padding;
                    y -= padding;
                    w += 2 * padding;
                    h += 2 * padding;
                }
                x = Math.max(0, x);
                y = Math.max(0, y);
                w = Math.min(w, serverW - x);
                h = Math.min(h, serverH - y);

                if (w > 0 && h > 0) {
                    double longestSide = Math.max(w, h);
                    double previewDownsample = Math.max(config.getDownsample(),
                            longestSide / maxDimension);
                    RenderedExportConfig previewConfig = buildPreviewConfig(config, previewDownsample);
                    return renderRegionPreview(imageData, baseServer, classifier,
                            mapSource, previewConfig, x, y, w, h);
                }
            }
            // Fall through to whole-image preview if no annotation found
        }

        // Compute downsample to fit within maxDimension
        double longestSide = Math.max(serverW, serverH);
        double previewDownsample = Math.max(config.getDownsample(),
                longestSide / maxDimension);

        RenderedExportConfig previewConfig = buildPreviewConfig(config, previewDownsample);

        ImageServer<BufferedImage> displayServer = null;
        PixelClassificationImageServer classificationServer = null;
        MapLayer mapLayer = null;

        try {
            displayServer = resolveDisplayServer(imageData, baseServer, previewConfig);

            // For preview, use fixed text from config or "A" as default
            String previewLabel = resolvePanelLabel(previewConfig, 0);

            if (config.getRenderMode() == RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY
                    && classifier != null) {
                if (!classifier.supportsImage(imageData)) {
                    throw new IOException(
                            "Classifier is not compatible with this image "
                            + "(channel count or pixel type mismatch). "
                            + "Choose a different classifier or open a compatible image.");
                }
                classificationServer = new PixelClassificationImageServer(imageData, classifier);
                try {
                    return renderClassifierComposite(
                            imageData, baseServer, classificationServer, displayServer,
                            previewConfig, previewLabel);
                } catch (ArrayIndexOutOfBoundsException e) {
                    throw new IOException(
                            "Classifier failed on this image -- likely a channel mismatch "
                            + "(e.g. classifier expects RGB stains but image has "
                            + baseServer.nChannels() + " channel(s)). "
                            + "Pick a different classifier or open a compatible image.", e);
                } catch (Exception e) {
                    throw new IOException("Failed to render classifier preview", e);
                }
            } else if (config.getRenderMode() == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY
                    && mapSource != null) {
                mapLayer = mapSource.open(imageData);
                try {
                    return renderDensityMapComposite(
                            imageData, baseServer, mapLayer, displayServer,
                            previewConfig, previewLabel);
                } catch (Exception e) {
                    throw new IOException("Failed to render density map preview", e);
                }
            } else {
                try {
                    return renderObjectComposite(
                            imageData, baseServer, displayServer, previewConfig, previewLabel);
                } catch (Exception e) {
                    throw new IOException("Failed to render object overlay preview", e);
                }
            }
        } finally {
            closeQuietly(displayServer, "preview");
            closeQuietly(classificationServer, "preview");
            closeQuietly(mapLayer, "preview");
        }
    }

    /**
     * Build a preview config with the specified downsample, copying all other settings.
     */
    private static RenderedExportConfig buildPreviewConfig(RenderedExportConfig config,
                                                            double previewDownsample) {
        return copyForRender(config).downsample(previewDownsample).build();
    }

    /**
     * A copy of {@code config} with its scale bar turned off, for a montage that draws
     * its own scale bars after fitting each image.
     */
    static RenderedExportConfig withoutScaleBar(RenderedExportConfig config) {
        var sb = config.scaleBar();
        return copyForRender(config)
                .scaleBar(new RenderedExportConfig.ScaleBarConfig(false, sb.position(),
                        sb.colorHex(), sb.fontSize(), sb.bold(), sb.backgroundBox()))
                .build();
    }

    /**
     * A copy of {@code config} drawing no channel or object legend and no color scale bar,
     * for a panel that draws its legends beside the grid.
     */
    static RenderedExportConfig withoutLegends(RenderedExportConfig config) {
        var cs = config.colorScaleBar();
        var split = config.splitChannel();
        return copyForRender(config)
                .showChannelLegend(false)
                .showObjectLegend(false)
                .colorScaleBar(new RenderedExportConfig.ColorScaleBarConfig(false,
                        cs.position(), cs.fontSize(), cs.bold()))
                .splitChannel(new RenderedExportConfig.SplitChannelConfig(split.enabled(),
                        split.grayscale(), split.colorBorder(), false, split.colorLegendPosition()))
                .build();
    }

    /** A builder carrying every setting that affects rendering. */
    private static RenderedExportConfig.Builder copyForRender(RenderedExportConfig config) {
        return RenderedExportConfig.Builder.from(config);
    }

    /**
     * Find the first annotation matching the classification filter.
     */
    private static PathObject findFirstMatchingAnnotation(ImageData<BufferedImage> imageData,
                                                           RenderedExportConfig config) {
        var annotations = imageData.getHierarchy().getAnnotationObjects();
        var selectedClasses = config.getSelectedClassifications();
        if (selectedClasses != null) {
            var wanted = ClassNames.predicate(selectedClasses);
            for (var a : annotations) {
                if (wanted.test(a)) return a;
            }
            return null;
        }
        return annotations.isEmpty() ? null : annotations.iterator().next();
    }

    /**
     * Render a preview of a specific region using the renderRegion helper.
     */
    private static BufferedImage renderRegionPreview(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            PixelClassifier classifier,
            MapOverlaySource mapSource,
            RenderedExportConfig config,
            int x, int y, int w, int h) throws IOException {

        PixelClassificationImageServer classificationServer = null;
        ImageServer<BufferedImage> displayServer = null;
        MapLayer mapLayer = null;

        try {
            displayServer = resolveDisplayServer(imageData, baseServer, config);

            if (config.getRenderMode() == RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY
                    && classifier != null) {
                classificationServer = new PixelClassificationImageServer(imageData, classifier);
            } else if (config.getRenderMode() == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY
                    && mapSource != null) {
                mapLayer = mapSource.open(imageData);
            }

            String previewLabel = resolvePanelLabel(config, 0);
            return renderRegion(imageData, baseServer,
                    classificationServer, mapLayer, displayServer,
                    config, x, y, w, h, previewLabel);

        } catch (Exception e) {
            throw new IOException("Failed to render per-annotation preview", e);
        } finally {
            closeQuietly(displayServer, "preview");
            closeQuietly(classificationServer, "preview");
            closeQuietly(mapLayer, "preview");
        }
    }

    /**
     * Backward-compatible overload without density map builder parameter.
     */
    public static BufferedImage renderPreview(ImageData<BufferedImage> imageData,
                                              PixelClassifier classifier,
                                              RenderedExportConfig config,
                                              int maxDimension) throws IOException {
        return renderPreview(imageData, classifier, null, config, maxDimension);
    }

    /**
     * Shared rendering logic for classifier overlay compositing.
     */
    private static BufferedImage renderClassifierComposite(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            PixelClassificationImageServer classificationServer,
            ImageServer<BufferedImage> displayServer,
            RenderedExportConfig config,
            String panelLabel) throws Exception {
        return renderClassifierComposite(imageData, baseServer, classificationServer,
                displayServer, config, panelLabel, null);
    }

    private static BufferedImage renderClassifierComposite(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            PixelClassificationImageServer classificationServer,
            ImageServer<BufferedImage> displayServer,
            RenderedExportConfig config,
            String panelLabel,
            String entryName) throws Exception {

        double downsample = resolveEffectiveDownsample(config, baseServer);
        int outputWidth = (int) Math.ceil(baseServer.getWidth() / downsample);
        int outputHeight = (int) Math.ceil(baseServer.getHeight() / downsample);

        BufferedImage baseImage = readForRender(
                imageData, baseServer, displayServer, config,
                0, 0, baseServer.getWidth(), baseServer.getHeight(), downsample);

        RegionRequest classRequest = RegionRequest.createInstance(
                classificationServer.getPath(), downsample,
                0, 0, classificationServer.getWidth(), classificationServer.getHeight());
        BufferedImage classImage = classificationServer.readRegion(classRequest);

        BufferedImage result = new BufferedImage(
                baseImage.getWidth(), baseImage.getHeight(),
                BufferedImage.TYPE_INT_RGB);

        Graphics2D g2d = result.createGraphics();
        g2d.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        g2d.drawImage(baseImage, 0, 0, null);

        float opacity = (float) config.getOverlayOpacity();
        if (opacity > 0 && classImage != null) {
            g2d.setComposite(AlphaComposite.getInstance(
                    AlphaComposite.SRC_OVER, opacity));
            g2d.drawImage(classImage,
                    0, 0, baseImage.getWidth(), baseImage.getHeight(), null);
        }

        if (config.overlays().includeAnnotations() || config.overlays().includeDetections()) {
            g2d.setComposite(AlphaComposite.getInstance(
                    AlphaComposite.SRC_OVER, 1.0f));
            paintObjects(g2d, imageData, downsample, outputWidth, outputHeight,
                    config.overlays().includeAnnotations(), config.overlays().includeDetections(),
                    config.overlays().fillAnnotations(), config.overlays().showNames(),
                    notDrawnAsShape(config));
        }

        String infoText = config.infoLabel().show()
                ? resolveInfoLabelTemplate(config.infoLabel().text(), entryName, imageData, config)
                : null;
        drawTextOverlays(g2d, imageData, null, config,
                0, 0, baseServer.getWidth(), baseServer.getHeight(),
                baseImage.getWidth(), baseImage.getHeight(), downsample,
                panelLabel, infoText, TextRenderUtils.Backdrop.of(result), true);

        maybeDrawInset(g2d, result, config);

        g2d.dispose();
        return result;
    }

    /**
     * Shared rendering logic for object overlay compositing.
     */
    private static BufferedImage renderObjectComposite(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            ImageServer<BufferedImage> displayServer,
            RenderedExportConfig config,
            String panelLabel) throws Exception {
        return renderObjectComposite(imageData, baseServer, displayServer,
                config, panelLabel, null);
    }

    private static BufferedImage renderObjectComposite(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            ImageServer<BufferedImage> displayServer,
            RenderedExportConfig config,
            String panelLabel,
            String entryName) throws Exception {

        double downsample = resolveEffectiveDownsample(config, baseServer);
        int outputWidth = (int) Math.ceil(baseServer.getWidth() / downsample);
        int outputHeight = (int) Math.ceil(baseServer.getHeight() / downsample);

        BufferedImage baseImage = readForRender(
                imageData, baseServer, displayServer, config,
                0, 0, baseServer.getWidth(), baseServer.getHeight(), downsample);

        BufferedImage result = new BufferedImage(
                baseImage.getWidth(), baseImage.getHeight(),
                BufferedImage.TYPE_INT_RGB);

        Graphics2D g2d = result.createGraphics();
        g2d.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        g2d.drawImage(baseImage, 0, 0, null);

        float opacity = (float) config.getOverlayOpacity();
        if (opacity > 0) {
            g2d.setComposite(AlphaComposite.getInstance(
                    AlphaComposite.SRC_OVER, opacity));
            paintObjects(g2d, imageData, downsample, outputWidth, outputHeight,
                    config.overlays().includeAnnotations(), config.overlays().includeDetections(),
                    config.overlays().fillAnnotations(), config.overlays().showNames(),
                    notDrawnAsShape(config));
        }

        String infoText = config.infoLabel().show()
                ? resolveInfoLabelTemplate(config.infoLabel().text(), entryName, imageData, config)
                : null;
        drawTextOverlays(g2d, imageData, null, config,
                0, 0, baseServer.getWidth(), baseServer.getHeight(),
                baseImage.getWidth(), baseImage.getHeight(), downsample,
                panelLabel, infoText, TextRenderUtils.Backdrop.of(result), opacity > 0);

        maybeDrawInset(g2d, result, config);

        g2d.dispose();
        return result;
    }

    /**
     * Create an ImageDisplay with config-appropriate settings applied.
     * GLOBAL_MATCHED mode uses capturedDisplaySettings (same path as CURRENT_VIEWER).
     *
     * @return the configured ImageDisplay, or null for RAW mode or on failure
     */
    /**
     * Render the first visible channel as a split-channel panel preview --
     * applies the same per-channel decorations the real export uses (grayscale
     * conversion, color border, color-legend swatch, scale bar). Returns null
     * if no channels are visible (caller falls back to merge preview).
     */
    private static BufferedImage renderSplitChannelPreview(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            RenderedExportConfig config,
            int maxDimension) throws IOException {
        var display = resolveImageDisplay(imageData, config);
        if (display == null) {
            return null;
        }
        var channels = display.selectedChannels();
        if (channels == null || channels.isEmpty()) {
            return null;
        }
        double longestSide = Math.max(baseServer.getWidth(), baseServer.getHeight());
        double previewDownsample = Math.max(config.getDownsample(),
                longestSide / Math.max(1, maxDimension));

        var channel = channels.get(0);
        try {
            BufferedImage raw = baseServer.readRegion(RegionRequest.createInstance(
                    baseServer.getPath(), previewDownsample,
                    0, 0, baseServer.getWidth(), baseServer.getHeight()));
            BufferedImage result = renderSingleChannel(raw, channel,
                    config.splitChannel().grayscale());
            int channelColor = channelColor(channel);
            Graphics2D g2d = result.createGraphics();
            try {
                if (config.splitChannel().colorBorder()) {
                    drawChannelColorBorder(g2d, result.getWidth(), result.getHeight(),
                            channelColor);
                }
                if (wantChannelSwatch(config)) {
                    drawChannelColorLegend(g2d, result, channelColor,
                            channelLegendName(channel, baseServer), config);
                }
                maybeDrawScaleBar(g2d, imageData, config,
                        result.getWidth(), result.getHeight(), previewDownsample,
                        TextRenderUtils.Backdrop.of(result));
            } finally {
                g2d.dispose();
            }
            return result;
        } catch (Exception e) {
            logger.warn("Failed to render split-channel preview: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Render one channel the way the viewer shows it: the channel's own
     * min/max and color, or its min/max mapped to gray.
     */
    static BufferedImage renderSingleChannel(BufferedImage raw, ChannelDisplayInfo channel,
                                             boolean grayscale) {
        return ImageDisplay.applyTransforms(raw, null, List.of(channel),
                grayscale ? ChannelDisplayMode.GRAYSCALE : ChannelDisplayMode.COLOR);
    }

    /** The channel's display color as packed RGB, white if it has none. */
    static int channelColor(ChannelDisplayInfo channel) {
        Integer color = channel.getColor();
        return color == null ? 0xFFFFFF : color & 0xFFFFFF;
    }

    /**
     * The channel name for a legend: the server's channel name, without the
     * " (C1)" suffix QuPath adds to display names.
     */
    static String channelLegendName(ChannelDisplayInfo channel,
                                    ImageServer<BufferedImage> server) {
        if (channel instanceof DirectServerChannelInfo direct) {
            int c = direct.getChannel();
            if (c >= 0 && c < server.nChannels()) {
                String name = server.getChannel(c).getName();
                if (name != null && !name.isBlank()) {
                    return name;
                }
            }
        }
        return channel.getName();
    }

    /** Per-channel panels carry a swatch when either legend option is on. */
    private static boolean wantChannelSwatch(RenderedExportConfig config) {
        return config.splitChannel().colorLegend() || config.isShowChannelLegend();
    }

    /**
     * Read a region from the base server and colorize it through the live
     * {@link ImageDisplay} the way QuPath's viewer does.
     * <p>
     * Why this exists: {@code ChannelDisplayTransformServer.createColorTransformServer}
     * is designed for ML / pixel-export pipelines and returns a multi-band raw
     * raster for multi-channel input. Drawing that onto a {@code TYPE_INT_RGB}
     * target silently grayscales the merge -- the bug the user hit on a
     * 6-visible-channel multiplex. {@link ImageDisplay#applyTransforms} is the
     * viewer's own RGB compositor and produces the right colors.
     * <p>
     * When the export is in RAW mode ({@code displayServer == null}) or no
     * {@link ImageDisplay} can be resolved, returns the raw region unchanged.
     */
    static BufferedImage readForRender(ImageData<BufferedImage> imageData,
                                        ImageServer<BufferedImage> baseServer,
                                        ImageServer<BufferedImage> displayServer,
                                        RenderedExportConfig config,
                                        int x, int y, int w, int h,
                                        double downsample) throws IOException {
        RegionRequest request = RegionRequest.createInstance(
                baseServer.getPath(), downsample, x, y, w, h);
        BufferedImage raw = baseServer.readRegion(request);
        if (displayServer == null) {
            return raw;
        }
        ImageDisplay display = resolveImageDisplay(imageData, config);
        if (display == null) {
            return raw;
        }
        try {
            return ImageDisplay.applyTransforms(raw, null,
                    display.selectedChannels(),
                    display.displayMode().getValue());
        } catch (Exception e) {
            logger.warn("ImageDisplay.applyTransforms failed; using raw region: {}",
                    e.getMessage());
            return raw;
        }
    }

    static ImageDisplay resolveImageDisplay(ImageData<BufferedImage> imageData,
                                             RenderedExportConfig config) {
        var mode = config.getDisplaySettingsMode();
        if (mode == RenderedExportConfig.DisplaySettingsMode.RAW) {
            return null;
        }

        try {
            var display = ImageDisplay.create(imageData);

            if (mode == RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER
                    || mode == RenderedExportConfig.DisplaySettingsMode.SAVED_PRESET
                    || mode == RenderedExportConfig.DisplaySettingsMode.GLOBAL_MATCHED) {
                var settings = config.getCapturedDisplaySettings();
                if (settings != null) {
                    DisplaySettingUtils.applySettingsToDisplay(display, settings);
                } else {
                    logger.warn("No display settings available for mode {}; "
                            + "using per-image defaults", mode);
                }
            }
            // PER_IMAGE_SAVED: display already loaded from imageData properties

            return display;
        } catch (Exception e) {
            logger.warn("Failed to create ImageDisplay: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Resolve display settings and wrap the base server if needed.
     *
     * @return a wrapped server applying display settings, or null for RAW mode
     *         or if display settings cannot be applied
     */
    private static ImageServer<BufferedImage> resolveDisplayServer(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            RenderedExportConfig config) throws IOException {

        var mode = config.getDisplaySettingsMode();
        if (mode == RenderedExportConfig.DisplaySettingsMode.RAW) {
            return null;
        }

        try {
            var display = resolveImageDisplay(imageData, config);
            if (display == null) return null;

            var channels = display.selectedChannels();
            if (channels == null || channels.isEmpty()) {
                logger.warn("No visible channels after applying display settings; "
                        + "falling back to raw pixel data");
                return null;
            }

            return ChannelDisplayTransformServer.createColorTransformServer(
                    baseServer, channels);
        } catch (Exception e) {
            logger.warn("Failed to create display transform server, "
                    + "falling back to raw pixel data: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Draw a scale bar if enabled and the image has pixel calibration.
     * Uses the provided effective downsample (which may differ from config.getDownsample()
     * when DPI mode is active).
     */
    private static void maybeDrawScaleBar(Graphics2D g2d,
                                           ImageData<BufferedImage> imageData,
                                           RenderedExportConfig config,
                                           int w, int h,
                                           double effectiveDownsample,
                                           TextRenderUtils.Backdrop backdrop) {
        if (!config.scaleBar().show()) return;
        var cal = imageData.getServer().getPixelCalibration();
        if (!cal.hasPixelSizeMicrons()) {
            logger.warn("Scale bar skipped -- no pixel calibration");
            return;
        }
        double pxSize = cal.getAveragedPixelSizeMicrons() * effectiveDownsample;
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f));
        ScaleBarRenderer.drawScaleBar(g2d, w, h, pxSize,
                config.scaleBar().position(),
                config.scaleBar().colorAsAwt(),
                config.scaleBar().fontSize(),
                config.scaleBar().bold(),
                scaleBarBackground(config), backdrop, 0);
    }

    /** The scale bar's own box setting forces a box; otherwise it follows the text style. */
    static TextBackground scaleBarBackground(RenderedExportConfig config) {
        return config.scaleBar().backgroundBox()
                ? TextBackground.BOX : config.textStyle().background();
    }

    /**
     * Shared rendering logic for density map overlay compositing.
     */
    private static BufferedImage renderDensityMapComposite(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            MapLayer mapLayer,
            ImageServer<BufferedImage> displayServer,
            RenderedExportConfig config,
            String panelLabel) throws Exception {
        return renderDensityMapComposite(imageData, baseServer, mapLayer,
                displayServer, config, panelLabel, null);
    }

    private static BufferedImage renderDensityMapComposite(
            ImageData<BufferedImage> imageData,
            ImageServer<BufferedImage> baseServer,
            MapLayer mapLayer,
            ImageServer<BufferedImage> displayServer,
            RenderedExportConfig config,
            String panelLabel,
            String entryName) throws Exception {

        double downsample = resolveEffectiveDownsample(config, baseServer);
        int outputWidth = (int) Math.ceil(baseServer.getWidth() / downsample);
        int outputHeight = (int) Math.ceil(baseServer.getHeight() / downsample);

        // Read base image
        BufferedImage baseImage = readForRender(
                imageData, baseServer, displayServer, config,
                0, 0, baseServer.getWidth(), baseServer.getHeight(), downsample);

        // Draw the map over the whole image at the output's size
        BufferedImage colorized = paintMap(mapLayer, config,
                0, 0, baseServer.getWidth(), baseServer.getHeight(), downsample,
                baseImage.getWidth(), baseImage.getHeight());

        // Composite onto base
        BufferedImage result = new BufferedImage(
                baseImage.getWidth(), baseImage.getHeight(),
                BufferedImage.TYPE_INT_RGB);

        Graphics2D g2d = result.createGraphics();
        g2d.setRenderingHint(
                RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        g2d.drawImage(baseImage, 0, 0, null);

        float opacity = (float) config.getOverlayOpacity();
        if (opacity > 0) {
            g2d.setComposite(AlphaComposite.getInstance(
                    AlphaComposite.SRC_OVER, opacity));
            g2d.drawImage(colorized, 0, 0, null);
        }

        // Object overlays on top if requested
        if (config.overlays().includeAnnotations() || config.overlays().includeDetections()) {
            g2d.setComposite(AlphaComposite.getInstance(
                    AlphaComposite.SRC_OVER, 1.0f));
            paintObjects(g2d, imageData, downsample, outputWidth, outputHeight,
                    config.overlays().includeAnnotations(), config.overlays().includeDetections(),
                    config.overlays().fillAnnotations(), config.overlays().showNames(),
                    notDrawnAsShape(config));
        }

        String infoText = config.infoLabel().show()
                ? resolveInfoLabelTemplate(config.infoLabel().text(), entryName, imageData, config)
                : null;
        drawTextOverlays(g2d, imageData, mapLayer, config,
                0, 0, baseServer.getWidth(), baseServer.getHeight(),
                baseImage.getWidth(), baseImage.getHeight(), downsample,
                panelLabel, infoText, TextRenderUtils.Backdrop.of(result), true);

        maybeDrawInset(g2d, result, config);

        g2d.dispose();
        return result;
    }

    /**
     * Look up a ColorMap by name from QuPath's registered color maps.
     * Falls back to the first available map if the name is not found.
     */
    static ColorMaps.ColorMap resolveColorMap(String name) {
        Map<String, ColorMaps.ColorMap> maps = ColorMaps.getColorMaps();
        if (name != null && maps.containsKey(name)) {
            return maps.get(name);
        }
        // Try case-insensitive match
        for (var entry : maps.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        // Fallback to first available
        if (!maps.isEmpty()) {
            logger.warn("Colormap '{}' not found, using default", name);
            return maps.values().iterator().next();
        }
        throw new IllegalStateException("No color maps available");
    }

    /**
     * Draw a color scale bar if enabled in the config.
     */
    /**
     * Draw a map layer over a region at the output's size, in the configured colors and range.
     */
    private static BufferedImage paintMap(MapLayer mapLayer, RenderedExportConfig config,
                                          int x, int y, int w, int h, double downsample,
                                          int outW, int outH) throws IOException {
        double[] minMax = mapLayer.range(x, y, w, h, downsample, config.mapOverlay());
        return mapLayer.paint(x, y, w, h, downsample, outW, outH,
                resolveColorMap(config.overlays().colormapName()), minMax[0], minMax[1],
                config.mapOverlay().hideAtOrBelowMin());
    }

    /**
     * Draw a panel label if enabled in the config.
     */
    private static void maybeDrawPanelLabel(Graphics2D g2d,
                                             RenderedExportConfig config,
                                             String label, int w, int h,
                                             TextRenderUtils.Backdrop backdrop) {
        if (!config.panelLabel().show()) return;
        if (label == null || label.isEmpty()) return;
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f));
        PanelLabelRenderer.drawPanelLabel(g2d, w, h, label,
                config.panelLabel().position(),
                config.panelLabel().fontSize(),
                config.panelLabel().bold(),
                config.textStyle().colorOrNull(), config.textStyle().background(), backdrop);
    }

    /**
     * Resolve the panel label text from config and panel index.
     * If config has fixed text, use it. Otherwise auto-increment from index.
     */
    private static String resolvePanelLabel(RenderedExportConfig config, int panelIndex) {
        if (!config.panelLabel().show()) return null;
        String text = config.panelLabel().text();
        if (text != null && !text.isBlank()) {
            return text;
        }
        return PanelLabelRenderer.labelForIndex(panelIndex);
    }

    /**
     * Export split-channel panels: one image per visible channel plus a merged composite.
     * The merge panel includes all overlays; individual channel panels are bare images
     * with optional grayscale conversion, color border, and color legend swatch.
     *
     * @param imageData      the image data to export
     * @param classifier     the pixel classifier (null for non-CLASSIFIER modes)
     * @param mapSource      the map overlay source (null for non-DENSITY_MAP modes)
     * @param config         rendered export configuration with splitChannels enabled
     * @param entryName      the image entry name (used for filename generation)
     * @param panelIndex     zero-based index for auto-incrementing panel labels
     * @return the number of files exported (channels + 1 for merge)
     * @throws IOException if the export fails
     */
    public static int exportSplitChannels(ImageData<BufferedImage> imageData,
                                           PixelClassifier classifier,
                                           MapOverlaySource mapSource,
                                           RenderedExportConfig config,
                                           String entryName,
                                           int panelIndex) throws IOException {
        var baseServer = imageData.getServer();
        var display = resolveImageDisplay(imageData, config);
        if (display == null) {
            logger.warn("Cannot resolve display for split-channel export; skipping");
            return 0;
        }

        var channels = display.selectedChannels();
        if (channels == null || channels.isEmpty()) {
            logger.warn("No visible channels for split-channel export; skipping");
            return 0;
        }

        double downsample = resolveEffectiveDownsample(config, baseServer);
        File outDir = config.getOutputDirectory();
        int filesExported = 0;

        // Open the map first: an image without one is skipped, not exported bare
        MapLayer splitLayer = config.getRenderMode() == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY
                && mapSource != null ? mapSource.open(imageData) : null;

        // 1. Merge panel -- full composite with all channels + overlays
        try {
            var mergeServer = ChannelDisplayTransformServer.createColorTransformServer(
                    baseServer, channels);
            String mergeFilename = config.buildMergeFilename(entryName);
            File mergeFile = new File(outDir, mergeFilename);
            String panelLabel = resolvePanelLabel(config, panelIndex);

            // Render merge based on render mode (reuse existing composite methods)
            BufferedImage mergeImage;
            switch (config.getRenderMode()) {
                case CLASSIFIER_OVERLAY -> {
                    if (classifier != null && classifier.supportsImage(imageData)) {
                        var classServer = new PixelClassificationImageServer(imageData, classifier);
                        mergeImage = renderClassifierComposite(
                                imageData, baseServer, classServer, mergeServer, config, panelLabel);
                        closeQuietly(classServer, entryName);
                    } else {
                        mergeImage = renderObjectComposite(
                                imageData, baseServer, mergeServer, config, panelLabel);
                    }
                }
                case DENSITY_MAP_OVERLAY -> {
                    if (splitLayer != null) {
                        mergeImage = renderDensityMapComposite(
                                imageData, baseServer, splitLayer,
                                mergeServer, config, panelLabel);
                    } else {
                        mergeImage = renderObjectComposite(
                                imageData, baseServer, mergeServer, config, panelLabel);
                    }
                }
                default -> mergeImage = renderObjectComposite(
                        imageData, baseServer, mergeServer, config, panelLabel);
            }

            writePanelImage(mergeImage, mergeFile, config);
            logger.info("Exported merge: {}", mergeFile.getAbsolutePath());
            filesExported++;
            closeQuietly(mergeServer, entryName);
        } catch (Exception e) {
            logger.error("Failed to export merge panel for {}: {}", entryName, e.getMessage());
        } finally {
            closeQuietly(splitLayer, entryName);
        }

        // 2. Per-channel panels, each rendered through the viewer's own display
        //    transform so its min/max and color match what the viewer shows.
        BufferedImage raw;
        try {
            raw = baseServer.readRegion(RegionRequest.createInstance(
                    baseServer.getPath(), downsample,
                    0, 0, baseServer.getWidth(), baseServer.getHeight()));
        } catch (Exception e) {
            logger.error("Failed to read {} for split-channel export: {}", entryName, e.getMessage());
            return filesExported;
        }
        for (int ch = 0; ch < channels.size(); ch++) {
            var channel = channels.get(ch);
            try {
                BufferedImage result = renderSingleChannel(raw, channel,
                        config.splitChannel().grayscale());
                int channelColor = channelColor(channel);
                String legendName = channelLegendName(channel, baseServer);

                Graphics2D g2d = result.createGraphics();
                if (config.splitChannel().colorBorder()) {
                    drawChannelColorBorder(g2d, result.getWidth(), result.getHeight(),
                            channelColor);
                }
                if (wantChannelSwatch(config)) {
                    drawChannelColorLegend(g2d, result, channelColor, legendName, config);
                }
                maybeDrawScaleBar(g2d, imageData, config,
                        result.getWidth(), result.getHeight(), config.getDownsample(),
                        TextRenderUtils.Backdrop.of(result));
                g2d.dispose();

                String chName = channel.getName();
                String chFilename = config.buildSplitChannelFilename(entryName, ch, chName);
                File chFile = new File(outDir, chFilename);
                writePanelImage(result, chFile, config);
                logger.info("Exported channel {}: {}", chName, chFile.getAbsolutePath());
                filesExported++;
            } catch (Exception e) {
                logger.error("Failed to export channel {} for {}: {}",
                        ch, entryName, e.getMessage());
            }
        }

        return filesExported;
    }

    /**
     * Export deconvolved-stain panels: one image per stain (H, E, DAB, ...) on
     * a brightfield image with color deconvolution stains set on its
     * {@link ImageData}.
     * <p>
     * Brightfield equivalent of {@link #exportSplitChannels}. Decorations
     * (grayscale, colour border, colour-legend swatch, scale bar) mirror the
     * split-channel pipeline so the two outputs look like siblings on a panel
     * figure. The residual stain is skipped unless
     * {@link RenderedExportConfig.SplitStainsConfig#includeResidual()} is set.
     * <p>
     * The image must be brightfield with stains set; otherwise the export is
     * skipped (the caller logs and returns 0) -- {@code BatchExportTask}
     * surfaces this as a per-image warning rather than an error.
     *
     * @param imageData  the image data to export (must be brightfield with stains)
     * @param config     rendered export configuration with splitStains enabled
     * @param entryName  the image entry name (used for filename generation)
     * @param panelIndex zero-based index, currently unused but reserved for
     *                   future panel-label support per stain
     * @return the number of files exported (0 if the image has no stains)
     * @throws IOException if the export fails
     */
    public static int exportSplitStains(ImageData<BufferedImage> imageData,
                                         RenderedExportConfig config,
                                         String entryName,
                                         int panelIndex) throws IOException {
        ColorDeconvolutionStains stains = imageData.getColorDeconvolutionStains();
        if (stains == null) {
            logger.warn("Split-stains export skipped for {}: image has no stains set "
                    + "(only brightfield images with color deconvolution stains are supported)",
                    entryName);
            return 0;
        }

        var baseServer = imageData.getServer();
        double downsample = resolveEffectiveDownsample(config, baseServer);
        File outDir = config.getOutputDirectory();
        boolean includeResidual = config.splitStains().includeResidual();
        int filesExported = 0;

        for (int stainIdx = 1; stainIdx <= 3; stainIdx++) {
            StainVector stain = stains.getStain(stainIdx);
            if (stain == null) {
                continue;
            }
            if (stain.isResidual() && !includeResidual) {
                continue;
            }
            ImageServer<BufferedImage> stainServer = null;
            try {
                stainServer = new TransformedServerBuilder(baseServer)
                        .deconvolveStains(stains, stainIdx)
                        .build();

                RegionRequest request = RegionRequest.createInstance(
                        stainServer.getPath(), downsample,
                        0, 0, stainServer.getWidth(), stainServer.getHeight());
                BufferedImage stainImage = stainServer.readRegion(request);

                if (config.splitStains().grayscale()) {
                    stainImage = convertToGrayscale(stainImage);
                }

                BufferedImage result = new BufferedImage(
                        stainImage.getWidth(), stainImage.getHeight(),
                        BufferedImage.TYPE_INT_RGB);
                Graphics2D g2d = result.createGraphics();
                try {
                    g2d.drawImage(stainImage, 0, 0, null);

                    int packedColor = stain.getColor();
                    if (config.splitStains().colorBorder()) {
                        drawChannelColorBorder(g2d, result.getWidth(), result.getHeight(),
                                packedColor);
                    }
                    if (config.splitStains().colorLegend()) {
                        // Split-stains shares the split-channel legend position
                        // for consistency on the per-stain panel.
                        drawChannelColorLegend(g2d, result, packedColor, stain.getName(), config);
                    }
                    maybeDrawScaleBar(g2d, imageData, config,
                            result.getWidth(), result.getHeight(), config.getDownsample(),
                            TextRenderUtils.Backdrop.of(result));
                } finally {
                    g2d.dispose();
                }

                String stainFilename = config.buildSplitStainFilename(
                        entryName, stainIdx, stain.getName());
                File stainFile = new File(outDir, stainFilename);
                writePanelImage(result, stainFile, config);
                logger.info("Exported stain {} ({}): {}",
                        stainIdx, stain.getName(), stainFile.getAbsolutePath());
                filesExported++;
            } catch (Exception e) {
                logger.error("Failed to export stain {} for {}: {}",
                        stainIdx, entryName, e.getMessage());
            } finally {
                closeQuietly(stainServer, entryName);
            }
        }

        return filesExported;
    }

    /**
     * Convert a color image to grayscale while preserving dimensions.
     */
    private static BufferedImage convertToGrayscale(BufferedImage src) {
        var gray = new BufferedImage(src.getWidth(), src.getHeight(),
                BufferedImage.TYPE_BYTE_GRAY);
        var g = gray.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return gray;
    }

    /**
     * Draw a thin colored border around the image using the channel's pseudocolor.
     */
    private static void drawChannelColorBorder(Graphics2D g2d, int w, int h,
                                                int packedColor) {
        int r = (packedColor >> 16) & 0xFF;
        int g = (packedColor >> 8) & 0xFF;
        int b = packedColor & 0xFF;
        Color borderColor = new Color(r, g, b);

        int borderWidth = Math.max(2, Math.min(w, h) / 100);
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f));
        g2d.setColor(borderColor);
        g2d.setStroke(new BasicStroke(borderWidth));
        int half = borderWidth / 2;
        g2d.drawRect(half, half, w - borderWidth, h - borderWidth);
    }

    /**
     * Draw the swatch and name of the one channel or stain a split-channel file shows, in
     * the split-channel legend's corner.
     *
     * @param image the per-channel image being drawn on
     */
    private static void drawChannelColorLegend(Graphics2D g2d, BufferedImage image,
                                                int packedColor, String channelName,
                                                RenderedExportConfig config) {
        var entry = new LegendRenderer.Entry(channelName == null ? "" : channelName,
                packedColor & 0xFFFFFF, LegendRenderer.SwatchKind.FILL);
        var style = config.textStyle();
        LegendRenderer.drawCornerLegend(g2d, List.of(entry),
                config.splitChannel().colorLegendPosition(),
                image.getWidth(), image.getHeight(),
                style.background(), style.colorOrNull(), TextRenderUtils.Backdrop.of(image));
    }

    /**
     * Resolve effective downsample from config, using target DPI if set and
     * the image has pixel calibration.
     */
    private static double resolveEffectiveDownsample(RenderedExportConfig config,
                                                       ImageServer<BufferedImage> server) {
        if (config.getTargetDpi() > 0) {
            var cal = server.getPixelCalibration();
            if (cal.hasPixelSizeMicrons()) {
                return config.computeEffectiveDownsample(cal.getAveragedPixelSizeMicrons());
            }
        }
        return config.getDownsample();
    }

    /**
     * Resolve info label template placeholders with per-image values.
     */
    private static String resolveInfoLabelTemplate(String template, String entryName,
                                                     ImageData<BufferedImage> imageData,
                                                     RenderedExportConfig config) {
        if (template == null || template.isEmpty()) return null;

        String result = template;
        // The image's own name, not the output filename: entryName may carry a
        // prefix/suffix or have lost its extension. A project entry's server is
        // renamed to the entry name by readImageData().
        String imageName = imageData.getServerMetadata().getName();
        if (imageName == null || imageName.isBlank()) {
            imageName = entryName != null ? entryName : "";
        }
        result = result.replace("{imageName}", imageName);

        var server = imageData.getServer();
        var cal = server.getPixelCalibration();
        if (cal.hasPixelSizeMicrons()) {
            String pxSize = String.format("%.3f \u00B5m/px", cal.getAveragedPixelSizeMicrons());
            result = result.replace("{pixelSize}", pxSize);
        } else {
            result = result.replace("{pixelSize}", "uncalibrated");
        }

        result = result.replace("{date}",
                LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE));
        result = result.replace("{time}",
                LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));

        // Image dimensions
        result = result.replace("{width}", String.valueOf(server.getWidth()));
        result = result.replace("{height}", String.valueOf(server.getHeight()));

        // Classifier name
        String classifierName = config.overlays().classifierName();
        result = result.replace("{classifier}",
                classifierName != null ? classifierName : "");

        return result;
    }

    /**
     * Whether the whole image carries a channel/stain legend: asked for, or split channels
     * with a color legend, so the merge carries the legend the per-channel files do.
     */
    static boolean wantChannelLegend(RenderedExportConfig config) {
        return config.isShowChannelLegend()
                || (config.splitChannel().enabled() && config.splitChannel().colorLegend());
    }

    /**
     * Legend rows for the image's channels: the color deconvolution stains of a brightfield
     * image, otherwise the visible channels in their display colors.
     */
    static List<LegendRenderer.Entry> channelEntries(ImageData<BufferedImage> imageData,
                                                     RenderedExportConfig config) {
        var entries = new ArrayList<LegendRenderer.Entry>();
        var stains = imageData.getColorDeconvolutionStains();
        if (stains != null) {
            for (int i = 1; i <= 3; i++) {
                var stain = stains.getStain(i);
                if (stain != null && !stain.isResidual()) {
                    entries.add(new LegendRenderer.Entry(stain.getName(),
                            stain.getColor() & 0xFFFFFF, LegendRenderer.SwatchKind.FILL));
                }
            }
        }
        // Fluorescence: the visible channels, in the display's colors. (Matching
        // display names against server names never worked: QuPath appends
        // " (C1)" to display names, so no channel matched and no legend drew.)
        if (entries.isEmpty()) {
            ImageDisplay display = resolveImageDisplay(imageData, config);
            if (display != null && display.selectedChannels() != null) {
                for (var ch : display.selectedChannels()) {
                    if (ch != null) {
                        entries.add(new LegendRenderer.Entry(
                                channelLegendName(ch, imageData.getServer()),
                                channelColor(ch), LegendRenderer.SwatchKind.FILL));
                    }
                }
            }
        }
        return entries;
    }

    /**
     * Draw an info label if enabled in the config.
     */
    private static void maybeDrawInfoLabel(Graphics2D g2d,
                                            RenderedExportConfig config,
                                            String resolvedText, int w, int h,
                                            TextRenderUtils.Backdrop backdrop) {
        if (!config.infoLabel().show()) return;
        if (resolvedText == null || resolvedText.isEmpty()) return;
        g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1.0f));
        InfoLabelRenderer.drawInfoLabel(g2d, w, h, resolvedText,
                config.infoLabel().position(),
                config.infoLabel().fontSize(),
                config.infoLabel().bold(),
                config.textStyle().colorOrNull(), config.textStyle().background(), backdrop);
    }

    /**
     * Draw a magnified inset panel if enabled in the config.
     * Must be called after all other overlays, as the inset crops from the
     * composited result image.
     */
    private static void maybeDrawInset(Graphics2D g2d, BufferedImage result,
                                        RenderedExportConfig config) {
        if (!config.inset().show()) return;
        InsetRenderer.drawInset(g2d, result,
                config.inset().sourceX(), config.inset().sourceY(),
                config.inset().sourceW(), config.inset().sourceH(),
                config.inset().magnification(),
                config.inset().position(),
                config.inset().frameColorAsAwt(),
                config.inset().frameWidth(),
                config.inset().connectingLines());
    }

    private static void closeQuietly(AutoCloseable closeable, String context) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (Exception e) {
                logger.warn("Error closing resource for: {}", context, e);
            }
        }
    }

    /**
     * Paint object overlays onto a graphics context.
     * <p>
     * Whole-image counterpart to {@link #paintObjectsInRegion}; both bypass
     * QuPath's {@code HierarchyOverlay} for the same reason: it drops detections
     * when downsample > 1.0 unless a viewer-side {@code regionStore} tile cache
     * is provided, which we don't have in headless export. See GitHub #1.
     */
    private static void paintObjects(Graphics2D g2d,
                                     ImageData<BufferedImage> imageData,
                                     double downsample,
                                     int width, int height,
                                     boolean showAnnotations,
                                     boolean showDetections,
                                     boolean fillAnnotations,
                                     boolean showNames,
                                     Predicate<PathObject> drawnAsText) {
        try {
            var overlayOptions = new OverlayOptions();
            overlayOptions.setShowAnnotations(showAnnotations);
            overlayOptions.setShowDetections(showDetections);
            overlayOptions.setFillAnnotations(fillAnnotations);
            overlayOptions.setShowNames(showNames);

            var hierarchy = imageData.getHierarchy();
            var server = imageData.getServer();
            var region = ImageRegion.createInstance(
                    0, 0, server.getWidth(), server.getHeight(), 0, 0);
            var paintable = hierarchy.getObjectsForRegion(null, region, null).stream()
                    .filter(PathObject::hasROI)
                    .filter(o -> {
                        if (o.isAnnotation()) return showAnnotations && !drawnAsText.test(o);
                        if (o.isDetection()) return showDetections;
                        return false;
                    })
                    .toList();
            if (paintable.isEmpty()) {
                return;
            }

            var gCopy = (Graphics2D) g2d.create();
            try {
                gCopy.scale(1.0 / downsample, 1.0 / downsample);
                PathObjectPainter.paintSpecifiedObjects(
                        gCopy, paintOrder(paintable), overlayOptions, null, downsample);
            } finally {
                gCopy.dispose();
            }
        } catch (Exception e) {
            logger.warn("Failed to paint objects: {}", e.getMessage());
        }
    }
}
