package qupath.ext.quiet.export;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javafx.application.Platform;
import javafx.concurrent.Task;
import qupath.lib.classifiers.pixel.PixelClassifier;
import qupath.lib.display.settings.ImageDisplaySettings;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServer;
import qupath.lib.images.servers.PixelCalibration;
import qupath.lib.objects.PathObject;
import qupath.lib.plugins.workflow.DefaultScriptableWorkflowStep;
import qupath.lib.projects.ProjectImageEntry;

/**
 * Background JavaFX Task that exports selected project images based on
 * the chosen export category.
 * <p>
 * Reports progress (N of M images) and handles errors per-image,
 * continuing to process remaining images if one fails.
 */
public class BatchExportTask extends Task<ExportResult> {

    private static final Logger logger = LoggerFactory.getLogger(BatchExportTask.class);

    private final List<ProjectImageEntry<BufferedImage>> entries;
    private final ExportCategory category;
    private final RenderedExportConfig renderedConfig;
    private final MaskExportConfig maskConfig;
    private final RawExportConfig rawConfig;
    private final TiledExportConfig tiledConfig;
    private final ObjectCropConfig objectCropConfig;
    private final PanelExportConfig panelConfig;
    private final PixelClassifier classifier;
    private final MapOverlaySource mapSource;
    private final String workflowScript;
    private final boolean exportGeoJson;
    private final File outputDirectory;
    private final String filenamePrefix;
    private final String filenameSuffix;
    private boolean stripImageExtension;
    private List<String> projectImageNames;
    private final boolean channelsConsistent;

    private boolean hashSources;
    private final double viewerGamma;
    private final long startMillis = System.currentTimeMillis();
    private final List<ExportManifest.Entry> manifestEntries = new ArrayList<>();
    private RepresentativeRanking.Applied representativeSelection;
    private final Set<String> exportedIds = new LinkedHashSet<>();
    private OpenImages openImages = OpenImages.none();

    /** Effective config after optional GLOBAL_MATCHED pre-scan. */
    private RenderedExportConfig effectiveConfig;

    /** GLOBAL_MATCHED: one group per image kind, and each image's group settings by batch index. */
    private List<GlobalDisplayRangeScanner.MatchedGroup> matchedGroups = List.of();
    private final Map<Integer, ImageDisplaySettings> matchedSettings = new HashMap<>();

    /**
     * Create a batch export task for rendered exports.
     */
    public static BatchExportTask forRendered(List<ProjectImageEntry<BufferedImage>> entries,
                                              RenderedExportConfig config,
                                              PixelClassifier classifier,
                                              MapOverlaySource mapSource,
                                              String workflowScript,
                                              boolean exportGeoJson,
                                              String filenamePrefix,
                                              String filenameSuffix,
                                              boolean channelsConsistent) {
        return new BatchExportTask(entries, ExportCategory.RENDERED,
                config, null, null, null, null, null, classifier, mapSource,
                workflowScript, exportGeoJson, config.getOutputDirectory(),
                filenamePrefix, filenameSuffix, channelsConsistent);
    }

    /**
     * Create a batch export task for a panel / montage export. Panel mode
     * renders each selected image through a recipe and composes the results
     * into a single figure (one output file).
     *
     * @param classifier     the pixel classifier for a CLASSIFIER_OVERLAY
     *                       rendered recipe (null otherwise)
     * @param mapSource      the map overlay source for a DENSITY_MAP_OVERLAY
     *                       rendered recipe (null otherwise)
     */
    public static BatchExportTask forPanel(List<ProjectImageEntry<BufferedImage>> entries,
                                           PanelExportConfig config,
                                           PixelClassifier classifier,
                                           MapOverlaySource mapSource,
                                           String workflowScript) {
        return new BatchExportTask(entries, ExportCategory.PANEL,
                null, null, null, null, null, config, classifier, mapSource,
                workflowScript, false, config.getOutputDirectory(), "", "", true);
    }

    /**
     * Create a batch export task for mask exports.
     */
    public static BatchExportTask forMask(List<ProjectImageEntry<BufferedImage>> entries,
                                          MaskExportConfig config,
                                          String workflowScript,
                                          boolean exportGeoJson,
                                          String filenamePrefix,
                                          String filenameSuffix) {
        return new BatchExportTask(entries, ExportCategory.MASK,
                null, config, null, null, null, null, null, null, workflowScript,
                exportGeoJson, config.getOutputDirectory(), filenamePrefix, filenameSuffix, true);
    }

    /**
     * Create a batch export task for raw exports.
     */
    public static BatchExportTask forRaw(List<ProjectImageEntry<BufferedImage>> entries,
                                         RawExportConfig config,
                                         String workflowScript,
                                         boolean exportGeoJson,
                                         String filenamePrefix,
                                         String filenameSuffix,
                                         boolean channelsConsistent) {
        return new BatchExportTask(entries, ExportCategory.RAW,
                null, null, config, null, null, null, null, null, workflowScript,
                exportGeoJson, config.getOutputDirectory(), filenamePrefix, filenameSuffix,
                channelsConsistent);
    }

    /**
     * Create a batch export task for tiled exports.
     */
    public static BatchExportTask forTiled(List<ProjectImageEntry<BufferedImage>> entries,
                                           TiledExportConfig config,
                                           String workflowScript,
                                           boolean exportGeoJson,
                                           String filenamePrefix,
                                           String filenameSuffix) {
        return new BatchExportTask(entries, ExportCategory.TILED,
                null, null, null, config, null, null, null, null, workflowScript,
                exportGeoJson, config.getOutputDirectory(), filenamePrefix, filenameSuffix, true);
    }

    /**
     * Create a batch export task for object crop exports.
     */
    public static BatchExportTask forObjectCrops(List<ProjectImageEntry<BufferedImage>> entries,
                                                  ObjectCropConfig config,
                                                  String workflowScript,
                                                  boolean exportGeoJson,
                                                  String filenamePrefix,
                                                  String filenameSuffix,
                                                  boolean channelsConsistent) {
        return new BatchExportTask(entries, ExportCategory.OBJECT_CROPS,
                null, null, null, null, config, null, null, null, workflowScript,
                exportGeoJson, config.getOutputDirectory(), filenamePrefix, filenameSuffix,
                channelsConsistent);
    }

    private BatchExportTask(List<ProjectImageEntry<BufferedImage>> entries,
                            ExportCategory category,
                            RenderedExportConfig renderedConfig,
                            MaskExportConfig maskConfig,
                            RawExportConfig rawConfig,
                            TiledExportConfig tiledConfig,
                            ObjectCropConfig objectCropConfig,
                            PanelExportConfig panelConfig,
                            PixelClassifier classifier,
                            MapOverlaySource mapSource,
                            String workflowScript,
                            boolean exportGeoJson,
                            File outputDirectory,
                            String filenamePrefix,
                            String filenameSuffix,
                            boolean channelsConsistent) {
        this.entries = List.copyOf(entries);
        this.category = category;
        this.renderedConfig = renderedConfig;
        this.maskConfig = maskConfig;
        this.rawConfig = rawConfig;
        this.tiledConfig = tiledConfig;
        this.objectCropConfig = objectCropConfig;
        this.panelConfig = panelConfig;
        this.classifier = classifier;
        this.mapSource = mapSource;
        this.workflowScript = workflowScript;
        this.exportGeoJson = exportGeoJson;
        this.outputDirectory = outputDirectory;
        this.filenamePrefix = filenamePrefix != null ? filenamePrefix : "";
        this.filenameSuffix = filenameSuffix != null ? filenameSuffix : "";
        this.channelsConsistent = channelsConsistent;
        this.viewerGamma = ExportRecorder.readViewerGamma();
    }

    /**
     * Record the SHA-256 of each local source file in the export manifest (Rendered and
     * Panel exports). Must be set before the task starts.
     *
     * @param hash true to hash every source file once
     */
    public void setHashSources(boolean hash) {
        this.hashSources = hash;
    }

    /**
     * Name the images that are open in a viewer. Each is exported from the viewer's image
     * data, with its unsaved changes, and its workflow step is added there without saving.
     * Must be set before the task starts; without it every image is read from its saved data.
     *
     * @param openImages the open images, captured on the JavaFX thread
     */
    public void setOpenImages(OpenImages openImages) {
        this.openImages = openImages == null ? OpenImages.none() : openImages;
    }

    /**
     * Name outputs after the image name without its source file extension.
     * Must be set before the task starts.
     *
     * @param strip             true to drop extensions such as {@code .tif} or {@code .ome.tif}
     * @param projectImageNames every image name in the project, used to keep the
     *                          extension on names that would otherwise collide
     */
    public void setStripImageExtension(boolean strip, List<String> projectImageNames) {
        this.stripImageExtension = strip;
        this.projectImageNames = projectImageNames == null ? null : List.copyOf(projectImageNames);
    }

    /**
     * Record a representative-image suggestion applied before this export: the task writes
     * {@value RepresentativeRanking#FILE_NAME} beside the info file and states in the methods
     * text how the images were chosen. Must be set before the task starts.
     *
     * @param applied the applied suggestion; null if none was applied
     */
    public void setRepresentativeSelection(RepresentativeRanking.Applied applied) {
        this.representativeSelection = applied;
    }

    @Override
    protected ExportResult call() throws Exception {
        // Panel / Montage mode: render every image through a recipe, compose
        // once, write once. Structurally distinct from the per-image loop.
        if (category == ExportCategory.PANEL) {
            return runPanelExport();
        }

        int total = entries.size();
        int succeeded = 0;
        int failed = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        // Resolve effective config (may pre-scan for GLOBAL_MATCHED)
        effectiveConfig = renderedConfig;
        if (renderedConfig != null && category == ExportCategory.RENDERED
                && renderedConfig.getDisplaySettingsMode()
                    == RenderedExportConfig.DisplaySettingsMode.GLOBAL_MATCHED) {
            updateMessage("Scanning images for display range matching...");
            matchedGroups = GlobalDisplayRangeScanner.computeGroupedRanges(
                    entries, renderedConfig.getMatchedDisplayPercentile(), 32.0,
                    (i, t) -> {
                        updateMessage(String.format(
                                "Scanning %d of %d for display ranges...", i + 1, t));
                        updateProgress(i, t + total);
                    });
            for (var group : matchedGroups) {
                var settings = GlobalDisplayRangeScanner.buildDisplaySettings(
                        group.ranges(), entries.get(group.indices().get(0)));
                if (settings == null) continue;
                for (int index : group.indices()) {
                    matchedSettings.put(index, settings);
                }
                if (effectiveConfig == renderedConfig) {
                    // The first kind's settings stand in wherever one setting is needed
                    effectiveConfig = RenderedExportConfig.Builder.from(renderedConfig)
                            .capturedDisplaySettings(settings)
                            .build();
                }
            }
        }

        // One map color range for every image (SHARED range mode)
        if (effectiveConfig != null && category == ExportCategory.RENDERED) {
            effectiveConfig = MapRangeScanner.resolve(entries, mapSource, effectiveConfig,
                    (i, t) -> {
                        updateMessage(String.format(
                                "Scanning map %d of %d for the shared range...", i + 1, t));
                        updateProgress(i, t + total);
                    },
                    this::isCancelled);
            var map = effectiveConfig.mapOverlay();
            if (map.rangeResolved()) {
                logger.info("Map overlay range for all images: {} to {}",
                        map.rangeMin(), map.rangeMax());
            }
        }

        // Metadata tracking
        Map<String, ExportMetadataWriter.ChannelGroup> channelGroups = new LinkedHashMap<>();
        PixelCalibration firstCalibration = null;

        List<String> baseNames = ImageNames.baseNames(
                entries.stream().map(e -> e.getImageName()).toList(), projectImageNames, stripImageExtension);

        for (int i = 0; i < total; i++) {
            if (isCancelled()) {
                logger.info("Export cancelled by user after {} of {} images", i, total);
                break;
            }

            var entry = entries.get(i);
            String entryName = filenamePrefix + baseNames.get(i) + filenameSuffix;

            updateMessage(String.format("Exporting %d of %d: %s", i + 1, total, entryName));
            updateProgress(i, total);

            ImageData<BufferedImage> imageData = null;
            ImageData<BufferedImage> openData = openImages.get(entry);
            try {
                if (openData != null) {
                    imageData = openData;
                    logger.info("Exporting {} from the viewer (open image, unsaved changes included)", entryName);
                } else {
                    imageData = entry.readImageData();
                }

                // Skip images without matching classifications (mask export)
                if (category == ExportCategory.MASK && maskConfig != null
                        && maskConfig.isSkipEmptyImages()
                        && !maskConfig.getSelectedClassifications().isEmpty()) {
                    if (!hasMatchingClassifications(imageData, maskConfig)) {
                        skipped++;
                        logger.info("Skipping {}: no objects with selected classifications", entryName);
                        continue;
                    }
                }

                switch (category) {
                    case RENDERED -> exportRendered(imageData, entryName, i);
                    case MASK -> MaskImageExporter.exportMask(imageData, maskConfig, entryName);
                    case RAW -> RawImageExporter.exportRaw(imageData, rawConfig, entryName);
                    case TILED -> TiledImageExporter.exportTiled(imageData, tiledConfig, entryName);
                    case OBJECT_CROPS -> ObjectCropExporter.exportObjectCrops(
                            imageData, objectCropConfig, entryName);
                    case PANEL -> throw new IllegalStateException(
                            "Panel export does not use the per-image loop");
                }

                // GeoJSON export (orthogonal to image export)
                if (exportGeoJson && outputDirectory != null) {
                    try {
                        GeoJsonExporter.exportGeoJson(imageData, outputDirectory, entryName);
                    } catch (Exception ge) {
                        logger.warn("GeoJSON export failed for {}: {}", entryName, ge.getMessage());
                    }
                }
                succeeded++;
                exportedIds.add(entry.getID());

                if (category == ExportCategory.RENDERED) {
                    updateMessage(String.format("Recording %d of %d: %s", i + 1, total, entryName));
                    recordRendered(imageData, entryName, entry.getImageName(), i);
                }

                // Track channel info for metadata sidecar
                trackChannelGroup(channelGroups, imageData, entryName, matchedSettings.get(i));
                if (firstCalibration == null) {
                    firstCalibration = imageData.getServer().getPixelCalibration();
                }

                // Add workflow step if configured
                if (shouldAddWorkflow() && workflowScript != null) {
                    addWorkflowStep(imageData, entry);
                }

            } catch (IllegalArgumentException e) {
                // Classifier doesn't support image - skip
                skipped++;
                String msg = entryName + ": " + e.getMessage();
                errors.add(msg);
                logger.warn("Skipping {}: {}", entryName, e.getMessage());
            } catch (Exception e) {
                failed++;
                String errorMsg = entryName + ": " + e.getMessage();
                errors.add(errorMsg);
                logger.error("Failed to export image: {}", entryName, e);
            } finally {
                // The viewer's image data stays open
                if (openData == null) {
                    OpenImages.close(imageData, entryName);
                }
            }
        }

        // Write metadata sidecar file
        if (succeeded > 0) {
            writeMetadataSidecar(channelGroups, firstCalibration);
            writeSelectionRecord(outputDirectory);
        }

        updateProgress(total, total);
        updateMessage("Export complete");

        return new ExportResult(succeeded, failed, skipped, errors);
    }

    /**
     * Run the panel / montage export: a two-phase render-then-compose flow.
     * Progress is reported as "Rendering panel k of N" then "Composing figure".
     */
    private ExportResult runPanelExport() throws Exception {
        var listener = new PanelImageExporter.ProgressListener() {
            @Override
            public void onProgress(int current, int total, String message) {
                updateMessage(message);
                if (total > 0) {
                    updateProgress(current, total);
                }
            }
        };
        PanelImageExporter.CancelCheck cancel = this::isCancelled;
        try {
            var result = PanelImageExporter.exportPanel(entries, panelConfig,
                    classifier, mapSource, listener, cancel, openImages);
            updateProgress(1, 1);
            updateMessage("Panel export complete");
            // Write the provenance sidecar next to the composed figure so the
            // figure can be traced back to its inputs and recipe.
            manifestEntries.addAll(result.getManifestEntries());
            for (int index : result.getPlacedEntryIndices()) {
                exportedIds.add(entries.get(index).getID());
            }
            File figureDir = result.getOutputFile() == null ? null
                    : result.getOutputFile().getParentFile();
            writeManifest(figureDir);
            writeSelectionRecord(figureDir);
            ExportMetadataWriter.writePanelInfo(panelConfig, entries,
                    result.getOutputFile(), result.getFigureWidth(),
                    result.getFigureHeight(), result.getComposedCells(),
                    result.getSkipped(), result.getRecordLines(),
                    methodsLines(() -> MethodsText.forPanel(panelConfig,
                            result.getManifestEntries(), methodsContext(),
                            result.getCommonScale(), selectionSentence())));
            // Record the panel export as a workflow step on every source image.
            if (workflowScript != null && !entries.isEmpty()) {
                addPanelWorkflowStep();
            }
            return new ExportResult(result.getComposedCells(), 0,
                    result.getSkipped(), result.getErrors(), result.getSummary());
        } catch (java.io.IOException e) {
            if ("cancelled".equals(e.getMessage())) {
                logger.info("Panel export cancelled by user");
                return new ExportResult(0, 0, 0, List.of(), "Export cancelled.");
            }
            throw e;
        }
    }

    /**
     * Record the panel export as a workflow step on every source image, so a
     * reviewer looking at any one slide sees it was used in a figure.
     */
    private void addPanelWorkflowStep() {
        for (var entry : entries) {
            ImageData<BufferedImage> openData = openImages.live(entry);
            if (openData != null) {
                addStepToOpenImage(openData, "Panel / Montage Export", entry.getImageName());
                continue;
            }
            ImageData<BufferedImage> imageData = null;
            try {
                imageData = entry.readImageData();
                imageData.getHistoryWorkflow().addStep(
                        new DefaultScriptableWorkflowStep("Panel / Montage Export",
                                workflowScript));
                entry.saveImageData(imageData);
            } catch (Exception e) {
                logger.warn("Failed to add panel workflow step for {}: {}",
                        entry.getImageName(), e.getMessage());
            } finally {
                if (imageData != null) {
                    try {
                        imageData.getServer().close();
                    } catch (Exception ignored) {
                        // best effort
                    }
                }
            }
        }
    }

    /** The configuration image {@code index} is rendered with. */
    private RenderedExportConfig renderConfigFor(int index) {
        var config = effectiveConfig != null ? effectiveConfig : renderedConfig;
        var matched = matchedSettings.get(index);
        if (matched != null && matched != config.getCapturedDisplaySettings()) {
            config = RenderedExportConfig.Builder.from(config).capturedDisplaySettings(matched).build();
        }
        return config;
    }

    /** Add the manifest entries of one rendered image; failures are logged, never thrown. */
    private void recordRendered(ImageData<BufferedImage> imageData, String entryName,
                                String imageName, int index) {
        try {
            manifestEntries.addAll(ExportRecorder.renderedEntries(imageData,
                    renderConfigFor(index), entryName, imageName, viewerGamma, true, startMillis));
        } catch (Exception e) {
            logger.warn("Could not record {} for the export manifest: {}", entryName, e.getMessage());
        }
    }

    private void exportRendered(ImageData<BufferedImage> imageData, String entryName,
                                int panelIndex) throws Exception {
        var config = renderConfigFor(panelIndex);

        // Split-channel dispatch
        if (config.splitChannel().enabled()) {
            RenderedImageExporter.exportSplitChannels(
                    imageData, classifier, mapSource, config, entryName, panelIndex);
            return;
        }

        // Split-stains (color deconvolution) dispatch.
        // The UI keeps split-stains and split-channels mutually exclusive, but
        // if both are somehow enabled the split-channel branch above wins.
        if (config.splitStains().enabled()) {
            RenderedImageExporter.exportSplitStains(
                    imageData, config, entryName, panelIndex);
            return;
        }

        if (config.getRegionType() == RenderedExportConfig.RegionType.ALL_ANNOTATIONS) {
            RenderedImageExporter.exportPerAnnotation(
                    imageData, classifier, mapSource, config, entryName, panelIndex);
        } else {
            switch (config.getRenderMode()) {
                case OBJECT_OVERLAY, NONE ->
                    RenderedImageExporter.exportWithObjectOverlay(
                            imageData, config, entryName, panelIndex);
                case DENSITY_MAP_OVERLAY ->
                    RenderedImageExporter.exportWithDensityMap(
                            imageData, mapSource, config, entryName, panelIndex);
                case CLASSIFIER_OVERLAY -> {
                    if (!classifier.supportsImage(imageData)) {
                        throw new IllegalArgumentException(
                                "Classifier does not support image: " + entryName);
                    }
                    RenderedImageExporter.exportWithClassifier(
                            imageData, classifier, config, entryName, panelIndex);
                }
            }
        }
    }

    /**
     * Compute a signature string for an image's channel configuration.
     * Used for channel consistency validation across images.
     */
    public static String channelSignature(ImageServer<?> server) {
        var channels = server.getMetadata().getChannels();
        var sb = new StringBuilder();
        for (var ch : channels) {
            sb.append(ch.getName()).append('|')
              .append(Integer.toHexString(ch.getColor())).append(',');
        }
        return sb.toString();
    }

    /**
     * Track channel group information for the metadata sidecar.
     */
    private void trackChannelGroup(Map<String, ExportMetadataWriter.ChannelGroup> groups,
                                    ImageData<BufferedImage> imageData,
                                    String entryName,
                                    ImageDisplaySettings displaySettings) {
        try {
            var server = imageData.getServer();
            // Images matched separately are reported separately
            String sig = channelSignature(server)
                    + (displaySettings == null ? "" : "#" + System.identityHashCode(displaySettings));
            var group = groups.get(sig);
            if (group == null) {
                var channels = List.copyOf(server.getMetadata().getChannels());
                var stains = imageData.getColorDeconvolutionStains();
                var cal = server.getPixelCalibration();
                var filenames = new ArrayList<String>();
                // Compute the exported filename using the appropriate config
                String exportedName = switch (category) {
                    case RENDERED -> renderedConfig.buildOutputFilename(entryName);
                    case MASK -> maskConfig.buildOutputFilename(entryName);
                    case RAW -> rawConfig.buildOutputFilename(entryName);
                    case TILED -> tiledConfig.buildOutputFilename(entryName);
                    case OBJECT_CROPS -> objectCropConfig.buildOutputFilename(entryName);
                    case PANEL -> entryName;
                };
                filenames.add(exportedName);
                groups.put(sig, new ExportMetadataWriter.ChannelGroup(
                        channels, imageData.getImageType(), stains, cal, filenames, displaySettings));
            } else {
                String exportedName = switch (category) {
                    case RENDERED -> renderedConfig.buildOutputFilename(entryName);
                    case MASK -> maskConfig.buildOutputFilename(entryName);
                    case RAW -> rawConfig.buildOutputFilename(entryName);
                    case TILED -> tiledConfig.buildOutputFilename(entryName);
                    case OBJECT_CROPS -> objectCropConfig.buildOutputFilename(entryName);
                    case PANEL -> entryName;
                };
                group.filenames().add(exportedName);
            }
        } catch (Exception e) {
            logger.debug("Failed to track channel group for {}: {}", entryName, e.getMessage());
        }
    }

    /**
     * Write the metadata sidecar file appropriate for the export category.
     */
    private void writeMetadataSidecar(Map<String, ExportMetadataWriter.ChannelGroup> channelGroups,
                                       PixelCalibration firstCalibration) {
        try {
            switch (category) {
                case MASK -> ExportMetadataWriter.writeMaskLegend(
                        maskConfig, firstCalibration,
                        maskConfig.getDownsample(), outputDirectory);
                case RENDERED -> {
                    var config = effectiveConfig != null ? effectiveConfig : renderedConfig;
                    boolean manifest = writeManifest(outputDirectory);
                    ExportMetadataWriter.writeExportInfo(
                            List.copyOf(channelGroups.values()),
                            renderedConfig.getDownsample(), category, config,
                            null, outputDirectory,
                            channelsConsistent,
                            ExportMetadataWriter.scalingLines(config, viewerGamma, manifest),
                            methodsLines(() -> MethodsText.forRendered(config,
                                    manifestEntries, methodsContext(), selectionSentence())));
                }
                case RAW -> ExportMetadataWriter.writeExportInfo(
                        List.copyOf(channelGroups.values()),
                        rawConfig.getDownsample(), category,
                        null, null, outputDirectory,
                        channelsConsistent);
                case TILED -> ExportMetadataWriter.writeExportInfo(
                        List.copyOf(channelGroups.values()),
                        tiledConfig.getDownsample(), category,
                        null, tiledConfig, outputDirectory,
                        channelsConsistent);
                case OBJECT_CROPS -> ExportMetadataWriter.writeExportInfo(
                        List.copyOf(channelGroups.values()),
                        objectCropConfig.getDownsample(), category,
                        null, null, outputDirectory,
                        channelsConsistent);
                case PANEL -> {
                    // Panel mode does not use the per-image sidecar path.
                }
            }
        } catch (Exception e) {
            logger.warn("Failed to write metadata sidecar file: {}", e.getMessage());
        }
    }

    /** How the images were chosen, for the methods text; null when no suggestion was applied. */
    private String selectionSentence() {
        if (representativeSelection == null) {
            return null;
        }
        var handed = new LinkedHashSet<String>();
        for (var entry : entries) {
            handed.add(entry.getID());
        }
        return MethodsText.selectionSentence(representativeSelection, handed, exportedIds);
    }

    /** Write selection.csv in {@code dir} when a suggestion was applied; failures are logged. */
    private void writeSelectionRecord(File dir) {
        if (representativeSelection == null || dir == null) {
            return;
        }
        try {
            File file = RepresentativeRanking.writeRecord(dir, representativeSelection, exportedIds);
            logger.info("Wrote representative-image record: {}", file.getAbsolutePath());
        } catch (Exception e) {
            logger.warn("Failed to write {}: {}", RepresentativeRanking.FILE_NAME, e.getMessage());
        }
    }

    /** Versions and viewer gamma for the methods text. */
    private MethodsText.Context methodsContext() {
        return new MethodsText.Context(qupath.lib.common.GeneralTools.getVersion(),
                qupath.ext.quiet.QuietExtension.QUIET_VERSION, viewerGamma);
    }

    /** The methods block, or nothing if it cannot be built. */
    private static List<String> methodsLines(java.util.function.Supplier<List<String>> builder) {
        try {
            return builder.get();
        } catch (Exception e) {
            logger.warn("Could not write the suggested methods text: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * Write export_manifest.csv in {@code dir}, hashing the sources first when asked.
     *
     * @return true if the manifest was written
     */
    private boolean writeManifest(File dir) {
        if (dir == null || manifestEntries.isEmpty()) {
            return false;
        }
        try {
            Map<String, String> hashes = Map.of();
            if (hashSources) {
                hashes = ExportManifest.hashSources(manifestEntries, this::updateMessage,
                        this::isCancelled);
            }
            updateMessage("Writing " + ExportManifest.FILE_NAME);
            ExportManifest.write(new File(dir, ExportManifest.FILE_NAME), manifestEntries, hashes);
            return true;
        } catch (Exception e) {
            logger.warn("Failed to write the export manifest: {}", e.getMessage());
            return false;
        }
    }

    private boolean shouldAddWorkflow() {
        return switch (category) {
            case RENDERED -> renderedConfig != null && renderedConfig.isAddToWorkflow();
            case MASK -> maskConfig != null && maskConfig.isAddToWorkflow();
            case RAW -> rawConfig != null && rawConfig.isAddToWorkflow();
            case TILED -> tiledConfig != null && tiledConfig.isAddToWorkflow();
            case OBJECT_CROPS -> objectCropConfig != null && objectCropConfig.isAddToWorkflow();
            case PANEL -> false;
        };
    }

    private void addWorkflowStep(ImageData<BufferedImage> imageData,
                                 ProjectImageEntry<BufferedImage> entry) {
        try {
            String stepName = switch (category) {
                case RENDERED -> switch (renderedConfig.getRenderMode()) {
                    case OBJECT_OVERLAY -> "Object Overlay Export";
                    case DENSITY_MAP_OVERLAY -> "Density Map Export";
                    case CLASSIFIER_OVERLAY -> "Classifier Export";
                    case NONE -> "Rendered Image Export";
                };
                case MASK -> "Mask Export";
                case RAW -> "Raw Image Export";
                case TILED -> "Tiled Export";
                case OBJECT_CROPS -> "Object Crop Export";
                case PANEL -> "Panel / Montage Export";
            };
            ImageData<BufferedImage> liveData = openImages.live(entry);
            if (liveData != null) {
                // Also when the saved copy was exported: a step saved behind the viewer is lost
                // the next time the viewer's image is saved.
                addStepToOpenImage(liveData, stepName, entry.getImageName());
                return;
            }
            imageData.getHistoryWorkflow().addStep(
                    new DefaultScriptableWorkflowStep(stepName, workflowScript));
            entry.saveImageData(imageData);
            logger.debug("Added workflow step for: {}", entry.getImageName());
        } catch (Exception e) {
            logger.warn("Failed to add workflow step for: {}", entry.getImageName(), e);
        }
    }

    /**
     * Add the export step to an image that is open in a viewer, on the JavaFX thread, and
     * leave saving it to the user.
     *
     * @param imageData the viewer's image data
     * @param stepName  the step name
     * @param imageName the image name for the log
     */
    private void addStepToOpenImage(ImageData<BufferedImage> imageData, String stepName, String imageName) {
        var step = new DefaultScriptableWorkflowStep(stepName, workflowScript);
        Platform.runLater(() -> {
            imageData.getHistoryWorkflow().addStep(step);
            logger.info("Added the workflow step to the open image {}; it is saved when the image is saved",
                    imageName);
        });
    }

    /**
     * Check whether an image contains any objects matching the mask config's
     * selected classifications, using the configured object source.
     */
    private static boolean hasMatchingClassifications(ImageData<BufferedImage> imageData,
                                                       MaskExportConfig config) {
        var hierarchy = imageData.getHierarchy();
        Collection<? extends PathObject> objects = switch (config.getObjectSource()) {
            case ANNOTATIONS -> hierarchy.getAnnotationObjects();
            case DETECTIONS -> hierarchy.getDetectionObjects();
            case CELLS -> hierarchy.getCellObjects();
        };
        Set<String> classSet = new HashSet<>(config.getSelectedClassifications());
        return objects.stream().anyMatch(obj ->
                obj.getPathClass() != null && classSet.contains(obj.getPathClass().toString()));
    }
}
