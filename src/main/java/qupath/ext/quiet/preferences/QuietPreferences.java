package qupath.ext.quiet.preferences;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.StringProperty;
import qupath.ext.quiet.export.ExportCategory;
import qupath.lib.gui.prefs.PathPrefs;

/**
 * Persistent preferences for the QuIET extension.
 * <p>
 * All settings are automatically persisted across QuPath sessions using
 * QuPath's preference system. Values are restored when the extension loads.
 */
public class QuietPreferences {

    private static final String PREFIX = "quiet.";

    // --- Global preferences ---

    private static final StringProperty lastCategory =
            PathPrefs.createPersistentPreference(PREFIX + "lastCategory", "RENDERED");

    private static final BooleanProperty addToWorkflow =
            PathPrefs.createPersistentPreference(PREFIX + "addToWorkflow", true);

    private static final BooleanProperty exportGeoJson =
            PathPrefs.createPersistentPreference(PREFIX + "exportGeoJson", false);

    private static final BooleanProperty hashSourceFiles =
            PathPrefs.createPersistentPreference(PREFIX + "hashSourceFiles", false);

    private static final BooleanProperty simpleMode =
            PathPrefs.createPersistentPreference(PREFIX + "simpleMode", true);

    private static final DoubleProperty wizardWidth =
            PathPrefs.createPersistentPreference(PREFIX + "wizardWidth", 750.0);

    private static final DoubleProperty wizardHeight =
            PathPrefs.createPersistentPreference(PREFIX + "wizardHeight", 700.0);

    private static final StringProperty filenamePrefix =
            PathPrefs.createPersistentPreference(PREFIX + "filenamePrefix", "");

    private static final StringProperty filenameSuffix =
            PathPrefs.createPersistentPreference(PREFIX + "filenameSuffix", "");
    private static final BooleanProperty stripImageExtension =
            PathPrefs.createPersistentPreference(PREFIX + "stripImageExtension", true);

    // --- Rendered export preferences ---

    private static final StringProperty renderedMode =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.mode", "NONE");

    private static final StringProperty renderedClassifierName =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.classifierName", "");

    private static final DoubleProperty renderedOpacity =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.opacity", 0.5);

    private static final DoubleProperty renderedDownsample =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.downsample", 4.0);

    private static final StringProperty renderedFormat =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.format", "PNG");

    private static final BooleanProperty renderedIncludeAnnotations =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.includeAnnotations", false);

    private static final BooleanProperty renderedIncludeDetections =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.includeDetections", true);

    private static final BooleanProperty renderedFillAnnotations =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.fillAnnotations", false);

    private static final BooleanProperty renderedShowNames =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.showNames", false);

    private static final StringProperty renderedAnnotationTextClass =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.annotationTextClass", "");

    private static final IntegerProperty renderedAnnotationTextFontSize =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.annotationTextFontSize", 0);

    private static final StringProperty renderedDisplayMode =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.displayMode", "PER_IMAGE_SAVED");

    private static final StringProperty renderedDisplayPresetName =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.displayPresetName", "");

    private static final BooleanProperty renderedShowScaleBar =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.showScaleBar", false);

    private static final StringProperty renderedScaleBarPosition =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.scaleBarPosition", "LOWER_RIGHT");

    private static final StringProperty renderedScaleBarColor =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.scaleBarColor", "#FFFFFF");

    private static final IntegerProperty renderedScaleBarFontSize =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.scaleBarFontSize", 0);

    private static final BooleanProperty renderedScaleBarBold =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.scaleBarBold", true);

    private static final BooleanProperty renderedScaleBarBackgroundBox =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.scaleBarBackgroundBox", false);

    private static final BooleanProperty renderedShowChannelLegend =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.showChannelLegend", false);

    private static final BooleanProperty renderedShowObjectLegend =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.showObjectLegend", false);

    private static final StringProperty renderedLegendPosition =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.legendPosition", "UPPER_LEFT");

    /** OUTLINE, BOX or AUTO. */
    private static final StringProperty renderedTextBackground =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.textBackground", "AUTO");

    /** {@code #RRGGBB}, or blank for Auto. */
    private static final StringProperty renderedTextColor =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.textColor", "");

    // --- Rendered region type preferences ---

    private static final StringProperty renderedRegionType =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.regionType", "WHOLE_IMAGE");

    private static final IntegerProperty renderedPadding =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.padding", 0);

    // --- Rendered density map preferences ---

    private static final StringProperty renderedDensityMapName =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.densityMapName", "");

    private static final StringProperty renderedColormapName =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.colormapName", "Viridis");

    // --- Rendered map overlay source and range ---

    private static final StringProperty renderedMapSource =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.mapSource", "PROJECT_DENSITY_MAP");
    private static final StringProperty renderedMapFilePattern =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.mapFilePattern", "");
    private static final StringProperty renderedMapChannel =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.mapChannel", "");
    private static final StringProperty renderedMapRangeMode =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.mapRangeMode", "PER_IMAGE");
    private static final DoubleProperty renderedMapRangeMin =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.mapRangeMin", 0.0);
    private static final DoubleProperty renderedMapRangeMax =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.mapRangeMax", 1.0);
    private static final DoubleProperty renderedMapLowPercentile =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.mapLowPercentile", 1.0);
    private static final DoubleProperty renderedMapHighPercentile =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.mapHighPercentile", 99.0);
    private static final StringProperty renderedMapLabel =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.mapLabel", "");
    private static final BooleanProperty renderedMapHideAtOrBelowMin =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.mapHideAtOrBelowMin", false);

    private static final BooleanProperty renderedShowColorScaleBar =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.showColorScaleBar", false);

    private static final StringProperty renderedColorScaleBarPosition =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.colorScaleBarPosition", "LOWER_RIGHT");

    private static final IntegerProperty renderedColorScaleBarFontSize =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.colorScaleBarFontSize", 0);

    private static final BooleanProperty renderedColorScaleBarBold =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.colorScaleBarBold", true);

    // --- Rendered panel label preferences ---

    private static final BooleanProperty renderedShowPanelLabel =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.showPanelLabel", false);

    private static final StringProperty renderedPanelLabelText =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.panelLabelText", "");

    private static final StringProperty renderedPanelLabelPosition =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.panelLabelPosition", "UPPER_LEFT");

    private static final IntegerProperty renderedPanelLabelFontSize =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.panelLabelFontSize", 0);

    private static final BooleanProperty renderedPanelLabelBold =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.panelLabelBold", true);

    // --- Rendered split-channel preferences ---

    private static final BooleanProperty renderedSplitChannels =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.splitChannels", false);

    private static final BooleanProperty renderedSplitChannelsGrayscale =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.splitChannelsGrayscale", true);

    private static final BooleanProperty renderedSplitChannelColorBorder =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.splitChannelColorBorder", false);

    private static final BooleanProperty renderedChannelColorLegend =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.channelColorLegend", true);

    private static final StringProperty renderedChannelColorLegendPosition =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.channelColorLegendPosition", "UPPER_LEFT");

    private static final BooleanProperty renderedSplitStains =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.splitStains", false);

    private static final BooleanProperty renderedSplitStainsIncludeResidual =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.splitStainsIncludeResidual", false);

    private static final BooleanProperty renderedSplitStainsGrayscale =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.splitStainsGrayscale", true);

    private static final BooleanProperty renderedSplitStainsColorBorder =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.splitStainsColorBorder", false);

    private static final BooleanProperty renderedSplitStainsColorLegend =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.splitStainsColorLegend", true);

    private static final DoubleProperty renderedMatchedDisplayPercentile =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.matchedDisplayPercentile", 0.1);

    /**
     * Maximum vector detections per SVG document before falling back to
     * rasterizing detections into the embedded base image (annotations always
     * stay vector). 0 means "never rasterize" -- emit every detection as its
     * own SVG path regardless of count. Default 1000 keeps the document
     * browser-viewable on typical detection sets.
     */
    private static final IntegerProperty renderedSvgMaxVectorDetections =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.svgMaxVectorDetections", 1000);

    // --- Rendered info label preferences ---

    private static final BooleanProperty renderedShowInfoLabel =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.showInfoLabel", false);

    private static final StringProperty renderedInfoLabelTemplate =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.infoLabelTemplate", "");

    private static final StringProperty renderedInfoLabelPosition =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.infoLabelPosition", "LOWER_LEFT");

    private static final IntegerProperty renderedInfoLabelFontSize =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.infoLabelFontSize", 0);

    private static final BooleanProperty renderedInfoLabelBold =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.infoLabelBold", false);

    // --- Rendered DPI control preferences ---

    private static final IntegerProperty renderedTargetDpi =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.targetDpi", 0);

    private static final StringProperty renderedResolutionMode =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.resolutionMode", "DOWNSAMPLE");

    // --- Rendered inset/zoom preferences ---

    private static final BooleanProperty renderedShowInset =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.showInset", false);

    private static final DoubleProperty renderedInsetSourceX =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.insetSourceX", 0.4);

    private static final DoubleProperty renderedInsetSourceY =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.insetSourceY", 0.4);

    private static final DoubleProperty renderedInsetSourceW =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.insetSourceW", 0.15);

    private static final DoubleProperty renderedInsetSourceH =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.insetSourceH", 0.15);

    private static final IntegerProperty renderedInsetMagnification =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.insetMagnification", 4);

    private static final StringProperty renderedInsetPosition =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.insetPosition", "UPPER_RIGHT");

    private static final StringProperty renderedInsetFrameColor =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.insetFrameColor", "#FFFF00");

    private static final IntegerProperty renderedInsetFrameWidth =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.insetFrameWidth", 0);

    private static final BooleanProperty renderedInsetConnectingLines =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.insetConnectingLines", true);

    // --- Mask export preferences ---

    private static final StringProperty maskType =
            PathPrefs.createPersistentPreference(PREFIX + "mask.maskType", "BINARY");

    private static final IntegerProperty maskBackgroundLabel =
            PathPrefs.createPersistentPreference(PREFIX + "mask.backgroundLabel", 0);

    private static final IntegerProperty maskBoundaryLabel =
            PathPrefs.createPersistentPreference(PREFIX + "mask.boundaryLabel", -1);

    private static final BooleanProperty maskEnableBoundary =
            PathPrefs.createPersistentPreference(PREFIX + "mask.enableBoundary", false);

    private static final StringProperty maskObjectSource =
            PathPrefs.createPersistentPreference(PREFIX + "mask.objectSource", "ANNOTATIONS");

    private static final DoubleProperty maskDownsample =
            PathPrefs.createPersistentPreference(PREFIX + "mask.downsample", 4.0);

    private static final StringProperty maskFormat =
            PathPrefs.createPersistentPreference(PREFIX + "mask.format", "PNG");

    private static final BooleanProperty maskGrayscaleLut =
            PathPrefs.createPersistentPreference(PREFIX + "mask.grayscaleLut", false);

    private static final BooleanProperty maskShuffleInstanceLabels =
            PathPrefs.createPersistentPreference(PREFIX + "mask.shuffleInstanceLabels", false);

    private static final IntegerProperty maskBoundaryThickness =
            PathPrefs.createPersistentPreference(PREFIX + "mask.boundaryThickness", 1);

    private static final BooleanProperty maskSkipEmptyImages =
            PathPrefs.createPersistentPreference(PREFIX + "mask.skipEmptyImages", false);

    // --- Raw export preferences ---

    private static final StringProperty rawRegionType =
            PathPrefs.createPersistentPreference(PREFIX + "raw.regionType", "WHOLE_IMAGE");

    private static final DoubleProperty rawDownsample =
            PathPrefs.createPersistentPreference(PREFIX + "raw.downsample", 4.0);

    private static final StringProperty rawFormat =
            PathPrefs.createPersistentPreference(PREFIX + "raw.format", "TIFF");

    private static final IntegerProperty rawPadding =
            PathPrefs.createPersistentPreference(PREFIX + "raw.padding", 0);

    private static final IntegerProperty rawPyramidLevels =
            PathPrefs.createPersistentPreference(PREFIX + "raw.pyramidLevels", 4);

    private static final IntegerProperty rawTileSize =
            PathPrefs.createPersistentPreference(PREFIX + "raw.tileSize", 512);

    private static final StringProperty rawCompression =
            PathPrefs.createPersistentPreference(PREFIX + "raw.compression", "DEFAULT");

    // --- Tiled export preferences ---

    private static final IntegerProperty tiledTileSize =
            PathPrefs.createPersistentPreference(PREFIX + "tiled.tileSize", 512);

    private static final IntegerProperty tiledOverlap =
            PathPrefs.createPersistentPreference(PREFIX + "tiled.overlap", 0);

    private static final DoubleProperty tiledDownsample =
            PathPrefs.createPersistentPreference(PREFIX + "tiled.downsample", 1.0);

    private static final StringProperty tiledImageFormat =
            PathPrefs.createPersistentPreference(PREFIX + "tiled.imageFormat", "TIFF");

    private static final BooleanProperty tiledAnnotatedOnly =
            PathPrefs.createPersistentPreference(PREFIX + "tiled.annotatedOnly", true);

    private static final BooleanProperty tiledExportJson =
            PathPrefs.createPersistentPreference(PREFIX + "tiled.exportJson", false);

    private static final BooleanProperty tiledEnableLabels =
            PathPrefs.createPersistentPreference(PREFIX + "tiled.enableLabels", true);

    private static final StringProperty tiledLabelFormat =
            PathPrefs.createPersistentPreference(PREFIX + "tiled.labelFormat", "PNG");

    // --- Object Crops export preferences ---

    private static final StringProperty objectCropType =
            PathPrefs.createPersistentPreference(PREFIX + "objectCrops.objectType", "DETECTIONS");

    private static final IntegerProperty objectCropSize =
            PathPrefs.createPersistentPreference(PREFIX + "objectCrops.cropSize", 64);

    private static final IntegerProperty objectCropPadding =
            PathPrefs.createPersistentPreference(PREFIX + "objectCrops.padding", 0);

    private static final DoubleProperty objectCropDownsample =
            PathPrefs.createPersistentPreference(PREFIX + "objectCrops.downsample", 1.0);

    private static final StringProperty objectCropLabelFormat =
            PathPrefs.createPersistentPreference(PREFIX + "objectCrops.labelFormat", "SUBDIRECTORY");

    private static final StringProperty objectCropFormat =
            PathPrefs.createPersistentPreference(PREFIX + "objectCrops.format", "PNG");

    // --- Panel / Montage export preferences ---

    private static final StringProperty panelRecipeCategory =
            PathPrefs.createPersistentPreference(PREFIX + "panel.recipeCategory", "RENDERED");

    private static final IntegerProperty panelRows =
            PathPrefs.createPersistentPreference(PREFIX + "panel.rows", 2);

    private static final IntegerProperty panelCols =
            PathPrefs.createPersistentPreference(PREFIX + "panel.cols", 2);

    /** Image count the persisted rows/cols were last seeded for (0 = unseeded). */
    private static final IntegerProperty panelSeededCount =
            PathPrefs.createPersistentPreference(PREFIX + "panel.seededCount", 0);

    private static final IntegerProperty panelGutterX =
            PathPrefs.createPersistentPreference(PREFIX + "panel.gutterX", 10);

    private static final IntegerProperty panelGutterY =
            PathPrefs.createPersistentPreference(PREFIX + "panel.gutterY", 10);

    private static final StringProperty panelBackgroundColor =
            PathPrefs.createPersistentPreference(PREFIX + "panel.backgroundColor", "#FFFFFF");

    private static final StringProperty panelCellFitMode =
            PathPrefs.createPersistentPreference(PREFIX + "panel.cellFitMode", "FIT_LETTERBOX");

    private static final StringProperty panelFormat =
            PathPrefs.createPersistentPreference(PREFIX + "panel.format", "PNG");

    private static final BooleanProperty panelShowFilenameCaption =
            PathPrefs.createPersistentPreference(PREFIX + "panel.showFilenameCaption", false);

    private static final StringProperty panelCaptionPosition =
            PathPrefs.createPersistentPreference(PREFIX + "panel.captionPosition", "BELOW");

    private static final StringProperty panelMetadataFields =
            PathPrefs.createPersistentPreference(PREFIX + "panel.metadataFields", "");

    private static final IntegerProperty panelCaptionFontSize =
            PathPrefs.createPersistentPreference(PREFIX + "panel.captionFontSize", 14);

    private static final StringProperty panelCaptionColor =
            PathPrefs.createPersistentPreference(PREFIX + "panel.captionColor", "#000000");

    private static final StringProperty panelFilename =
            PathPrefs.createPersistentPreference(PREFIX + "panel.filename", "panel_figure");

    /** Whether the one-time panel-mode intro dialog is still shown. */
    private static final BooleanProperty panelShowIntroDialog =
            PathPrefs.createPersistentPreference(PREFIX + "panel.showIntroDialog", true);

    private static final StringProperty panelLabelStyle =
            PathPrefs.createPersistentPreference(PREFIX + "panel.label.style", "NONE");

    private static final StringProperty panelLabelPosition =
            PathPrefs.createPersistentPreference(PREFIX + "panel.label.position", "UPPER_LEFT");

    private static final IntegerProperty panelLabelFontSize =
            PathPrefs.createPersistentPreference(PREFIX + "panel.label.fontSize", 0);

    private static final BooleanProperty panelLabelBold =
            PathPrefs.createPersistentPreference(PREFIX + "panel.label.bold", true);

    private static final StringProperty panelLabelColor =
            PathPrefs.createPersistentPreference(PREFIX + "panel.label.color", "#FFFFFF");

    private static final BooleanProperty panelFixedCellSize =
            PathPrefs.createPersistentPreference(PREFIX + "panel.fixedCellSize", false);

    private static final IntegerProperty panelCellWidth =
            PathPrefs.createPersistentPreference(PREFIX + "panel.cellWidth", 800);

    private static final IntegerProperty panelCellHeight =
            PathPrefs.createPersistentPreference(PREFIX + "panel.cellHeight", 800);

    private static final BooleanProperty panelMatchScale =
            PathPrefs.createPersistentPreference(PREFIX + "panel.matchScale", false);

    private static final StringProperty panelLegendMode =
            PathPrefs.createPersistentPreference(PREFIX + "panel.legendMode", "RIGHT");

    private static final StringProperty panelTextBackground =
            PathPrefs.createPersistentPreference(PREFIX + "panel.textBackground", "AUTO");

    private static final StringProperty panelJournal =
            PathPrefs.createPersistentPreference(PREFIX + "panel.journal", "");
    private static final StringProperty panelJournalColumn =
            PathPrefs.createPersistentPreference(PREFIX + "panel.journalColumn", "");
    private static final IntegerProperty panelFigureDpi =
            PathPrefs.createPersistentPreference(PREFIX + "panel.figureDpi", 0);
    private static final StringProperty panelCustomJournalColumn1 =
            PathPrefs.createPersistentPreference(PREFIX + "panel.customJournal.column1Mm", "");
    private static final StringProperty panelCustomJournalColumn2 =
            PathPrefs.createPersistentPreference(PREFIX + "panel.customJournal.column2Mm", "");
    private static final StringProperty panelCustomJournalMaxHeight =
            PathPrefs.createPersistentPreference(PREFIX + "panel.customJournal.maxHeightMm", "");
    private static final StringProperty panelCustomJournalMinFont =
            PathPrefs.createPersistentPreference(PREFIX + "panel.customJournal.minFontPt", "");
    private static final StringProperty panelCustomJournalMinDpi =
            PathPrefs.createPersistentPreference(PREFIX + "panel.customJournal.minDpi", "");

    private static final StringProperty panelScaleBarMode =
            PathPrefs.createPersistentPreference(PREFIX + "panel.scaleBar.mode", "NONE");

    private static final StringProperty panelScaleBarPosition =
            PathPrefs.createPersistentPreference(PREFIX + "panel.scaleBar.position", "LOWER_RIGHT");

    private static final DoubleProperty panelScaleBarLength =
            PathPrefs.createPersistentPreference(PREFIX + "panel.scaleBar.lengthMicrons", 0.0);

    private static final StringProperty panelScaleBarColor =
            PathPrefs.createPersistentPreference(PREFIX + "panel.scaleBar.color", "#FFFFFF");

    private static final IntegerProperty panelScaleBarFontSize =
            PathPrefs.createPersistentPreference(PREFIX + "panel.scaleBar.fontSize", 0);

    private static final BooleanProperty panelScaleBarBold =
            PathPrefs.createPersistentPreference(PREFIX + "panel.scaleBar.bold", true);

    private static final BooleanProperty panelInsetShow =
            PathPrefs.createPersistentPreference(PREFIX + "panel.inset.show", false);
    private static final StringProperty panelInsetSource =
            PathPrefs.createPersistentPreference(PREFIX + "panel.inset.source", "ANNOTATION");
    private static final StringProperty panelInsetSourceClass =
            PathPrefs.createPersistentPreference(PREFIX + "panel.inset.sourceClass", "");
    private static final DoubleProperty panelInsetSourceX =
            PathPrefs.createPersistentPreference(PREFIX + "panel.inset.sourceX", 0.4);
    private static final DoubleProperty panelInsetSourceY =
            PathPrefs.createPersistentPreference(PREFIX + "panel.inset.sourceY", 0.4);
    private static final DoubleProperty panelInsetSourceW =
            PathPrefs.createPersistentPreference(PREFIX + "panel.inset.sourceW", 0.15);
    private static final DoubleProperty panelInsetSourceH =
            PathPrefs.createPersistentPreference(PREFIX + "panel.inset.sourceH", 0.15);
    private static final IntegerProperty panelInsetMagnification =
            PathPrefs.createPersistentPreference(PREFIX + "panel.inset.magnification", 4);
    private static final StringProperty panelInsetPosition =
            PathPrefs.createPersistentPreference(PREFIX + "panel.inset.position", "UPPER_RIGHT");
    private static final StringProperty panelInsetFrameColor =
            PathPrefs.createPersistentPreference(PREFIX + "panel.inset.frameColor", "#FFFF00");
    private static final IntegerProperty panelInsetFrameWidth =
            PathPrefs.createPersistentPreference(PREFIX + "panel.inset.frameWidth", 0);

    private QuietPreferences() {
        // Utility class
    }

    // ==================== Global ====================

    public static StringProperty lastCategoryProperty() { return lastCategory; }
    public static String getLastCategory() { return lastCategory.get(); }
    public static void setLastCategory(String value) { lastCategory.set(value != null ? value : "RENDERED"); }

    public static BooleanProperty addToWorkflowProperty() { return addToWorkflow; }
    public static boolean isAddToWorkflow() { return addToWorkflow.get(); }
    public static void setAddToWorkflow(boolean value) { addToWorkflow.set(value); }

    public static BooleanProperty exportGeoJsonProperty() { return exportGeoJson; }
    public static boolean isExportGeoJson() { return exportGeoJson.get(); }
    public static void setExportGeoJson(boolean value) { exportGeoJson.set(value); }

    public static BooleanProperty hashSourceFilesProperty() { return hashSourceFiles; }
    public static boolean isHashSourceFiles() { return hashSourceFiles.get(); }
    public static void setHashSourceFiles(boolean value) { hashSourceFiles.set(value); }

    public static BooleanProperty simpleModeProperty() { return simpleMode; }
    public static boolean isSimpleMode() { return simpleMode.get(); }
    public static void setSimpleMode(boolean value) { simpleMode.set(value); }

    public static DoubleProperty wizardWidthProperty() { return wizardWidth; }
    public static double getWizardWidth() { return wizardWidth.get(); }
    public static void setWizardWidth(double value) { wizardWidth.set(value); }

    public static DoubleProperty wizardHeightProperty() { return wizardHeight; }
    public static double getWizardHeight() { return wizardHeight.get(); }
    public static void setWizardHeight(double value) { wizardHeight.set(value); }

    public static StringProperty filenamePrefixProperty() { return filenamePrefix; }
    public static String getFilenamePrefix() { return filenamePrefix.get(); }
    public static void setFilenamePrefix(String value) { filenamePrefix.set(value != null ? value : ""); }

    public static StringProperty filenameSuffixProperty() { return filenameSuffix; }
    public static String getFilenameSuffix() { return filenameSuffix.get(); }
    public static void setFilenameSuffix(String value) { filenameSuffix.set(value != null ? value : ""); }

    public static BooleanProperty stripImageExtensionProperty() { return stripImageExtension; }
    public static boolean isStripImageExtension() { return stripImageExtension.get(); }
    public static void setStripImageExtension(boolean value) { stripImageExtension.set(value); }

    // ==================== Rendered ====================

    public static StringProperty renderedModeProperty() { return renderedMode; }
    public static String getRenderedMode() { return renderedMode.get(); }
    public static void setRenderedMode(String value) { renderedMode.set(value != null ? value : "NONE"); }

    public static StringProperty renderedClassifierNameProperty() { return renderedClassifierName; }
    public static String getRenderedClassifierName() { return renderedClassifierName.get(); }
    public static void setRenderedClassifierName(String value) { renderedClassifierName.set(value != null ? value : ""); }

    public static DoubleProperty renderedOpacityProperty() { return renderedOpacity; }
    public static double getRenderedOpacity() { return renderedOpacity.get(); }
    public static void setRenderedOpacity(double value) { renderedOpacity.set(value); }

    public static DoubleProperty renderedDownsampleProperty() { return renderedDownsample; }
    public static double getRenderedDownsample() { return renderedDownsample.get(); }
    public static void setRenderedDownsample(double value) { renderedDownsample.set(value); }

    public static StringProperty renderedFormatProperty() { return renderedFormat; }
    public static String getRenderedFormat() { return renderedFormat.get(); }
    public static void setRenderedFormat(String value) { renderedFormat.set(value != null ? value : "PNG"); }

    /** Whether the user has picked a rendered output format; QuIET then never changes it. */
    private static final BooleanProperty renderedFormatChosen =
            PathPrefs.createPersistentPreference(PREFIX + "rendered.formatChosen", false);
    public static boolean isRenderedFormatChosen() { return renderedFormatChosen.get(); }
    public static void setRenderedFormatChosen(boolean value) { renderedFormatChosen.set(value); }

    public static BooleanProperty renderedIncludeAnnotationsProperty() { return renderedIncludeAnnotations; }
    public static boolean isRenderedIncludeAnnotations() { return renderedIncludeAnnotations.get(); }
    public static void setRenderedIncludeAnnotations(boolean value) { renderedIncludeAnnotations.set(value); }

    public static BooleanProperty renderedIncludeDetectionsProperty() { return renderedIncludeDetections; }
    public static boolean isRenderedIncludeDetections() { return renderedIncludeDetections.get(); }
    public static void setRenderedIncludeDetections(boolean value) { renderedIncludeDetections.set(value); }

    public static BooleanProperty renderedFillAnnotationsProperty() { return renderedFillAnnotations; }
    public static boolean isRenderedFillAnnotations() { return renderedFillAnnotations.get(); }
    public static void setRenderedFillAnnotations(boolean value) { renderedFillAnnotations.set(value); }

    public static BooleanProperty renderedShowNamesProperty() { return renderedShowNames; }
    public static boolean isRenderedShowNames() { return renderedShowNames.get(); }
    public static void setRenderedShowNames(boolean value) { renderedShowNames.set(value); }

    public static StringProperty renderedAnnotationTextClassProperty() { return renderedAnnotationTextClass; }
    public static String getRenderedAnnotationTextClass() { return renderedAnnotationTextClass.get(); }
    public static void setRenderedAnnotationTextClass(String value) { renderedAnnotationTextClass.set(value != null ? value : ""); }

    public static IntegerProperty renderedAnnotationTextFontSizeProperty() { return renderedAnnotationTextFontSize; }
    public static int getRenderedAnnotationTextFontSize() { return renderedAnnotationTextFontSize.get(); }
    public static void setRenderedAnnotationTextFontSize(int value) { renderedAnnotationTextFontSize.set(value); }

    public static StringProperty renderedDisplayModeProperty() { return renderedDisplayMode; }
    public static String getRenderedDisplayMode() { return renderedDisplayMode.get(); }
    public static void setRenderedDisplayMode(String value) { renderedDisplayMode.set(value != null ? value : "PER_IMAGE_SAVED"); }

    public static StringProperty renderedDisplayPresetNameProperty() { return renderedDisplayPresetName; }
    public static String getRenderedDisplayPresetName() { return renderedDisplayPresetName.get(); }
    public static void setRenderedDisplayPresetName(String value) { renderedDisplayPresetName.set(value != null ? value : ""); }

    public static BooleanProperty renderedShowScaleBarProperty() { return renderedShowScaleBar; }
    public static boolean isRenderedShowScaleBar() { return renderedShowScaleBar.get(); }
    public static void setRenderedShowScaleBar(boolean value) { renderedShowScaleBar.set(value); }

    public static StringProperty renderedScaleBarPositionProperty() { return renderedScaleBarPosition; }
    public static String getRenderedScaleBarPosition() { return renderedScaleBarPosition.get(); }
    public static void setRenderedScaleBarPosition(String value) { renderedScaleBarPosition.set(value != null ? value : "LOWER_RIGHT"); }

    public static StringProperty renderedScaleBarColorProperty() { return renderedScaleBarColor; }
    public static String getRenderedScaleBarColor() { return renderedScaleBarColor.get(); }
    public static void setRenderedScaleBarColor(String value) { renderedScaleBarColor.set(value != null ? value : "#FFFFFF"); }

    public static IntegerProperty renderedScaleBarFontSizeProperty() { return renderedScaleBarFontSize; }
    public static int getRenderedScaleBarFontSize() { return renderedScaleBarFontSize.get(); }
    public static void setRenderedScaleBarFontSize(int value) { renderedScaleBarFontSize.set(value); }

    public static BooleanProperty renderedScaleBarBoldProperty() { return renderedScaleBarBold; }
    public static boolean isRenderedScaleBarBold() { return renderedScaleBarBold.get(); }
    public static void setRenderedScaleBarBold(boolean value) { renderedScaleBarBold.set(value); }

    public static BooleanProperty renderedScaleBarBackgroundBoxProperty() { return renderedScaleBarBackgroundBox; }
    public static boolean isRenderedScaleBarBackgroundBox() { return renderedScaleBarBackgroundBox.get(); }
    public static void setRenderedScaleBarBackgroundBox(boolean value) { renderedScaleBarBackgroundBox.set(value); }

    public static BooleanProperty renderedShowChannelLegendProperty() { return renderedShowChannelLegend; }
    public static boolean isRenderedShowChannelLegend() { return renderedShowChannelLegend.get(); }
    public static void setRenderedShowChannelLegend(boolean value) { renderedShowChannelLegend.set(value); }

    public static boolean isRenderedShowObjectLegend() { return renderedShowObjectLegend.get(); }
    public static void setRenderedShowObjectLegend(boolean value) { renderedShowObjectLegend.set(value); }

    public static String getRenderedLegendPosition() { return renderedLegendPosition.get(); }
    public static void setRenderedLegendPosition(String value) { renderedLegendPosition.set(value != null ? value : "UPPER_LEFT"); }

    public static String getRenderedTextBackground() { return renderedTextBackground.get(); }
    public static void setRenderedTextBackground(String value) { renderedTextBackground.set(value != null ? value : "AUTO"); }

    public static String getRenderedTextColor() { return renderedTextColor.get(); }
    public static void setRenderedTextColor(String value) { renderedTextColor.set(value != null ? value : ""); }

    // --- Region type ---

    public static StringProperty renderedRegionTypeProperty() { return renderedRegionType; }
    public static String getRenderedRegionType() { return renderedRegionType.get(); }
    public static void setRenderedRegionType(String value) { renderedRegionType.set(value != null ? value : "WHOLE_IMAGE"); }

    public static IntegerProperty renderedPaddingProperty() { return renderedPadding; }
    public static int getRenderedPadding() { return renderedPadding.get(); }
    public static void setRenderedPadding(int value) { renderedPadding.set(value); }

    // --- Density map ---

    public static StringProperty renderedDensityMapNameProperty() { return renderedDensityMapName; }
    public static String getRenderedDensityMapName() { return renderedDensityMapName.get(); }
    public static void setRenderedDensityMapName(String value) { renderedDensityMapName.set(value != null ? value : ""); }

    public static StringProperty renderedColormapNameProperty() { return renderedColormapName; }
    public static String getRenderedColormapName() { return renderedColormapName.get(); }
    public static void setRenderedColormapName(String value) { renderedColormapName.set(value != null ? value : "Viridis"); }

    public static String getRenderedMapSource() { return renderedMapSource.get(); }
    public static void setRenderedMapSource(String value) { renderedMapSource.set(value != null ? value : "PROJECT_DENSITY_MAP"); }
    public static String getRenderedMapFilePattern() { return renderedMapFilePattern.get(); }
    public static void setRenderedMapFilePattern(String value) { renderedMapFilePattern.set(value != null ? value : ""); }
    public static String getRenderedMapChannel() { return renderedMapChannel.get(); }
    public static void setRenderedMapChannel(String value) { renderedMapChannel.set(value != null ? value : ""); }
    public static String getRenderedMapRangeMode() { return renderedMapRangeMode.get(); }
    public static void setRenderedMapRangeMode(String value) { renderedMapRangeMode.set(value != null ? value : "PER_IMAGE"); }
    public static double getRenderedMapRangeMin() { return renderedMapRangeMin.get(); }
    public static void setRenderedMapRangeMin(double value) { renderedMapRangeMin.set(value); }
    public static double getRenderedMapRangeMax() { return renderedMapRangeMax.get(); }
    public static void setRenderedMapRangeMax(double value) { renderedMapRangeMax.set(value); }
    public static double getRenderedMapLowPercentile() { return renderedMapLowPercentile.get(); }
    public static void setRenderedMapLowPercentile(double value) { renderedMapLowPercentile.set(value); }
    public static double getRenderedMapHighPercentile() { return renderedMapHighPercentile.get(); }
    public static void setRenderedMapHighPercentile(double value) { renderedMapHighPercentile.set(value); }
    public static String getRenderedMapLabel() { return renderedMapLabel.get(); }
    public static void setRenderedMapLabel(String value) { renderedMapLabel.set(value != null ? value : ""); }
    public static boolean isRenderedMapHideAtOrBelowMin() { return renderedMapHideAtOrBelowMin.get(); }
    public static void setRenderedMapHideAtOrBelowMin(boolean value) { renderedMapHideAtOrBelowMin.set(value); }

    public static BooleanProperty renderedShowColorScaleBarProperty() { return renderedShowColorScaleBar; }
    public static boolean isRenderedShowColorScaleBar() { return renderedShowColorScaleBar.get(); }
    public static void setRenderedShowColorScaleBar(boolean value) { renderedShowColorScaleBar.set(value); }

    public static StringProperty renderedColorScaleBarPositionProperty() { return renderedColorScaleBarPosition; }
    public static String getRenderedColorScaleBarPosition() { return renderedColorScaleBarPosition.get(); }
    public static void setRenderedColorScaleBarPosition(String value) { renderedColorScaleBarPosition.set(value != null ? value : "LOWER_RIGHT"); }

    public static IntegerProperty renderedColorScaleBarFontSizeProperty() { return renderedColorScaleBarFontSize; }
    public static int getRenderedColorScaleBarFontSize() { return renderedColorScaleBarFontSize.get(); }
    public static void setRenderedColorScaleBarFontSize(int value) { renderedColorScaleBarFontSize.set(value); }

    public static BooleanProperty renderedColorScaleBarBoldProperty() { return renderedColorScaleBarBold; }
    public static boolean isRenderedColorScaleBarBold() { return renderedColorScaleBarBold.get(); }
    public static void setRenderedColorScaleBarBold(boolean value) { renderedColorScaleBarBold.set(value); }

    // --- Panel label ---

    public static BooleanProperty renderedShowPanelLabelProperty() { return renderedShowPanelLabel; }
    public static boolean isRenderedShowPanelLabel() { return renderedShowPanelLabel.get(); }
    public static void setRenderedShowPanelLabel(boolean value) { renderedShowPanelLabel.set(value); }

    public static StringProperty renderedPanelLabelTextProperty() { return renderedPanelLabelText; }
    public static String getRenderedPanelLabelText() { return renderedPanelLabelText.get(); }
    public static void setRenderedPanelLabelText(String value) { renderedPanelLabelText.set(value != null ? value : ""); }

    public static StringProperty renderedPanelLabelPositionProperty() { return renderedPanelLabelPosition; }
    public static String getRenderedPanelLabelPosition() { return renderedPanelLabelPosition.get(); }
    public static void setRenderedPanelLabelPosition(String value) { renderedPanelLabelPosition.set(value != null ? value : "UPPER_LEFT"); }

    public static IntegerProperty renderedPanelLabelFontSizeProperty() { return renderedPanelLabelFontSize; }
    public static int getRenderedPanelLabelFontSize() { return renderedPanelLabelFontSize.get(); }
    public static void setRenderedPanelLabelFontSize(int value) { renderedPanelLabelFontSize.set(value); }

    public static BooleanProperty renderedPanelLabelBoldProperty() { return renderedPanelLabelBold; }
    public static boolean isRenderedPanelLabelBold() { return renderedPanelLabelBold.get(); }
    public static void setRenderedPanelLabelBold(boolean value) { renderedPanelLabelBold.set(value); }

    // --- Split-channel ---

    public static BooleanProperty renderedSplitChannelsProperty() { return renderedSplitChannels; }
    public static boolean isRenderedSplitChannels() { return renderedSplitChannels.get(); }
    public static void setRenderedSplitChannels(boolean value) { renderedSplitChannels.set(value); }

    public static BooleanProperty renderedSplitChannelsGrayscaleProperty() { return renderedSplitChannelsGrayscale; }
    public static boolean isRenderedSplitChannelsGrayscale() { return renderedSplitChannelsGrayscale.get(); }
    public static void setRenderedSplitChannelsGrayscale(boolean value) { renderedSplitChannelsGrayscale.set(value); }

    public static BooleanProperty renderedSplitChannelColorBorderProperty() { return renderedSplitChannelColorBorder; }
    public static boolean isRenderedSplitChannelColorBorder() { return renderedSplitChannelColorBorder.get(); }
    public static void setRenderedSplitChannelColorBorder(boolean value) { renderedSplitChannelColorBorder.set(value); }

    public static BooleanProperty renderedChannelColorLegendProperty() { return renderedChannelColorLegend; }
    public static boolean isRenderedChannelColorLegend() { return renderedChannelColorLegend.get(); }
    public static void setRenderedChannelColorLegend(boolean value) { renderedChannelColorLegend.set(value); }

    public static StringProperty renderedChannelColorLegendPositionProperty() { return renderedChannelColorLegendPosition; }
    public static String getRenderedChannelColorLegendPosition() { return renderedChannelColorLegendPosition.get(); }
    public static void setRenderedChannelColorLegendPosition(String value) { renderedChannelColorLegendPosition.set(value != null ? value : "UPPER_LEFT"); }

    public static BooleanProperty renderedSplitStainsProperty() { return renderedSplitStains; }
    public static boolean isRenderedSplitStains() { return renderedSplitStains.get(); }
    public static void setRenderedSplitStains(boolean value) { renderedSplitStains.set(value); }

    public static BooleanProperty renderedSplitStainsIncludeResidualProperty() { return renderedSplitStainsIncludeResidual; }
    public static boolean isRenderedSplitStainsIncludeResidual() { return renderedSplitStainsIncludeResidual.get(); }
    public static void setRenderedSplitStainsIncludeResidual(boolean value) { renderedSplitStainsIncludeResidual.set(value); }

    public static BooleanProperty renderedSplitStainsGrayscaleProperty() { return renderedSplitStainsGrayscale; }
    public static boolean isRenderedSplitStainsGrayscale() { return renderedSplitStainsGrayscale.get(); }
    public static void setRenderedSplitStainsGrayscale(boolean value) { renderedSplitStainsGrayscale.set(value); }

    public static BooleanProperty renderedSplitStainsColorBorderProperty() { return renderedSplitStainsColorBorder; }
    public static boolean isRenderedSplitStainsColorBorder() { return renderedSplitStainsColorBorder.get(); }
    public static void setRenderedSplitStainsColorBorder(boolean value) { renderedSplitStainsColorBorder.set(value); }

    public static BooleanProperty renderedSplitStainsColorLegendProperty() { return renderedSplitStainsColorLegend; }
    public static boolean isRenderedSplitStainsColorLegend() { return renderedSplitStainsColorLegend.get(); }
    public static void setRenderedSplitStainsColorLegend(boolean value) { renderedSplitStainsColorLegend.set(value); }

    public static DoubleProperty renderedMatchedDisplayPercentileProperty() { return renderedMatchedDisplayPercentile; }
    public static double getRenderedMatchedDisplayPercentile() { return renderedMatchedDisplayPercentile.get(); }
    public static void setRenderedMatchedDisplayPercentile(double value) { renderedMatchedDisplayPercentile.set(value); }

    public static IntegerProperty renderedSvgMaxVectorDetectionsProperty() { return renderedSvgMaxVectorDetections; }
    public static int getRenderedSvgMaxVectorDetections() { return renderedSvgMaxVectorDetections.get(); }
    public static void setRenderedSvgMaxVectorDetections(int value) { renderedSvgMaxVectorDetections.set(Math.max(0, value)); }

    // --- Info label ---

    public static BooleanProperty renderedShowInfoLabelProperty() { return renderedShowInfoLabel; }
    public static boolean isRenderedShowInfoLabel() { return renderedShowInfoLabel.get(); }
    public static void setRenderedShowInfoLabel(boolean value) { renderedShowInfoLabel.set(value); }

    public static StringProperty renderedInfoLabelTemplateProperty() { return renderedInfoLabelTemplate; }
    public static String getRenderedInfoLabelTemplate() { return renderedInfoLabelTemplate.get(); }
    public static void setRenderedInfoLabelTemplate(String value) { renderedInfoLabelTemplate.set(value != null ? value : ""); }

    public static StringProperty renderedInfoLabelPositionProperty() { return renderedInfoLabelPosition; }
    public static String getRenderedInfoLabelPosition() { return renderedInfoLabelPosition.get(); }
    public static void setRenderedInfoLabelPosition(String value) { renderedInfoLabelPosition.set(value != null ? value : "LOWER_LEFT"); }

    public static IntegerProperty renderedInfoLabelFontSizeProperty() { return renderedInfoLabelFontSize; }
    public static int getRenderedInfoLabelFontSize() { return renderedInfoLabelFontSize.get(); }
    public static void setRenderedInfoLabelFontSize(int value) { renderedInfoLabelFontSize.set(value); }

    public static BooleanProperty renderedInfoLabelBoldProperty() { return renderedInfoLabelBold; }
    public static boolean isRenderedInfoLabelBold() { return renderedInfoLabelBold.get(); }
    public static void setRenderedInfoLabelBold(boolean value) { renderedInfoLabelBold.set(value); }

    // --- DPI control ---

    public static IntegerProperty renderedTargetDpiProperty() { return renderedTargetDpi; }
    public static int getRenderedTargetDpi() { return renderedTargetDpi.get(); }
    public static void setRenderedTargetDpi(int value) { renderedTargetDpi.set(value); }

    public static StringProperty renderedResolutionModeProperty() { return renderedResolutionMode; }
    public static String getRenderedResolutionMode() { return renderedResolutionMode.get(); }
    public static void setRenderedResolutionMode(String value) { renderedResolutionMode.set(value != null ? value : "DOWNSAMPLE"); }

    // --- Inset/zoom ---

    public static BooleanProperty renderedShowInsetProperty() { return renderedShowInset; }
    public static boolean isRenderedShowInset() { return renderedShowInset.get(); }
    public static void setRenderedShowInset(boolean value) { renderedShowInset.set(value); }

    public static DoubleProperty renderedInsetSourceXProperty() { return renderedInsetSourceX; }
    public static double getRenderedInsetSourceX() { return renderedInsetSourceX.get(); }
    public static void setRenderedInsetSourceX(double value) { renderedInsetSourceX.set(value); }

    public static DoubleProperty renderedInsetSourceYProperty() { return renderedInsetSourceY; }
    public static double getRenderedInsetSourceY() { return renderedInsetSourceY.get(); }
    public static void setRenderedInsetSourceY(double value) { renderedInsetSourceY.set(value); }

    public static DoubleProperty renderedInsetSourceWProperty() { return renderedInsetSourceW; }
    public static double getRenderedInsetSourceW() { return renderedInsetSourceW.get(); }
    public static void setRenderedInsetSourceW(double value) { renderedInsetSourceW.set(value); }

    public static DoubleProperty renderedInsetSourceHProperty() { return renderedInsetSourceH; }
    public static double getRenderedInsetSourceH() { return renderedInsetSourceH.get(); }
    public static void setRenderedInsetSourceH(double value) { renderedInsetSourceH.set(value); }

    public static IntegerProperty renderedInsetMagnificationProperty() { return renderedInsetMagnification; }
    public static int getRenderedInsetMagnification() { return renderedInsetMagnification.get(); }
    public static void setRenderedInsetMagnification(int value) { renderedInsetMagnification.set(value); }

    public static StringProperty renderedInsetPositionProperty() { return renderedInsetPosition; }
    public static String getRenderedInsetPosition() { return renderedInsetPosition.get(); }
    public static void setRenderedInsetPosition(String value) { renderedInsetPosition.set(value != null ? value : "UPPER_RIGHT"); }

    public static StringProperty renderedInsetFrameColorProperty() { return renderedInsetFrameColor; }
    public static String getRenderedInsetFrameColor() { return renderedInsetFrameColor.get(); }
    public static void setRenderedInsetFrameColor(String value) { renderedInsetFrameColor.set(value != null ? value : "#FFFF00"); }

    public static IntegerProperty renderedInsetFrameWidthProperty() { return renderedInsetFrameWidth; }
    public static int getRenderedInsetFrameWidth() { return renderedInsetFrameWidth.get(); }
    public static void setRenderedInsetFrameWidth(int value) { renderedInsetFrameWidth.set(value); }

    public static BooleanProperty renderedInsetConnectingLinesProperty() { return renderedInsetConnectingLines; }
    public static boolean isRenderedInsetConnectingLines() { return renderedInsetConnectingLines.get(); }
    public static void setRenderedInsetConnectingLines(boolean value) { renderedInsetConnectingLines.set(value); }

    // ==================== Mask ====================

    public static StringProperty maskTypeProperty() { return maskType; }
    public static String getMaskType() { return maskType.get(); }
    public static void setMaskType(String value) { maskType.set(value != null ? value : "BINARY"); }

    public static IntegerProperty maskBackgroundLabelProperty() { return maskBackgroundLabel; }
    public static int getMaskBackgroundLabel() { return maskBackgroundLabel.get(); }
    public static void setMaskBackgroundLabel(int value) { maskBackgroundLabel.set(value); }

    public static IntegerProperty maskBoundaryLabelProperty() { return maskBoundaryLabel; }
    public static int getMaskBoundaryLabel() { return maskBoundaryLabel.get(); }
    public static void setMaskBoundaryLabel(int value) { maskBoundaryLabel.set(value); }

    public static BooleanProperty maskEnableBoundaryProperty() { return maskEnableBoundary; }
    public static boolean isMaskEnableBoundary() { return maskEnableBoundary.get(); }
    public static void setMaskEnableBoundary(boolean value) { maskEnableBoundary.set(value); }

    public static StringProperty maskObjectSourceProperty() { return maskObjectSource; }
    public static String getMaskObjectSource() { return maskObjectSource.get(); }
    public static void setMaskObjectSource(String value) { maskObjectSource.set(value != null ? value : "ANNOTATIONS"); }

    public static DoubleProperty maskDownsampleProperty() { return maskDownsample; }
    public static double getMaskDownsample() { return maskDownsample.get(); }
    public static void setMaskDownsample(double value) { maskDownsample.set(value); }

    public static StringProperty maskFormatProperty() { return maskFormat; }
    public static String getMaskFormat() { return maskFormat.get(); }
    public static void setMaskFormat(String value) { maskFormat.set(value != null ? value : "PNG"); }

    public static BooleanProperty maskGrayscaleLutProperty() { return maskGrayscaleLut; }
    public static boolean isMaskGrayscaleLut() { return maskGrayscaleLut.get(); }
    public static void setMaskGrayscaleLut(boolean value) { maskGrayscaleLut.set(value); }

    public static BooleanProperty maskShuffleInstanceLabelsProperty() { return maskShuffleInstanceLabels; }
    public static boolean isMaskShuffleInstanceLabels() { return maskShuffleInstanceLabels.get(); }
    public static void setMaskShuffleInstanceLabels(boolean value) { maskShuffleInstanceLabels.set(value); }

    public static IntegerProperty maskBoundaryThicknessProperty() { return maskBoundaryThickness; }
    public static int getMaskBoundaryThickness() { return maskBoundaryThickness.get(); }
    public static void setMaskBoundaryThickness(int value) { maskBoundaryThickness.set(value); }

    public static BooleanProperty maskSkipEmptyImagesProperty() { return maskSkipEmptyImages; }
    public static boolean isMaskSkipEmptyImages() { return maskSkipEmptyImages.get(); }
    public static void setMaskSkipEmptyImages(boolean value) { maskSkipEmptyImages.set(value); }

    // ==================== Raw ====================

    public static StringProperty rawRegionTypeProperty() { return rawRegionType; }
    public static String getRawRegionType() { return rawRegionType.get(); }
    public static void setRawRegionType(String value) { rawRegionType.set(value != null ? value : "WHOLE_IMAGE"); }

    public static DoubleProperty rawDownsampleProperty() { return rawDownsample; }
    public static double getRawDownsample() { return rawDownsample.get(); }
    public static void setRawDownsample(double value) { rawDownsample.set(value); }

    public static StringProperty rawFormatProperty() { return rawFormat; }
    public static String getRawFormat() { return rawFormat.get(); }
    public static void setRawFormat(String value) { rawFormat.set(value != null ? value : "TIFF"); }

    public static IntegerProperty rawPaddingProperty() { return rawPadding; }
    public static int getRawPadding() { return rawPadding.get(); }
    public static void setRawPadding(int value) { rawPadding.set(value); }

    public static IntegerProperty rawPyramidLevelsProperty() { return rawPyramidLevels; }
    public static int getRawPyramidLevels() { return rawPyramidLevels.get(); }
    public static void setRawPyramidLevels(int value) { rawPyramidLevels.set(value); }

    public static IntegerProperty rawTileSizeProperty() { return rawTileSize; }
    public static int getRawTileSize() { return rawTileSize.get(); }
    public static void setRawTileSize(int value) { rawTileSize.set(value); }

    public static StringProperty rawCompressionProperty() { return rawCompression; }
    public static String getRawCompression() { return rawCompression.get(); }
    public static void setRawCompression(String value) { rawCompression.set(value != null ? value : "DEFAULT"); }

    // ==================== Tiled ====================

    public static IntegerProperty tiledTileSizeProperty() { return tiledTileSize; }
    public static int getTiledTileSize() { return tiledTileSize.get(); }
    public static void setTiledTileSize(int value) { tiledTileSize.set(value); }

    public static IntegerProperty tiledOverlapProperty() { return tiledOverlap; }
    public static int getTiledOverlap() { return tiledOverlap.get(); }
    public static void setTiledOverlap(int value) { tiledOverlap.set(value); }

    public static DoubleProperty tiledDownsampleProperty() { return tiledDownsample; }
    public static double getTiledDownsample() { return tiledDownsample.get(); }
    public static void setTiledDownsample(double value) { tiledDownsample.set(value); }

    public static StringProperty tiledImageFormatProperty() { return tiledImageFormat; }
    public static String getTiledImageFormat() { return tiledImageFormat.get(); }
    public static void setTiledImageFormat(String value) { tiledImageFormat.set(value != null ? value : "TIFF"); }

    public static BooleanProperty tiledAnnotatedOnlyProperty() { return tiledAnnotatedOnly; }
    public static boolean isTiledAnnotatedOnly() { return tiledAnnotatedOnly.get(); }
    public static void setTiledAnnotatedOnly(boolean value) { tiledAnnotatedOnly.set(value); }

    public static BooleanProperty tiledExportJsonProperty() { return tiledExportJson; }
    public static boolean isTiledExportJson() { return tiledExportJson.get(); }
    public static void setTiledExportJson(boolean value) { tiledExportJson.set(value); }

    public static BooleanProperty tiledEnableLabelsProperty() { return tiledEnableLabels; }
    public static boolean isTiledEnableLabels() { return tiledEnableLabels.get(); }
    public static void setTiledEnableLabels(boolean value) { tiledEnableLabels.set(value); }

    public static StringProperty tiledLabelFormatProperty() { return tiledLabelFormat; }
    public static String getTiledLabelFormat() { return tiledLabelFormat.get(); }
    public static void setTiledLabelFormat(String value) { tiledLabelFormat.set(value != null ? value : "PNG"); }

    // ==================== Object Crops ====================

    public static StringProperty objectCropTypeProperty() { return objectCropType; }
    public static String getObjectCropType() { return objectCropType.get(); }
    public static void setObjectCropType(String value) { objectCropType.set(value != null ? value : "DETECTIONS"); }

    public static IntegerProperty objectCropSizeProperty() { return objectCropSize; }
    public static int getObjectCropSize() { return objectCropSize.get(); }
    public static void setObjectCropSize(int value) { objectCropSize.set(value); }

    public static IntegerProperty objectCropPaddingProperty() { return objectCropPadding; }
    public static int getObjectCropPadding() { return objectCropPadding.get(); }
    public static void setObjectCropPadding(int value) { objectCropPadding.set(value); }

    public static DoubleProperty objectCropDownsampleProperty() { return objectCropDownsample; }
    public static double getObjectCropDownsample() { return objectCropDownsample.get(); }
    public static void setObjectCropDownsample(double value) { objectCropDownsample.set(value); }

    public static StringProperty objectCropLabelFormatProperty() { return objectCropLabelFormat; }
    public static String getObjectCropLabelFormat() { return objectCropLabelFormat.get(); }
    public static void setObjectCropLabelFormat(String value) { objectCropLabelFormat.set(value != null ? value : "SUBDIRECTORY"); }

    public static StringProperty objectCropFormatProperty() { return objectCropFormat; }
    public static String getObjectCropFormat() { return objectCropFormat.get(); }
    public static void setObjectCropFormat(String value) { objectCropFormat.set(value != null ? value : "PNG"); }

    // ==================== Panel / Montage ====================

    public static StringProperty panelRecipeCategoryProperty() { return panelRecipeCategory; }
    public static String getPanelRecipeCategory() { return panelRecipeCategory.get(); }
    public static void setPanelRecipeCategory(String value) { panelRecipeCategory.set(value != null ? value : "RENDERED"); }

    public static IntegerProperty panelRowsProperty() { return panelRows; }
    public static int getPanelRows() { return panelRows.get(); }
    public static void setPanelRows(int value) { panelRows.set(value); }

    public static IntegerProperty panelColsProperty() { return panelCols; }
    public static int getPanelCols() { return panelCols.get(); }
    public static void setPanelCols(int value) { panelCols.set(value); }

    public static IntegerProperty panelSeededCountProperty() { return panelSeededCount; }
    public static int getPanelSeededCount() { return panelSeededCount.get(); }
    public static void setPanelSeededCount(int value) { panelSeededCount.set(value); }

    public static IntegerProperty panelGutterXProperty() { return panelGutterX; }
    public static int getPanelGutterX() { return panelGutterX.get(); }
    public static void setPanelGutterX(int value) { panelGutterX.set(value); }

    public static IntegerProperty panelGutterYProperty() { return panelGutterY; }
    public static int getPanelGutterY() { return panelGutterY.get(); }
    public static void setPanelGutterY(int value) { panelGutterY.set(value); }

    public static StringProperty panelBackgroundColorProperty() { return panelBackgroundColor; }
    public static String getPanelBackgroundColor() { return panelBackgroundColor.get(); }
    public static void setPanelBackgroundColor(String value) { panelBackgroundColor.set(value != null ? value : "#FFFFFF"); }

    public static StringProperty panelCellFitModeProperty() { return panelCellFitMode; }
    public static String getPanelCellFitMode() { return panelCellFitMode.get(); }
    public static void setPanelCellFitMode(String value) { panelCellFitMode.set(value != null ? value : "FIT_LETTERBOX"); }

    public static StringProperty panelFormatProperty() { return panelFormat; }
    public static String getPanelFormat() { return panelFormat.get(); }
    public static void setPanelFormat(String value) { panelFormat.set(value != null ? value : "PNG"); }

    public static BooleanProperty panelShowFilenameCaptionProperty() { return panelShowFilenameCaption; }
    public static boolean isPanelShowFilenameCaption() { return panelShowFilenameCaption.get(); }
    public static void setPanelShowFilenameCaption(boolean value) { panelShowFilenameCaption.set(value); }

    public static StringProperty panelCaptionPositionProperty() { return panelCaptionPosition; }
    public static String getPanelCaptionPosition() { return panelCaptionPosition.get(); }
    public static void setPanelCaptionPosition(String value) { panelCaptionPosition.set(value != null ? value : "BELOW"); }

    public static StringProperty panelMetadataFieldsProperty() { return panelMetadataFields; }
    public static String getPanelMetadataFields() { return panelMetadataFields.get(); }
    public static void setPanelMetadataFields(String value) { panelMetadataFields.set(value != null ? value : ""); }

    public static IntegerProperty panelCaptionFontSizeProperty() { return panelCaptionFontSize; }
    public static int getPanelCaptionFontSize() { return panelCaptionFontSize.get(); }
    public static void setPanelCaptionFontSize(int value) { panelCaptionFontSize.set(value); }

    public static StringProperty panelCaptionColorProperty() { return panelCaptionColor; }
    public static String getPanelCaptionColor() { return panelCaptionColor.get(); }
    public static void setPanelCaptionColor(String value) { panelCaptionColor.set(value != null ? value : "#000000"); }

    public static StringProperty panelFilenameProperty() { return panelFilename; }
    public static String getPanelFilename() { return panelFilename.get(); }
    public static void setPanelFilename(String value) { panelFilename.set(value != null ? value : "panel_figure"); }

    public static BooleanProperty panelShowIntroDialogProperty() { return panelShowIntroDialog; }
    public static boolean isPanelShowIntroDialog() { return panelShowIntroDialog.get(); }
    public static void setPanelShowIntroDialog(boolean value) { panelShowIntroDialog.set(value); }

    public static StringProperty panelLabelStyleProperty() { return panelLabelStyle; }
    public static String getPanelLabelStyle() { return panelLabelStyle.get(); }
    public static void setPanelLabelStyle(String value) { panelLabelStyle.set(value != null ? value : "NONE"); }

    public static StringProperty panelLabelPositionProperty() { return panelLabelPosition; }
    public static String getPanelLabelPosition() { return panelLabelPosition.get(); }
    public static void setPanelLabelPosition(String value) { panelLabelPosition.set(value != null ? value : "UPPER_LEFT"); }

    public static IntegerProperty panelLabelFontSizeProperty() { return panelLabelFontSize; }
    public static int getPanelLabelFontSize() { return panelLabelFontSize.get(); }
    public static void setPanelLabelFontSize(int value) { panelLabelFontSize.set(value); }

    public static BooleanProperty panelLabelBoldProperty() { return panelLabelBold; }
    public static boolean isPanelLabelBold() { return panelLabelBold.get(); }
    public static void setPanelLabelBold(boolean value) { panelLabelBold.set(value); }

    public static StringProperty panelLabelColorProperty() { return panelLabelColor; }
    public static String getPanelLabelColor() { return panelLabelColor.get(); }
    public static void setPanelLabelColor(String value) { panelLabelColor.set(value != null ? value : "#FFFFFF"); }

    public static boolean isPanelFixedCellSize() { return panelFixedCellSize.get(); }
    public static void setPanelFixedCellSize(boolean value) { panelFixedCellSize.set(value); }

    public static int getPanelCellWidth() { return panelCellWidth.get(); }
    public static void setPanelCellWidth(int value) { panelCellWidth.set(value); }

    public static int getPanelCellHeight() { return panelCellHeight.get(); }
    public static void setPanelCellHeight(int value) { panelCellHeight.set(value); }

    public static boolean isPanelMatchScale() { return panelMatchScale.get(); }
    public static void setPanelMatchScale(boolean value) { panelMatchScale.set(value); }

    public static String getPanelLegendMode() { return panelLegendMode.get(); }
    public static void setPanelLegendMode(String value) { panelLegendMode.set(value != null ? value : "RIGHT"); }

    /** Chosen journal id; empty means none. */
    public static String getPanelJournal() { return panelJournal.get(); }
    public static void setPanelJournal(String value) { panelJournal.set(value != null ? value : ""); }

    public static String getPanelJournalColumn() { return panelJournalColumn.get(); }
    public static void setPanelJournalColumn(String value) { panelJournalColumn.set(value != null ? value : ""); }

    /** Figure resolution for the journal check; 0 means not set. */
    public static int getPanelFigureDpi() { return panelFigureDpi.get(); }
    public static void setPanelFigureDpi(int value) { panelFigureDpi.set(Math.max(0, value)); }

    /** Custom journal values as typed; empty means not set. */
    public static String getPanelCustomJournalColumn1() { return panelCustomJournalColumn1.get(); }
    public static void setPanelCustomJournalColumn1(String value) { panelCustomJournalColumn1.set(value != null ? value : ""); }
    public static String getPanelCustomJournalColumn2() { return panelCustomJournalColumn2.get(); }
    public static void setPanelCustomJournalColumn2(String value) { panelCustomJournalColumn2.set(value != null ? value : ""); }
    public static String getPanelCustomJournalMaxHeight() { return panelCustomJournalMaxHeight.get(); }
    public static void setPanelCustomJournalMaxHeight(String value) { panelCustomJournalMaxHeight.set(value != null ? value : ""); }
    public static String getPanelCustomJournalMinFont() { return panelCustomJournalMinFont.get(); }
    public static void setPanelCustomJournalMinFont(String value) { panelCustomJournalMinFont.set(value != null ? value : ""); }
    public static String getPanelCustomJournalMinDpi() { return panelCustomJournalMinDpi.get(); }
    public static void setPanelCustomJournalMinDpi(String value) { panelCustomJournalMinDpi.set(value != null ? value : ""); }

    public static String getPanelTextBackground() { return panelTextBackground.get(); }
    public static void setPanelTextBackground(String value) { panelTextBackground.set(value != null ? value : "AUTO"); }

    public static String getPanelScaleBarMode() { return panelScaleBarMode.get(); }
    public static void setPanelScaleBarMode(String value) { panelScaleBarMode.set(value != null ? value : "NONE"); }

    public static String getPanelScaleBarPosition() { return panelScaleBarPosition.get(); }
    public static void setPanelScaleBarPosition(String value) { panelScaleBarPosition.set(value != null ? value : "LOWER_RIGHT"); }

    public static double getPanelScaleBarLength() { return panelScaleBarLength.get(); }
    public static void setPanelScaleBarLength(double value) { panelScaleBarLength.set(value); }

    public static String getPanelScaleBarColor() { return panelScaleBarColor.get(); }
    public static void setPanelScaleBarColor(String value) { panelScaleBarColor.set(value != null ? value : "#FFFFFF"); }

    public static int getPanelScaleBarFontSize() { return panelScaleBarFontSize.get(); }
    public static void setPanelScaleBarFontSize(int value) { panelScaleBarFontSize.set(value); }

    public static boolean isPanelScaleBarBold() { return panelScaleBarBold.get(); }
    public static void setPanelScaleBarBold(boolean value) { panelScaleBarBold.set(value); }

    // --- Panel inset ---
    public static boolean isPanelInsetShow() { return panelInsetShow.get(); }
    public static void setPanelInsetShow(boolean value) { panelInsetShow.set(value); }
    public static String getPanelInsetSource() { return panelInsetSource.get(); }
    public static void setPanelInsetSource(String value) { panelInsetSource.set(value != null ? value : "ANNOTATION"); }
    public static String getPanelInsetSourceClass() { return panelInsetSourceClass.get(); }
    public static void setPanelInsetSourceClass(String value) { panelInsetSourceClass.set(value != null ? value : ""); }
    public static double getPanelInsetSourceX() { return panelInsetSourceX.get(); }
    public static void setPanelInsetSourceX(double value) { panelInsetSourceX.set(value); }
    public static double getPanelInsetSourceY() { return panelInsetSourceY.get(); }
    public static void setPanelInsetSourceY(double value) { panelInsetSourceY.set(value); }
    public static double getPanelInsetSourceW() { return panelInsetSourceW.get(); }
    public static void setPanelInsetSourceW(double value) { panelInsetSourceW.set(value); }
    public static double getPanelInsetSourceH() { return panelInsetSourceH.get(); }
    public static void setPanelInsetSourceH(double value) { panelInsetSourceH.set(value); }
    public static int getPanelInsetMagnification() { return panelInsetMagnification.get(); }
    public static void setPanelInsetMagnification(int value) { panelInsetMagnification.set(value); }
    public static String getPanelInsetPosition() { return panelInsetPosition.get(); }
    public static void setPanelInsetPosition(String value) { panelInsetPosition.set(value != null ? value : "UPPER_RIGHT"); }
    public static String getPanelInsetFrameColor() { return panelInsetFrameColor.get(); }
    public static void setPanelInsetFrameColor(String value) { panelInsetFrameColor.set(value != null ? value : "#FFFF00"); }
    public static int getPanelInsetFrameWidth() { return panelInsetFrameWidth.get(); }
    public static void setPanelInsetFrameWidth(int value) { panelInsetFrameWidth.set(value); }

    // ==================== Recipe snapshot / restore ====================

    /**
     * Mapping of every {@code quiet.<category>.*} preference key to its live
     * typed property, used to snapshot and restore single-image recipe
     * settings. Only the four single-image categories are represented.
     */
    private static java.util.Map<String, javafx.beans.property.Property<?>>
            recipeKeysFor(ExportCategory category) {
        var map = new java.util.LinkedHashMap<String, javafx.beans.property.Property<?>>();
        switch (category) {
            case RENDERED -> {
                map.put(PREFIX + "rendered.mode", renderedMode);
                map.put(PREFIX + "rendered.classifierName", renderedClassifierName);
                map.put(PREFIX + "rendered.opacity", renderedOpacity);
                map.put(PREFIX + "rendered.downsample", renderedDownsample);
                map.put(PREFIX + "rendered.format", renderedFormat);
                map.put(PREFIX + "rendered.includeAnnotations", renderedIncludeAnnotations);
                map.put(PREFIX + "rendered.includeDetections", renderedIncludeDetections);
                map.put(PREFIX + "rendered.fillAnnotations", renderedFillAnnotations);
                map.put(PREFIX + "rendered.showNames", renderedShowNames);
                map.put(PREFIX + "rendered.annotationTextClass", renderedAnnotationTextClass);
                map.put(PREFIX + "rendered.annotationTextFontSize", renderedAnnotationTextFontSize);
                map.put(PREFIX + "rendered.displayMode", renderedDisplayMode);
                map.put(PREFIX + "rendered.displayPresetName", renderedDisplayPresetName);
                map.put(PREFIX + "rendered.showScaleBar", renderedShowScaleBar);
                map.put(PREFIX + "rendered.scaleBarPosition", renderedScaleBarPosition);
                map.put(PREFIX + "rendered.scaleBarColor", renderedScaleBarColor);
                map.put(PREFIX + "rendered.scaleBarFontSize", renderedScaleBarFontSize);
                map.put(PREFIX + "rendered.scaleBarBold", renderedScaleBarBold);
                map.put(PREFIX + "rendered.scaleBarBackgroundBox", renderedScaleBarBackgroundBox);
                map.put(PREFIX + "rendered.showChannelLegend", renderedShowChannelLegend);
                map.put(PREFIX + "rendered.showObjectLegend", renderedShowObjectLegend);
                map.put(PREFIX + "rendered.legendPosition", renderedLegendPosition);
                map.put(PREFIX + "rendered.textBackground", renderedTextBackground);
                map.put(PREFIX + "rendered.textColor", renderedTextColor);
                map.put(PREFIX + "rendered.regionType", renderedRegionType);
                map.put(PREFIX + "rendered.padding", renderedPadding);
                map.put(PREFIX + "rendered.densityMapName", renderedDensityMapName);
                map.put(PREFIX + "rendered.colormapName", renderedColormapName);
                map.put(PREFIX + "rendered.mapSource", renderedMapSource);
                map.put(PREFIX + "rendered.mapFilePattern", renderedMapFilePattern);
                map.put(PREFIX + "rendered.mapChannel", renderedMapChannel);
                map.put(PREFIX + "rendered.mapRangeMode", renderedMapRangeMode);
                map.put(PREFIX + "rendered.mapRangeMin", renderedMapRangeMin);
                map.put(PREFIX + "rendered.mapRangeMax", renderedMapRangeMax);
                map.put(PREFIX + "rendered.mapLowPercentile", renderedMapLowPercentile);
                map.put(PREFIX + "rendered.mapHighPercentile", renderedMapHighPercentile);
                map.put(PREFIX + "rendered.mapLabel", renderedMapLabel);
                map.put(PREFIX + "rendered.showColorScaleBar", renderedShowColorScaleBar);
                map.put(PREFIX + "rendered.colorScaleBarPosition", renderedColorScaleBarPosition);
                map.put(PREFIX + "rendered.colorScaleBarFontSize", renderedColorScaleBarFontSize);
                map.put(PREFIX + "rendered.colorScaleBarBold", renderedColorScaleBarBold);
                map.put(PREFIX + "rendered.showPanelLabel", renderedShowPanelLabel);
                map.put(PREFIX + "rendered.panelLabelText", renderedPanelLabelText);
                map.put(PREFIX + "rendered.panelLabelPosition", renderedPanelLabelPosition);
                map.put(PREFIX + "rendered.panelLabelFontSize", renderedPanelLabelFontSize);
                map.put(PREFIX + "rendered.panelLabelBold", renderedPanelLabelBold);
                map.put(PREFIX + "rendered.splitChannels", renderedSplitChannels);
                map.put(PREFIX + "rendered.splitChannelsGrayscale", renderedSplitChannelsGrayscale);
                map.put(PREFIX + "rendered.splitChannelColorBorder", renderedSplitChannelColorBorder);
                map.put(PREFIX + "rendered.channelColorLegend", renderedChannelColorLegend);
                map.put(PREFIX + "rendered.channelColorLegendPosition", renderedChannelColorLegendPosition);
                map.put(PREFIX + "rendered.splitStains", renderedSplitStains);
                map.put(PREFIX + "rendered.splitStainsIncludeResidual", renderedSplitStainsIncludeResidual);
                map.put(PREFIX + "rendered.splitStainsGrayscale", renderedSplitStainsGrayscale);
                map.put(PREFIX + "rendered.splitStainsColorBorder", renderedSplitStainsColorBorder);
                map.put(PREFIX + "rendered.splitStainsColorLegend", renderedSplitStainsColorLegend);
                map.put(PREFIX + "rendered.matchedDisplayPercentile", renderedMatchedDisplayPercentile);
                map.put(PREFIX + "rendered.svgMaxVectorDetections", renderedSvgMaxVectorDetections);
                map.put(PREFIX + "rendered.showInfoLabel", renderedShowInfoLabel);
                map.put(PREFIX + "rendered.infoLabelTemplate", renderedInfoLabelTemplate);
                map.put(PREFIX + "rendered.infoLabelPosition", renderedInfoLabelPosition);
                map.put(PREFIX + "rendered.infoLabelFontSize", renderedInfoLabelFontSize);
                map.put(PREFIX + "rendered.infoLabelBold", renderedInfoLabelBold);
                map.put(PREFIX + "rendered.targetDpi", renderedTargetDpi);
                map.put(PREFIX + "rendered.resolutionMode", renderedResolutionMode);
                map.put(PREFIX + "rendered.showInset", renderedShowInset);
                map.put(PREFIX + "rendered.insetSourceX", renderedInsetSourceX);
                map.put(PREFIX + "rendered.insetSourceY", renderedInsetSourceY);
                map.put(PREFIX + "rendered.insetSourceW", renderedInsetSourceW);
                map.put(PREFIX + "rendered.insetSourceH", renderedInsetSourceH);
                map.put(PREFIX + "rendered.insetMagnification", renderedInsetMagnification);
                map.put(PREFIX + "rendered.insetPosition", renderedInsetPosition);
                map.put(PREFIX + "rendered.insetFrameColor", renderedInsetFrameColor);
                map.put(PREFIX + "rendered.insetFrameWidth", renderedInsetFrameWidth);
                map.put(PREFIX + "rendered.insetConnectingLines", renderedInsetConnectingLines);
            }
            case MASK -> {
                map.put(PREFIX + "mask.maskType", maskType);
                map.put(PREFIX + "mask.backgroundLabel", maskBackgroundLabel);
                map.put(PREFIX + "mask.boundaryLabel", maskBoundaryLabel);
                map.put(PREFIX + "mask.enableBoundary", maskEnableBoundary);
                map.put(PREFIX + "mask.objectSource", maskObjectSource);
                map.put(PREFIX + "mask.downsample", maskDownsample);
                map.put(PREFIX + "mask.format", maskFormat);
                map.put(PREFIX + "mask.grayscaleLut", maskGrayscaleLut);
                map.put(PREFIX + "mask.shuffleInstanceLabels", maskShuffleInstanceLabels);
                map.put(PREFIX + "mask.boundaryThickness", maskBoundaryThickness);
                map.put(PREFIX + "mask.skipEmptyImages", maskSkipEmptyImages);
            }
            case RAW -> {
                map.put(PREFIX + "raw.regionType", rawRegionType);
                map.put(PREFIX + "raw.downsample", rawDownsample);
                map.put(PREFIX + "raw.format", rawFormat);
                map.put(PREFIX + "raw.padding", rawPadding);
                map.put(PREFIX + "raw.pyramidLevels", rawPyramidLevels);
                map.put(PREFIX + "raw.tileSize", rawTileSize);
                map.put(PREFIX + "raw.compression", rawCompression);
            }
            case OBJECT_CROPS -> {
                map.put(PREFIX + "objectCrops.objectType", objectCropType);
                map.put(PREFIX + "objectCrops.cropSize", objectCropSize);
                map.put(PREFIX + "objectCrops.padding", objectCropPadding);
                map.put(PREFIX + "objectCrops.downsample", objectCropDownsample);
                map.put(PREFIX + "objectCrops.labelFormat", objectCropLabelFormat);
                map.put(PREFIX + "objectCrops.format", objectCropFormat);
            }
            case TILED, PANEL -> {
                // No recipe snapshot for these categories.
            }
        }
        return map;
    }

    /**
     * The set of {@code quiet.<category>.*} preference keys that make up a
     * complete recipe for a category. Used to validate that a loaded recipe
     * is not missing keys before it is applied.
     *
     * @param category one of the four single-image categories
     * @return the ordered key set (empty for TILED/PANEL)
     */
    public static java.util.Set<String> recipeKeyNames(ExportCategory category) {
        return recipeKeysFor(category).keySet();
    }

    /**
     * The recipe keys a loaded recipe lacks for its category. Keys added after recipes
     * first shipped are not counted, since {@link #restoreCategoryPreferences} sets them to
     * their defaults.
     *
     * @param category the recipe's category
     * @param settings the recipe's key/value settings
     * @return the missing keys, in recipe order; empty when the recipe is complete
     */
    public static java.util.List<String> missingRecipeKeys(ExportCategory category,
                                                           java.util.Map<String, String> settings) {
        var filled = withRecipeDefaults(settings);
        var missing = new java.util.ArrayList<String>();
        for (String key : recipeKeyNames(category)) {
            if (!filled.containsKey(key)) {
                missing.add(key);
            }
        }
        return missing;
    }

    /** Recipe keys added after recipes first shipped, with the value an older recipe means. */
    private static final java.util.Map<String, String> RECIPE_DEFAULTS_WHEN_ABSENT = java.util.Map.of(
            PREFIX + "rendered.annotationTextClass", "",
            PREFIX + "rendered.annotationTextFontSize", "0");

    /**
     * A recipe snapshot with the defaults filled in for settings it predates, so an older
     * recipe turns a newer setting off instead of keeping the current value.
     *
     * @param snapshot the recipe key/value snapshot
     * @return a copy with the missing newer keys at their defaults
     */
    public static java.util.Map<String, String> withRecipeDefaults(java.util.Map<String, String> snapshot) {
        var filled = new java.util.LinkedHashMap<String, String>(snapshot);
        RECIPE_DEFAULTS_WHEN_ABSENT.forEach(filled::putIfAbsent);
        return filled;
    }

    /**
     * Capture the current single-image preference values for a category as a
     * flat string map suitable for {@link qupath.ext.quiet.export.ExportRecipe}.
     *
     * @param category one of the four single-image categories
     * @return an ordered key/value snapshot (empty for TILED/PANEL)
     */
    public static java.util.Map<String, String> snapshotCategoryPreferences(
            ExportCategory category) {
        var snapshot = new java.util.LinkedHashMap<String, String>();
        for (var entry : recipeKeysFor(category).entrySet()) {
            Object value = entry.getValue().getValue();
            snapshot.put(entry.getKey(), value != null ? value.toString() : "");
        }
        return snapshot;
    }

    /**
     * Restore single-image preference values for a category from a recipe
     * snapshot. Unknown keys are ignored; unparseable values keep the existing
     * value. Each value is parsed according to the typed property and clamped
     * by the receiving config pane on its next build.
     *
     * @param category one of the four single-image categories
     * @param snapshot the recipe key/value snapshot (may contain extra keys)
     */
    @SuppressWarnings("unchecked")
    public static void restoreCategoryPreferences(ExportCategory category,
                                                  java.util.Map<String, String> snapshot) {
        if (snapshot == null) {
            return;
        }
        snapshot = withRecipeDefaults(snapshot);
        for (var entry : recipeKeysFor(category).entrySet()) {
            String raw = snapshot.get(entry.getKey());
            if (raw == null) {
                continue;
            }
            javafx.beans.property.Property<?> prop = entry.getValue();
            try {
                if (prop instanceof IntegerProperty ip) {
                    ip.set((int) Double.parseDouble(raw.trim()));
                } else if (prop instanceof DoubleProperty dp) {
                    dp.set(Double.parseDouble(raw.trim()));
                } else if (prop instanceof BooleanProperty bp) {
                    bp.set(Boolean.parseBoolean(raw.trim()));
                } else if (prop instanceof StringProperty sp) {
                    sp.set(raw);
                }
            } catch (NumberFormatException e) {
                // Leave the existing value in place for an unparseable entry.
            }
        }
    }
}
