package qupath.ext.quiet.ui;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import org.controlsfx.control.CheckComboBox;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.StringConverter;

import qupath.ext.quiet.export.ClassNames;
import qupath.ext.quiet.export.ColorBlindSimulator;
import qupath.ext.quiet.export.MapOverlaySource;
import qupath.ext.quiet.export.OutputFormat;
import qupath.ext.quiet.export.RenderedExportConfig;
import qupath.ext.quiet.export.RenderedExportConfig.DisplaySettingsMode;
import qupath.ext.quiet.export.RenderedImageExporter;
import qupath.ext.quiet.export.ScaleBarRenderer;
import qupath.ext.quiet.export.TextBackground;
import qupath.ext.quiet.export.TiffDescription;
import qupath.ext.quiet.preferences.QuietPreferences;
import qupath.fx.utils.FXUtils;
import qupath.lib.analysis.heatmaps.DensityMaps;
import qupath.lib.analysis.heatmaps.DensityMaps.DensityMapBuilder;
import qupath.lib.classifiers.pixel.PixelClassificationImageServer;
import qupath.lib.classifiers.pixel.PixelClassifier;
import qupath.lib.color.ColorMaps;
import qupath.lib.display.settings.DisplaySettingUtils;
import qupath.lib.display.settings.ImageDisplaySettings;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.gui.viewer.overlays.PixelClassificationOverlay;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServer;
import qupath.lib.images.servers.ImageServers;
import qupath.lib.objects.classes.PathClass;

/**
 * Step 2a of the export wizard: Configure rendered image export.
 */
public class RenderedConfigPane extends VBox {

    private static final Logger logger = LoggerFactory.getLogger(RenderedConfigPane.class);
    private static final ResourceBundle resources =
            ResourceBundle.getBundle("qupath.ext.quiet.ui.strings");

    /** Sentinel value stored in config classifierName to indicate "use the active overlay". */
    static final String ACTIVE_OVERLAY_SENTINEL = "\u0000__ACTIVE_OVERLAY__";

    /** Display label shown in the classifier combo for the active overlay option. */
    static final String ACTIVE_OVERLAY_DISPLAY_LABEL = "(Active Overlay)";

    private final QuPathGUI qupath;

    private ComboBox<RenderedExportConfig.RegionType> regionTypeCombo;
    private CheckComboBox<String> classificationCombo;
    private Label classificationFilterLabel;
    private HBox classificationFilterBox;
    private Label paddingLabel;
    private Spinner<Integer> paddingSpinner;

    private ComboBox<RenderedExportConfig.RenderMode> modeCombo;
    private ComboBox<DisplaySettingsMode> displaySettingsCombo;
    private ComboBox<String> presetNameCombo;
    private ComboBox<String> classifierCombo;
    private Slider opacitySlider;
    private Label opacityValueLabel;
    private ComboBox<Double> downsampleCombo;
    private ComboBox<OutputFormat> formatCombo;
    private CheckBox includeAnnotationsCheck;
    private CheckBox includeDetectionsCheck;
    private CheckBox fillAnnotationsCheck;
    private CheckBox showNamesCheck;
    private Label annotationTextClassLabel;
    private ComboBox<String> annotationTextClassCombo;
    private Label annotationTextFontSizeLabel;
    private Spinner<Integer> annotationTextFontSizeSpinner;
    private CheckBox showScaleBarCheck;
    private ComboBox<ScaleBarRenderer.Position> scaleBarPositionCombo;
    private ColorPicker scaleBarColorPicker;
    private Spinner<Integer> scaleBarFontSizeSpinner;
    private CheckBox scaleBarBoldCheck;
    private CheckBox scaleBarBackgroundBoxCheck;
    private Label scaleBarColorHintLabel;
    private CheckBox showChannelLegendCheck;
    private CheckBox showObjectLegendCheck;
    private Label legendPositionLabel;
    private ComboBox<ScaleBarRenderer.Position> legendPositionCombo;
    private Label textBackgroundLabel;
    private ComboBox<TextBackground> textBackgroundCombo;
    private Label textColorLabel;
    private CheckBox textColorAutoCheck;
    private ColorPicker textColorPicker;
    private HBox textColorBox;
    private Button previewButton;

    // Density map controls
    private ComboBox<String> densityMapCombo;
    private Label densityMapLabel;
    private HBox densityMapBox;
    private ComboBox<String> colormapCombo;
    private Label colormapLabel;

    // Map overlay source and color range
    private ComboBox<RenderedExportConfig.MapSource> mapSourceCombo;
    private Label mapSourceLabel;
    private ComboBox<String> mapFilePatternCombo;
    private Label mapFileLabel;
    private HBox mapFileBox;
    private Label mapFileStatusLabel;
    private ComboBox<String> mapChannelCombo;
    private Label mapChannelLabel;
    private ComboBox<RenderedExportConfig.MapRangeMode> mapRangeCombo;
    private Label mapRangeLabel;
    private TextField mapRangeMinField;
    private TextField mapRangeMaxField;
    private Label mapFixedLabel;
    private HBox mapFixedBox;
    private Spinner<Double> mapLowPercentileSpinner;
    private Spinner<Double> mapHighPercentileSpinner;
    private Label mapPercentileLabel;
    private HBox mapPercentileBox;
    private Label mapSharedNoteLabel;
    private CheckBox mapHideAtOrBelowMinCheck;
    private Label mapChannelNoteLabel;
    /** Angle period by channel name, from the open image's map file. */
    private final java.util.Map<String, Double> mapChannelAxial = new java.util.HashMap<>();
    /** Class names by class-index channel name, from the open image's map file. */
    private final java.util.Map<String, List<String>> mapChannelClasses = new java.util.HashMap<>();
    /** The angle channel whose color map and range defaults were last applied. */
    private String angleDefaultsAppliedFor;
    private TextField mapLabelField;
    private Label mapLabelLabel;
    /** The title last filled in from the channel, replaced while the user has not edited it. */
    private String lastAutoMapLabel = "";
    /** Units of the last checked map file's channels, by channel name. */
    private final java.util.Map<String, String> mapChannelUnits = new java.util.HashMap<>();

    /** Example patterns offered in the map file box. */
    private static final List<String> MAP_PATTERN_EXAMPLES = List.of(
            "{imageDir}/{imageBase}_map.ome.tif",
            "{project}/maps/{imageSafe}.ome.tif",
            "{project}/fiber-analysis/density-maps/{imageSafe}_density.ome.tif",
            "{project}/fiber-analysis/classifier-maps/{imageSafe}_*.ome.tif");

    // Color scale bar controls
    private CheckBox showColorScaleBarCheck;
    private ComboBox<ScaleBarRenderer.Position> colorScaleBarPositionCombo;
    private Label colorScaleBarPositionLabel;
    private Spinner<Integer> colorScaleBarFontSizeSpinner;
    private Label colorScaleBarFontSizeLabel;
    private CheckBox colorScaleBarBoldCheck;

    // Panel label controls
    private CheckBox showPanelLabelCheck;
    private TextField panelLabelTextField;
    private Label panelLabelTextLabel;
    private ComboBox<ScaleBarRenderer.Position> panelLabelPositionCombo;
    private Label panelLabelPositionLabel;
    private Spinner<Integer> panelLabelFontSizeSpinner;
    private Label panelLabelFontSizeLabel;
    private CheckBox panelLabelBoldCheck;

    // Split-channel controls
    private CheckBox splitChannelsCheck;
    private CheckBox splitChannelsGrayscaleCheck;
    private CheckBox splitChannelColorBorderCheck;
    private CheckBox channelColorLegendCheck;
    private ComboBox<ScaleBarRenderer.Position> channelColorLegendPositionCombo;
    private Label channelColorLegendPositionLabel;

    /** Amber warning shown above the Preview button when overlays share a corner. */
    private Label overlayCollisionWarningLabel;
    private Label splitChannelNoteLabel;

    // Split-stains (color deconvolution) controls
    private CheckBox splitStainsCheck;
    private CheckBox splitStainsIncludeResidualCheck;
    private CheckBox splitStainsGrayscaleCheck;
    private CheckBox splitStainsColorBorderCheck;
    private CheckBox splitStainsColorLegendCheck;
    private Label splitStainsNoteLabel;

    // Global matched controls
    private Label matchedPercentileLabel;
    private Spinner<Double> matchedPercentileSpinner;

    // DPI resolution controls
    private ComboBox<String> resolutionModeCombo;
    private Label resolutionModeLabel;
    private Label downsampleLabel;
    private Spinner<Integer> dpiSpinner;
    private Label dpiLabel;
    private Label dpiNoteLabel;

    // Info label controls
    private CheckBox showInfoLabelCheck;
    private TextField infoLabelTemplateField;
    private Label infoLabelTemplateLabel;
    private Label infoLabelPlaceholderRef;
    private Label infoLabelPreviewLabel;
    private ComboBox<ScaleBarRenderer.Position> infoLabelPositionCombo;
    private Label infoLabelPositionLabel;
    private Spinner<Integer> infoLabelFontSizeSpinner;
    private Label infoLabelFontSizeLabel;
    private CheckBox infoLabelBoldCheck;

    // Format info label
    private Label formatInfoLabel;

    // SVG vector-detection cap
    private Label svgVectorCapLabel;
    private Spinner<Integer> svgVectorCapSpinner;
    private Label svgVectorCapNoteLabel;

    // Labels promoted for tooltip wiring (were inline new Label(...))
    private Label modeLabel;
    private Label regionTypeLabel;
    private Label displaySettingsLabel;
    private Label opacityLabel;
    private Label formatLabel;

    // Controls needing visibility toggling
    private Label classifierLabel;
    private HBox classifierBox;
    private Label presetLabel;
    private HBox presetBox;
    private Label scaleBarPositionLabel;
    private Label scaleBarColorLabel;
    private Label scaleBarFontSizeLabel;

    // Section TitledPanes needing visibility toggling
    private TitledPane imageSettingsSection;
    private TitledPane overlaySourceSection;
    private TitledPane objectOverlaysSection;
    private TitledPane splitChannelSection;
    private TitledPane splitStainsSection;
    private TitledPane scaleBarSection;
    private TitledPane colorScaleBarSection;
    private TitledPane infoLabelSection;

    // Simple mode state
    private boolean simpleMode;

    /** True while saved settings are being applied to the controls. */
    private boolean restoringPreferences;

    /** True while {@link #maybeSwitchToSvg} sets the format, so it is not taken as the user's pick. */
    private boolean switchingToSvg;

    // Live preview: one window, re-rendered when a setting changes while it is open
    private Stage previewStage;
    private ImageView previewView;
    private Label previewStatus;
    private BufferedImage previewRendered;
    private ComboBox<ColorBlindSimulator.Type> previewCdvBox;
    private Label previewCdvNote;
    private int previewCdvToken;
    private boolean previewRendering;
    private boolean previewDirty;
    private final PauseTransition previewDebounce = new PauseTransition(Duration.millis(300));

    public RenderedConfigPane(QuPathGUI qupath) {
        this.qupath = qupath;
        setSpacing(10);
        setPadding(new Insets(10));
        buildUI();
        populateClassifiers();
        populatePresets();
        populateDensityMaps();
        restorePreferences();
        previewDebounce.setOnFinished(e -> refreshPreview());
        watchForLivePreview(this);
    }

    /** Re-render the open preview when any setting control below {@code node} changes. */
    private void watchForLivePreview(javafx.scene.Node node) {
        javafx.beans.InvalidationListener changed = o -> requestLivePreview();
        if (node instanceof TitledPane tp) {
            if (tp.getContent() != null) {
                watchForLivePreview(tp.getContent());
            }
        } else if (node instanceof CheckBox c) {
            c.selectedProperty().addListener(changed);
        } else if (node instanceof ComboBox<?> c) {
            c.valueProperty().addListener(changed);
        } else if (node instanceof ColorPicker c) {
            c.valueProperty().addListener(changed);
        } else if (node instanceof Spinner<?> c) {
            c.valueProperty().addListener(changed);
        } else if (node instanceof Slider c) {
            c.valueProperty().addListener(changed);
        } else if (node instanceof TextField c) {
            c.textProperty().addListener(changed);
        } else if (node instanceof CheckComboBox<?> c) {
            c.getCheckModel().getCheckedItems().addListener(changed);
        } else if (node instanceof javafx.scene.layout.Pane pane) {
            for (var child : pane.getChildren()) {
                watchForLivePreview(child);
            }
        }
    }

    private void requestLivePreview() {
        if (previewStage != null && previewStage.isShowing()) {
            previewDebounce.playFromStart();
        }
    }

    private void buildUI() {
        var header = new Label(resources.getString("wizard.step2.title") + " - Rendered Image");
        header.setFont(Font.font(null, FontWeight.BOLD, 14));

        imageSettingsSection = buildImageSettingsSection();
        overlaySourceSection = buildOverlaySourceSection();
        objectOverlaysSection = buildObjectOverlaysSection();
        splitChannelSection = buildSplitChannelSection();
        splitStainsSection = buildSplitStainsSection();
        scaleBarSection = buildScaleBarSection();
        colorScaleBarSection = buildColorScaleBarSection();
        infoLabelSection = buildInfoLabelSection();

        previewButton = new Button(resources.getString("rendered.label.previewImage"));
        previewButton.setOnAction(e -> handlePreview());
        previewButton.setMaxWidth(Double.MAX_VALUE);

        overlayCollisionWarningLabel = new Label();
        overlayCollisionWarningLabel.setWrapText(true);
        overlayCollisionWarningLabel.setMaxWidth(Double.MAX_VALUE);
        overlayCollisionWarningLabel.setStyle("-fx-text-fill: " + ThemeColors.WARNING + "; "
                + "-fx-font-style: italic; -fx-font-size: 11;");
        overlayCollisionWarningLabel.setVisible(false);
        overlayCollisionWarningLabel.setManaged(false);

        getChildren().addAll(header, imageSettingsSection, overlaySourceSection,
                objectOverlaysSection, splitChannelSection, splitStainsSection,
                scaleBarSection, colorScaleBarSection, infoLabelSection,
                overlayCollisionWarningLabel,
                previewButton);

        // Scale bar visibility toggling + SVG auto-default
        showScaleBarCheck.selectedProperty().addListener(
                (obs, oldVal, newVal) -> {
                    if (newVal) maybeSwitchToSvg();
                    updateScaleBarVisibility(newVal);
                });
        updateScaleBarVisibility(false);

        // Color scale bar visibility toggling + SVG auto-default
        showColorScaleBarCheck.selectedProperty().addListener(
                (obs, oldVal, newVal) -> {
                    if (newVal) maybeSwitchToSvg();
                    updateColorScaleBarVisibility(newVal);
                });
        updateColorScaleBarVisibility(false);

        // Panel label visibility toggling + SVG auto-default
        showPanelLabelCheck.selectedProperty().addListener(
                (obs, oldVal, newVal) -> {
                    if (newVal) maybeSwitchToSvg();
                    updatePanelLabelVisibility(newVal);
                });
        updatePanelLabelVisibility(false);

        // Info label visibility toggling + SVG auto-default
        showInfoLabelCheck.selectedProperty().addListener(
                (obs, oldVal, newVal) -> {
                    if (newVal) maybeSwitchToSvg();
                    updateInfoLabelVisibility(newVal);
                });
        updateInfoLabelVisibility(false);

        // DPI/downsample mode toggling
        resolutionModeCombo.valueProperty().addListener(
                (obs, oldVal, newVal) -> updateResolutionModeVisibility(newVal));
        updateResolutionModeVisibility("By Downsample");

        // Split-channel sub-option visibility
        splitChannelsCheck.selectedProperty().addListener(
                (obs, oldVal, newVal) -> {
                    updateSplitChannelVisibility(newVal);
                    if (newVal && splitStainsCheck != null
                            && splitStainsCheck.isSelected()) {
                        splitStainsCheck.setSelected(false);
                    }
                });
        // Re-evaluate visibility (and the collision warning) whenever the
        // channel-legend toggle flips, so the position picker shows/hides.
        channelColorLegendCheck.selectedProperty().addListener(
                (obs, oldVal, newVal) -> {
                    updateSplitChannelVisibility(splitChannelsCheck.isSelected());
                    updateOverlayCollisionWarning();
                });
        updateSplitChannelVisibility(false);

        // Split-stains sub-option visibility (mutually exclusive with split-channel)
        splitStainsCheck.selectedProperty().addListener(
                (obs, oldVal, newVal) -> {
                    updateSplitStainsVisibility(newVal);
                    if (newVal && splitChannelsCheck != null
                            && splitChannelsCheck.isSelected()) {
                        splitChannelsCheck.setSelected(false);
                    }
                });
        updateSplitStainsVisibility(false);

        // Object overlay SVG auto-default
        includeAnnotationsCheck.selectedProperty().addListener(
                (obs, oldVal, newVal) -> { if (newVal) maybeSwitchToSvg(); });
        includeDetectionsCheck.selectedProperty().addListener(
                (obs, oldVal, newVal) -> { if (newVal) maybeSwitchToSvg(); });

        // Overlay-corner collision warning: re-check whenever any of the
        // corner-anchored overlays change their show flag or position.
        Runnable warn = this::updateOverlayCollisionWarning;
        showScaleBarCheck.selectedProperty().addListener((o, a, b) -> warn.run());
        scaleBarPositionCombo.valueProperty().addListener((o, a, b) -> warn.run());
        showColorScaleBarCheck.selectedProperty().addListener((o, a, b) -> warn.run());
        colorScaleBarPositionCombo.valueProperty().addListener((o, a, b) -> warn.run());
        showPanelLabelCheck.selectedProperty().addListener((o, a, b) -> warn.run());
        panelLabelPositionCombo.valueProperty().addListener((o, a, b) -> warn.run());
        showInfoLabelCheck.selectedProperty().addListener((o, a, b) -> warn.run());
        infoLabelPositionCombo.valueProperty().addListener((o, a, b) -> warn.run());
        showChannelLegendCheck.selectedProperty().addListener((o, a, b) -> warn.run());
        showObjectLegendCheck.selectedProperty().addListener((o, a, b) -> warn.run());
        legendPositionCombo.valueProperty().addListener((o, a, b) -> warn.run());
        splitChannelsCheck.selectedProperty().addListener((o, a, b) -> warn.run());
        channelColorLegendPositionCombo.valueProperty().addListener((o, a, b) -> warn.run());
        updateOverlayCollisionWarning();

        // Preview button enabled state depends on image being open
        updatePreviewButtonState();
        qupath.imageDataProperty().addListener((obs, oldVal, newVal) -> updatePreviewButtonState());

        // Mode switching
        modeCombo.valueProperty().addListener((obs, oldMode, newMode) -> updateModeVisibility(newMode));
        updateModeVisibility(RenderedExportConfig.RenderMode.NONE);

        // Region type visibility (default hidden)
        updateRegionTypeVisibility(RenderedExportConfig.RegionType.WHOLE_IMAGE);

        wireTooltips();
    }

    private TitledPane buildImageSettingsSection() {
        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        int row = 0;

        // Render mode selection
        modeLabel = new Label(resources.getString("rendered.label.mode"));
        grid.add(modeLabel, 0, row);
        modeCombo = new ComboBox<>(FXCollections.observableArrayList(
                RenderedExportConfig.RenderMode.values()));
        modeCombo.setValue(RenderedExportConfig.RenderMode.NONE);
        modeCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(RenderedExportConfig.RenderMode mode) {
                if (mode == null) return "";
                return switch (mode) {
                    case CLASSIFIER_OVERLAY -> resources.getString("rendered.mode.classifier");
                    case OBJECT_OVERLAY -> resources.getString("rendered.mode.object");
                    case DENSITY_MAP_OVERLAY -> resources.getString("rendered.mode.densityMap");
                    case NONE -> resources.getString("rendered.mode.none");
                };
            }
            @Override
            public RenderedExportConfig.RenderMode fromString(String s) {
                return RenderedExportConfig.RenderMode.NONE;
            }
        });
        grid.add(modeCombo, 1, row);
        row++;

        // Region type selection
        regionTypeLabel = new Label(resources.getString("rendered.label.regionType"));
        grid.add(regionTypeLabel, 0, row);
        regionTypeCombo = new ComboBox<>(FXCollections.observableArrayList(
                RenderedExportConfig.RegionType.values()));
        regionTypeCombo.setValue(RenderedExportConfig.RegionType.WHOLE_IMAGE);
        regionTypeCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(RenderedExportConfig.RegionType type) {
                if (type == null) return "";
                return switch (type) {
                    case WHOLE_IMAGE -> resources.getString("rendered.region.wholeImage");
                    case ALL_ANNOTATIONS -> resources.getString("rendered.region.allAnnotations");
                };
            }
            @Override
            public RenderedExportConfig.RegionType fromString(String s) {
                return RenderedExportConfig.RegionType.WHOLE_IMAGE;
            }
        });
        regionTypeCombo.valueProperty().addListener(
                (obs, oldVal, newVal) -> updateRegionTypeVisibility(newVal));
        grid.add(regionTypeCombo, 1, row);
        row++;

        // Classification filter (ALL_ANNOTATIONS mode only)
        classificationFilterLabel = new Label(resources.getString("rendered.label.classificationFilter"));
        grid.add(classificationFilterLabel, 0, row);
        classificationCombo = new CheckComboBox<>();
        classificationCombo.setMaxWidth(Double.MAX_VALUE);
        GridPane.setHgrow(classificationCombo, Priority.ALWAYS);
        FXUtils.installSelectAllOrNoneMenu(classificationCombo);
        classificationCombo.getCheckModel().getCheckedItems().addListener(
                (javafx.collections.ListChangeListener<String>) c -> updateClassificationTitle());
        var classRefreshButton = new Button(resources.getString("button.refresh"));
        classRefreshButton.setTooltip(createTooltip("tooltip.rendered.refreshClassifications"));
        classRefreshButton.setOnAction(e -> populateAnnotationClassifications());
        classificationFilterBox = new HBox(5, classificationCombo, classRefreshButton);
        HBox.setHgrow(classificationCombo, Priority.ALWAYS);
        grid.add(classificationFilterBox, 1, row);
        row++;

        // Padding spinner (ALL_ANNOTATIONS mode only)
        paddingLabel = new Label(resources.getString("rendered.label.padding"));
        grid.add(paddingLabel, 0, row);
        paddingSpinner = new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 10000, 0, 10));
        paddingSpinner.setEditable(true);
        paddingSpinner.setPrefWidth(100);
        grid.add(paddingSpinner, 1, row);
        row++;

        // Display settings mode
        displaySettingsLabel = new Label(resources.getString("rendered.label.displaySettings"));
        grid.add(displaySettingsLabel, 0, row);
        displaySettingsCombo = new ComboBox<>(FXCollections.observableArrayList(
                DisplaySettingsMode.values()));
        displaySettingsCombo.setValue(DisplaySettingsMode.PER_IMAGE_SAVED);
        displaySettingsCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(DisplaySettingsMode mode) {
                if (mode == null) return "";
                return switch (mode) {
                    case PER_IMAGE_SAVED -> resources.getString("rendered.display.perImage");
                    case CURRENT_VIEWER -> resources.getString("rendered.display.currentViewer");
                    case SAVED_PRESET -> resources.getString("rendered.display.savedPreset");
                    case GLOBAL_MATCHED -> resources.getString("rendered.display.globalMatched");
                    case RAW -> resources.getString("rendered.display.raw");
                };
            }
            @Override
            public DisplaySettingsMode fromString(String s) {
                return DisplaySettingsMode.PER_IMAGE_SAVED;
            }
        });
        // Disable CURRENT_VIEWER when no image is open in the viewer
        displaySettingsCombo.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(DisplaySettingsMode item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setDisable(false);
                } else {
                    setText(displaySettingsCombo.getConverter().toString(item));
                    if (item == DisplaySettingsMode.CURRENT_VIEWER) {
                        boolean noViewer = qupath.getViewer() == null
                                || qupath.getViewer().getImageData() == null;
                        setDisable(noViewer);
                        if (noViewer) {
                            setTooltip(new Tooltip(
                                    resources.getString("rendered.display.viewerRequired")));
                        }
                    } else {
                        setDisable(false);
                        setTooltip(null);
                    }
                }
            }
        });
        displaySettingsCombo.valueProperty().addListener(
                (obs, oldVal, newVal) -> updateDisplaySettingsVisibility(newVal));
        grid.add(displaySettingsCombo, 1, row);
        row++;

        // Preset name selection (SAVED_PRESET mode only)
        presetLabel = new Label(resources.getString("rendered.label.presetName"));
        grid.add(presetLabel, 0, row);
        presetNameCombo = new ComboBox<>();
        presetNameCombo.setMaxWidth(Double.MAX_VALUE);
        GridPane.setHgrow(presetNameCombo, Priority.ALWAYS);
        presetNameCombo.setPromptText(resources.getString("rendered.display.noPresets"));
        var presetRefreshButton = new Button(resources.getString("button.refresh"));
        presetRefreshButton.setTooltip(createTooltip("tooltip.rendered.refreshPresets"));
        presetRefreshButton.setOnAction(e -> populatePresets());
        presetBox = new HBox(5, presetNameCombo, presetRefreshButton);
        HBox.setHgrow(presetNameCombo, Priority.ALWAYS);
        grid.add(presetBox, 1, row);
        row++;

        // Matched percentile spinner (GLOBAL_MATCHED mode only)
        matchedPercentileLabel = new Label(resources.getString("rendered.label.matchedPercentile"));
        grid.add(matchedPercentileLabel, 0, row);
        matchedPercentileSpinner = new Spinner<>(
                new SpinnerValueFactory.DoubleSpinnerValueFactory(0.0, 5.0, 0.1, 0.05));
        matchedPercentileSpinner.setEditable(true);
        matchedPercentileSpinner.setPrefWidth(100);
        grid.add(matchedPercentileSpinner, 1, row);
        row++;

        // Opacity slider
        opacityLabel = new Label(resources.getString("rendered.label.opacity"));
        grid.add(opacityLabel, 0, row);
        opacitySlider = new Slider(0.0, 1.0, 0.5);
        opacitySlider.setShowTickMarks(true);
        opacitySlider.setShowTickLabels(true);
        opacitySlider.setMajorTickUnit(0.25);
        opacitySlider.setBlockIncrement(0.05);
        opacityValueLabel = new Label("0.50");
        opacityValueLabel.setMinWidth(35);
        opacitySlider.valueProperty().addListener((obs, oldVal, newVal) ->
                opacityValueLabel.setText(String.format("%.2f", newVal.doubleValue())));
        var opacityBox = new HBox(5, opacitySlider, opacityValueLabel);
        HBox.setHgrow(opacitySlider, Priority.ALWAYS);
        grid.add(opacityBox, 1, row);
        row++;

        // Resolution mode toggle
        resolutionModeLabel = new Label(resources.getString("rendered.label.resolutionMode"));
        grid.add(resolutionModeLabel, 0, row);
        resolutionModeCombo = new ComboBox<>(FXCollections.observableArrayList(
                "By Downsample", "By Target DPI"));
        resolutionModeCombo.setValue("By Downsample");
        grid.add(resolutionModeCombo, 1, row);
        row++;

        // Downsample combo
        downsampleLabel = new Label(resources.getString("rendered.label.downsample"));
        grid.add(downsampleLabel, 0, row);
        downsampleCombo = new ComboBox<>(FXCollections.observableArrayList(
                1.0, 2.0, 4.0, 8.0, 16.0, 32.0));
        downsampleCombo.setEditable(true);
        downsampleCombo.setValue(4.0);
        downsampleCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Double value) {
                if (value == null) return "";
                return value == Math.floor(value) ?
                        String.valueOf(value.intValue()) : String.valueOf(value);
            }
            @Override
            public Double fromString(String string) {
                try { return Double.parseDouble(string); }
                catch (NumberFormatException e) { return 4.0; }
            }
        });
        grid.add(downsampleCombo, 1, row);
        row++;

        // DPI spinner
        dpiLabel = new Label(resources.getString("rendered.label.targetDpi"));
        grid.add(dpiLabel, 0, row);
        dpiSpinner = new Spinner<>(new SpinnerValueFactory.IntegerSpinnerValueFactory(72, 1200, 300, 50));
        dpiSpinner.setEditable(true);
        dpiSpinner.setPrefWidth(100);
        grid.add(dpiSpinner, 1, row);
        row++;

        // DPI note
        dpiNoteLabel = new Label(resources.getString("rendered.label.dpiNote"));
        dpiNoteLabel.setWrapText(true);
        dpiNoteLabel.setMaxWidth(400);
        dpiNoteLabel.setStyle("-fx-font-size: 11; -fx-text-fill: " + ThemeColors.MUTED + "; -fx-font-style: italic;");
        grid.add(dpiNoteLabel, 1, row);
        row++;

        // Channel/stain legend
        showChannelLegendCheck = new CheckBox(resources.getString("rendered.label.showChannelLegend"));
        grid.add(showChannelLegendCheck, 0, row, 2, 1);
        row++;

        // Object class legend, sharing the legend corner
        showObjectLegendCheck = new CheckBox(resources.getString("rendered.label.showObjectLegend"));
        grid.add(showObjectLegendCheck, 0, row, 2, 1);
        row++;
        legendPositionLabel = new Label(resources.getString("rendered.label.legendPosition"));
        grid.add(legendPositionLabel, 0, row);
        legendPositionCombo = new ComboBox<>(FXCollections.observableArrayList(
                ScaleBarRenderer.Position.values()));
        legendPositionCombo.setValue(ScaleBarRenderer.Position.UPPER_LEFT);
        legendPositionCombo.setConverter(positionConverter(ScaleBarRenderer.Position.UPPER_LEFT));
        grid.add(legendPositionCombo, 1, row);
        row++;

        // How every text block on the image is kept readable
        textBackgroundLabel = new Label(resources.getString("rendered.label.textBackground"));
        grid.add(textBackgroundLabel, 0, row);
        textBackgroundCombo = new ComboBox<>(FXCollections.observableArrayList(TextBackground.values()));
        textBackgroundCombo.setValue(TextBackground.AUTO);
        grid.add(textBackgroundCombo, 1, row);
        row++;
        textColorLabel = new Label(resources.getString("rendered.label.textColor"));
        grid.add(textColorLabel, 0, row);
        textColorAutoCheck = new CheckBox(resources.getString("rendered.textColor.auto"));
        textColorAutoCheck.setSelected(true);
        textColorPicker = new ColorPicker(javafx.scene.paint.Color.WHITE);
        textColorPicker.disableProperty().bind(textColorAutoCheck.selectedProperty());
        textColorBox = new HBox(10, textColorAutoCheck, textColorPicker);
        textColorBox.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        grid.add(textColorBox, 1, row);
        row++;

        // Format combo
        formatLabel = new Label(resources.getString("rendered.label.format"));
        grid.add(formatLabel, 0, row);
        formatCombo = new ComboBox<>(FXCollections.observableArrayList(OutputFormat.values()));
        formatCombo.setValue(OutputFormat.PNG);
        grid.add(formatCombo, 1, row);
        row++;

        // Format info label
        formatInfoLabel = new Label();
        formatInfoLabel.setWrapText(true);
        formatInfoLabel.setMaxWidth(400);
        formatInfoLabel.setStyle("-fx-font-size: 11; -fx-text-fill: " + ThemeColors.MUTED + ";");
        grid.add(formatInfoLabel, 1, row);
        row++;

        // SVG: vector detection cap (only relevant when SVG format is selected)
        svgVectorCapLabel = new Label(resources.getString("rendered.label.svgVectorCap"));
        grid.add(svgVectorCapLabel, 0, row);
        var svgCapFactory = new SpinnerValueFactory.IntegerSpinnerValueFactory(
                0, 1_000_000, 1000, 500);
        svgVectorCapSpinner = new Spinner<>(svgCapFactory);
        svgVectorCapSpinner.setEditable(true);
        svgVectorCapSpinner.setPrefWidth(120);
        svgVectorCapSpinner.setTooltip(createTooltip("tooltip.rendered.svgVectorCap"));
        grid.add(svgVectorCapSpinner, 1, row);
        row++;
        svgVectorCapNoteLabel = new Label(resources.getString("rendered.label.svgVectorCapNote"));
        svgVectorCapNoteLabel.setWrapText(true);
        svgVectorCapNoteLabel.setMaxWidth(400);
        svgVectorCapNoteLabel.setStyle("-fx-font-size: 11; -fx-text-fill: " + ThemeColors.MUTED + "; "
                + "-fx-font-style: italic;");
        grid.add(svgVectorCapNoteLabel, 1, row);
        row++;

        formatCombo.valueProperty().addListener((obs, old, val) -> {
            updateFormatInfo(val);
            updateSvgVectorCapVisibility(val == OutputFormat.SVG);
            if (!restoringPreferences && !switchingToSvg && val != null) {
                QuietPreferences.setRenderedFormatChosen(true);
            }
        });
        updateFormatInfo(OutputFormat.PNG);
        updateSvgVectorCapVisibility(false);

        return SectionBuilder.createSection(
                resources.getString("rendered.section.imageSettings"), true, grid);
    }

    /** A saved corner name, or {@code fallback} if it is not one. */
    private static ScaleBarRenderer.Position parsePosition(String name,
                                                           ScaleBarRenderer.Position fallback) {
        try {
            return ScaleBarRenderer.Position.valueOf(name);
        } catch (IllegalArgumentException | NullPointerException e) {
            return fallback;
        }
    }

    /** Corner names for a position combo box. */
    private StringConverter<ScaleBarRenderer.Position> positionConverter(
            ScaleBarRenderer.Position fallback) {
        return new StringConverter<>() {
            @Override
            public String toString(ScaleBarRenderer.Position pos) {
                if (pos == null) return "";
                return switch (pos) {
                    case LOWER_RIGHT -> resources.getString("rendered.scaleBar.lowerRight");
                    case LOWER_LEFT -> resources.getString("rendered.scaleBar.lowerLeft");
                    case UPPER_RIGHT -> resources.getString("rendered.scaleBar.upperRight");
                    case UPPER_LEFT -> resources.getString("rendered.scaleBar.upperLeft");
                };
            }
            @Override
            public ScaleBarRenderer.Position fromString(String s) {
                return fallback;
            }
        };
    }

    private TitledPane buildOverlaySourceSection() {
        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        // A long map file pattern must not squeeze the labels
        var labelColumn = new javafx.scene.layout.ColumnConstraints();
        labelColumn.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        var fieldColumn = new javafx.scene.layout.ColumnConstraints();
        fieldColumn.setHgrow(Priority.ALWAYS);
        fieldColumn.setMinWidth(0);
        grid.getColumnConstraints().addAll(labelColumn, fieldColumn);
        int row = 0;

        // Classifier selection (classifier mode only)
        classifierLabel = new Label(resources.getString("rendered.label.classifier"));
        grid.add(classifierLabel, 0, row);
        classifierCombo = new ComboBox<>();
        classifierCombo.setMaxWidth(Double.MAX_VALUE);
        GridPane.setHgrow(classifierCombo, Priority.ALWAYS);
        var refreshButton = new Button(resources.getString("button.refresh"));
        refreshButton.setTooltip(createTooltip("tooltip.rendered.refreshClassifiers"));
        refreshButton.setOnAction(e -> populateClassifiers());
        classifierBox = new HBox(5, classifierCombo, refreshButton);
        HBox.setHgrow(classifierCombo, Priority.ALWAYS);
        grid.add(classifierBox, 1, row);
        row++;

        // Map source (density map mode only)
        mapSourceLabel = new Label(resources.getString("rendered.label.mapSource"));
        grid.add(mapSourceLabel, 0, row);
        mapSourceCombo = new ComboBox<>(FXCollections.observableArrayList(
                RenderedExportConfig.MapSource.values()));
        mapSourceCombo.setValue(RenderedExportConfig.MapSource.PROJECT_DENSITY_MAP);
        mapSourceCombo.setMaxWidth(Double.MAX_VALUE);
        mapSourceCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(RenderedExportConfig.MapSource source) {
                if (source == null) return "";
                return switch (source) {
                    case PROJECT_DENSITY_MAP -> resources.getString("rendered.mapSource.project");
                    case IMAGE_FILE -> resources.getString("rendered.mapSource.file");
                };
            }
            @Override
            public RenderedExportConfig.MapSource fromString(String s) {
                return RenderedExportConfig.MapSource.PROJECT_DENSITY_MAP;
            }
        });
        mapSourceCombo.valueProperty().addListener((obs, o, n) -> {
            updateMapVisibility();
            if (n == RenderedExportConfig.MapSource.IMAGE_FILE) checkMapFile();
        });
        grid.add(mapSourceCombo, 1, row);
        row++;

        // Density map selector (density map mode only)
        densityMapLabel = new Label(resources.getString("rendered.label.densityMap"));
        grid.add(densityMapLabel, 0, row);
        densityMapCombo = new ComboBox<>();
        densityMapCombo.setMaxWidth(Double.MAX_VALUE);
        GridPane.setHgrow(densityMapCombo, Priority.ALWAYS);
        var dmRefreshButton = new Button(resources.getString("button.refresh"));
        dmRefreshButton.setTooltip(createTooltip("tooltip.rendered.refreshDensityMaps"));
        dmRefreshButton.setOnAction(e -> populateDensityMaps());
        densityMapBox = new HBox(5, densityMapCombo, dmRefreshButton);
        HBox.setHgrow(densityMapCombo, Priority.ALWAYS);
        grid.add(densityMapBox, 1, row);
        row++;

        // Map file pattern + channel (map file source only)
        mapFileLabel = new Label(resources.getString("rendered.label.mapFile"));
        grid.add(mapFileLabel, 0, row);
        mapFilePatternCombo = new ComboBox<>(FXCollections.observableArrayList(MAP_PATTERN_EXAMPLES));
        mapFilePatternCombo.setEditable(true);
        mapFilePatternCombo.setMaxWidth(Double.MAX_VALUE);
        mapFilePatternCombo.setMinWidth(150);
        mapFilePatternCombo.setPrefWidth(300);
        mapFilePatternCombo.setPromptText(MAP_PATTERN_EXAMPLES.get(0));
        mapFilePatternCombo.valueProperty().addListener((obs, o, n) -> checkMapFile());
        var mapCheckButton = new Button(resources.getString("rendered.button.checkMapFile"));
        mapCheckButton.setTooltip(createTooltip("tooltip.rendered.checkMapFile"));
        mapCheckButton.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
        mapCheckButton.setOnAction(e -> {
            // Commit typed text first; an editable combo only commits on Enter
            mapFilePatternCombo.setValue(mapFilePatternCombo.getEditor().getText());
            checkMapFile();
        });
        mapFileBox = new HBox(5, mapFilePatternCombo, mapCheckButton);
        HBox.setHgrow(mapFilePatternCombo, Priority.ALWAYS);
        grid.add(mapFileBox, 1, row);
        row++;

        mapFileStatusLabel = new Label();
        mapFileStatusLabel.setWrapText(true);
        mapFileStatusLabel.setStyle("-fx-font-size: 11; -fx-text-fill: " + ThemeColors.MUTED + ";");
        grid.add(mapFileStatusLabel, 1, row);
        row++;

        mapChannelLabel = new Label(resources.getString("rendered.label.mapChannel"));
        grid.add(mapChannelLabel, 0, row);
        mapChannelCombo = new ComboBox<>();
        mapChannelCombo.setEditable(true);
        mapChannelCombo.setMaxWidth(Double.MAX_VALUE);
        mapChannelCombo.setPromptText(resources.getString("rendered.mapChannel.first"));
        mapChannelCombo.valueProperty().addListener((obs, o, n) -> {
            updateAutoMapLabel();
            updateChannelNote();
        });
        grid.add(mapChannelCombo, 1, row);
        row++;

        mapChannelNoteLabel = new Label();
        mapChannelNoteLabel.setWrapText(true);
        mapChannelNoteLabel.setStyle("-fx-font-size: 11; -fx-text-fill: " + ThemeColors.MUTED + ";");
        grid.add(mapChannelNoteLabel, 1, row);
        row++;

        // Colormap/LUT selector (density map mode only)
        colormapLabel = new Label(resources.getString("rendered.label.colormap"));
        grid.add(colormapLabel, 0, row);
        colormapCombo = new ComboBox<>();
        colormapCombo.getItems().addAll(ColorMaps.getColorMaps().keySet());
        colormapCombo.setValue("Viridis");
        // Custom cell factory to show colormap gradient swatches
        colormapCombo.setCellFactory(lv -> createColormapCell());
        colormapCombo.setButtonCell(createColormapCell());
        grid.add(colormapCombo, 1, row);
        row++;

        // Color range (density map mode only)
        mapRangeLabel = new Label(resources.getString("rendered.label.mapRange"));
        grid.add(mapRangeLabel, 0, row);
        mapRangeCombo = new ComboBox<>(FXCollections.observableArrayList(
                RenderedExportConfig.MapRangeMode.values()));
        mapRangeCombo.setValue(RenderedExportConfig.MapRangeMode.PER_IMAGE);
        mapRangeCombo.setMaxWidth(Double.MAX_VALUE);
        mapRangeCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(RenderedExportConfig.MapRangeMode mode) {
                if (mode == null) return "";
                return switch (mode) {
                    case PER_IMAGE -> resources.getString("rendered.mapRange.perImage");
                    case FIXED -> resources.getString("rendered.mapRange.fixed");
                    case SHARED -> resources.getString("rendered.mapRange.shared");
                };
            }
            @Override
            public RenderedExportConfig.MapRangeMode fromString(String s) {
                return RenderedExportConfig.MapRangeMode.PER_IMAGE;
            }
        });
        mapRangeCombo.valueProperty().addListener((obs, o, n) -> updateMapVisibility());
        grid.add(mapRangeCombo, 1, row);
        row++;

        mapFixedLabel = new Label(resources.getString("rendered.label.mapFixedRange"));
        grid.add(mapFixedLabel, 0, row);
        mapRangeMinField = new TextField("0");
        mapRangeMinField.setPrefColumnCount(7);
        mapRangeMaxField = new TextField("1");
        mapRangeMaxField.setPrefColumnCount(7);
        mapFixedBox = new HBox(5, mapRangeMinField,
                new Label(resources.getString("rendered.label.rangeTo")), mapRangeMaxField);
        mapFixedBox.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        grid.add(mapFixedBox, 1, row);
        row++;

        mapPercentileLabel = new Label(resources.getString("rendered.label.mapPercentiles"));
        grid.add(mapPercentileLabel, 0, row);
        mapLowPercentileSpinner = new Spinner<>(0.0, 100.0, 1.0, 0.5);
        mapLowPercentileSpinner.setEditable(true);
        mapLowPercentileSpinner.setPrefWidth(90);
        mapHighPercentileSpinner = new Spinner<>(0.0, 100.0, 99.0, 0.5);
        mapHighPercentileSpinner.setEditable(true);
        mapHighPercentileSpinner.setPrefWidth(90);
        mapPercentileBox = new HBox(5, mapLowPercentileSpinner,
                new Label(resources.getString("rendered.label.rangeTo")), mapHighPercentileSpinner);
        mapPercentileBox.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
        grid.add(mapPercentileBox, 1, row);
        row++;

        mapSharedNoteLabel = new Label(resources.getString("rendered.mapRange.sharedNote"));
        mapSharedNoteLabel.setWrapText(true);
        mapSharedNoteLabel.setStyle("-fx-font-size: 11; -fx-text-fill: " + ThemeColors.MUTED
                + "; -fx-font-style: italic;");
        grid.add(mapSharedNoteLabel, 1, row);
        row++;

        mapHideAtOrBelowMinCheck = new CheckBox(resources.getString("rendered.mapHideAtOrBelowMin"));
        grid.add(mapHideAtOrBelowMinCheck, 1, row);
        row++;

        return SectionBuilder.createSection(
                resources.getString("rendered.section.overlaySource"), true, grid);
    }

    private TitledPane buildObjectOverlaysSection() {
        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        int row = 0;

        includeAnnotationsCheck = new CheckBox(resources.getString("rendered.label.includeAnnotations"));
        grid.add(includeAnnotationsCheck, 0, row, 2, 1);
        row++;

        includeDetectionsCheck = new CheckBox(resources.getString("rendered.label.includeDetections"));
        includeDetectionsCheck.setSelected(true);
        grid.add(includeDetectionsCheck, 0, row, 2, 1);
        row++;

        fillAnnotationsCheck = new CheckBox(resources.getString("rendered.label.fillAnnotations"));
        grid.add(fillAnnotationsCheck, 0, row, 2, 1);
        row++;

        showNamesCheck = new CheckBox(resources.getString("rendered.label.showNames"));
        grid.add(showNamesCheck, 0, row, 2, 1);
        row++;

        annotationTextClassLabel = new Label(resources.getString("rendered.label.annotationTextClass"));
        annotationTextClassCombo = new ComboBox<>();
        annotationTextClassCombo.setMaxWidth(Double.MAX_VALUE);
        annotationTextClassCombo.setOnShowing(e -> refreshAnnotationTextClasses());
        grid.add(annotationTextClassLabel, 0, row);
        grid.add(annotationTextClassCombo, 1, row);
        row++;

        annotationTextFontSizeLabel = new Label(resources.getString("rendered.label.annotationTextFontSize"));
        var atFontSizeFactory = new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 200, 0);
        atFontSizeFactory.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer value) {
                if (value == null || value == 0)
                    return resources.getString("rendered.scaleBar.fontSizeAuto");
                return String.valueOf(value);
            }
            @Override
            public Integer fromString(String string) {
                try { return Integer.parseInt(string.trim()); }
                catch (RuntimeException e) { return 0; }
            }
        });
        annotationTextFontSizeSpinner = new Spinner<>(atFontSizeFactory);
        annotationTextFontSizeSpinner.setEditable(true);
        grid.add(annotationTextFontSizeLabel, 0, row);
        grid.add(annotationTextFontSizeSpinner, 1, row);
        row++;

        return SectionBuilder.createSection(
                resources.getString("rendered.section.objectOverlays"), false, grid);
    }

    /** Fill the annotation text class list from QuPath's classes, keeping the current choice. */
    private void refreshAnnotationTextClasses() {
        String none = resources.getString("rendered.annotationText.none");
        String current = annotationTextClassCombo.getValue();
        var items = new ArrayList<String>();
        items.add(none);
        for (var pc : qupath.getAvailablePathClasses()) {
            if (pc != null && pc != PathClass.NULL_CLASS) {
                items.add(ClassNames.displayName(pc));
            }
        }
        if (current != null && !items.contains(current)) {
            items.add(current);
        }
        annotationTextClassCombo.getItems().setAll(items);
        annotationTextClassCombo.setValue(current != null ? current : none);
    }

    /** The chosen annotation text class, or "" for none. */
    private String annotationTextClass() {
        String value = annotationTextClassCombo.getValue();
        return value == null || value.equals(resources.getString("rendered.annotationText.none")) ? "" : value;
    }

    private TitledPane buildScaleBarSection() {
        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        int row = 0;

        showScaleBarCheck = new CheckBox(resources.getString("rendered.label.showScaleBar"));
        grid.add(showScaleBarCheck, 0, row, 2, 1);
        row++;

        scaleBarPositionLabel = new Label(resources.getString("rendered.label.scaleBarPosition"));
        grid.add(scaleBarPositionLabel, 0, row);
        scaleBarPositionCombo = new ComboBox<>(FXCollections.observableArrayList(
                ScaleBarRenderer.Position.values()));
        scaleBarPositionCombo.setValue(ScaleBarRenderer.Position.LOWER_RIGHT);
        scaleBarPositionCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(ScaleBarRenderer.Position pos) {
                if (pos == null) return "";
                return switch (pos) {
                    case LOWER_RIGHT -> resources.getString("rendered.scaleBar.lowerRight");
                    case LOWER_LEFT -> resources.getString("rendered.scaleBar.lowerLeft");
                    case UPPER_RIGHT -> resources.getString("rendered.scaleBar.upperRight");
                    case UPPER_LEFT -> resources.getString("rendered.scaleBar.upperLeft");
                };
            }
            @Override
            public ScaleBarRenderer.Position fromString(String s) {
                return ScaleBarRenderer.Position.LOWER_RIGHT;
            }
        });
        grid.add(scaleBarPositionCombo, 1, row);
        row++;

        scaleBarColorLabel = new Label(resources.getString("rendered.label.scaleBarColor"));
        grid.add(scaleBarColorLabel, 0, row);
        scaleBarColorPicker = new ColorPicker(javafx.scene.paint.Color.WHITE);
        grid.add(scaleBarColorPicker, 1, row);
        row++;

        scaleBarFontSizeLabel = new Label(resources.getString("rendered.label.scaleBarFontSize"));
        grid.add(scaleBarFontSizeLabel, 0, row);
        var fontSizeFactory = new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 72, 0);
        fontSizeFactory.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer value) {
                if (value == null || value == 0)
                    return resources.getString("rendered.scaleBar.fontSizeAuto");
                return String.valueOf(value);
            }
            @Override
            public Integer fromString(String string) {
                if (string == null || string.isBlank()
                        || string.equalsIgnoreCase(resources.getString("rendered.scaleBar.fontSizeAuto"))) {
                    return 0;
                }
                try { return Integer.parseInt(string); }
                catch (NumberFormatException e) { return 0; }
            }
        });
        scaleBarFontSizeSpinner = new Spinner<>(fontSizeFactory);
        scaleBarFontSizeSpinner.setEditable(true);
        grid.add(scaleBarFontSizeSpinner, 1, row);
        row++;

        scaleBarBoldCheck = new CheckBox(resources.getString("rendered.label.scaleBarBold"));
        scaleBarBoldCheck.setSelected(true);
        grid.add(scaleBarBoldCheck, 0, row, 2, 1);
        row++;

        scaleBarBackgroundBoxCheck = new CheckBox(resources.getString("rendered.label.scaleBarBackgroundBox"));
        grid.add(scaleBarBackgroundBoxCheck, 0, row, 2, 1);
        row++;

        scaleBarColorHintLabel = new Label(resources.getString("rendered.scaleBar.colorHint"));
        scaleBarColorHintLabel.setWrapText(true);
        scaleBarColorHintLabel.setStyle("-fx-font-size: 0.85em; -fx-text-fill: " + ThemeColors.MUTED + "; -fx-font-style: italic;");
        grid.add(scaleBarColorHintLabel, 0, row, 2, 1);
        row++;

        return SectionBuilder.createSection(
                resources.getString("rendered.section.scaleBar"), false, grid);
    }

    private TitledPane buildColorScaleBarSection() {
        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        int row = 0;

        showColorScaleBarCheck = new CheckBox(resources.getString("rendered.label.showColorScaleBar"));
        grid.add(showColorScaleBarCheck, 0, row, 2, 1);
        row++;

        colorScaleBarPositionLabel = new Label(resources.getString("rendered.label.colorScaleBarPosition"));
        grid.add(colorScaleBarPositionLabel, 0, row);
        colorScaleBarPositionCombo = new ComboBox<>(FXCollections.observableArrayList(
                ScaleBarRenderer.Position.values()));
        colorScaleBarPositionCombo.setValue(ScaleBarRenderer.Position.LOWER_RIGHT);
        colorScaleBarPositionCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(ScaleBarRenderer.Position pos) {
                if (pos == null) return "";
                return switch (pos) {
                    case LOWER_RIGHT -> resources.getString("rendered.scaleBar.lowerRight");
                    case LOWER_LEFT -> resources.getString("rendered.scaleBar.lowerLeft");
                    case UPPER_RIGHT -> resources.getString("rendered.scaleBar.upperRight");
                    case UPPER_LEFT -> resources.getString("rendered.scaleBar.upperLeft");
                };
            }
            @Override
            public ScaleBarRenderer.Position fromString(String s) {
                return ScaleBarRenderer.Position.LOWER_RIGHT;
            }
        });
        grid.add(colorScaleBarPositionCombo, 1, row);
        row++;

        mapLabelLabel = new Label(resources.getString("rendered.label.colorScaleBarTitle"));
        grid.add(mapLabelLabel, 0, row);
        mapLabelField = new TextField();
        mapLabelField.setPromptText(resources.getString("rendered.colorScaleBarTitle.prompt"));
        mapLabelField.setPrefColumnCount(28);
        grid.add(mapLabelField, 1, row);
        row++;

        colorScaleBarFontSizeLabel = new Label(resources.getString("rendered.label.colorScaleBarFontSize"));
        grid.add(colorScaleBarFontSizeLabel, 0, row);
        var csFontSizeFactory = new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 72, 0);
        csFontSizeFactory.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer value) {
                if (value == null || value == 0)
                    return resources.getString("rendered.scaleBar.fontSizeAuto");
                return String.valueOf(value);
            }
            @Override
            public Integer fromString(String string) {
                if (string == null || string.isBlank()
                        || string.equalsIgnoreCase(resources.getString("rendered.scaleBar.fontSizeAuto"))) {
                    return 0;
                }
                try { return Integer.parseInt(string); }
                catch (NumberFormatException e) { return 0; }
            }
        });
        colorScaleBarFontSizeSpinner = new Spinner<>(csFontSizeFactory);
        colorScaleBarFontSizeSpinner.setEditable(true);
        grid.add(colorScaleBarFontSizeSpinner, 1, row);
        row++;

        colorScaleBarBoldCheck = new CheckBox(resources.getString("rendered.label.colorScaleBarBold"));
        colorScaleBarBoldCheck.setSelected(true);
        grid.add(colorScaleBarBoldCheck, 0, row, 2, 1);
        row++;

        return SectionBuilder.createSection(
                resources.getString("rendered.section.colorScaleBar"), false, grid);
    }

    // Panel label controls are now part of buildSplitChannelSection()

    private TitledPane buildInfoLabelSection() {
        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        int row = 0;

        showInfoLabelCheck = new CheckBox(resources.getString("rendered.label.showInfoLabel"));
        grid.add(showInfoLabelCheck, 0, row, 2, 1);
        row++;

        infoLabelTemplateLabel = new Label(resources.getString("rendered.label.infoLabelTemplate"));
        grid.add(infoLabelTemplateLabel, 0, row);
        infoLabelTemplateField = new TextField();
        infoLabelTemplateField.setPromptText("{imageName} - {pixelSize}");
        infoLabelTemplateField.textProperty().addListener((obs, oldVal, newVal) ->
                updateInfoLabelPreview());
        grid.add(infoLabelTemplateField, 1, row);
        row++;

        // Inline placeholder reference
        infoLabelPlaceholderRef = new Label(resources.getString("rendered.infoLabel.placeholderRef"));
        infoLabelPlaceholderRef.setWrapText(true);
        infoLabelPlaceholderRef.setStyle("-fx-font-size: 0.85em; -fx-text-fill: " + ThemeColors.MUTED + "; -fx-font-family: monospace;");
        grid.add(infoLabelPlaceholderRef, 0, row, 2, 1);
        row++;

        // Live preview
        infoLabelPreviewLabel = new Label();
        infoLabelPreviewLabel.setWrapText(true);
        infoLabelPreviewLabel.setStyle("-fx-font-size: 0.9em; -fx-background-color: " + ThemeColors.INFO_BG + "; "
                + "-fx-padding: 6; -fx-background-radius: 4;");
        grid.add(infoLabelPreviewLabel, 0, row, 2, 1);
        row++;

        infoLabelPositionLabel = new Label(resources.getString("rendered.label.infoLabelPosition"));
        grid.add(infoLabelPositionLabel, 0, row);
        infoLabelPositionCombo = new ComboBox<>(FXCollections.observableArrayList(
                ScaleBarRenderer.Position.values()));
        infoLabelPositionCombo.setValue(ScaleBarRenderer.Position.LOWER_LEFT);
        infoLabelPositionCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(ScaleBarRenderer.Position pos) {
                if (pos == null) return "";
                return switch (pos) {
                    case LOWER_RIGHT -> resources.getString("rendered.scaleBar.lowerRight");
                    case LOWER_LEFT -> resources.getString("rendered.scaleBar.lowerLeft");
                    case UPPER_RIGHT -> resources.getString("rendered.scaleBar.upperRight");
                    case UPPER_LEFT -> resources.getString("rendered.scaleBar.upperLeft");
                };
            }
            @Override
            public ScaleBarRenderer.Position fromString(String s) {
                return ScaleBarRenderer.Position.LOWER_LEFT;
            }
        });
        grid.add(infoLabelPositionCombo, 1, row);
        row++;

        infoLabelFontSizeLabel = new Label(resources.getString("rendered.label.infoLabelFontSize"));
        grid.add(infoLabelFontSizeLabel, 0, row);
        var ilFontSizeFactory = new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 72, 0);
        ilFontSizeFactory.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer value) {
                if (value == null || value == 0)
                    return resources.getString("rendered.scaleBar.fontSizeAuto");
                return String.valueOf(value);
            }
            @Override
            public Integer fromString(String string) {
                if (string == null || string.isBlank()
                        || string.equalsIgnoreCase(resources.getString("rendered.scaleBar.fontSizeAuto"))) {
                    return 0;
                }
                try { return Integer.parseInt(string); }
                catch (NumberFormatException e) { return 0; }
            }
        });
        infoLabelFontSizeSpinner = new Spinner<>(ilFontSizeFactory);
        infoLabelFontSizeSpinner.setEditable(true);
        grid.add(infoLabelFontSizeSpinner, 1, row);
        row++;

        infoLabelBoldCheck = new CheckBox(resources.getString("rendered.label.infoLabelBold"));
        grid.add(infoLabelBoldCheck, 0, row, 2, 1);
        row++;

        return SectionBuilder.createSection(
                resources.getString("rendered.section.infoLabel"), false, grid);
    }

    private TitledPane buildSplitChannelSection() {
        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        int row = 0;

        splitChannelsCheck = new CheckBox(resources.getString("rendered.label.splitChannels"));
        grid.add(splitChannelsCheck, 0, row, 2, 1);
        row++;

        splitChannelsGrayscaleCheck = new CheckBox(resources.getString("rendered.label.splitGrayscale"));
        splitChannelsGrayscaleCheck.setSelected(true);
        grid.add(splitChannelsGrayscaleCheck, 0, row, 2, 1);
        row++;

        splitChannelColorBorderCheck = new CheckBox(
                resources.getString("rendered.label.splitChannelColorBorder"));
        grid.add(splitChannelColorBorderCheck, 0, row, 2, 1);
        row++;

        channelColorLegendCheck = new CheckBox(
                resources.getString("rendered.label.channelColorLegend"));
        channelColorLegendCheck.setSelected(true);
        grid.add(channelColorLegendCheck, 0, row, 2, 1);
        row++;

        channelColorLegendPositionLabel = new Label(
                resources.getString("rendered.label.channelColorLegendPosition"));
        grid.add(channelColorLegendPositionLabel, 0, row);
        channelColorLegendPositionCombo = new ComboBox<>(FXCollections.observableArrayList(
                ScaleBarRenderer.Position.values()));
        channelColorLegendPositionCombo.setValue(ScaleBarRenderer.Position.UPPER_LEFT);
        channelColorLegendPositionCombo.setConverter(new StringConverter<>() {
            @Override public String toString(ScaleBarRenderer.Position pos) {
                if (pos == null) return "";
                return switch (pos) {
                    case LOWER_RIGHT -> resources.getString("rendered.scaleBar.lowerRight");
                    case LOWER_LEFT -> resources.getString("rendered.scaleBar.lowerLeft");
                    case UPPER_RIGHT -> resources.getString("rendered.scaleBar.upperRight");
                    case UPPER_LEFT -> resources.getString("rendered.scaleBar.upperLeft");
                };
            }
            @Override public ScaleBarRenderer.Position fromString(String s) {
                return ScaleBarRenderer.Position.UPPER_LEFT;
            }
        });
        grid.add(channelColorLegendPositionCombo, 1, row);
        row++;

        // Informational note about grayscale vs color
        splitChannelNoteLabel = new Label(resources.getString("rendered.label.splitChannelNote"));
        splitChannelNoteLabel.setWrapText(true);
        splitChannelNoteLabel.setMaxWidth(400);
        splitChannelNoteLabel.setStyle("-fx-font-size: 11; -fx-text-fill: " + ThemeColors.MUTED + "; -fx-font-style: italic;");
        grid.add(splitChannelNoteLabel, 0, row, 2, 1);
        row++;

        // Panel label (A, B, C...) for split-channel panels
        showPanelLabelCheck = new CheckBox(resources.getString("rendered.label.showPanelLabel"));
        grid.add(showPanelLabelCheck, 0, row, 2, 1);
        row++;

        panelLabelTextLabel = new Label(resources.getString("rendered.label.panelLabelText"));
        grid.add(panelLabelTextLabel, 0, row);
        panelLabelTextField = new TextField();
        panelLabelTextField.setPromptText("Auto (A, B, C...)");
        grid.add(panelLabelTextField, 1, row);
        row++;

        panelLabelPositionLabel = new Label(resources.getString("rendered.label.panelLabelPosition"));
        grid.add(panelLabelPositionLabel, 0, row);
        panelLabelPositionCombo = new ComboBox<>(FXCollections.observableArrayList(
                ScaleBarRenderer.Position.values()));
        panelLabelPositionCombo.setValue(ScaleBarRenderer.Position.UPPER_LEFT);
        panelLabelPositionCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(ScaleBarRenderer.Position pos) {
                if (pos == null) return "";
                return switch (pos) {
                    case LOWER_RIGHT -> resources.getString("rendered.scaleBar.lowerRight");
                    case LOWER_LEFT -> resources.getString("rendered.scaleBar.lowerLeft");
                    case UPPER_RIGHT -> resources.getString("rendered.scaleBar.upperRight");
                    case UPPER_LEFT -> resources.getString("rendered.scaleBar.upperLeft");
                };
            }
            @Override
            public ScaleBarRenderer.Position fromString(String s) {
                return ScaleBarRenderer.Position.UPPER_LEFT;
            }
        });
        grid.add(panelLabelPositionCombo, 1, row);
        row++;

        panelLabelFontSizeLabel = new Label(resources.getString("rendered.label.panelLabelFontSize"));
        grid.add(panelLabelFontSizeLabel, 0, row);
        var plFontSizeFactory = new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 72, 0);
        plFontSizeFactory.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer value) {
                if (value == null || value == 0)
                    return resources.getString("rendered.scaleBar.fontSizeAuto");
                return String.valueOf(value);
            }
            @Override
            public Integer fromString(String string) {
                if (string == null || string.isBlank()
                        || string.equalsIgnoreCase(resources.getString("rendered.scaleBar.fontSizeAuto"))) {
                    return 0;
                }
                try { return Integer.parseInt(string); }
                catch (NumberFormatException e) { return 0; }
            }
        });
        panelLabelFontSizeSpinner = new Spinner<>(plFontSizeFactory);
        panelLabelFontSizeSpinner.setEditable(true);
        grid.add(panelLabelFontSizeSpinner, 1, row);
        row++;

        panelLabelBoldCheck = new CheckBox(resources.getString("rendered.label.panelLabelBold"));
        panelLabelBoldCheck.setSelected(true);
        grid.add(panelLabelBoldCheck, 0, row, 2, 1);
        row++;

        return SectionBuilder.createSection(
                resources.getString("rendered.section.splitChannel"), false, grid);
    }

    private TitledPane buildSplitStainsSection() {
        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        int row = 0;

        splitStainsCheck = new CheckBox(resources.getString("rendered.label.splitStains"));
        splitStainsCheck.setTooltip(createTooltip("tooltip.rendered.splitStains"));
        grid.add(splitStainsCheck, 0, row, 2, 1);
        row++;

        splitStainsIncludeResidualCheck = new CheckBox(
                resources.getString("rendered.label.splitStainsIncludeResidual"));
        splitStainsIncludeResidualCheck.setTooltip(
                createTooltip("tooltip.rendered.splitStainsIncludeResidual"));
        grid.add(splitStainsIncludeResidualCheck, 0, row, 2, 1);
        row++;

        splitStainsGrayscaleCheck = new CheckBox(
                resources.getString("rendered.label.splitStainsGrayscale"));
        splitStainsGrayscaleCheck.setSelected(true);
        splitStainsGrayscaleCheck.setTooltip(
                createTooltip("tooltip.rendered.splitStainsGrayscale"));
        grid.add(splitStainsGrayscaleCheck, 0, row, 2, 1);
        row++;

        splitStainsColorBorderCheck = new CheckBox(
                resources.getString("rendered.label.splitStainsColorBorder"));
        splitStainsColorBorderCheck.setTooltip(
                createTooltip("tooltip.rendered.splitStainsColorBorder"));
        grid.add(splitStainsColorBorderCheck, 0, row, 2, 1);
        row++;

        splitStainsColorLegendCheck = new CheckBox(
                resources.getString("rendered.label.splitStainsColorLegend"));
        splitStainsColorLegendCheck.setSelected(true);
        splitStainsColorLegendCheck.setTooltip(
                createTooltip("tooltip.rendered.splitStainsColorLegend"));
        grid.add(splitStainsColorLegendCheck, 0, row, 2, 1);
        row++;

        splitStainsNoteLabel = new Label(resources.getString("rendered.label.splitStainsNote"));
        splitStainsNoteLabel.setWrapText(true);
        splitStainsNoteLabel.setMaxWidth(400);
        splitStainsNoteLabel.setStyle("-fx-font-size: 11; -fx-text-fill: " + ThemeColors.MUTED + "; "
                + "-fx-font-style: italic;");
        grid.add(splitStainsNoteLabel, 0, row, 2, 1);
        row++;

        return SectionBuilder.createSection(
                resources.getString("rendered.section.splitStains"), false, grid);
    }

    private void updateSplitStainsVisibility(boolean splitEnabled) {
        splitStainsIncludeResidualCheck.setVisible(splitEnabled);
        splitStainsIncludeResidualCheck.setManaged(splitEnabled);
        splitStainsGrayscaleCheck.setVisible(splitEnabled);
        splitStainsGrayscaleCheck.setManaged(splitEnabled);
        splitStainsColorBorderCheck.setVisible(splitEnabled);
        splitStainsColorBorderCheck.setManaged(splitEnabled);
        splitStainsColorLegendCheck.setVisible(splitEnabled);
        splitStainsColorLegendCheck.setManaged(splitEnabled);
        splitStainsNoteLabel.setVisible(splitEnabled);
        splitStainsNoteLabel.setManaged(splitEnabled);
        applySimpleModeOverrides();
    }

    private void updateSplitChannelVisibility(boolean splitEnabled) {
        // Panel label toggle stays visible even when split-channel is off, so
        // the user can opt out of the auto-incrementing "A" label on a plain
        // whole-image render. (The toggle was previously hidden here, so a
        // checked-then-buried preference produced a stuck "A" with no UI
        // affordance to turn it off.)
        showPanelLabelCheck.setVisible(true);
        showPanelLabelCheck.setManaged(true);
        splitChannelsGrayscaleCheck.setVisible(splitEnabled);
        splitChannelsGrayscaleCheck.setManaged(splitEnabled);
        splitChannelColorBorderCheck.setVisible(splitEnabled);
        splitChannelColorBorderCheck.setManaged(splitEnabled);
        channelColorLegendCheck.setVisible(splitEnabled);
        channelColorLegendCheck.setManaged(splitEnabled);
        boolean showLegendPos = splitEnabled && channelColorLegendCheck.isSelected();
        channelColorLegendPositionLabel.setVisible(showLegendPos);
        channelColorLegendPositionLabel.setManaged(showLegendPos);
        channelColorLegendPositionCombo.setVisible(showLegendPos);
        channelColorLegendPositionCombo.setManaged(showLegendPos);
        splitChannelNoteLabel.setVisible(splitEnabled);
        splitChannelNoteLabel.setManaged(splitEnabled);
        // Panel label was previously hidden when split-channel was off, which
        // left no way to turn off a stuck-on "A" label. Already forced visible
        // above. Aux controls (text / position / font / bold) still depend on
        // whether the toggle itself is checked.
        updatePanelLabelVisibility(showPanelLabelCheck.isSelected());
        applySimpleModeOverrides();
    }

    private void updateModeVisibility(RenderedExportConfig.RenderMode mode) {
        boolean isClassifier = (mode == RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY);
        boolean isDensityMap = (mode == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY);
        boolean hasOverlaySource = isClassifier || isDensityMap;

        // Individual controls within overlay source section
        classifierLabel.setVisible(isClassifier);
        classifierLabel.setManaged(isClassifier);
        classifierBox.setVisible(isClassifier);
        classifierBox.setManaged(isClassifier);

        updateMapVisibility();
        colormapLabel.setVisible(isDensityMap);
        colormapLabel.setManaged(isDensityMap);
        colormapCombo.setVisible(isDensityMap);
        colormapCombo.setManaged(isDensityMap);

        // Toggle entire overlay source section -- only relevant when an overlay source is selected
        overlaySourceSection.setVisible(hasOverlaySource);
        overlaySourceSection.setManaged(hasOverlaySource);

        // Deselect object overlays when switching to classifier/density map modes
        // (the overlay is the classifier/density map itself, not objects)
        if (hasOverlaySource) {
            includeAnnotationsCheck.setSelected(false);
            includeDetectionsCheck.setSelected(false);
        }

        // Color scale bar section only for density map mode
        colorScaleBarSection.setVisible(isDensityMap);
        colorScaleBarSection.setManaged(isDensityMap);
        if (!isDensityMap) {
            updateColorScaleBarVisibility(false);
        } else {
            updateColorScaleBarVisibility(showColorScaleBarCheck.isSelected());
        }
        applySimpleModeOverrides();
    }

    private static void showNode(javafx.scene.Node node, boolean show) {
        node.setVisible(show);
        node.setManaged(show);
    }

    /** Show the map source and range controls that apply to the current choices. */
    private void updateMapVisibility() {
        if (mapSourceCombo == null || mapRangeCombo == null) return;
        boolean map = modeCombo != null
                && modeCombo.getValue() == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY;
        boolean file = map && mapSourceCombo.getValue() == RenderedExportConfig.MapSource.IMAGE_FILE;
        var range = mapRangeCombo.getValue();
        showNode(mapSourceLabel, map);
        showNode(mapSourceCombo, map);
        showNode(densityMapLabel, map && !file);
        showNode(densityMapBox, map && !file);
        showNode(mapFileLabel, file);
        showNode(mapFileBox, file);
        showNode(mapFileStatusLabel, file);
        showNode(mapChannelLabel, file);
        showNode(mapChannelCombo, file);
        showNode(mapRangeLabel, map);
        showNode(mapRangeCombo, map);
        boolean fixed = map && range == RenderedExportConfig.MapRangeMode.FIXED;
        boolean shared = map && range == RenderedExportConfig.MapRangeMode.SHARED;
        showNode(mapFixedLabel, fixed);
        showNode(mapFixedBox, fixed);
        showNode(mapPercentileLabel, shared);
        showNode(mapPercentileBox, shared);
        showNode(mapSharedNoteLabel, shared);
        showNode(mapHideAtOrBelowMinCheck, map);
        updateChannelNote();
    }

    /** Say how an angle or class channel is drawn, and pick an angle channel's defaults once. */
    private void updateChannelNote() {
        if (mapChannelNoteLabel == null) return;
        boolean file = modeCombo != null
                && modeCombo.getValue() == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY
                && mapSourceCombo.getValue() == RenderedExportConfig.MapSource.IMAGE_FILE;
        String channel = mapChannelCombo.getValue();
        Double period = channel == null ? null : mapChannelAxial.get(channel);
        List<String> classes = channel == null ? null : mapChannelClasses.get(channel);
        String note = "";
        if (period != null) {
            String p = formatRangeValue(period);
            note = String.format(resources.getString("rendered.mapChannel.angleNote"), p, p);
            if (file && !restoringPreferences && !channel.equals(angleDefaultsAppliedFor)) {
                // A per-image or percentile range would turn the color wheel between images
                angleDefaultsAppliedFor = channel;
                ColorMaps.getColorMaps().keySet().stream()
                        .filter(n -> n.equalsIgnoreCase("Angle (cyclic)"))
                        .findFirst().ifPresent(colormapCombo::setValue);
                mapRangeCombo.setValue(RenderedExportConfig.MapRangeMode.FIXED);
                mapRangeMinField.setText("0");
                mapRangeMaxField.setText(p);
            }
        } else if (classes != null) {
            note = String.format(resources.getString("rendered.mapChannel.classNote"),
                    classes.size(), String.join(", ", classes));
        }
        mapChannelNoteLabel.setText(note);
        showNode(mapChannelNoteLabel, file && !note.isEmpty());
    }

    /**
     * Look up the open image's map file in the background, list its channels and
     * report the file (or why there is none) under the pattern box.
     */
    private void checkMapFile() {
        if (mapSourceCombo == null
                || mapSourceCombo.getValue() != RenderedExportConfig.MapSource.IMAGE_FILE) {
            return;
        }
        String pattern = mapFilePatternCombo.getValue();
        var viewer = qupath.getViewer();
        if (pattern == null || pattern.isBlank()) {
            mapFileStatusLabel.setText(resources.getString("rendered.mapFile.noPattern"));
            return;
        }
        if (viewer == null || viewer.getImageData() == null) {
            mapFileStatusLabel.setText(resources.getString("rendered.mapFile.noImage"));
            return;
        }
        @SuppressWarnings("unchecked")
        ImageData<BufferedImage> imageData = (ImageData<BufferedImage>) viewer.getImageData();
        var project = qupath.getProject();
        mapFileStatusLabel.setText(resources.getString("rendered.mapFile.checking"));
        Thread t = new Thread(() -> {
            String status;
            List<String> channels = new ArrayList<>();
            java.util.Map<String, String> units = new java.util.HashMap<>();
            java.util.Map<String, Double> axial = new java.util.HashMap<>();
            java.util.Map<String, List<String>> classes = new java.util.HashMap<>();
            try {
                var source = (MapOverlaySource.ImageFileSource)
                        MapOverlaySource.ofImageFiles(project, pattern, "");
                File file = source.findFile(imageData);
                try (var server = ImageServers.buildServer(file.toURI())) {
                    String description = TiffDescription.read(file);
                    var unitByIndex = TiffDescription.channelUnits(description);
                    var axialByIndex = TiffDescription.channelAxialPeriods(description);
                    for (int c = 0; c < server.nChannels(); c++) {
                        String name = server.getChannel(c).getName();
                        channels.add(name);
                        if (unitByIndex.containsKey(c)) units.put(name, unitByIndex.get(c));
                        if (axialByIndex.containsKey(c)) axial.put(name, axialByIndex.get(c));
                        var classNames = MapOverlaySource.classNames(server, c);
                        if (classNames != null) classes.put(name, classNames);
                    }
                    status = String.format(resources.getString("rendered.mapFile.found"),
                            file.getName(), server.getWidth(), server.getHeight(),
                            server.nChannels(), server.getPixelType().toString().toLowerCase(Locale.ROOT));
                }
            } catch (Exception e) {
                status = String.format(resources.getString("rendered.mapFile.notFound"),
                        e.getMessage());
            }
            final String finalStatus = status;
            Platform.runLater(() -> {
                mapFileStatusLabel.setText(finalStatus);
                if (channels.isEmpty()) return;
                mapChannelUnits.clear();
                mapChannelUnits.putAll(units);
                mapChannelAxial.clear();
                mapChannelAxial.putAll(axial);
                mapChannelClasses.clear();
                mapChannelClasses.putAll(classes);
                String current = mapChannelCombo.getValue();
                mapChannelCombo.getItems().setAll(channels);
                if (current != null && channels.contains(current)) {
                    mapChannelCombo.setValue(current);
                } else if (current == null || current.isBlank() || !channels.contains(current)) {
                    mapChannelCombo.setValue(channels.get(0));
                }
                updateAutoMapLabel();
                updateChannelNote();
            });
        });
        t.setDaemon(true);
        t.setName("quiet-map-file-check");
        t.start();
    }

    /** Fill the color bar title from the channel and its unit, unless the user has typed one. */
    private void updateAutoMapLabel() {
        if (mapLabelField == null
                || mapSourceCombo.getValue() != RenderedExportConfig.MapSource.IMAGE_FILE) {
            return;
        }
        String channel = mapChannelCombo.getValue();
        if (channel == null || channel.isBlank()) return;
        String unit = mapChannelUnits.get(channel);
        String auto = unit == null || unit.isBlank() || channel.contains(unit)
                ? channel : channel + " (" + unit + ")";
        String text = mapLabelField.getText();
        if (text == null || text.isBlank() || text.equals(lastAutoMapLabel)) {
            mapLabelField.setText(auto);
        }
        lastAutoMapLabel = auto;
    }

    /** The map overlay settings from the controls. */
    private RenderedExportConfig.MapOverlayConfig buildMapOverlayConfig() {
        double min = parseRangeValue(mapRangeMinField.getText(), "minimum");
        double max = parseRangeValue(mapRangeMaxField.getText(), "maximum");
        String pattern = mapFilePatternCombo.getValue();
        String channel = mapChannelCombo.getValue();
        return new RenderedExportConfig.MapOverlayConfig(
                mapSourceCombo.getValue(),
                pattern == null ? "" : pattern.trim(),
                channel == null ? "" : channel.trim(),
                mapRangeCombo.getValue(),
                min, max,
                mapLowPercentileSpinner.getValue() != null ? mapLowPercentileSpinner.getValue() : 1.0,
                mapHighPercentileSpinner.getValue() != null ? mapHighPercentileSpinner.getValue() : 99.0,
                false,
                mapLabelField.getText() == null ? "" : mapLabelField.getText().trim(),
                mapHideAtOrBelowMinCheck.isSelected());
    }

    private double parseRangeValue(String text, String which) {
        if (mapRangeCombo.getValue() != RenderedExportConfig.MapRangeMode.FIXED) {
            try {
                return Double.parseDouble(text.trim());
            } catch (RuntimeException e) {
                return "maximum".equals(which) ? 1.0 : 0.0;
            }
        }
        try {
            return Double.parseDouble(text.trim());
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("The map range " + which + " is not a number: " + text);
        }
    }

    private void updateDisplaySettingsVisibility(DisplaySettingsMode mode) {
        boolean isPreset = (mode == DisplaySettingsMode.SAVED_PRESET);
        presetLabel.setVisible(isPreset);
        presetLabel.setManaged(isPreset);
        presetBox.setVisible(isPreset);
        presetBox.setManaged(isPreset);

        boolean isMatched = (mode == DisplaySettingsMode.GLOBAL_MATCHED);
        matchedPercentileLabel.setVisible(isMatched);
        matchedPercentileLabel.setManaged(isMatched);
        matchedPercentileSpinner.setVisible(isMatched);
        matchedPercentileSpinner.setManaged(isMatched);
        applySimpleModeOverrides();
    }

    private void updateScaleBarVisibility(boolean showScaleBar) {
        scaleBarPositionLabel.setVisible(showScaleBar);
        scaleBarPositionLabel.setManaged(showScaleBar);
        scaleBarPositionCombo.setVisible(showScaleBar);
        scaleBarPositionCombo.setManaged(showScaleBar);
        scaleBarColorLabel.setVisible(showScaleBar);
        scaleBarColorLabel.setManaged(showScaleBar);
        scaleBarColorPicker.setVisible(showScaleBar);
        scaleBarColorPicker.setManaged(showScaleBar);
        scaleBarFontSizeLabel.setVisible(showScaleBar);
        scaleBarFontSizeLabel.setManaged(showScaleBar);
        scaleBarFontSizeSpinner.setVisible(showScaleBar);
        scaleBarFontSizeSpinner.setManaged(showScaleBar);
        scaleBarBoldCheck.setVisible(showScaleBar);
        scaleBarBoldCheck.setManaged(showScaleBar);
        scaleBarBackgroundBoxCheck.setVisible(showScaleBar);
        scaleBarBackgroundBoxCheck.setManaged(showScaleBar);
        scaleBarColorHintLabel.setVisible(showScaleBar);
        scaleBarColorHintLabel.setManaged(showScaleBar);
        applySimpleModeOverrides();
    }

    private void updateColorScaleBarVisibility(boolean show) {
        colorScaleBarPositionLabel.setVisible(show);
        colorScaleBarPositionLabel.setManaged(show);
        colorScaleBarPositionCombo.setVisible(show);
        colorScaleBarPositionCombo.setManaged(show);
        colorScaleBarFontSizeLabel.setVisible(show);
        colorScaleBarFontSizeLabel.setManaged(show);
        colorScaleBarFontSizeSpinner.setVisible(show);
        colorScaleBarFontSizeSpinner.setManaged(show);
        colorScaleBarBoldCheck.setVisible(show);
        colorScaleBarBoldCheck.setManaged(show);
        mapLabelLabel.setVisible(show);
        mapLabelLabel.setManaged(show);
        mapLabelField.setVisible(show);
        mapLabelField.setManaged(show);
        applySimpleModeOverrides();
    }

    private void updatePanelLabelVisibility(boolean show) {
        panelLabelTextLabel.setVisible(show);
        panelLabelTextLabel.setManaged(show);
        panelLabelTextField.setVisible(show);
        panelLabelTextField.setManaged(show);
        panelLabelPositionLabel.setVisible(show);
        panelLabelPositionLabel.setManaged(show);
        panelLabelPositionCombo.setVisible(show);
        panelLabelPositionCombo.setManaged(show);
        panelLabelFontSizeLabel.setVisible(show);
        panelLabelFontSizeLabel.setManaged(show);
        panelLabelFontSizeSpinner.setVisible(show);
        panelLabelFontSizeSpinner.setManaged(show);
        panelLabelBoldCheck.setVisible(show);
        panelLabelBoldCheck.setManaged(show);
        applySimpleModeOverrides();
    }

    private void updateInfoLabelVisibility(boolean show) {
        infoLabelTemplateLabel.setVisible(show);
        infoLabelTemplateLabel.setManaged(show);
        infoLabelTemplateField.setVisible(show);
        infoLabelTemplateField.setManaged(show);
        infoLabelPlaceholderRef.setVisible(show);
        infoLabelPlaceholderRef.setManaged(show);
        infoLabelPreviewLabel.setVisible(show);
        infoLabelPreviewLabel.setManaged(show);
        infoLabelPositionLabel.setVisible(show);
        infoLabelPositionLabel.setManaged(show);
        infoLabelPositionCombo.setVisible(show);
        infoLabelPositionCombo.setManaged(show);
        infoLabelFontSizeLabel.setVisible(show);
        infoLabelFontSizeLabel.setManaged(show);
        infoLabelFontSizeSpinner.setVisible(show);
        infoLabelFontSizeSpinner.setManaged(show);
        infoLabelBoldCheck.setVisible(show);
        infoLabelBoldCheck.setManaged(show);
        if (show) updateInfoLabelPreview();
        applySimpleModeOverrides();
    }

    /**
     * Resolve the info label template against the current viewer image (if any)
     * and display a live preview. Highlights empty placeholders so the user
     * knows which variables have no value.
     */
    private void updateInfoLabelPreview() {
        String template = infoLabelTemplateField.getText();
        if (template == null || template.isBlank()) {
            infoLabelPreviewLabel.setText(resources.getString("rendered.infoLabel.preview.empty"));
            infoLabelPreviewLabel.setStyle("-fx-font-size: 0.9em; -fx-background-color: " + ThemeColors.INFO_BG + "; "
                    + "-fx-padding: 6; -fx-background-radius: 4; -fx-text-fill: " + ThemeColors.MUTED + ";");
            return;
        }

        // Resolve against current image if available
        var imageData = qupath.getImageData();
        String resolved = template;
        var warnings = new java.util.ArrayList<String>();

        if (imageData != null) {
            var entry = qupath.getProject() != null ? qupath.getProject().getEntry(imageData) : null;
            String entryName = entry != null ? entry.getImageName() : "(current image)";
            resolved = resolved.replace("{imageName}", entryName);

            var server = imageData.getServer();
            var cal = server.getPixelCalibration();
            if (cal.hasPixelSizeMicrons()) {
                resolved = resolved.replace("{pixelSize}",
                        String.format("%.3f \u00B5m/px", cal.getAveragedPixelSizeMicrons()));
            } else {
                resolved = resolved.replace("{pixelSize}", "uncalibrated");
                warnings.add("{pixelSize} -> uncalibrated");
            }
            resolved = resolved.replace("{width}", String.valueOf(server.getWidth()));
            resolved = resolved.replace("{height}", String.valueOf(server.getHeight()));
        } else {
            // No image open -- show example values
            resolved = resolved.replace("{imageName}", "(no image open)");
            resolved = resolved.replace("{pixelSize}", "0.500 \u00B5m/px");
            resolved = resolved.replace("{width}", "1920");
            resolved = resolved.replace("{height}", "1080");
            warnings.add("No image open -- showing example values");
        }

        resolved = resolved.replace("{date}",
                java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE));
        resolved = resolved.replace("{time}",
                java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));

        // Classifier: check if one is actually set
        if (template.contains("{classifier}")) {
            // No easy way to get classifier name at config time; warn user
            resolved = resolved.replace("{classifier}", "");
            String trimmed = resolved.trim();
            if (!trimmed.equals(resolved.replace("{classifier}", "").trim())) {
                // placeholder was there but resolved to empty
            }
            warnings.add("{classifier} resolves at export time (empty if no classifier overlay selected)");
        }

        // Check for any unresolved placeholders
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\{\\w+\\}").matcher(resolved);
        while (m.find()) {
            warnings.add(m.group() + " is not a recognized placeholder");
        }

        var sb = new StringBuilder();
        sb.append(resources.getString("rendered.infoLabel.preview.prefix")).append(" ");
        sb.append(resolved.trim().isEmpty() ? "(empty -- all placeholders resolved to blank)" : resolved);
        if (!warnings.isEmpty()) {
            sb.append("\n");
            for (String w : warnings) {
                sb.append("  * ").append(w).append("\n");
            }
        }

        infoLabelPreviewLabel.setText(sb.toString().trim());
        boolean hasWarnings = !warnings.isEmpty();
        infoLabelPreviewLabel.setStyle("-fx-font-size: 0.9em; -fx-background-color: "
                + (hasWarnings ? ThemeColors.WARNING_BG : ThemeColors.INFO_BG)
                + "; -fx-padding: 6; -fx-background-radius: 4;");
    }

    private void updateResolutionModeVisibility(String mode) {
        boolean isDpi = "By Target DPI".equals(mode);
        downsampleLabel.setVisible(!isDpi);
        downsampleLabel.setManaged(!isDpi);
        downsampleCombo.setVisible(!isDpi);
        downsampleCombo.setManaged(!isDpi);
        dpiLabel.setVisible(isDpi);
        dpiLabel.setManaged(isDpi);
        dpiSpinner.setVisible(isDpi);
        dpiSpinner.setManaged(isDpi);
        dpiNoteLabel.setVisible(isDpi);
        dpiNoteLabel.setManaged(isDpi);
        applySimpleModeOverrides();
    }

    private void updateSvgVectorCapVisibility(boolean svgSelected) {
        if (svgVectorCapLabel == null) return;
        svgVectorCapLabel.setVisible(svgSelected);
        svgVectorCapLabel.setManaged(svgSelected);
        svgVectorCapSpinner.setVisible(svgSelected);
        svgVectorCapSpinner.setManaged(svgSelected);
        svgVectorCapNoteLabel.setVisible(svgSelected);
        svgVectorCapNoteLabel.setManaged(svgSelected);
    }

    private void updateFormatInfo(OutputFormat format) {
        if (format == null) {
            formatInfoLabel.setText("");
            formatInfoLabel.setVisible(false);
            formatInfoLabel.setManaged(false);
            return;
        }
        if (format == OutputFormat.SVG) {
            formatInfoLabel.setText(resources.getString("rendered.format.info.svg"));
            formatInfoLabel.setVisible(true);
            formatInfoLabel.setManaged(true);
        } else {
            formatInfoLabel.setText("");
            formatInfoLabel.setVisible(false);
            formatInfoLabel.setManaged(false);
        }
    }

    /**
     * When an overlay is enabled and format is the default PNG,
     * auto-switch to SVG for vector-sharp overlays -- only until the user has
     * picked a format (a render-mode change ticks overlay boxes in code).
     */
    private void maybeSwitchToSvg() {
        // Never override a saved format, or one the user picked
        if (restoringPreferences || QuietPreferences.isRenderedFormatChosen()) return;
        if (formatCombo.getValue() == OutputFormat.PNG) {
            switchingToSvg = true;
            try {
                formatCombo.setValue(OutputFormat.SVG);
            } finally {
                switchingToSvg = false;
            }
        }
    }

    private void updateRegionTypeVisibility(RenderedExportConfig.RegionType regionType) {
        boolean isPerAnnotation = (regionType == RenderedExportConfig.RegionType.ALL_ANNOTATIONS);
        classificationFilterLabel.setVisible(isPerAnnotation);
        classificationFilterLabel.setManaged(isPerAnnotation);
        classificationFilterBox.setVisible(isPerAnnotation);
        classificationFilterBox.setManaged(isPerAnnotation);
        paddingLabel.setVisible(isPerAnnotation);
        paddingLabel.setManaged(isPerAnnotation);
        paddingSpinner.setVisible(isPerAnnotation);
        paddingSpinner.setManaged(isPerAnnotation);
        if (isPerAnnotation) {
            populateAnnotationClassifications();
        }
        applySimpleModeOverrides();
    }

    /**
     * Show or hide advanced controls for simple mode.
     * All settings keep their values when switching modes.
     */
    public void setSimpleMode(boolean simple) {
        this.simpleMode = simple;
        if (simple) {
            applySimpleModeOverrides();
        } else {
            restoreAdvancedVisibility();
        }
    }

    /**
     * Show or hide this pane's output-format control. Hidden when the pane is
     * embedded as a panel recipe -- the panel itself owns the composed-figure
     * output format, so a second format control here would be redundant.
     */
    public void setFormatControlVisible(boolean visible) {
        formatLabel.setVisible(visible);
        formatLabel.setManaged(visible);
        formatCombo.setVisible(visible);
        formatCombo.setManaged(visible);
        formatInfoLabel.setVisible(visible);
        formatInfoLabel.setManaged(visible);
    }

    /**
     * Restore visibility for controls hidden by {@link #applySimpleModeOverrides()}.
     * Always-visible controls are set visible directly; conditional controls
     * (preset, padding, scale bar styling, etc.) are re-evaluated by their
     * existing update*Visibility methods, which read the current state.
     */
    private void restoreAdvancedVisibility() {
        // Unconditionally visible advanced controls
        setVisibleManaged(opacitySlider, true);
        setVisibleManaged(opacityValueLabel, true);
        setVisibleManaged(opacityLabel, true);
        setVisibleManaged(displaySettingsCombo, true);
        setVisibleManaged(displaySettingsLabel, true);
        setVisibleManaged(resolutionModeCombo, true);
        setVisibleManaged(resolutionModeLabel, true);
        setVisibleManaged(fillAnnotationsCheck, true);
        setVisibleManaged(showNamesCheck, true);
        setVisibleManaged(annotationTextClassLabel, true);
        setVisibleManaged(annotationTextClassCombo, true);
        setVisibleManaged(annotationTextFontSizeLabel, true);
        setVisibleManaged(annotationTextFontSizeSpinner, true);
        setVisibleManaged(showChannelLegendCheck, true);
        setVisibleManaged(showObjectLegendCheck, true);
        setVisibleManaged(legendPositionLabel, true);
        setVisibleManaged(legendPositionCombo, true);
        setVisibleManaged(textBackgroundLabel, true);
        setVisibleManaged(textBackgroundCombo, true);
        setVisibleManaged(textColorLabel, true);
        setVisibleManaged(textColorBox, true);
        setVisibleManaged(formatInfoLabel, true);
        setVisibleManaged(infoLabelSection, true);
        setVisibleManaged(splitChannelSection, true);
        setVisibleManaged(splitStainsSection, true);

        // Conditional sections / controls -- delegate to existing update fns
        updateSplitStainsVisibility(splitStainsCheck.isSelected());
        updateSvgVectorCapVisibility(formatCombo.getValue() == OutputFormat.SVG);
        updateModeVisibility(modeCombo.getValue());
        updateRegionTypeVisibility(regionTypeCombo.getValue());
        updateDisplaySettingsVisibility(displaySettingsCombo.getValue());
        updateResolutionModeVisibility(resolutionModeCombo.getValue());
        updateScaleBarVisibility(showScaleBarCheck.isSelected());
        updateColorScaleBarVisibility(showColorScaleBarCheck.isSelected());
        updateSplitChannelVisibility(splitChannelsCheck.isSelected());
        updatePanelLabelVisibility(showPanelLabelCheck.isSelected());
        updateInfoLabelVisibility(showInfoLabelCheck.isSelected());
    }

    private static void setVisibleManaged(javafx.scene.Node node, boolean visible) {
        if (node == null) return;
        node.setVisible(visible);
        node.setManaged(visible);
    }

    /**
     * Re-hide controls that should be hidden in simple mode.
     * Only hides, never shows - safe to call after any visibility update.
     */
    private void applySimpleModeOverrides() {
        if (!simpleMode) return;
        // Display settings (preset/matched percentile)
        displaySettingsCombo.setVisible(false);
        displaySettingsCombo.setManaged(false);
        displaySettingsLabel.setVisible(false);
        displaySettingsLabel.setManaged(false);
        presetLabel.setVisible(false);
        presetLabel.setManaged(false);
        presetBox.setVisible(false);
        presetBox.setManaged(false);
        matchedPercentileLabel.setVisible(false);
        matchedPercentileLabel.setManaged(false);
        matchedPercentileSpinner.setVisible(false);
        matchedPercentileSpinner.setManaged(false);
        // SVG vector-detection cap (always hidden in Simple mode -- the format
        // listener will keep it hidden unless SVG is selected anyway)
        if (svgVectorCapLabel != null) {
            svgVectorCapLabel.setVisible(false);
            svgVectorCapLabel.setManaged(false);
            svgVectorCapSpinner.setVisible(false);
            svgVectorCapSpinner.setManaged(false);
            svgVectorCapNoteLabel.setVisible(false);
            svgVectorCapNoteLabel.setManaged(false);
        }
        // DPI/resolution mode
        resolutionModeCombo.setVisible(false);
        resolutionModeCombo.setManaged(false);
        resolutionModeLabel.setVisible(false);
        resolutionModeLabel.setManaged(false);
        dpiLabel.setVisible(false);
        dpiLabel.setManaged(false);
        dpiSpinner.setVisible(false);
        dpiSpinner.setManaged(false);
        dpiNoteLabel.setVisible(false);
        dpiNoteLabel.setManaged(false);
        // Padding
        paddingLabel.setVisible(false);
        paddingLabel.setManaged(false);
        paddingSpinner.setVisible(false);
        paddingSpinner.setManaged(false);
        // The overlay source, its opacity and the map's color scale bar stay
        // visible in Simple mode when the render mode needs them: they decide
        // what the export draws.
        var mode = modeCombo.getValue();
        boolean hasSource = mode == RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY
                || mode == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY;
        boolean isMap = mode == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY;
        overlaySourceSection.setVisible(hasSource);
        overlaySourceSection.setManaged(hasSource);
        opacitySlider.setVisible(hasSource);
        opacitySlider.setManaged(hasSource);
        opacityValueLabel.setVisible(hasSource);
        opacityValueLabel.setManaged(hasSource);
        opacityLabel.setVisible(hasSource);
        opacityLabel.setManaged(hasSource);
        // Object overlay details (fill annotations/show names)
        fillAnnotationsCheck.setVisible(false);
        fillAnnotationsCheck.setManaged(false);
        showNamesCheck.setVisible(false);
        showNamesCheck.setManaged(false);
        for (var node : new javafx.scene.Node[]{annotationTextClassLabel, annotationTextClassCombo,
                annotationTextFontSizeLabel, annotationTextFontSizeSpinner}) {
            node.setVisible(false);
            node.setManaged(false);
        }
        // Split channels section
        splitChannelSection.setVisible(false);
        splitChannelSection.setManaged(false);
        // Split stains section
        splitStainsSection.setVisible(false);
        splitStainsSection.setManaged(false);
        // Scale bar styling (keep show checkbox visible; hide styling controls)
        scaleBarPositionLabel.setVisible(false);
        scaleBarPositionLabel.setManaged(false);
        scaleBarPositionCombo.setVisible(false);
        scaleBarPositionCombo.setManaged(false);
        scaleBarColorLabel.setVisible(false);
        scaleBarColorLabel.setManaged(false);
        scaleBarColorPicker.setVisible(false);
        scaleBarColorPicker.setManaged(false);
        scaleBarFontSizeLabel.setVisible(false);
        scaleBarFontSizeLabel.setManaged(false);
        scaleBarFontSizeSpinner.setVisible(false);
        scaleBarFontSizeSpinner.setManaged(false);
        scaleBarBoldCheck.setVisible(false);
        scaleBarBoldCheck.setManaged(false);
        scaleBarBackgroundBoxCheck.setVisible(false);
        scaleBarBackgroundBoxCheck.setManaged(false);
        scaleBarColorHintLabel.setVisible(false);
        scaleBarColorHintLabel.setManaged(false);
        // Color scale bar section (map overlays only)
        colorScaleBarSection.setVisible(isMap);
        colorScaleBarSection.setManaged(isMap);
        // Info label section
        infoLabelSection.setVisible(false);
        infoLabelSection.setManaged(false);
        // Legends and text style (Auto readable text is the default)
        for (var node : new javafx.scene.Node[]{showChannelLegendCheck, showObjectLegendCheck,
                legendPositionLabel, legendPositionCombo, textBackgroundLabel,
                textBackgroundCombo, textColorLabel, textColorBox}) {
            node.setVisible(false);
            node.setManaged(false);
        }
        // Format info note
        formatInfoLabel.setVisible(false);
        formatInfoLabel.setManaged(false);
    }

    private void populateAnnotationClassifications() {
        // Keep the user's ticks across a rebuild (it runs whenever the layout is re-applied)
        var previousItems = new java.util.HashSet<>(classificationCombo.getItems());
        var previousChecked = new java.util.HashSet<>(classificationCombo.getCheckModel().getCheckedItems());
        boolean narrowed = !previousItems.isEmpty() && !previousChecked.containsAll(previousItems);
        // Clear checks BEFORE clearing items to avoid ControlsFX
        // IndexOutOfBoundsException when clearChecks fires change events
        // that reference items by index
        classificationCombo.getCheckModel().clearChecks();
        classificationCombo.getItems().clear();
        var project = qupath.getProject();
        if (project == null) return;

        // Scan all project images to collect actual annotation classes
        var classNames = new java.util.TreeSet<String>();
        boolean hasUnclassified = false;

        for (var entry : project.getImageList()) {
            try {
                var hierarchy = entry.readHierarchy();
                if (hierarchy == null) continue;
                for (var annotation : hierarchy.getAnnotationObjects()) {
                    var pathClass = annotation.getPathClass();
                    if (pathClass == null || pathClass == PathClass.NULL_CLASS) {
                        hasUnclassified = true;
                    } else {
                        classNames.add(ClassNames.displayName(pathClass));
                    }
                }
            } catch (Exception e) {
                logger.debug("Could not read hierarchy for {}: {}",
                        entry.getImageName(), e.getMessage());
            }
        }

        // Fall back to project class list if no annotations found
        if (classNames.isEmpty() && !hasUnclassified) {
            for (PathClass pc : project.getPathClasses()) {
                if (pc == null || pc == PathClass.NULL_CLASS) continue;
                classNames.add(pc.toString());
            }
            // Include Unclassified in fallback so the filter is not empty
            hasUnclassified = true;
        }

        if (hasUnclassified && !classNames.contains(ClassNames.UNCLASSIFIED)) {
            classificationCombo.getItems().add(ClassNames.UNCLASSIFIED);
        }
        classificationCombo.getItems().addAll(classNames);

        // Everything is checked by default; after the user narrowed the list, only what they
        // left checked stays checked (a class that appears since then is not added)
        for (int i = 0; i < classificationCombo.getItems().size(); i++) {
            String item = classificationCombo.getItems().get(i);
            boolean wasThere = previousItems.contains(item);
            if (!narrowed || (wasThere && previousChecked.contains(item))) {
                classificationCombo.getCheckModel().check(i);
            }
        }
        updateClassificationTitle();
    }

    /**
     * Keeps the class picker's button text honest. ControlsFX shows a non-null
     * CheckComboBox title INSTEAD of the checked items, so the title is cleared
     * unless it is summarising an all-or-nothing state.
     */
    private void updateClassificationTitle() {
        int checked = classificationCombo.getCheckModel().getCheckedItems().size();
        int total = classificationCombo.getItems().size();
        if (checked == 0) {
            classificationCombo.setTitle(total == 0 ? "No classes found" : "None checked");
        } else if (checked == total) {
            classificationCombo.setTitle("All classes");
        } else {
            classificationCombo.setTitle(null);
        }
    }

    private void updatePreviewButtonState() {
        boolean hasImage = qupath.getViewer() != null
                && qupath.getViewer().getImageData() != null;
        previewButton.setDisable(!hasImage);
    }

    private void wireTooltips() {
        // Controls + their paired labels
        modeCombo.setTooltip(createTooltip("tooltip.rendered.mode"));
        modeLabel.setTooltip(createTooltip("tooltip.rendered.mode"));
        regionTypeCombo.setTooltip(createTooltip("tooltip.rendered.regionType"));
        regionTypeLabel.setTooltip(createTooltip("tooltip.rendered.regionType"));
        classificationCombo.setTooltip(createTooltip("tooltip.rendered.classificationFilter"));
        classificationFilterLabel.setTooltip(createTooltip("tooltip.rendered.classificationFilter"));
        paddingSpinner.setTooltip(createTooltip("tooltip.rendered.padding"));
        paddingLabel.setTooltip(createTooltip("tooltip.rendered.padding"));
        displaySettingsCombo.setTooltip(createTooltip("tooltip.rendered.displaySettings"));
        displaySettingsLabel.setTooltip(createTooltip("tooltip.rendered.displaySettings"));
        presetNameCombo.setTooltip(createTooltip("tooltip.rendered.preset"));
        presetLabel.setTooltip(createTooltip("tooltip.rendered.preset"));
        classifierCombo.setTooltip(createTooltip("tooltip.rendered.classifier"));
        classifierLabel.setTooltip(createTooltip("tooltip.rendered.classifier"));
        opacitySlider.setTooltip(createTooltip("tooltip.rendered.opacity"));
        opacityLabel.setTooltip(createTooltip("tooltip.rendered.opacity"));
        downsampleCombo.setTooltip(createTooltip("tooltip.rendered.downsample"));
        downsampleLabel.setTooltip(createTooltip("tooltip.rendered.downsample"));
        formatCombo.setTooltip(createTooltip("tooltip.rendered.format"));
        formatLabel.setTooltip(createTooltip("tooltip.rendered.format"));
        matchedPercentileSpinner.setTooltip(createTooltip("tooltip.rendered.matchedPercentile"));
        matchedPercentileLabel.setTooltip(createTooltip("tooltip.rendered.matchedPercentile"));
        resolutionModeCombo.setTooltip(createTooltip("tooltip.rendered.resolutionMode"));
        resolutionModeLabel.setTooltip(createTooltip("tooltip.rendered.resolutionMode"));
        dpiSpinner.setTooltip(createTooltip("tooltip.rendered.targetDpi"));
        dpiLabel.setTooltip(createTooltip("tooltip.rendered.targetDpi"));
        densityMapCombo.setTooltip(createTooltip("tooltip.rendered.densityMap"));
        densityMapLabel.setTooltip(createTooltip("tooltip.rendered.densityMap"));
        colormapCombo.setTooltip(createTooltip("tooltip.rendered.colormap"));
        mapSourceCombo.setTooltip(createTooltip("tooltip.rendered.mapSource"));
        mapSourceLabel.setTooltip(createTooltip("tooltip.rendered.mapSource"));
        mapFilePatternCombo.setTooltip(createTooltip("tooltip.rendered.mapFile"));
        mapFileLabel.setTooltip(createTooltip("tooltip.rendered.mapFile"));
        mapChannelCombo.setTooltip(createTooltip("tooltip.rendered.mapChannel"));
        mapChannelLabel.setTooltip(createTooltip("tooltip.rendered.mapChannel"));
        mapRangeCombo.setTooltip(createTooltip("tooltip.rendered.mapRange"));
        mapRangeLabel.setTooltip(createTooltip("tooltip.rendered.mapRange"));
        mapFixedLabel.setTooltip(createTooltip("tooltip.rendered.mapRange"));
        mapPercentileLabel.setTooltip(createTooltip("tooltip.rendered.mapPercentiles"));
        mapLowPercentileSpinner.setTooltip(createTooltip("tooltip.rendered.mapPercentiles"));
        mapHighPercentileSpinner.setTooltip(createTooltip("tooltip.rendered.mapPercentiles"));
        mapHideAtOrBelowMinCheck.setTooltip(createTooltip("tooltip.rendered.mapHideAtOrBelowMin"));
        mapLabelField.setTooltip(createTooltip("tooltip.rendered.colorScaleBarTitle"));
        mapLabelLabel.setTooltip(createTooltip("tooltip.rendered.colorScaleBarTitle"));
        colormapLabel.setTooltip(createTooltip("tooltip.rendered.colormap"));

        // Object overlay checkboxes (self-labeling)
        includeAnnotationsCheck.setTooltip(createTooltip("tooltip.rendered.includeAnnotations"));
        includeDetectionsCheck.setTooltip(createTooltip("tooltip.rendered.includeDetections"));
        fillAnnotationsCheck.setTooltip(createTooltip("tooltip.rendered.fillAnnotations"));
        showNamesCheck.setTooltip(createTooltip("tooltip.rendered.showNames"));
        annotationTextClassCombo.setTooltip(createTooltip("tooltip.rendered.annotationTextClass"));
        annotationTextFontSizeSpinner.setTooltip(createTooltip("tooltip.rendered.annotationTextFontSize"));

        // Scale bar controls + labels
        showScaleBarCheck.setTooltip(createTooltip("tooltip.rendered.showScaleBar"));
        scaleBarPositionCombo.setTooltip(createTooltip("tooltip.rendered.scaleBarPosition"));
        scaleBarPositionLabel.setTooltip(createTooltip("tooltip.rendered.scaleBarPosition"));
        scaleBarColorPicker.setTooltip(createTooltip("tooltip.rendered.scaleBarColor"));
        scaleBarColorLabel.setTooltip(createTooltip("tooltip.rendered.scaleBarColor"));
        scaleBarFontSizeSpinner.setTooltip(createTooltip("tooltip.rendered.scaleBarFontSize"));
        scaleBarFontSizeLabel.setTooltip(createTooltip("tooltip.rendered.scaleBarFontSize"));
        scaleBarBoldCheck.setTooltip(createTooltip("tooltip.rendered.scaleBarBold"));
        scaleBarBackgroundBoxCheck.setTooltip(createTooltip("tooltip.rendered.scaleBarBackgroundBox"));
        showChannelLegendCheck.setTooltip(createTooltip("tooltip.rendered.showChannelLegend"));
        showObjectLegendCheck.setTooltip(createTooltip("tooltip.rendered.showObjectLegend"));
        legendPositionCombo.setTooltip(createTooltip("tooltip.rendered.legendPosition"));
        legendPositionLabel.setTooltip(createTooltip("tooltip.rendered.legendPosition"));
        textBackgroundCombo.setTooltip(createTooltip("tooltip.rendered.textBackground"));
        textBackgroundLabel.setTooltip(createTooltip("tooltip.rendered.textBackground"));
        textColorAutoCheck.setTooltip(createTooltip("tooltip.rendered.textColor"));
        textColorPicker.setTooltip(createTooltip("tooltip.rendered.textColor"));
        textColorLabel.setTooltip(createTooltip("tooltip.rendered.textColor"));
        previewButton.setTooltip(createTooltip("tooltip.rendered.previewImage"));

        // Color scale bar controls + labels
        showColorScaleBarCheck.setTooltip(createTooltip("tooltip.rendered.showColorScaleBar"));
        colorScaleBarPositionCombo.setTooltip(createTooltip("tooltip.rendered.colorScaleBarPosition"));
        colorScaleBarPositionLabel.setTooltip(createTooltip("tooltip.rendered.colorScaleBarPosition"));
        colorScaleBarFontSizeSpinner.setTooltip(createTooltip("tooltip.rendered.colorScaleBarFontSize"));
        colorScaleBarFontSizeLabel.setTooltip(createTooltip("tooltip.rendered.colorScaleBarFontSize"));
        colorScaleBarBoldCheck.setTooltip(createTooltip("tooltip.rendered.colorScaleBarBold"));

        // Panel label controls + labels
        showPanelLabelCheck.setTooltip(createTooltip("tooltip.rendered.showPanelLabel"));
        panelLabelTextField.setTooltip(createTooltip("tooltip.rendered.panelLabelText"));
        panelLabelTextLabel.setTooltip(createTooltip("tooltip.rendered.panelLabelText"));
        panelLabelPositionCombo.setTooltip(createTooltip("tooltip.rendered.panelLabelPosition"));
        panelLabelPositionLabel.setTooltip(createTooltip("tooltip.rendered.panelLabelPosition"));
        panelLabelFontSizeSpinner.setTooltip(createTooltip("tooltip.rendered.panelLabelFontSize"));
        panelLabelFontSizeLabel.setTooltip(createTooltip("tooltip.rendered.panelLabelFontSize"));
        panelLabelBoldCheck.setTooltip(createTooltip("tooltip.rendered.panelLabelBold"));

        // Split channel controls
        splitChannelsCheck.setTooltip(createTooltip("tooltip.rendered.splitChannels"));
        splitChannelsGrayscaleCheck.setTooltip(createTooltip("tooltip.rendered.splitGrayscale"));
        splitChannelColorBorderCheck.setTooltip(createTooltip("tooltip.rendered.splitChannelColorBorder"));
        channelColorLegendCheck.setTooltip(createTooltip("tooltip.rendered.channelColorLegend"));

        // Info label controls + labels
        showInfoLabelCheck.setTooltip(createTooltip("tooltip.rendered.showInfoLabel"));
        infoLabelTemplateField.setTooltip(createTooltip("tooltip.rendered.infoLabelTemplate"));
        infoLabelTemplateLabel.setTooltip(createTooltip("tooltip.rendered.infoLabelTemplate"));
        infoLabelPositionCombo.setTooltip(createTooltip("tooltip.rendered.infoLabelPosition"));
        infoLabelPositionLabel.setTooltip(createTooltip("tooltip.rendered.infoLabelPosition"));
        infoLabelFontSizeSpinner.setTooltip(createTooltip("tooltip.rendered.infoLabelFontSize"));
        infoLabelFontSizeLabel.setTooltip(createTooltip("tooltip.rendered.infoLabelFontSize"));
        infoLabelBoldCheck.setTooltip(createTooltip("tooltip.rendered.infoLabelBold"));
    }

    private static Tooltip createTooltip(String key) {
        var tip = new Tooltip(resources.getString(key));
        tip.setWrapText(true);
        tip.setMaxWidth(400);
        tip.setShowDuration(javafx.util.Duration.seconds(30));
        return tip;
    }

    /**
     * Ring the render-mode dropdown while it still sits on "None", until the
     * user opens or changes it.
     */
    private void installModeHalo() {
        if (modeCombo.getValue() != RenderedExportConfig.RenderMode.NONE) {
            return;
        }
        var halo = new javafx.scene.effect.DropShadow(
                javafx.scene.effect.BlurType.GAUSSIAN, javafx.scene.paint.Color.web("#2E9BFF"), 12, 0.6, 0, 0);
        modeCombo.setEffect(halo);
        Runnable clear = () -> {
            if (modeCombo.getEffect() == halo) {
                modeCombo.setEffect(null);
            }
        };
        modeCombo.showingProperty().addListener((obs, was, showing) -> clear.run());
        modeCombo.valueProperty().addListener((obs, was, now) -> clear.run());
    }

    private void populateClassifiers() {
        classifierCombo.getItems().clear();

        // Check for active pixel classification overlay on the current viewer
        if (hasActivePixelOverlay()) {
            classifierCombo.getItems().add(ACTIVE_OVERLAY_DISPLAY_LABEL);
        }

        // List project-saved classifiers
        var project = qupath.getProject();
        if (project != null) {
            try {
                var names = project.getPixelClassifiers().getNames();
                classifierCombo.getItems().addAll(names);
            } catch (IOException e) {
                logger.error("Failed to load pixel classifier names", e);
            }
        }

        // Selection: prefer active overlay if present, else saved preference, else first
        if (classifierCombo.getItems().contains(ACTIVE_OVERLAY_DISPLAY_LABEL)) {
            classifierCombo.setValue(ACTIVE_OVERLAY_DISPLAY_LABEL);
        } else if (!classifierCombo.getItems().isEmpty()) {
            String saved = QuietPreferences.getRenderedClassifierName();
            if (saved != null && classifierCombo.getItems().contains(saved)) {
                classifierCombo.setValue(saved);
            } else {
                classifierCombo.getSelectionModel().selectFirst();
            }
        }
    }

    /**
     * Check whether the current viewer has an active pixel classification overlay.
     */
    private boolean hasActivePixelOverlay() {
        var viewer = qupath.getViewer();
        if (viewer == null) return false;
        var overlay = viewer.getCustomPixelLayerOverlay();
        return overlay instanceof PixelClassificationOverlay;
    }

    /**
     * Extract the {@link PixelClassifier} from the viewer's active pixel classification overlay.
     * Returns null if no suitable overlay is active.
     */
    @SuppressWarnings("unchecked")
    static PixelClassifier getActiveOverlayClassifier(QuPathGUI qupath) {
        var viewer = qupath.getViewer();
        if (viewer == null) return null;
        var overlay = viewer.getCustomPixelLayerOverlay();
        if (!(overlay instanceof PixelClassificationOverlay pco)) return null;
        var imageData = (ImageData<BufferedImage>) viewer.getImageData();
        if (imageData == null) return null;
        ImageServer<BufferedImage> server = pco.getPixelClassificationServer(imageData);
        if (server instanceof PixelClassificationImageServer pcis) {
            return pcis.getClassifier();
        }
        return null;
    }

    private void populatePresets() {
        presetNameCombo.getItems().clear();
        var project = qupath.getProject();
        if (project == null) return;
        try {
            var manager = DisplaySettingUtils.getResourcesForProject(project);
            var names = manager.getNames();
            presetNameCombo.getItems().addAll(names);
            if (!names.isEmpty()) {
                String saved = QuietPreferences.getRenderedDisplayPresetName();
                if (saved != null && names.contains(saved)) {
                    presetNameCombo.setValue(saved);
                } else {
                    presetNameCombo.getSelectionModel().selectFirst();
                }
            }
        } catch (IOException e) {
            logger.error("Failed to load display setting presets", e);
        }
    }

    private void populateDensityMaps() {
        densityMapCombo.getItems().clear();
        var project = qupath.getProject();
        if (project == null) return;
        try {
            var resources = project.getResources(
                    DensityMaps.PROJECT_LOCATION, DensityMapBuilder.class, "json");
            var names = resources.getNames();
            densityMapCombo.getItems().addAll(names);
            if (!names.isEmpty()) {
                String saved = QuietPreferences.getRenderedDensityMapName();
                if (saved != null && names.contains(saved)) {
                    densityMapCombo.setValue(saved);
                } else {
                    densityMapCombo.getSelectionModel().selectFirst();
                }
            }
        } catch (IOException e) {
            logger.error("Failed to load density map names", e);
        }
    }

    private void restorePreferences() {
        restoringPreferences = true;
        try {
            restoreSavedPreferences();
        } finally {
            restoringPreferences = false;
        }
    }

    private void restoreSavedPreferences() {
        String savedRegionType = QuietPreferences.getRenderedRegionType();
        try {
            regionTypeCombo.setValue(RenderedExportConfig.RegionType.valueOf(savedRegionType));
        } catch (IllegalArgumentException e) { /* keep default */ }
        updateRegionTypeVisibility(regionTypeCombo.getValue());

        paddingSpinner.getValueFactory().setValue(QuietPreferences.getRenderedPadding());

        String savedMode = QuietPreferences.getRenderedMode();
        try {
            var mode = RenderedExportConfig.RenderMode.valueOf(savedMode);
            // A remembered classifier mode with nothing to overlay fails at export time.
            if (mode == RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY
                    && classifierCombo.getItems().isEmpty()) {
                mode = RenderedExportConfig.RenderMode.NONE;
            }
            modeCombo.setValue(mode);
        } catch (IllegalArgumentException e) { /* keep default */ }
        installModeHalo();

        String savedDisplayMode = QuietPreferences.getRenderedDisplayMode();
        try {
            displaySettingsCombo.setValue(DisplaySettingsMode.valueOf(savedDisplayMode));
        } catch (IllegalArgumentException e) { /* keep default */ }
        updateDisplaySettingsVisibility(displaySettingsCombo.getValue());

        opacitySlider.setValue(QuietPreferences.getRenderedOpacity());
        opacityValueLabel.setText(String.format("%.2f", QuietPreferences.getRenderedOpacity()));

        double savedDs = QuietPreferences.getRenderedDownsample();
        if (savedDs >= 1.0) downsampleCombo.setValue(savedDs);

        String savedFormat = QuietPreferences.getRenderedFormat();
        try { formatCombo.setValue(OutputFormat.valueOf(savedFormat)); }
        catch (IllegalArgumentException e) { /* keep default */ }

        includeAnnotationsCheck.setSelected(QuietPreferences.isRenderedIncludeAnnotations());
        includeDetectionsCheck.setSelected(QuietPreferences.isRenderedIncludeDetections());
        fillAnnotationsCheck.setSelected(QuietPreferences.isRenderedFillAnnotations());
        showNamesCheck.setSelected(QuietPreferences.isRenderedShowNames());
        String savedTextClass = QuietPreferences.getRenderedAnnotationTextClass();
        annotationTextClassCombo.setValue(savedTextClass == null || savedTextClass.isBlank()
                ? resources.getString("rendered.annotationText.none") : savedTextClass);
        refreshAnnotationTextClasses();
        annotationTextFontSizeSpinner.getValueFactory().setValue(
                Math.max(0, QuietPreferences.getRenderedAnnotationTextFontSize()));

        showScaleBarCheck.setSelected(QuietPreferences.isRenderedShowScaleBar());
        try {
            scaleBarPositionCombo.setValue(
                    ScaleBarRenderer.Position.valueOf(QuietPreferences.getRenderedScaleBarPosition()));
        } catch (IllegalArgumentException e) { /* keep default */ }

        // Restore scale bar color from hex string (handle legacy enum names gracefully)
        String savedColor = QuietPreferences.getRenderedScaleBarColor();
        scaleBarColorPicker.setValue(hexToFxColor(savedColor));

        scaleBarFontSizeSpinner.getValueFactory().setValue(QuietPreferences.getRenderedScaleBarFontSize());
        scaleBarBoldCheck.setSelected(QuietPreferences.isRenderedScaleBarBold());
        scaleBarBackgroundBoxCheck.setSelected(QuietPreferences.isRenderedScaleBarBackgroundBox());
        showChannelLegendCheck.setSelected(QuietPreferences.isRenderedShowChannelLegend());
        showObjectLegendCheck.setSelected(QuietPreferences.isRenderedShowObjectLegend());
        legendPositionCombo.setValue(parsePosition(QuietPreferences.getRenderedLegendPosition(),
                ScaleBarRenderer.Position.UPPER_LEFT));
        textBackgroundCombo.setValue(TextBackground.parse(QuietPreferences.getRenderedTextBackground()));
        String savedTextColor = QuietPreferences.getRenderedTextColor();
        textColorAutoCheck.setSelected(savedTextColor == null || savedTextColor.isBlank());
        if (savedTextColor != null && !savedTextColor.isBlank()) {
            try {
                textColorPicker.setValue(javafx.scene.paint.Color.web(savedTextColor));
            } catch (IllegalArgumentException e) {
                textColorAutoCheck.setSelected(true);
            }
        }

        // Smart default: auto-detect scale bar color from project image types
        // Only applies when the color is still the default white (#FFFFFF)
        applySmartScaleBarColorDefault(savedColor);

        updateScaleBarVisibility(showScaleBarCheck.isSelected());

        // Density map preferences
        String savedColormap = QuietPreferences.getRenderedColormapName();
        if (savedColormap != null && !savedColormap.isBlank()) {
            colormapCombo.setValue(savedColormap);
        }
        try {
            mapSourceCombo.setValue(RenderedExportConfig.MapSource.valueOf(
                    QuietPreferences.getRenderedMapSource()));
        } catch (IllegalArgumentException e) { /* keep default */ }
        String savedPattern = QuietPreferences.getRenderedMapFilePattern();
        if (savedPattern != null && !savedPattern.isBlank()) {
            mapFilePatternCombo.setValue(savedPattern);
        }
        String savedChannel = QuietPreferences.getRenderedMapChannel();
        if (savedChannel != null && !savedChannel.isBlank()) {
            mapChannelCombo.setValue(savedChannel);
        }
        try {
            mapRangeCombo.setValue(RenderedExportConfig.MapRangeMode.valueOf(
                    QuietPreferences.getRenderedMapRangeMode()));
        } catch (IllegalArgumentException e) { /* keep default */ }
        mapRangeMinField.setText(formatRangeValue(QuietPreferences.getRenderedMapRangeMin()));
        mapRangeMaxField.setText(formatRangeValue(QuietPreferences.getRenderedMapRangeMax()));
        mapLowPercentileSpinner.getValueFactory().setValue(QuietPreferences.getRenderedMapLowPercentile());
        mapHighPercentileSpinner.getValueFactory().setValue(QuietPreferences.getRenderedMapHighPercentile());
        mapLabelField.setText(QuietPreferences.getRenderedMapLabel());
        lastAutoMapLabel = mapLabelField.getText();
        mapHideAtOrBelowMinCheck.setSelected(QuietPreferences.isRenderedMapHideAtOrBelowMin());
        updateMapVisibility();

        // Color scale bar preferences
        showColorScaleBarCheck.setSelected(QuietPreferences.isRenderedShowColorScaleBar());
        try {
            colorScaleBarPositionCombo.setValue(
                    ScaleBarRenderer.Position.valueOf(QuietPreferences.getRenderedColorScaleBarPosition()));
        } catch (IllegalArgumentException e) { /* keep default */ }
        colorScaleBarFontSizeSpinner.getValueFactory().setValue(QuietPreferences.getRenderedColorScaleBarFontSize());
        colorScaleBarBoldCheck.setSelected(QuietPreferences.isRenderedColorScaleBarBold());
        updateColorScaleBarVisibility(showColorScaleBarCheck.isSelected());

        // Panel label preferences
        showPanelLabelCheck.setSelected(QuietPreferences.isRenderedShowPanelLabel());
        String savedPanelText = QuietPreferences.getRenderedPanelLabelText();
        if (savedPanelText != null && !savedPanelText.isBlank()) {
            panelLabelTextField.setText(savedPanelText);
        }
        try {
            panelLabelPositionCombo.setValue(
                    ScaleBarRenderer.Position.valueOf(QuietPreferences.getRenderedPanelLabelPosition()));
        } catch (IllegalArgumentException e) { /* keep default */ }
        panelLabelFontSizeSpinner.getValueFactory().setValue(QuietPreferences.getRenderedPanelLabelFontSize());
        panelLabelBoldCheck.setSelected(QuietPreferences.isRenderedPanelLabelBold());
        updatePanelLabelVisibility(showPanelLabelCheck.isSelected());

        // Split-channel preferences
        splitChannelsCheck.setSelected(QuietPreferences.isRenderedSplitChannels());
        splitChannelsGrayscaleCheck.setSelected(QuietPreferences.isRenderedSplitChannelsGrayscale());
        splitChannelColorBorderCheck.setSelected(QuietPreferences.isRenderedSplitChannelColorBorder());
        channelColorLegendCheck.setSelected(QuietPreferences.isRenderedChannelColorLegend());
        updateSplitChannelVisibility(splitChannelsCheck.isSelected());

        // Split-stains preferences
        splitStainsCheck.setSelected(QuietPreferences.isRenderedSplitStains());
        splitStainsIncludeResidualCheck.setSelected(
                QuietPreferences.isRenderedSplitStainsIncludeResidual());
        splitStainsGrayscaleCheck.setSelected(QuietPreferences.isRenderedSplitStainsGrayscale());
        splitStainsColorBorderCheck.setSelected(QuietPreferences.isRenderedSplitStainsColorBorder());
        splitStainsColorLegendCheck.setSelected(QuietPreferences.isRenderedSplitStainsColorLegend());
        updateSplitStainsVisibility(splitStainsCheck.isSelected());

        // Channel-legend corner
        try {
            channelColorLegendPositionCombo.setValue(ScaleBarRenderer.Position.valueOf(
                    QuietPreferences.getRenderedChannelColorLegendPosition()));
        } catch (IllegalArgumentException e) {
            channelColorLegendPositionCombo.setValue(ScaleBarRenderer.Position.UPPER_LEFT);
        }

        // Global matched preferences
        matchedPercentileSpinner.getValueFactory().setValue(
                QuietPreferences.getRenderedMatchedDisplayPercentile());

        // SVG vector-detection cap
        svgVectorCapSpinner.getValueFactory().setValue(
                QuietPreferences.getRenderedSvgMaxVectorDetections());

        // DPI preferences
        String savedResMode = QuietPreferences.getRenderedResolutionMode();
        if (savedResMode != null && !savedResMode.isBlank()) {
            resolutionModeCombo.setValue(savedResMode);
        }
        dpiSpinner.getValueFactory().setValue(QuietPreferences.getRenderedTargetDpi());
        updateResolutionModeVisibility(resolutionModeCombo.getValue());

        // Info label preferences
        showInfoLabelCheck.setSelected(QuietPreferences.isRenderedShowInfoLabel());
        String savedInfoTemplate = QuietPreferences.getRenderedInfoLabelTemplate();
        if (savedInfoTemplate != null && !savedInfoTemplate.isBlank()) {
            infoLabelTemplateField.setText(savedInfoTemplate);
        }
        try {
            infoLabelPositionCombo.setValue(
                    ScaleBarRenderer.Position.valueOf(QuietPreferences.getRenderedInfoLabelPosition()));
        } catch (IllegalArgumentException e) { /* keep default */ }
        infoLabelFontSizeSpinner.getValueFactory().setValue(QuietPreferences.getRenderedInfoLabelFontSize());
        infoLabelBoldCheck.setSelected(QuietPreferences.isRenderedInfoLabelBold());
        updateInfoLabelVisibility(showInfoLabelCheck.isSelected());

    }

    /**
     * Save current UI state to persistent preferences.
     */
    public void savePreferences() {
        var regionType = regionTypeCombo.getValue();
        if (regionType != null) QuietPreferences.setRenderedRegionType(regionType.name());
        QuietPreferences.setRenderedPadding(
                paddingSpinner.getValue() != null ? paddingSpinner.getValue() : 0);
        var mode = modeCombo.getValue();
        if (mode != null) QuietPreferences.setRenderedMode(mode.name());
        var dsMode = displaySettingsCombo.getValue();
        if (dsMode != null) QuietPreferences.setRenderedDisplayMode(dsMode.name());
        var preset = presetNameCombo.getValue();
        if (preset != null) QuietPreferences.setRenderedDisplayPresetName(preset);
        var classifier = classifierCombo.getValue();
        if (classifier != null) QuietPreferences.setRenderedClassifierName(classifier);
        QuietPreferences.setRenderedOpacity(opacitySlider.getValue());
        Double ds = downsampleCombo.getValue();
        if (ds != null) QuietPreferences.setRenderedDownsample(ds);
        var fmt = formatCombo.getValue();
        if (fmt != null) {
            QuietPreferences.setRenderedFormat(fmt.name());
            // A format an export ran with is the user's choice from now on
            QuietPreferences.setRenderedFormatChosen(true);
        }
        QuietPreferences.setRenderedIncludeAnnotations(includeAnnotationsCheck.isSelected());
        QuietPreferences.setRenderedIncludeDetections(includeDetectionsCheck.isSelected());
        QuietPreferences.setRenderedFillAnnotations(fillAnnotationsCheck.isSelected());
        QuietPreferences.setRenderedShowNames(showNamesCheck.isSelected());
        QuietPreferences.setRenderedAnnotationTextClass(annotationTextClass());
        QuietPreferences.setRenderedAnnotationTextFontSize(
                annotationTextFontSizeSpinner.getValue() != null ? annotationTextFontSizeSpinner.getValue() : 0);
        QuietPreferences.setRenderedShowScaleBar(showScaleBarCheck.isSelected());
        var sbPos = scaleBarPositionCombo.getValue();
        if (sbPos != null) QuietPreferences.setRenderedScaleBarPosition(sbPos.name());
        QuietPreferences.setRenderedScaleBarColor(fxColorToHex(scaleBarColorPicker.getValue()));
        QuietPreferences.setRenderedScaleBarFontSize(
                scaleBarFontSizeSpinner.getValue() != null ? scaleBarFontSizeSpinner.getValue() : 0);
        QuietPreferences.setRenderedScaleBarBold(scaleBarBoldCheck.isSelected());
        QuietPreferences.setRenderedScaleBarBackgroundBox(scaleBarBackgroundBoxCheck.isSelected());
        QuietPreferences.setRenderedShowChannelLegend(showChannelLegendCheck.isSelected());
        QuietPreferences.setRenderedShowObjectLegend(showObjectLegendCheck.isSelected());
        QuietPreferences.setRenderedLegendPosition(legendPositionCombo.getValue() != null
                ? legendPositionCombo.getValue().name() : "UPPER_LEFT");
        QuietPreferences.setRenderedTextBackground(textBackgroundCombo.getValue() != null
                ? textBackgroundCombo.getValue().name() : "AUTO");
        QuietPreferences.setRenderedTextColor(textColorAutoCheck.isSelected()
                ? "" : fxColorToHex(textColorPicker.getValue()));
        var densityMap = densityMapCombo.getValue();
        if (densityMap != null) QuietPreferences.setRenderedDensityMapName(densityMap);
        var colormap = colormapCombo.getValue();
        if (colormap != null) QuietPreferences.setRenderedColormapName(colormap);
        if (mapSourceCombo.getValue() != null) {
            QuietPreferences.setRenderedMapSource(mapSourceCombo.getValue().name());
        }
        QuietPreferences.setRenderedMapFilePattern(mapFilePatternCombo.getValue());
        QuietPreferences.setRenderedMapChannel(mapChannelCombo.getValue());
        if (mapRangeCombo.getValue() != null) {
            QuietPreferences.setRenderedMapRangeMode(mapRangeCombo.getValue().name());
        }
        try {
            QuietPreferences.setRenderedMapRangeMin(Double.parseDouble(mapRangeMinField.getText().trim()));
            QuietPreferences.setRenderedMapRangeMax(Double.parseDouble(mapRangeMaxField.getText().trim()));
        } catch (RuntimeException e) {
            // keep the last valid range
        }
        if (mapLowPercentileSpinner.getValue() != null) {
            QuietPreferences.setRenderedMapLowPercentile(mapLowPercentileSpinner.getValue());
        }
        if (mapHighPercentileSpinner.getValue() != null) {
            QuietPreferences.setRenderedMapHighPercentile(mapHighPercentileSpinner.getValue());
        }
        QuietPreferences.setRenderedMapLabel(mapLabelField.getText());
        QuietPreferences.setRenderedMapHideAtOrBelowMin(mapHideAtOrBelowMinCheck.isSelected());
        QuietPreferences.setRenderedShowColorScaleBar(showColorScaleBarCheck.isSelected());
        var csPos = colorScaleBarPositionCombo.getValue();
        if (csPos != null) QuietPreferences.setRenderedColorScaleBarPosition(csPos.name());
        QuietPreferences.setRenderedColorScaleBarFontSize(
                colorScaleBarFontSizeSpinner.getValue() != null ? colorScaleBarFontSizeSpinner.getValue() : 0);
        QuietPreferences.setRenderedColorScaleBarBold(colorScaleBarBoldCheck.isSelected());
        QuietPreferences.setRenderedShowPanelLabel(showPanelLabelCheck.isSelected());
        QuietPreferences.setRenderedPanelLabelText(
                panelLabelTextField.getText() != null ? panelLabelTextField.getText() : "");
        var plPos = panelLabelPositionCombo.getValue();
        if (plPos != null) QuietPreferences.setRenderedPanelLabelPosition(plPos.name());
        QuietPreferences.setRenderedPanelLabelFontSize(
                panelLabelFontSizeSpinner.getValue() != null ? panelLabelFontSizeSpinner.getValue() : 0);
        QuietPreferences.setRenderedPanelLabelBold(panelLabelBoldCheck.isSelected());
        QuietPreferences.setRenderedSplitChannels(splitChannelsCheck.isSelected());
        QuietPreferences.setRenderedSplitChannelsGrayscale(splitChannelsGrayscaleCheck.isSelected());
        QuietPreferences.setRenderedSplitChannelColorBorder(splitChannelColorBorderCheck.isSelected());
        QuietPreferences.setRenderedChannelColorLegend(channelColorLegendCheck.isSelected());
        if (channelColorLegendPositionCombo.getValue() != null) {
            QuietPreferences.setRenderedChannelColorLegendPosition(
                    channelColorLegendPositionCombo.getValue().name());
        }
        QuietPreferences.setRenderedSplitStains(splitStainsCheck.isSelected());
        QuietPreferences.setRenderedSplitStainsIncludeResidual(
                splitStainsIncludeResidualCheck.isSelected());
        QuietPreferences.setRenderedSplitStainsGrayscale(splitStainsGrayscaleCheck.isSelected());
        QuietPreferences.setRenderedSplitStainsColorBorder(splitStainsColorBorderCheck.isSelected());
        QuietPreferences.setRenderedSplitStainsColorLegend(splitStainsColorLegendCheck.isSelected());
        QuietPreferences.setRenderedMatchedDisplayPercentile(
                matchedPercentileSpinner.getValue() != null ? matchedPercentileSpinner.getValue() : 0.1);
        QuietPreferences.setRenderedSvgMaxVectorDetections(
                svgVectorCapSpinner.getValue() != null ? svgVectorCapSpinner.getValue() : 1000);

        // DPI preferences
        String resMode = resolutionModeCombo.getValue();
        if (resMode != null) QuietPreferences.setRenderedResolutionMode(resMode);
        QuietPreferences.setRenderedTargetDpi(
                dpiSpinner.getValue() != null ? dpiSpinner.getValue() : 300);

        // Info label preferences
        QuietPreferences.setRenderedShowInfoLabel(showInfoLabelCheck.isSelected());
        QuietPreferences.setRenderedInfoLabelTemplate(
                infoLabelTemplateField.getText() != null ? infoLabelTemplateField.getText() : "");
        var ilPos = infoLabelPositionCombo.getValue();
        if (ilPos != null) QuietPreferences.setRenderedInfoLabelPosition(ilPos.name());
        QuietPreferences.setRenderedInfoLabelFontSize(
                infoLabelFontSizeSpinner.getValue() != null ? infoLabelFontSizeSpinner.getValue() : 0);
        QuietPreferences.setRenderedInfoLabelBold(infoLabelBoldCheck.isSelected());

    }

    /**
     * Build a RenderedExportConfig from current UI state.
     *
     * @param outputDir the output directory
     * @return the config, or null if validation fails
     */
    public RenderedExportConfig buildConfig(File outputDir) {
        var dsMode = displaySettingsCombo.getValue() != null
                ? displaySettingsCombo.getValue()
                : DisplaySettingsMode.PER_IMAGE_SAVED;

        // Collect selected classifications from CheckComboBox
        List<String> selectedClassifications = null;
        var currentRegionType = regionTypeCombo.getValue() != null
                ? regionTypeCombo.getValue()
                : RenderedExportConfig.RegionType.WHOLE_IMAGE;
        if (currentRegionType == RenderedExportConfig.RegionType.ALL_ANNOTATIONS) {
            selectedClassifications = new ArrayList<>(
                    classificationCombo.getCheckModel().getCheckedItems());
        }

        var builder = new RenderedExportConfig.Builder()
                .regionType(currentRegionType)
                .selectedClassifications(selectedClassifications)
                .paddingPixels(paddingSpinner.getValue() != null ? paddingSpinner.getValue() : 0)
                .renderMode(modeCombo.getValue())
                .displaySettingsMode(dsMode)
                .overlayOpacity(opacitySlider.getValue())
                .downsample(downsampleCombo.getValue() != null ? downsampleCombo.getValue() : 4.0)
                .format(formatCombo.getValue())
                .showChannelLegend(showChannelLegendCheck.isSelected())
                .showObjectLegend(showObjectLegendCheck.isSelected())
                .legendPosition(legendPositionCombo.getValue())
                .textBackground(textBackgroundCombo.getValue())
                .textColorHex(textColorAutoCheck.isSelected()
                        ? "" : fxColorToHex(textColorPicker.getValue()))
                .outputDirectory(outputDir)
                .includeAnnotations(includeAnnotationsCheck.isSelected())
                .includeDetections(includeDetectionsCheck.isSelected())
                .fillAnnotations(fillAnnotationsCheck.isSelected())
                .showNames(showNamesCheck.isSelected())
                .annotationTextClass(annotationTextClass())
                .annotationTextFontSize(annotationTextFontSizeSpinner.getValue() != null
                        ? annotationTextFontSizeSpinner.getValue() : 0)
                .showScaleBar(showScaleBarCheck.isSelected())
                .scaleBarPosition(scaleBarPositionCombo.getValue() != null
                        ? scaleBarPositionCombo.getValue()
                        : ScaleBarRenderer.Position.LOWER_RIGHT)
                .scaleBarColorHex(fxColorToHex(scaleBarColorPicker.getValue()))
                .scaleBarFontSize(scaleBarFontSizeSpinner.getValue() != null
                        ? scaleBarFontSizeSpinner.getValue() : 0)
                .scaleBarBoldText(scaleBarBoldCheck.isSelected())
                .scaleBarBackgroundBox(scaleBarBackgroundBoxCheck.isSelected());

        // Panel label options
        String panelText = panelLabelTextField.getText();
        builder.showPanelLabel(showPanelLabelCheck.isSelected())
                .panelLabelText(panelText != null && !panelText.isBlank() ? panelText : null)
                .panelLabelPosition(panelLabelPositionCombo.getValue() != null
                        ? panelLabelPositionCombo.getValue()
                        : ScaleBarRenderer.Position.UPPER_LEFT)
                .panelLabelFontSize(panelLabelFontSizeSpinner.getValue() != null
                        ? panelLabelFontSizeSpinner.getValue() : 0)
                .panelLabelBold(panelLabelBoldCheck.isSelected());

        builder.densityMapName(densityMapCombo.getValue())
                .mapOverlay(buildMapOverlayConfig())
                .colormapName(colormapCombo.getValue())
                .showColorScaleBar(showColorScaleBarCheck.isSelected())
                .colorScaleBarPosition(colorScaleBarPositionCombo.getValue() != null
                        ? colorScaleBarPositionCombo.getValue()
                        : ScaleBarRenderer.Position.LOWER_RIGHT)
                .colorScaleBarFontSize(colorScaleBarFontSizeSpinner.getValue() != null
                        ? colorScaleBarFontSizeSpinner.getValue() : 0)
                .colorScaleBarBoldText(colorScaleBarBoldCheck.isSelected());

        // Split-channel options
        builder.splitChannels(splitChannelsCheck.isSelected())
                .splitChannelsGrayscale(splitChannelsGrayscaleCheck.isSelected())
                .splitChannelColorBorder(splitChannelColorBorderCheck.isSelected())
                .channelColorLegend(channelColorLegendCheck.isSelected())
                .channelColorLegendPosition(
                        channelColorLegendPositionCombo.getValue() != null
                                ? channelColorLegendPositionCombo.getValue()
                                : ScaleBarRenderer.Position.UPPER_LEFT)
                .matchedDisplayPercentile(
                        matchedPercentileSpinner.getValue() != null
                                ? matchedPercentileSpinner.getValue() : 0.1)
                .svgMaxVectorDetections(
                        svgVectorCapSpinner.getValue() != null
                                ? svgVectorCapSpinner.getValue() : 1000);

        // Split-stains (color deconvolution) options
        builder.splitStains(splitStainsCheck.isSelected())
                .splitStainsIncludeResidual(splitStainsIncludeResidualCheck.isSelected())
                .splitStainsGrayscale(splitStainsGrayscaleCheck.isSelected())
                .splitStainsColorBorder(splitStainsColorBorderCheck.isSelected())
                .splitStainsColorLegend(splitStainsColorLegendCheck.isSelected());

        // DPI control
        boolean isDpiMode = "By Target DPI".equals(resolutionModeCombo.getValue());
        builder.targetDpi(isDpiMode && dpiSpinner.getValue() != null ? dpiSpinner.getValue() : 0);

        // Info label options
        String infoTemplate = infoLabelTemplateField.getText();
        builder.showInfoLabel(showInfoLabelCheck.isSelected())
                .infoLabelTemplate(infoTemplate != null && !infoTemplate.isBlank() ? infoTemplate : null)
                .infoLabelPosition(infoLabelPositionCombo.getValue() != null
                        ? infoLabelPositionCombo.getValue()
                        : ScaleBarRenderer.Position.LOWER_LEFT)
                .infoLabelFontSize(infoLabelFontSizeSpinner.getValue() != null
                        ? infoLabelFontSizeSpinner.getValue() : 0)
                .infoLabelBold(infoLabelBoldCheck.isSelected());

        // Inset/zoom not exposed in UI (defaults to off)

        if (modeCombo.getValue() == RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY) {
            String selected = classifierCombo.getValue();
            if (ACTIVE_OVERLAY_DISPLAY_LABEL.equals(selected)) {
                builder.classifierName(ACTIVE_OVERLAY_SENTINEL);
            } else {
                builder.classifierName(selected);
            }
        }

        // Capture display settings based on selected mode
        if (dsMode == DisplaySettingsMode.CURRENT_VIEWER) {
            var viewer = qupath.getViewer();
            if (viewer != null && viewer.getImageDisplay() != null) {
                var settings = DisplaySettingUtils.displayToSettings(
                        viewer.getImageDisplay(), "export");
                builder.capturedDisplaySettings(settings);
            }
        } else if (dsMode == DisplaySettingsMode.SAVED_PRESET) {
            String presetName = presetNameCombo.getValue();
            builder.displayPresetName(presetName);
            if (presetName != null && !presetName.isBlank()) {
                resolvePresetSettings(presetName, builder);
            }
        }

        return builder.build();
    }

    private void resolvePresetSettings(String presetName, RenderedExportConfig.Builder builder) {
        var project = qupath.getProject();
        if (project == null) return;
        try {
            var manager = DisplaySettingUtils.getResourcesForProject(project);
            var settings = manager.get(presetName);
            if (settings != null) {
                builder.capturedDisplaySettings(settings);
            } else {
                logger.warn("Display preset not found: {}", presetName);
            }
        } catch (IOException e) {
            logger.error("Failed to load display preset: {}", presetName, e);
        }
    }

    /**
     * Handle the preview button click.
     * Renders the current image with current settings in a background thread
     * and shows the result in a popup window.
     */
    /**
     * Recompute the overlay-collision warning. Walks every corner-anchored
     * overlay that is currently enabled (scale bar, color scale bar, panel
     * label, info label, channel/stain legend) and reports any corner with
     * more than one tenant. Warning text is the same color as the grid
     * overflow notice (amber italic) so it stays visible but not alarming.
     */
    private void updateOverlayCollisionWarning() {
        if (overlayCollisionWarningLabel == null) return;

        // Build (corner -> overlay names) for everything currently on. We use
        // the ResourceBundle short names so the warning reads in English.
        java.util.Map<ScaleBarRenderer.Position, java.util.List<String>> byCorner =
                new java.util.EnumMap<>(ScaleBarRenderer.Position.class);
        addOverlayPlacement(byCorner,
                showScaleBarCheck != null && showScaleBarCheck.isSelected(),
                scaleBarPositionCombo != null ? scaleBarPositionCombo.getValue() : null,
                "Scale bar");
        addOverlayPlacement(byCorner,
                showColorScaleBarCheck != null && showColorScaleBarCheck.isSelected(),
                colorScaleBarPositionCombo != null ? colorScaleBarPositionCombo.getValue() : null,
                "Color scale bar");
        addOverlayPlacement(byCorner,
                showPanelLabelCheck != null && showPanelLabelCheck.isSelected(),
                panelLabelPositionCombo != null ? panelLabelPositionCombo.getValue() : null,
                "Panel label");
        addOverlayPlacement(byCorner,
                showInfoLabelCheck != null && showInfoLabelCheck.isSelected(),
                infoLabelPositionCombo != null ? infoLabelPositionCombo.getValue() : null,
                "Info label");
        // Channel/stain and object legend: one block, in the split-channel legend's
        // corner when split channels are on, otherwise in the legend corner
        boolean split = splitChannelsCheck != null && splitChannelsCheck.isSelected();
        boolean legendOn = (showChannelLegendCheck != null
                && showChannelLegendCheck.isSelected())
                || (showObjectLegendCheck != null && showObjectLegendCheck.isSelected())
                || (split && channelColorLegendCheck != null
                        && channelColorLegendCheck.isSelected());
        var legendCorner = split
                ? (channelColorLegendPositionCombo != null ? channelColorLegendPositionCombo.getValue() : null)
                : (legendPositionCombo != null ? legendPositionCombo.getValue() : null);
        addOverlayPlacement(byCorner, legendOn, legendCorner, "Legend");

        var collisions = new java.util.ArrayList<String>();
        for (var entry : byCorner.entrySet()) {
            if (entry.getValue().size() > 1) {
                collisions.add(String.join(" + ", entry.getValue())
                        + " (" + cornerLabel(entry.getKey()) + ")");
            }
        }
        if (collisions.isEmpty()) {
            overlayCollisionWarningLabel.setVisible(false);
            overlayCollisionWarningLabel.setManaged(false);
        } else {
            overlayCollisionWarningLabel.setText(
                    "Overlapping placement -- these overlays share a corner and may "
                    + "draw on top of each other: "
                    + String.join("; ", collisions));
            overlayCollisionWarningLabel.setVisible(true);
            overlayCollisionWarningLabel.setManaged(true);
        }
    }

    private static void addOverlayPlacement(
            java.util.Map<ScaleBarRenderer.Position, java.util.List<String>> map,
            boolean enabled, ScaleBarRenderer.Position pos, String name) {
        if (!enabled || pos == null) return;
        map.computeIfAbsent(pos, k -> new java.util.ArrayList<>()).add(name);
    }

    private static String cornerLabel(ScaleBarRenderer.Position pos) {
        if (pos == null) return "";
        return switch (pos) {
            case UPPER_LEFT -> "upper left";
            case UPPER_RIGHT -> "upper right";
            case LOWER_LEFT -> "lower left";
            case LOWER_RIGHT -> "lower right";
        };
    }

    private void handlePreview() {
        if (previewStage != null && previewStage.isShowing()) {
            previewStage.toFront();
            refreshPreview();
            return;
        }
        var progressStage = new Stage();
        progressStage.setTitle("Rendering Preview...");
        var progressIndicator = new ProgressIndicator(-1);
        progressIndicator.setPrefSize(80, 80);
        var progressPane = new StackPane(progressIndicator);
        progressPane.setPadding(new Insets(20));
        progressStage.setScene(new Scene(progressPane));
        progressStage.setResizable(false);
        progressStage.show();
        renderPreviewAsync(preview -> {
            progressStage.close();
            showPreviewWindow(preview);
        }, message -> progressStage.close());
    }

    /** Re-render the open preview window with the current settings. */
    private void refreshPreview() {
        if (previewStage == null || !previewStage.isShowing()) {
            return;
        }
        if (previewRendering) {
            // One render at a time; the latest settings are rendered when this one finishes
            previewDirty = true;
            return;
        }
        previewStatus.setText("Updating...");
        renderPreviewAsync(preview -> {
            if (previewView != null) {
                previewRendered = preview;
                applyPreviewSimulation();
            }
            if (previewStatus != null) {
                previewStatus.setText(LIVE_PREVIEW_HINT);
            }
        }, message -> {
            if (previewStatus != null) {
                previewStatus.setText(message);
            }
        });
    }

    private static final String LIVE_PREVIEW_HINT = "Updates as you change the export settings.";

    /**
     * Render the preview on a background thread with the current settings.
     *
     * @param onDone called on the FX thread with the rendered image
     * @param onFail called on the FX thread with a short reason
     */
    private void renderPreviewAsync(java.util.function.Consumer<BufferedImage> onDone,
                                    java.util.function.Consumer<String> onFail) {
        var viewer = qupath.getViewer();
        if (viewer == null || viewer.getImageData() == null) {
            onFail.accept("No image is open.");
            return;
        }

        @SuppressWarnings("unchecked")
        ImageData<BufferedImage> imageData = (ImageData<BufferedImage>) viewer.getImageData();

        // Build config with a temp dir placeholder (not used for preview)
        File tempDir = new File(System.getProperty("java.io.tmpdir"));
        RenderedExportConfig config;
        try {
            config = buildConfig(tempDir);
        } catch (Exception e) {
            logger.error("Failed to build config for preview", e);
            onFail.accept("Preview failed: " + e.getMessage());
            return;
        }

        // Load classifier or density map builder if needed
        PixelClassifier classifier = null;
        MapOverlaySource mapSource = null;
        if (config.getRenderMode() == RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY) {
            String classifierName = config.overlays().classifierName();
            if (ACTIVE_OVERLAY_SENTINEL.equals(classifierName)) {
                classifier = getActiveOverlayClassifier(qupath);
                if (classifier == null) {
                    logger.warn("No active pixel classification overlay found for preview");
                    onFail.accept("No active pixel classification overlay.");
                    return;
                }
            } else if (classifierName != null && !classifierName.isBlank()) {
                var project = qupath.getProject();
                if (project != null) {
                    try {
                        classifier = project.getPixelClassifiers().get(classifierName);
                    } catch (Exception e) {
                        logger.error("Failed to load classifier for preview: {}", classifierName, e);
                        onFail.accept("Could not load classifier " + classifierName + ".");
                        return;
                    }
                }
            } else {
                logger.warn("No classifier selected for preview");
                onFail.accept("No classifier selected.");
                return;
            }
        } else if (config.getRenderMode() == RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY) {
            try {
                mapSource = MapOverlaySource.forConfig(qupath.getProject(), config);
            } catch (IOException e) {
                logger.warn("No map overlay for preview: {}", e.getMessage());
                onFail.accept("Preview failed: " + e.getMessage());
                return;
            }
        }

        final PixelClassifier finalClassifier = classifier;
        final MapOverlaySource finalMapSource = mapSource;

        // Render at up to half the screen's longer dimension so the preview
        // window can fill the cap without being blurry on a large monitor.
        // Bounded between 800 and 4000 px so a tiny screen still gets a
        // legible preview and a huge screen does not trigger a massive read.
        var previewBounds = Screen.getPrimary().getVisualBounds();
        int maxPreviewDim = (int) Math.max(800, Math.min(4000,
                Math.max(previewBounds.getWidth(), previewBounds.getHeight()) / 2.0));

        previewRendering = true;
        Thread previewThread = new Thread(() -> {
            BufferedImage preview = null;
            String failure = null;
            try {
                preview = RenderedImageExporter.renderPreview(
                        imageData, finalClassifier, finalMapSource, config, maxPreviewDim);
            } catch (Exception e) {
                logger.error("Preview rendering failed", e);
                failure = "Preview failed: " + e.getMessage();
            }
            final BufferedImage result = preview;
            final String reason = failure;
            Platform.runLater(() -> {
                previewRendering = false;
                if (result != null) {
                    onDone.accept(result);
                } else {
                    onFail.accept(reason);
                }
                if (previewDirty) {
                    previewDirty = false;
                    refreshPreview();
                }
            });
        });
        previewThread.setDaemon(true);
        previewThread.setName("quiet-preview");
        previewThread.start();
    }

    private void showPreviewWindow(BufferedImage preview) {
        var fxImage = SwingFXUtils.toFXImage(preview, null);
        double imgW = fxImage.getWidth();
        double imgH = fxImage.getHeight();

        // Expand the preview window to show the image at its natural size,
        // capped at half the primary screen's visible area on each axis.
        // Never upscale -- if the image is smaller than the cap, the window is
        // sized to the image. Aspect ratio is preserved.
        var screenBounds = Screen.getPrimary().getVisualBounds();
        double maxW = screenBounds.getWidth() / 2.0;
        double maxH = screenBounds.getHeight() / 2.0;
        double scale = Math.min(1.0, Math.min(maxW / imgW, maxH / imgH));
        double fitW = Math.max(1.0, imgW * scale);
        double fitH = Math.max(1.0, imgH * scale);

        var imageView = new ImageView(fxImage);
        imageView.setPreserveRatio(true);
        imageView.setFitWidth(fitW);
        imageView.setFitHeight(fitH);

        var status = new Label(LIVE_PREVIEW_HINT);
        status.setStyle("-fx-font-size: 0.85em; -fx-text-fill: " + ThemeColors.MUTED + ";");
        var cdvBox = new ComboBox<ColorBlindSimulator.Type>();
        cdvBox.getItems().setAll(ColorBlindSimulator.Type.values());
        cdvBox.setValue(ColorBlindSimulator.Type.NORMAL);
        cdvBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(ColorBlindSimulator.Type t) {
                return t == null
                        ? ""
                        : resources.getString("rendered.preview.cdv." + t.name().toLowerCase(java.util.Locale.ROOT));
            }

            @Override
            public ColorBlindSimulator.Type fromString(String s) {
                return null;
            }
        });
        var cdvRow = new HBox(6, new Label(resources.getString("rendered.preview.cdv.label")), cdvBox);
        cdvRow.setAlignment(Pos.CENTER_LEFT);
        var cdvNote = new Label(resources.getString("rendered.preview.cdv.note"));
        cdvNote.setWrapText(true);
        cdvNote.setStyle("-fx-font-size: 0.85em; -fx-text-fill: " + ThemeColors.MUTED + ";");
        cdvNote.setVisible(false);
        cdvNote.setManaged(false);
        var pane = new VBox(5, cdvRow, new StackPane(imageView), cdvNote, status);
        pane.setPadding(new Insets(5));

        var stage = new Stage();
        stage.setTitle("Export Preview");
        stage.setScene(new Scene(pane));
        stage.setResizable(true);
        stage.setOnHidden(e -> {
            previewDebounce.stop();
            previewStage = null;
            previewView = null;
            previewStatus = null;
            previewRendered = null;
            previewCdvBox = null;
            previewCdvNote = null;
            previewCdvToken++;
        });
        previewStage = stage;
        previewView = imageView;
        previewStatus = status;
        previewRendered = preview;
        previewCdvBox = cdvBox;
        previewCdvNote = cdvNote;
        cdvBox.valueProperty().addListener((obs, o, n) -> applyPreviewSimulation());
        stage.show();
    }

    /** Show the last rendered preview through the chosen color vision simulation; the simulation runs off the FX thread. */
    private void applyPreviewSimulation() {
        if (previewView == null || previewRendered == null || previewCdvBox == null) {
            return;
        }
        final BufferedImage source = previewRendered;
        final ColorBlindSimulator.Type type = previewCdvBox.getValue();
        final int token = ++previewCdvToken;
        boolean simulated = type != ColorBlindSimulator.Type.NORMAL;
        previewCdvNote.setVisible(simulated);
        previewCdvNote.setManaged(simulated);
        if (!simulated) {
            previewView.setImage(SwingFXUtils.toFXImage(source, null));
            return;
        }
        Thread t = new Thread(() -> {
            BufferedImage shown = ColorBlindSimulator.simulate(source, type);
            Platform.runLater(() -> {
                if (token == previewCdvToken && previewView != null) {
                    previewView.setImage(SwingFXUtils.toFXImage(shown, null));
                }
            });
        });
        t.setDaemon(true);
        t.setName("quiet-preview-cdv");
        t.start();
    }

    public String getClassifierName() {
        return classifierCombo.getValue();
    }

    public RenderedExportConfig.RenderMode getRenderMode() {
        return modeCombo.getValue();
    }

    private static String formatRangeValue(double v) {
        return v == Math.rint(v) && Math.abs(v) < 1e15 ? String.valueOf((long) v) : String.valueOf(v);
    }

    /**
     * Create a ListCell that shows a colormap gradient swatch next to the name.
     */
    private static ListCell<String> createColormapCell() {
        return new ListCell<>() {
            private final ImageView iv = new ImageView();
            @Override
            protected void updateItem(String name, boolean empty) {
                super.updateItem(name, empty);
                if (empty || name == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                setText(name);
                var cm = ColorMaps.getColorMaps().get(name);
                if (cm != null) {
                    WritableImage swatch = new WritableImage(60, 12);
                    var pw = swatch.getPixelWriter();
                    for (int x = 0; x < 60; x++) {
                        int rgb = cm.getColor((double) x / 59, 0.0, 1.0);
                        int r = (rgb >> 16) & 0xFF;
                        int g = (rgb >> 8) & 0xFF;
                        int b = rgb & 0xFF;
                        var fxColor = javafx.scene.paint.Color.rgb(r, g, b);
                        for (int y = 0; y < 12; y++) {
                            pw.setColor(x, y, fxColor);
                        }
                    }
                    iv.setImage(swatch);
                    setGraphic(iv);
                } else {
                    setGraphic(null);
                }
            }
        };
    }

    /**
     * Convert a JavaFX Color to a hex string like "#RRGGBB".
     */
    private static String fxColorToHex(javafx.scene.paint.Color color) {
        if (color == null) return "#FFFFFF";
        int r = (int) (color.getRed() * 255);
        int g = (int) (color.getGreen() * 255);
        int b = (int) (color.getBlue() * 255);
        return String.format("#%02X%02X%02X", r, g, b);
    }

    /**
     * Convert a hex string to a JavaFX Color.
     * Handles legacy enum names ("WHITE", "BLACK") gracefully.
     */
    /**
     * Highlight config sections that have associated publication advice items.
     * Call this when navigating back to Step 2 from Step 3.
     *
     * @param items the current advice items (from ImageSelectionPane)
     */
    void highlightAdviceSections(List<qupath.ext.quiet.advice.AdviceItem> items) {
        // Clear all highlights first
        clearSectionHighlight(imageSettingsSection);
        clearSectionHighlight(scaleBarSection);
        clearSectionHighlight(splitChannelSection);
        clearSectionHighlight(colorScaleBarSection);
        clearSectionHighlight(infoLabelSection);

        if (items == null || items.isEmpty()) return;

        // Map config sections to TitledPanes
        var sectionMap = java.util.Map.of(
                "scaleBar", scaleBarSection,
                "format", imageSettingsSection,
                "displaySettings", imageSettingsSection,
                "splitChannel", splitChannelSection
        );

        // Find the worst severity per section
        var worstSeverity = new java.util.HashMap<TitledPane, qupath.ext.quiet.advice.AdviceSeverity>();
        for (var item : items) {
            if (item.configSection() == null) continue;
            var pane = sectionMap.get(item.configSection());
            if (pane == null) continue;

            var current = worstSeverity.get(pane);
            if (current == null || item.severity().ordinal() < current.ordinal()) {
                worstSeverity.put(pane, item.severity());
            }
        }

        // Apply colored left border to flagged sections
        for (var entry : worstSeverity.entrySet()) {
            String color = switch (entry.getValue()) {
                case ERROR -> "#e74c3c";
                case WARNING -> "#e67e22";
                case INFO -> "#3498db";
            };
            entry.getKey().setStyle(
                    "-fx-border-color: " + color + " transparent transparent transparent; "
                    + "-fx-border-width: 3 0 0 0;");
        }
    }

    private static void clearSectionHighlight(TitledPane pane) {
        if (pane != null) pane.setStyle("");
    }

    private static javafx.scene.paint.Color hexToFxColor(String hex) {
        if (hex == null || hex.isBlank()) return javafx.scene.paint.Color.WHITE;
        // Handle legacy enum names from old preferences
        if ("WHITE".equalsIgnoreCase(hex)) return javafx.scene.paint.Color.WHITE;
        if ("BLACK".equalsIgnoreCase(hex)) return javafx.scene.paint.Color.BLACK;
        try {
            return javafx.scene.paint.Color.web(hex);
        } catch (IllegalArgumentException e) {
            return javafx.scene.paint.Color.WHITE;
        }
    }

    /**
     * Auto-detect the best default scale bar color from project image types.
     * Only applies when the saved color is still the hardcoded default (#FFFFFF),
     * indicating the user has not explicitly chosen a color.
     * <p>
     * Brightfield images (white/light background) -> black scale bar.
     * Fluorescence images (dark background) -> white scale bar (keep default).
     */
    private void applySmartScaleBarColorDefault(String savedColor) {
        // Only override when at the default value -- respect explicit user choices
        if (savedColor != null && !savedColor.isBlank()
                && !"#FFFFFF".equalsIgnoreCase(savedColor)
                && !"WHITE".equalsIgnoreCase(savedColor)) {
            return;
        }

        var project = qupath.getProject();
        if (project == null) return;

        var entries = project.getImageList();
        if (entries.isEmpty()) return;

        // Sample up to 10 images to determine the dominant type
        int brightfieldCount = 0;
        int fluorescenceCount = 0;
        int sampled = 0;
        int maxSample = Math.min(entries.size(), 10);

        // Type only: the viewer's for an open image, else the header of the data file
        var open = ProjectScan.openImages(qupath);
        for (int i = 0; i < maxSample; i++) {
            try {
                var type = open.imageType(entries.get(i));
                if (type == null) continue;
                sampled++;
                String typeName = type.name();
                if (typeName.startsWith("BRIGHTFIELD")) {
                    brightfieldCount++;
                } else if ("FLUORESCENCE".equals(typeName)) {
                    fluorescenceCount++;
                }
            } catch (Exception e) {
                logger.debug("Could not read image type for smart default: {}",
                        e.getMessage());
            }
        }

        if (sampled == 0) return;

        // If majority is brightfield, default to black for visibility on white backgrounds
        if (brightfieldCount > fluorescenceCount) {
            scaleBarColorPicker.setValue(javafx.scene.paint.Color.BLACK);
            logger.debug("Smart default: set scale bar color to black (brightfield-dominant project)");
        }
        // Fluorescence-dominant or mixed: keep white (the default)
    }
}
