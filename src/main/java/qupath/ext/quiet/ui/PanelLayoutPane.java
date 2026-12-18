package qupath.ext.quiet.ui;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.control.cell.CheckBoxListCell;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.DirectoryChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.StringConverter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import qupath.ext.quiet.advice.AdviceItem;
import qupath.ext.quiet.export.OpenImages;
import qupath.ext.quiet.export.CellFitMode;
import qupath.ext.quiet.export.ExportCategory;
import qupath.ext.quiet.export.OutputFormat;
import qupath.ext.quiet.export.PanelComposer;
import qupath.ext.quiet.export.PanelExportConfig;
import qupath.ext.quiet.export.PanelTextSizes;
import qupath.ext.quiet.export.PanelInset;
import qupath.ext.quiet.export.PanelImageExporter;
import qupath.ext.quiet.export.PanelLabelRenderer;
import qupath.ext.quiet.export.ScaleBarRenderer;
import qupath.ext.quiet.preferences.QuietPreferences;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.projects.ProjectImageEntry;

/**
 * Layout step of the panel / montage wizard: grid layout, captions, output
 * format and the live composed-size feedback.
 * <p>
 * The grid spinners seed to a near-square layout from the selected image
 * count; the output-format combo is gated live against a 100-megapixel cap
 * (only OME-TIFF above that). The pane builds a validated
 * {@link PanelExportConfig}.
 */
public class PanelLayoutPane extends VBox {

    private static final Logger logger = LoggerFactory.getLogger(PanelLayoutPane.class);

    private static final ResourceBundle resources =
            ResourceBundle.getBundle("qupath.ext.quiet.ui.strings");

    /** Composed-figure pixel cap above which only OME-TIFF is offered. */
    private static final long SIZE_CAP_PIXELS = 100_000_000L;

    /** Maximum images opened to estimate the cell size and metadata keys. */
    private static final int SCAN_LIMIT = 12;

    private final Stage ownerStage;

    private Spinner<Integer> rowsSpinner;
    private Spinner<Integer> colsSpinner;
    private Spinner<Integer> gutterXSpinner;
    private Spinner<Integer> gutterYSpinner;
    private ColorPicker backgroundPicker;
    private ComboBox<CellFitMode> cellFitCombo;
    private Label gridSummaryLabel;
    private Label reseedNoticeLabel;

    private CheckBox showFilenameCheck;
    private ToggleGroup captionPositionGroup;
    private RadioButton aboveRadio;
    private RadioButton belowRadio;
    private ListView<MetadataFieldItem> metadataFieldsList;
    private Spinner<Integer> captionFontSizeSpinner;
    private ColorPicker captionColorPicker;

    private ComboBox<PanelLabelRenderer.PanelLabelStyle> labelStyleCombo;
    private ComboBox<ScaleBarRenderer.Position> labelPositionCombo;
    private Spinner<Integer> labelFontSizeSpinner;
    private CheckBox labelBoldCheck;
    private ColorPicker labelColorPicker;

    private CheckBox insetShowCheck;
    private ComboBox<PanelInset.Source> insetSourceCombo;
    private ComboBox<String> insetClassCombo;
    private Spinner<Double> insetXSpinner;
    private Spinner<Double> insetYSpinner;
    private Spinner<Double> insetWSpinner;
    private Spinner<Double> insetHSpinner;
    private Spinner<Integer> insetMagnificationSpinner;
    private ComboBox<ScaleBarRenderer.Position> insetPositionCombo;
    private ColorPicker insetFrameColorPicker;
    private Spinner<Integer> insetFrameWidthSpinner;

    private CheckBox fixedCellSizeCheck;
    private Spinner<Integer> cellWidthSpinner;
    private Spinner<Integer> cellHeightSpinner;
    private CheckBox matchScaleCheck;
    private ComboBox<PanelExportConfig.ScaleBarMode> scaleBarModeCombo;
    private ComboBox<PanelExportConfig.LegendMode> legendModeCombo;
    private ComboBox<qupath.ext.quiet.export.TextBackground> textBackgroundCombo;
    private ComboBox<ScaleBarRenderer.Position> scaleBarPositionCombo;
    private Spinner<Double> scaleBarLengthSpinner;
    private ColorPicker scaleBarColorPicker;
    private Spinner<Integer> scaleBarFontSizeSpinner;
    private CheckBox scaleBarBoldCheck;
    private Label scaleNoticeLabel;
    private Label scaleAdviceLabel;

    private ComboBox<OutputFormat> formatCombo;
    private TextField outputDirField;
    private TextField filenameField;
    private Label extensionLabel;

    private final JournalFigurePane journalPane = new JournalFigurePane();
    private VBox journalSection;

    private Label composedSizeLabel;
    private Label estimatedFileSizeLabel;
    private Label formatGatingNotice;

    /** Interactive visual layout preview (grid + thumbnails + drag-reorder). */
    private PanelLayoutPreview layoutPreview;

    /** The separate preview window, or null when it is not open (singleton). */
    private Stage previewStage;

    private javafx.scene.control.ProgressBar progressBar;
    private Label statusLabel;

    private List<ProjectImageEntry<BufferedImage>> selectedEntries = new ArrayList<>();
    private int seededCount = -1;
    private int estimatedCellWidth = 512;
    private int estimatedCellHeight = 512;
    private int estimatedChannels = 3;

    /** Counts selection scans, so a late scan does not replace a newer one. */
    private int scanGeneration;

    /** The recipe's single-image config, used for the real per-cell downsample. */
    private Object recipeConfig;

    /** QuPath GUI reference, used to resolve pixel size for DPI-driven recipes. */
    private final QuPathGUI qupathRef;

    public PanelLayoutPane(QuPathGUI qupath, Stage ownerStage) {
        this.qupathRef = qupath;
        this.ownerStage = ownerStage;
        setSpacing(10);
        setPadding(new Insets(10));
        buildUI();
        restorePreferences();
    }

    private void buildUI() {
        var banner = new Label(resources.getString("panel.banner"));
        banner.setMaxWidth(Double.MAX_VALUE);
        banner.setStyle("-fx-background-color: " + ThemeColors.INFO_BG + "; -fx-padding: 6 10 6 10; "
                + "-fx-font-weight: bold;");

        var header = new Label(resources.getString("panel.step4.title"));
        header.setFont(Font.font(null, FontWeight.BOLD, 14));

        progressBar = new javafx.scene.control.ProgressBar(0);
        progressBar.setMaxWidth(Double.MAX_VALUE);
        progressBar.setVisible(false);
        progressBar.setManaged(false);
        statusLabel = new Label();
        statusLabel.setMaxWidth(Double.MAX_VALUE);

        getChildren().addAll(banner, header,
                buildGridSection(),
                buildScaleSection(),
                buildCaptionsSection(),
                buildLabelsSection(),
                buildInsetSection(),
                buildPreviewSection(),
                buildOutputSection(),
                buildSizeSection(),
                buildJournalSection(),
                progressBar,
                statusLabel);
    }

    private VBox buildLabelsSection() {
        labelStyleCombo = new ComboBox<>(FXCollections.observableArrayList(
                PanelLabelRenderer.PanelLabelStyle.values()));
        labelStyleCombo.setValue(PanelLabelRenderer.PanelLabelStyle.NONE);
        labelStyleCombo.setTooltip(tooltip("tooltip.panel.labelStyle"));
        labelStyleCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(PanelLabelRenderer.PanelLabelStyle s) {
                if (s == null) return "";
                return switch (s) {
                    case NONE -> resources.getString("panel.label.style.none");
                    case UPPER -> resources.getString("panel.label.style.upper");
                    case LOWER -> resources.getString("panel.label.style.lower");
                    case NUMERIC -> resources.getString("panel.label.style.numeric");
                };
            }

            @Override
            public PanelLabelRenderer.PanelLabelStyle fromString(String s) {
                return PanelLabelRenderer.PanelLabelStyle.NONE;
            }
        });

        labelPositionCombo = new ComboBox<>(FXCollections.observableArrayList(
                ScaleBarRenderer.Position.values()));
        labelPositionCombo.setValue(ScaleBarRenderer.Position.UPPER_LEFT);
        labelPositionCombo.setTooltip(tooltip("tooltip.panel.labelPosition"));
        labelPositionCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(ScaleBarRenderer.Position p) {
                if (p == null) return "";
                return switch (p) {
                    case UPPER_LEFT -> resources.getString("panel.label.position.upperLeft");
                    case UPPER_RIGHT -> resources.getString("panel.label.position.upperRight");
                    case LOWER_LEFT -> resources.getString("panel.label.position.lowerLeft");
                    case LOWER_RIGHT -> resources.getString("panel.label.position.lowerRight");
                };
            }

            @Override
            public ScaleBarRenderer.Position fromString(String s) {
                return ScaleBarRenderer.Position.UPPER_LEFT;
            }
        });

        labelFontSizeSpinner = intSpinner(0, 200, 0, 2);
        labelFontSizeSpinner.setTooltip(tooltip("tooltip.panel.labelFontSize"));

        labelBoldCheck = new CheckBox(resources.getString("panel.step4.labelBold"));
        labelBoldCheck.setTooltip(tooltip("tooltip.panel.labelBold"));
        labelBoldCheck.setSelected(true);

        labelColorPicker = new ColorPicker(Color.WHITE);
        labelColorPicker.setTooltip(tooltip("tooltip.panel.labelColor"));

        var note = new Label(resources.getString("panel.step4.labelsNote"));
        note.setWrapText(true);
        note.setStyle("-fx-text-fill: " + ThemeColors.MUTED + ";");

        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.add(new Label(resources.getString("panel.step4.labelStyleLabel")), 0, 0);
        grid.add(labelStyleCombo, 1, 0);
        grid.add(new Label(resources.getString("panel.step4.labelPositionLabel")), 2, 0);
        grid.add(labelPositionCombo, 3, 0);
        grid.add(new Label(resources.getString("panel.step4.labelFontSizeLabel")), 0, 1);
        grid.add(labelFontSizeSpinner, 1, 1);
        grid.add(labelBoldCheck, 2, 1);
        grid.add(new Label(resources.getString("panel.step4.labelColorLabel")), 0, 2);
        grid.add(labelColorPicker, 1, 2);

        Runnable updateEnabled = () -> {
            boolean enabled =
                    labelStyleCombo.getValue() != PanelLabelRenderer.PanelLabelStyle.NONE;
            labelPositionCombo.setDisable(!enabled);
            labelFontSizeSpinner.setDisable(!enabled);
            labelBoldCheck.setDisable(!enabled);
            labelColorPicker.setDisable(!enabled);
        };

        Runnable update = this::updateSizeFeedback;
        labelStyleCombo.valueProperty().addListener((o, a, b) -> {
            updateEnabled.run();
            update.run();
        });
        labelPositionCombo.valueProperty().addListener((o, a, b) -> update.run());
        labelFontSizeSpinner.valueProperty().addListener((o, a, b) -> update.run());
        labelBoldCheck.selectedProperty().addListener((o, a, b) -> update.run());
        labelColorPicker.valueProperty().addListener((o, a, b) -> update.run());
        updateEnabled.run();

        var content = new VBox(8, note, grid);
        content.setPadding(new Insets(5));
        return new VBox(6, SectionBuilder.createSection(
                resources.getString("panel.step4.labelsSection"), false, content));
    }

    /** One magnified inset per cell, its source region and its frame. */
    private VBox buildInsetSection() {
        insetShowCheck = new CheckBox(resources.getString("panel.inset.show"));
        insetShowCheck.setTooltip(tooltip("tooltip.panel.inset.show"));

        insetSourceCombo = new ComboBox<>(FXCollections.observableArrayList(PanelInset.Source.values()));
        insetSourceCombo.setValue(PanelInset.Source.ANNOTATION);
        insetSourceCombo.setTooltip(tooltip("tooltip.panel.inset.source"));
        insetSourceCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(PanelInset.Source source) {
                if (source == null) return "";
                return source == PanelInset.Source.ANNOTATION
                        ? resources.getString("panel.inset.source.annotation")
                        : resources.getString("panel.inset.source.fractions");
            }

            @Override
            public PanelInset.Source fromString(String s) {
                return PanelInset.Source.ANNOTATION;
            }
        });

        insetClassCombo = new ComboBox<>();
        insetClassCombo.setTooltip(tooltip("tooltip.panel.inset.sourceClass"));
        insetClassCombo.setOnShowing(e -> refreshInsetClasses());
        insetClassCombo.setPrefWidth(220);

        insetXSpinner = fractionSpinner(0.4);
        insetYSpinner = fractionSpinner(0.4);
        insetWSpinner = fractionSpinner(0.15);
        insetHSpinner = fractionSpinner(0.15);
        for (var sp : List.of(insetXSpinner, insetYSpinner, insetWSpinner, insetHSpinner)) {
            sp.setTooltip(tooltip("tooltip.panel.inset.fractions"));
        }

        insetMagnificationSpinner = intSpinner(2, 16, 4, 1);
        insetMagnificationSpinner.setTooltip(tooltip("tooltip.panel.inset.magnification"));
        insetPositionCombo = new ComboBox<>(FXCollections.observableArrayList(
                ScaleBarRenderer.Position.values()));
        insetPositionCombo.setValue(ScaleBarRenderer.Position.UPPER_RIGHT);
        insetPositionCombo.setConverter(positionConverter());
        insetPositionCombo.setTooltip(tooltip("tooltip.panel.inset.position"));
        insetFrameColorPicker = new ColorPicker(Color.YELLOW);
        insetFrameColorPicker.setTooltip(tooltip("tooltip.panel.inset.frameColor"));
        insetFrameWidthSpinner = intSpinner(0, 50, 0, 1);
        insetFrameWidthSpinner.setTooltip(tooltip("tooltip.panel.inset.frameWidth"));

        var note = new Label(resources.getString("panel.inset.note"));
        note.setWrapText(true);
        note.setStyle("-fx-text-fill: " + ThemeColors.MUTED + ";");

        var classLabel = new Label(resources.getString("panel.inset.classLabel"));
        var fractionsLabel = new Label(resources.getString("panel.inset.fractionsLabel"));
        var fractionsBox = new HBox(6, insetXSpinner, insetYSpinner, insetWSpinner, insetHSpinner);
        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.add(insetShowCheck, 0, 0, 4, 1);
        grid.add(new Label(resources.getString("panel.inset.sourceLabel")), 0, 1);
        grid.add(insetSourceCombo, 1, 1, 3, 1);
        grid.add(classLabel, 0, 2);
        grid.add(insetClassCombo, 1, 2, 3, 1);
        grid.add(fractionsLabel, 0, 3);
        grid.add(fractionsBox, 1, 3, 3, 1);
        grid.add(new Label(resources.getString("panel.inset.magnificationLabel")), 0, 4);
        grid.add(insetMagnificationSpinner, 1, 4);
        grid.add(new Label(resources.getString("panel.inset.positionLabel")), 2, 4);
        grid.add(insetPositionCombo, 3, 4);
        grid.add(new Label(resources.getString("panel.inset.frameColorLabel")), 0, 5);
        grid.add(insetFrameColorPicker, 1, 5);
        grid.add(new Label(resources.getString("panel.inset.frameWidthLabel")), 2, 5);
        grid.add(insetFrameWidthSpinner, 3, 5);

        Runnable updateEnabled = () -> {
            boolean on = insetShowCheck.isSelected();
            boolean annotation = insetSourceCombo.getValue() == PanelInset.Source.ANNOTATION;
            for (var node : List.of(insetSourceCombo, insetMagnificationSpinner, insetPositionCombo,
                    insetFrameColorPicker, insetFrameWidthSpinner)) {
                node.setDisable(!on);
            }
            for (var node : List.<javafx.scene.Node>of(classLabel, insetClassCombo)) {
                node.setVisible(annotation);
                node.setManaged(annotation);
            }
            for (var node : List.<javafx.scene.Node>of(fractionsLabel, fractionsBox)) {
                node.setVisible(!annotation);
                node.setManaged(!annotation);
            }
            insetClassCombo.setDisable(!on);
            fractionsBox.setDisable(!on);
        };
        insetShowCheck.selectedProperty().addListener((o, a, b) -> updateEnabled.run());
        insetSourceCombo.valueProperty().addListener((o, a, b) -> updateEnabled.run());
        updateEnabled.run();

        var content = new VBox(8, note, grid);
        content.setPadding(new Insets(5));
        return new VBox(6, SectionBuilder.createSection(
                resources.getString("panel.inset.section"), false, content));
    }

    /** A spinner for a fraction of the cell, 0 to 1. */
    private static Spinner<Double> fractionSpinner(double initial) {
        var spinner = new Spinner<Double>(
                new SpinnerValueFactory.DoubleSpinnerValueFactory(0, 1, initial, 0.01));
        spinner.setEditable(true);
        spinner.setPrefWidth(80);
        spinner.focusedProperty().addListener((obs, was, focused) -> {
            if (!focused) {
                commitSpinner(spinner);
            }
        });
        return spinner;
    }

    /** Fill the inset class list from QuPath's classes, keeping the current choice. */
    private void refreshInsetClasses() {
        String current = insetClassCombo.getValue();
        var items = new ArrayList<String>();
        if (qupathRef != null) {
            for (var pc : qupathRef.getAvailablePathClasses()) {
                if (pc != null && pc != qupath.lib.objects.classes.PathClass.NULL_CLASS) {
                    items.add(qupath.ext.quiet.export.ClassNames.displayName(pc));
                }
            }
        }
        if (current != null && !current.isBlank() && !items.contains(current)) {
            items.add(current);
        }
        insetClassCombo.getItems().setAll(items);
        insetClassCombo.setValue(current);
    }

    /** The inset settings from the controls. */
    private PanelInset buildInset() {
        return new PanelInset(insetShowCheck.isSelected(), insetSourceCombo.getValue(),
                insetClassCombo.getValue(),
                insetXSpinner.getValue(), insetYSpinner.getValue(),
                insetWSpinner.getValue(), insetHSpinner.getValue(),
                insetMagnificationSpinner.getValue(), insetPositionCombo.getValue(),
                toAwt(insetFrameColorPicker.getValue()), insetFrameWidthSpinner.getValue());
    }

    /** Cell size, same-scale and scale bar controls. */
    private VBox buildScaleSection() {
        fixedCellSizeCheck = new CheckBox(resources.getString("panel.step4.fixedCellSize"));
        fixedCellSizeCheck.setTooltip(tooltip("tooltip.panel.fixedCellSize"));
        cellWidthSpinner = intSpinner(16, 20000, 800, 50);
        cellWidthSpinner.setTooltip(tooltip("tooltip.panel.fixedCellSize"));
        cellHeightSpinner = intSpinner(16, 20000, 800, 50);
        cellHeightSpinner.setTooltip(tooltip("tooltip.panel.fixedCellSize"));

        matchScaleCheck = new CheckBox(resources.getString("panel.step4.matchScale"));
        matchScaleCheck.setTooltip(tooltip("tooltip.panel.matchScale"));

        scaleBarModeCombo = new ComboBox<>(FXCollections.observableArrayList(
                PanelExportConfig.ScaleBarMode.values()));
        scaleBarModeCombo.setValue(PanelExportConfig.ScaleBarMode.NONE);
        scaleBarModeCombo.setTooltip(tooltip("tooltip.panel.scaleBarMode"));
        scaleBarPositionCombo = new ComboBox<>(FXCollections.observableArrayList(
                ScaleBarRenderer.Position.values()));
        scaleBarPositionCombo.setValue(ScaleBarRenderer.Position.LOWER_RIGHT);
        scaleBarPositionCombo.setConverter(positionConverter());
        scaleBarPositionCombo.setTooltip(tooltip("tooltip.panel.scaleBarPosition"));
        scaleBarLengthSpinner = new Spinner<>(
                new SpinnerValueFactory.DoubleSpinnerValueFactory(0, 100000, 0, 10));
        scaleBarLengthSpinner.setEditable(true);
        scaleBarLengthSpinner.setPrefWidth(100);
        scaleBarLengthSpinner.setTooltip(tooltip("tooltip.panel.scaleBarLength"));
        scaleBarLengthSpinner.focusedProperty().addListener((obs, was, focused) -> {
            if (!focused) {
                commitSpinner(scaleBarLengthSpinner);
            }
        });
        scaleBarColorPicker = new ColorPicker(Color.WHITE);
        scaleBarColorPicker.setTooltip(tooltip("tooltip.panel.scaleBarColor"));
        scaleBarFontSizeSpinner = intSpinner(0, 200, 0, 2);
        scaleBarFontSizeSpinner.setTooltip(tooltip("tooltip.panel.scaleBarFontSize"));
        scaleBarBoldCheck = new CheckBox(resources.getString("panel.step4.labelBold"));
        scaleBarBoldCheck.setSelected(true);

        legendModeCombo = new ComboBox<>(FXCollections.observableArrayList(
                PanelExportConfig.LegendMode.values()));
        legendModeCombo.setValue(PanelExportConfig.LegendMode.RIGHT);
        legendModeCombo.setTooltip(tooltip("tooltip.panel.legendMode"));
        textBackgroundCombo = new ComboBox<>(FXCollections.observableArrayList(
                qupath.ext.quiet.export.TextBackground.values()));
        textBackgroundCombo.setValue(qupath.ext.quiet.export.TextBackground.AUTO);
        textBackgroundCombo.setTooltip(tooltip("tooltip.panel.textBackground"));

        scaleNoticeLabel = new Label();
        scaleNoticeLabel.setWrapText(true);
        scaleNoticeLabel.setStyle("-fx-text-fill: " + ThemeColors.WARNING + ";");

        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.add(fixedCellSizeCheck, 0, 0);
        grid.add(new javafx.scene.layout.HBox(6, cellWidthSpinner, new Label("x"),
                cellHeightSpinner, new Label("px")), 1, 0, 3, 1);
        grid.add(matchScaleCheck, 0, 1, 4, 1);
        grid.add(new Label(resources.getString("panel.step4.scaleBarModeLabel")), 0, 2);
        grid.add(scaleBarModeCombo, 1, 2);
        grid.add(new Label(resources.getString("panel.step4.labelPositionLabel")), 2, 2);
        grid.add(scaleBarPositionCombo, 3, 2);
        grid.add(new Label(resources.getString("panel.step4.scaleBarLengthLabel")), 0, 3);
        grid.add(scaleBarLengthSpinner, 1, 3);
        grid.add(new Label(resources.getString("panel.step4.labelColorLabel")), 2, 3);
        grid.add(scaleBarColorPicker, 3, 3);
        grid.add(new Label(resources.getString("panel.step4.labelFontSizeLabel")), 0, 4);
        grid.add(scaleBarFontSizeSpinner, 1, 4);
        grid.add(scaleBarBoldCheck, 2, 4);
        grid.add(new Label(resources.getString("panel.step4.legendModeLabel")), 0, 5);
        grid.add(legendModeCombo, 1, 5);
        grid.add(new Label(resources.getString("panel.step4.textBackgroundLabel")), 2, 5);
        grid.add(textBackgroundCombo, 3, 5);

        Runnable update = () -> {
            boolean bar = scaleBarModeCombo.getValue() != PanelExportConfig.ScaleBarMode.NONE;
            cellWidthSpinner.setDisable(!fixedCellSizeCheck.isSelected());
            cellHeightSpinner.setDisable(!fixedCellSizeCheck.isSelected());
            scaleBarPositionCombo.setDisable(!bar);
            scaleBarLengthSpinner.setDisable(!bar);
            scaleBarColorPicker.setDisable(!bar);
            scaleBarFontSizeSpinner.setDisable(!bar);
            scaleBarBoldCheck.setDisable(!bar);
            updateScaleNotice();
            updateSizeFeedback();
        };
        fixedCellSizeCheck.selectedProperty().addListener((o, a, b) -> update.run());
        cellWidthSpinner.valueProperty().addListener((o, a, b) -> update.run());
        cellHeightSpinner.valueProperty().addListener((o, a, b) -> update.run());
        matchScaleCheck.selectedProperty().addListener((o, a, b) -> update.run());
        scaleBarModeCombo.valueProperty().addListener((o, a, b) -> update.run());
        scaleBarPositionCombo.valueProperty().addListener((o, a, b) -> update.run());
        scaleBarLengthSpinner.valueProperty().addListener((o, a, b) -> update.run());
        scaleBarColorPicker.valueProperty().addListener((o, a, b) -> update.run());
        scaleBarFontSizeSpinner.valueProperty().addListener((o, a, b) -> update.run());
        scaleBarBoldCheck.selectedProperty().addListener((o, a, b) -> update.run());
        legendModeCombo.valueProperty().addListener((o, a, b) -> update.run());
        legendModeCombo.valueProperty().addListener((o, a, b) -> captionEnabledUpdater.run());
        textBackgroundCombo.valueProperty().addListener((o, a, b) -> update.run());
        update.run();

        var note = new Label(resources.getString("panel.step4.scaleNote"));
        note.setWrapText(true);
        note.setStyle("-fx-text-fill: " + ThemeColors.MUTED + ";");
        scaleAdviceLabel = new Label();
        scaleAdviceLabel.setWrapText(true);
        scaleAdviceLabel.setStyle("-fx-text-fill: " + ThemeColors.WARNING + ";");
        scaleAdviceLabel.setVisible(false);
        scaleAdviceLabel.setManaged(false);
        var content = new VBox(8, note, grid, scaleNoticeLabel, scaleAdviceLabel);
        content.setPadding(new Insets(5));
        return new VBox(6, SectionBuilder.createSection(
                resources.getString("panel.step4.scaleSection"), true, content));
    }

    /**
     * Warn about a recipe scale bar that the montage would resize, or a single bar
     * on cells that are not at one scale.
     */
    private void updateScaleNotice() {
        if (scaleNoticeLabel == null) {
            return;
        }
        var mode = scaleBarModeCombo.getValue();
        boolean recipeBar = recipeConfig instanceof qupath.ext.quiet.export.RenderedExportConfig rc
                && rc.scaleBar().show();
        String text = "";
        if (mode == PanelExportConfig.ScaleBarMode.LAST_CELL && !matchScaleCheck.isSelected()) {
            text = resources.getString("panel.step4.scaleNotice.lastCellNeedsMatch");
        } else if (recipeBar && mode == PanelExportConfig.ScaleBarMode.NONE) {
            text = resources.getString("panel.step4.scaleNotice.recipeBar");
        } else if (recipeBar) {
            text = resources.getString("panel.step4.scaleNotice.recipeBarReplaced");
        }
        scaleNoticeLabel.setText(text);
        scaleNoticeLabel.setVisible(!text.isEmpty());
        scaleNoticeLabel.setManaged(!text.isEmpty());
    }

    /** Show scale advice for the placed cells under the scale options. */
    private void showScaleAdvice(List<AdviceItem> items) {
        if (scaleAdviceLabel == null) {
            return;
        }
        var text = new StringBuilder();
        for (var item : items) {
            if (text.length() > 0) {
                text.append("\n\n");
            }
            text.append(item.title()).append(": ").append(item.description())
                    .append(' ').append(item.suggestedAction());
        }
        scaleAdviceLabel.setText(text.toString());
        scaleAdviceLabel.setVisible(text.length() > 0);
        scaleAdviceLabel.setManaged(text.length() > 0);
    }

    private static StringConverter<ScaleBarRenderer.Position> positionConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(ScaleBarRenderer.Position p) {
                if (p == null) return "";
                return switch (p) {
                    case UPPER_LEFT -> resources.getString("panel.label.position.upperLeft");
                    case UPPER_RIGHT -> resources.getString("panel.label.position.upperRight");
                    case LOWER_LEFT -> resources.getString("panel.label.position.lowerLeft");
                    case LOWER_RIGHT -> resources.getString("panel.label.position.lowerRight");
                };
            }

            @Override
            public ScaleBarRenderer.Position fromString(String s) {
                return ScaleBarRenderer.Position.LOWER_RIGHT;
            }
        };
    }

    /**
     * The layout preview section. The interactive {@link PanelLayoutPreview}
     * itself lives in a separate, non-modal window opened by the button here --
     * the wizard step is too narrow to host it comfortably. The preview
     * component instance is created eagerly so it keeps receiving live layout
     * updates even while its window is closed; reordering a cell in it makes
     * the preview's order the source of truth for the export.
     */
    private VBox buildPreviewSection() {
        layoutPreview = new PanelLayoutPreview();
        layoutPreview.setReorderListener(this::updateSizeFeedback);
        layoutPreview.setAdviceListener(this::showScaleAdvice);
        // The preview reads every image's size; use it over the partial scan estimate
        layoutPreview.setSizeListener((w, h) -> {
            if (w != estimatedCellWidth || h != estimatedCellHeight) {
                estimatedCellWidth = w;
                estimatedCellHeight = h;
                updateSizeFeedback();
            }
        });

        var note = new Label(resources.getString("panel.step4.openPreviewNote"));
        note.setWrapText(true);
        note.setStyle("-fx-text-fill: " + ThemeColors.MUTED + ";");

        var openButton = new Button(resources.getString("panel.step4.openPreviewButton"));
        openButton.setTooltip(tooltip("tooltip.panel.openPreview"));
        openButton.setOnAction(e -> showPreviewWindow());

        var content = new VBox(6, note, openButton);
        content.setPadding(new Insets(5));
        return new VBox(6, SectionBuilder.createSection(
                resources.getString("panel.step4.previewSection"), true, content));
    }

    /**
     * Open the interactive layout preview in its own window, or focus the
     * existing window if it is already open.
     * <p>
     * The window is owned by the wizard stage (so it closes with the wizard),
     * non-modal (so the user can keep changing wizard settings while it is
     * open) and always-on-top (so it is not lost behind the wizard). The
     * {@link PanelLayoutPreview} component is the same instance the wizard
     * feeds live updates to, so it stays current while the window is open.
     */
    private void showPreviewWindow() {
        if (previewStage != null) {
            // Singleton: already open -- raise and focus it.
            previewStage.toFront();
            previewStage.requestFocus();
            return;
        }
        var stage = new Stage();
        stage.initOwner(ownerStage);
        stage.initModality(Modality.NONE);
        stage.setAlwaysOnTop(true);
        stage.setTitle(resources.getString("panel.preview.windowTitle"));

        var note = new Label(resources.getString("panel.step4.previewNote"));
        note.setWrapText(true);
        note.setStyle("-fx-text-fill: " + ThemeColors.MUTED + ";");
        var hover = new Label();
        hover.setWrapText(true);
        hover.textProperty().bind(javafx.beans.binding.Bindings.when(
                        layoutPreview.hoverInfoProperty().isEmpty())
                .then(resources.getString("panel.preview.hoverPrompt"))
                .otherwise(layoutPreview.hoverInfoProperty()));
        var content = new VBox(8, note, layoutPreview, hover);
        content.setPadding(new Insets(10));
        VBox.setVgrow(layoutPreview, Priority.ALWAYS);

        stage.setScene(new javafx.scene.Scene(content, 720, 560));
        stage.setMinWidth(420);
        stage.setMinHeight(320);

        // Clear the tracking reference when the user closes the window, so the
        // button reopens it (and refreshes it with the latest settings).
        stage.setOnHidden(e -> {
            if (previewStage == stage) {
                previewStage = null;
            }
        });
        previewStage = stage;

        // Push the current layout into the preview before it is shown, so a
        // window opened after settings changed reflects them immediately.
        updateSizeFeedback();
        stage.show();
    }

    /**
     * Lower the preview window's always-on-top flag so wizard alerts and the
     * export progress / result dialogs are not hidden behind it. No-op when the
     * preview window is closed. See {@link #restorePreviewWindow()}.
     */
    public void suppressPreviewWindow() {
        if (previewStage != null) {
            previewStage.setAlwaysOnTop(false);
        }
    }

    /**
     * Restore the preview window's always-on-top flag after an export-related
     * dialog sequence has finished. No-op when the preview window is closed.
     */
    public void restorePreviewWindow() {
        if (previewStage != null) {
            previewStage.setAlwaysOnTop(true);
        }
    }

    /** The progress bar for the compose task. */
    public javafx.scene.control.ProgressBar getProgressBar() {
        return progressBar;
    }

    /** The status label for the compose task. */
    public Label getStatusLabel() {
        return statusLabel;
    }

    private VBox buildGridSection() {
        var sectionLabel = new Label(resources.getString("panel.step4.gridSection"));
        sectionLabel.setFont(Font.font(null, FontWeight.BOLD, 12));

        rowsSpinner = intSpinner(1, 100, 2, 1);
        rowsSpinner.setTooltip(tooltip("tooltip.panel.rows"));
        colsSpinner = intSpinner(1, 100, 2, 1);
        colsSpinner.setTooltip(tooltip("tooltip.panel.cols"));
        gutterXSpinner = intSpinner(0, 1000, 10, 5);
        gutterXSpinner.setTooltip(tooltip("tooltip.panel.gutterX"));
        gutterYSpinner = intSpinner(0, 1000, 10, 5);
        gutterYSpinner.setTooltip(tooltip("tooltip.panel.gutterY"));

        backgroundPicker = new ColorPicker(Color.WHITE);
        backgroundPicker.setTooltip(tooltip("tooltip.panel.background"));

        cellFitCombo = new ComboBox<>(FXCollections.observableArrayList(
                CellFitMode.values()));
        cellFitCombo.setValue(CellFitMode.FIT_LETTERBOX);
        cellFitCombo.setTooltip(tooltip("tooltip.panel.cellFit"));
        cellFitCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(CellFitMode m) {
                return m == null ? "" : m.getDisplayName();
            }

            @Override
            public CellFitMode fromString(String s) {
                return CellFitMode.FIT_LETTERBOX;
            }
        });

        gridSummaryLabel = new Label();
        gridSummaryLabel.setTooltip(tooltip("tooltip.panel.gridSummary"));
        reseedNoticeLabel = new Label();
        reseedNoticeLabel.setStyle("-fx-text-fill: " + ThemeColors.WARNING + ";");
        reseedNoticeLabel.setVisible(false);
        reseedNoticeLabel.setManaged(false);

        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.add(new Label(resources.getString("panel.step4.rowsLabel")), 0, 0);
        grid.add(rowsSpinner, 1, 0);
        grid.add(new Label(resources.getString("panel.step4.colsLabel")), 2, 0);
        grid.add(colsSpinner, 3, 0);
        grid.add(gridSummaryLabel, 4, 0);
        grid.add(new Label(resources.getString("panel.step4.gutterXLabel")), 0, 1);
        grid.add(gutterXSpinner, 1, 1);
        grid.add(new Label(resources.getString("panel.step4.gutterYLabel")), 2, 1);
        grid.add(gutterYSpinner, 3, 1);
        grid.add(new Label(resources.getString("panel.step4.backgroundLabel")), 0, 2);
        grid.add(backgroundPicker, 1, 2);
        grid.add(new Label(resources.getString("panel.step4.cellFitLabel")), 2, 2);
        grid.add(cellFitCombo, 3, 2);

        // Live updates.
        Runnable update = this::updateSizeFeedback;
        rowsSpinner.valueProperty().addListener((o, a, b) -> update.run());
        colsSpinner.valueProperty().addListener((o, a, b) -> update.run());
        gutterXSpinner.valueProperty().addListener((o, a, b) -> update.run());
        gutterYSpinner.valueProperty().addListener((o, a, b) -> update.run());
        cellFitCombo.valueProperty().addListener((o, a, b) -> update.run());
        // Background colour does not affect the size readout but does affect
        // the visual preview, so it also drives a redraw.
        backgroundPicker.valueProperty().addListener((o, a, b) -> update.run());

        return new VBox(6, sectionLabel, grid, reseedNoticeLabel);
    }

    private VBox buildCaptionsSection() {
        showFilenameCheck = new CheckBox(resources.getString("panel.step4.showFilename"));
        showFilenameCheck.setTooltip(tooltip("tooltip.panel.showFilename"));

        captionPositionGroup = new ToggleGroup();
        aboveRadio = new RadioButton(resources.getString("panel.step4.positionAbove"));
        aboveRadio.setToggleGroup(captionPositionGroup);
        aboveRadio.setTooltip(tooltip("tooltip.panel.captionPosition"));
        belowRadio = new RadioButton(resources.getString("panel.step4.positionBelow"));
        belowRadio.setToggleGroup(captionPositionGroup);
        belowRadio.setTooltip(tooltip("tooltip.panel.captionPosition"));
        belowRadio.setSelected(true);
        var positionRow = new HBox(10,
                new Label(resources.getString("panel.step4.captionPosition")),
                aboveRadio, belowRadio);
        positionRow.setAlignment(Pos.CENTER_LEFT);

        metadataFieldsList = new ListView<>();
        metadataFieldsList.setPrefHeight(110);
        metadataFieldsList.setTooltip(tooltip("tooltip.panel.metadataFields"));
        metadataFieldsList.setCellFactory(lv ->
                new CheckBoxListCell<>(MetadataFieldItem::selectedProperty));

        captionFontSizeSpinner = intSpinner(6, 96, 14, 1);
        captionFontSizeSpinner.setTooltip(tooltip("tooltip.panel.captionFontSize"));
        captionColorPicker = new ColorPicker(Color.BLACK);
        captionColorPicker.setTooltip(tooltip("tooltip.panel.captionColor"));

        var fontRow = new HBox(10,
                new Label(resources.getString("panel.step4.captionFontSize")),
                captionFontSizeSpinner,
                new Label(resources.getString("panel.step4.captionColor")),
                captionColorPicker);
        fontRow.setAlignment(Pos.CENTER_LEFT);

        var captionNote = new Label(resources.getString("panel.step4.captionNote"));
        captionNote.setWrapText(true);
        captionNote.setStyle("-fx-text-fill: " + ThemeColors.MUTED + ";");

        var content = new VBox(8, captionNote, showFilenameCheck, positionRow,
                new Label(resources.getString("panel.step4.metadataFieldsLabel")),
                metadataFieldsList, fontRow);
        content.setPadding(new Insets(5));

        // Disable caption font/colour when no caption content is on.
        Runnable updateEnabled = () -> {
            boolean anyContent = showFilenameCheck.isSelected()
                    || metadataFieldsList.getItems().stream()
                            .anyMatch(MetadataFieldItem::isSelected);
            // The caption font size also sets the shared legend's text
            captionFontSizeSpinner.setDisable(!anyContent && !PanelTextSizes.sharedLegendDrawn(
                    legendModeCombo == null ? null : legendModeCombo.getValue(), recipeConfig));
            captionColorPicker.setDisable(!anyContent);
            aboveRadio.setDisable(!anyContent);
            belowRadio.setDisable(!anyContent);
            updateSizeFeedback();
        };
        showFilenameCheck.selectedProperty().addListener((o, a, b) -> updateEnabled.run());
        captionFontSizeSpinner.valueProperty().addListener((o, a, b) -> updateSizeFeedback());
        // Caption position affects the preview (band above vs below the cell).
        captionPositionGroup.selectedToggleProperty()
                .addListener((o, a, b) -> updateSizeFeedback());

        captionEnabledUpdater = updateEnabled;

        return new VBox(6,
                SectionBuilder.createSection(
                        resources.getString("panel.step4.captionsSection"), false, content));
    }

    private Runnable captionEnabledUpdater = () -> { };

    private VBox buildOutputSection() {
        var sectionLabel = new Label(resources.getString("panel.step4.outputSection"));
        sectionLabel.setFont(Font.font(null, FontWeight.BOLD, 12));

        formatCombo = new ComboBox<>();
        formatCombo.setTooltip(tooltip("tooltip.panel.format"));
        formatCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(OutputFormat f) {
                return f == null ? "" : f.toString();
            }

            @Override
            public OutputFormat fromString(String s) {
                return OutputFormat.PNG;
            }
        });
        formatCombo.valueProperty().addListener((o, a, b) -> {
            if (b != null) {
                extensionLabel.setText("." + b.getExtension());
            }
        });

        outputDirField = new TextField();
        outputDirField.setTooltip(tooltip("tooltip.panel.outputFolder"));
        HBox.setHgrow(outputDirField, Priority.ALWAYS);
        var browseButton = new Button(resources.getString("button.browse"));
        browseButton.setTooltip(tooltip("tooltip.panel.browse"));
        browseButton.setOnAction(e -> browseOutputDir());

        filenameField = new TextField("panel_figure");
        filenameField.setTooltip(tooltip("tooltip.panel.filename"));
        HBox.setHgrow(filenameField, Priority.ALWAYS);
        extensionLabel = new Label(".png");

        var grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.add(new Label(resources.getString("panel.step4.formatLabel")), 0, 0);
        grid.add(formatCombo, 1, 0);
        grid.add(new Label(resources.getString("panel.step4.outputFolderLabel")), 0, 1);
        var dirRow = new HBox(5, outputDirField, browseButton);
        HBox.setHgrow(outputDirField, Priority.ALWAYS);
        grid.add(dirRow, 1, 1);
        GridPane.setHgrow(dirRow, Priority.ALWAYS);
        grid.add(new Label(resources.getString("panel.step4.filenameLabel")), 0, 2);
        var fileRow = new HBox(5, filenameField, extensionLabel);
        fileRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(filenameField, Priority.ALWAYS);
        grid.add(fileRow, 1, 2);
        GridPane.setHgrow(fileRow, Priority.ALWAYS);

        return new VBox(6, sectionLabel, grid);
    }

    private VBox buildJournalSection() {
        journalPane.setOnChange(this::updateSizeFeedback);
        var section = new VBox(6, SectionBuilder.createSection(
                resources.getString("panel.step4.journalSection"), false, journalPane));
        journalSection = section;
        section.setVisible(!journalPane.isSimple());
        section.setManaged(!journalPane.isSimple());
        return section;
    }

    /**
     * Show the journal controls in Advanced mode only; Simple mode turns the check off.
     *
     * @param simple true for Simple mode
     */
    public void setSimpleMode(boolean simple) {
        journalPane.setSimpleMode(simple);
        if (journalSection != null) {
            journalSection.setVisible(!simple);
            journalSection.setManaged(!simple);
        }
    }

    private VBox buildSizeSection() {
        composedSizeLabel = new Label();
        composedSizeLabel.setTooltip(tooltip("tooltip.panel.composedSize"));
        estimatedFileSizeLabel = new Label();
        estimatedFileSizeLabel.setTooltip(tooltip("tooltip.panel.estimatedFileSize"));
        formatGatingNotice = new Label(resources.getString("panel.step4.formatGatingNotice"));
        formatGatingNotice.setWrapText(true);
        formatGatingNotice.setStyle("-fx-text-fill: " + ThemeColors.WARNING + ";");
        formatGatingNotice.setVisible(false);
        formatGatingNotice.setManaged(false);

        var box = new VBox(4, composedSizeLabel, estimatedFileSizeLabel,
                formatGatingNotice);
        box.setPadding(new Insets(8));
        box.setStyle("-fx-border-color: " + ThemeColors.BORDER + "; -fx-border-radius: 4;");

        return new VBox(6, SectionBuilder.createSection(
                resources.getString("panel.step4.sizeSection"), true, box));
    }

    private static Spinner<Integer> intSpinner(int min, int max, int initial, int step) {
        var spinner = new Spinner<Integer>(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(min, max, initial, step));
        spinner.setEditable(true);
        spinner.setPrefWidth(90);
        // Commit a typed-but-not-entered value when focus leaves the spinner,
        // so the grid/gutter/font values used at compose time are never stale.
        spinner.focusedProperty().addListener((obs, was, focused) -> {
            if (!focused) {
                commitSpinner(spinner);
            }
        });
        return spinner;
    }

    /** Commit the spinner editor's current text into its value factory. */
    private static <T> void commitSpinner(Spinner<T> spinner) {
        if (!spinner.isEditable()) {
            return;
        }
        String text = spinner.getEditor().getText();
        var factory = spinner.getValueFactory();
        if (factory == null || text == null) {
            return;
        }
        try {
            factory.setValue(factory.getConverter().fromString(text));
        } catch (RuntimeException e) {
            // Reject unparseable input -- restore the editor to the live value.
            spinner.getEditor().setText(factory.getConverter().toString(factory.getValue()));
        }
    }

    private static Tooltip tooltip(String key) {
        var tip = new Tooltip(resources.getString(key));
        tip.setWrapText(true);
        tip.setMaxWidth(400);
        tip.setShowDuration(Duration.seconds(30));
        return tip;
    }

    private void browseOutputDir() {
        var chooser = new DirectoryChooser();
        chooser.setTitle(resources.getString("panel.step4.outputFolderLabel"));
        String current = outputDirField.getText();
        if (current != null && !current.isEmpty()) {
            File dir = new File(current);
            if (dir.isDirectory()) {
                chooser.setInitialDirectory(dir);
            }
        }
        File selected = chooser.showDialog(ownerStage);
        if (selected != null) {
            outputDirField.setText(selected.getAbsolutePath());
        }
    }

    private void restorePreferences() {
        rowsSpinner.getValueFactory().setValue(QuietPreferences.getPanelRows());
        colsSpinner.getValueFactory().setValue(QuietPreferences.getPanelCols());
        gutterXSpinner.getValueFactory().setValue(QuietPreferences.getPanelGutterX());
        gutterYSpinner.getValueFactory().setValue(QuietPreferences.getPanelGutterY());
        backgroundPicker.setValue(parseColor(QuietPreferences.getPanelBackgroundColor(),
                Color.WHITE));
        try {
            cellFitCombo.setValue(CellFitMode.valueOf(
                    QuietPreferences.getPanelCellFitMode()));
        } catch (IllegalArgumentException e) {
            cellFitCombo.setValue(CellFitMode.FIT_LETTERBOX);
        }
        showFilenameCheck.setSelected(QuietPreferences.isPanelShowFilenameCaption());
        if ("ABOVE".equals(QuietPreferences.getPanelCaptionPosition())) {
            aboveRadio.setSelected(true);
        } else {
            belowRadio.setSelected(true);
        }
        captionFontSizeSpinner.getValueFactory()
                .setValue(QuietPreferences.getPanelCaptionFontSize());
        captionColorPicker.setValue(parseColor(QuietPreferences.getPanelCaptionColor(),
                Color.BLACK));
        try {
            labelStyleCombo.setValue(PanelLabelRenderer.PanelLabelStyle.valueOf(
                    QuietPreferences.getPanelLabelStyle()));
        } catch (IllegalArgumentException e) {
            labelStyleCombo.setValue(PanelLabelRenderer.PanelLabelStyle.NONE);
        }
        try {
            labelPositionCombo.setValue(ScaleBarRenderer.Position.valueOf(
                    QuietPreferences.getPanelLabelPosition()));
        } catch (IllegalArgumentException e) {
            labelPositionCombo.setValue(ScaleBarRenderer.Position.UPPER_LEFT);
        }
        labelFontSizeSpinner.getValueFactory()
                .setValue(QuietPreferences.getPanelLabelFontSize());
        labelBoldCheck.setSelected(QuietPreferences.isPanelLabelBold());
        labelColorPicker.setValue(parseColor(QuietPreferences.getPanelLabelColor(),
                Color.WHITE));
        fixedCellSizeCheck.setSelected(QuietPreferences.isPanelFixedCellSize());
        cellWidthSpinner.getValueFactory().setValue(QuietPreferences.getPanelCellWidth());
        cellHeightSpinner.getValueFactory().setValue(QuietPreferences.getPanelCellHeight());
        matchScaleCheck.setSelected(QuietPreferences.isPanelMatchScale());
        try {
            scaleBarModeCombo.setValue(PanelExportConfig.ScaleBarMode.valueOf(
                    QuietPreferences.getPanelScaleBarMode()));
        } catch (IllegalArgumentException e) {
            scaleBarModeCombo.setValue(PanelExportConfig.ScaleBarMode.NONE);
        }
        try {
            legendModeCombo.setValue(PanelExportConfig.LegendMode.valueOf(
                    QuietPreferences.getPanelLegendMode()));
        } catch (IllegalArgumentException e) {
            legendModeCombo.setValue(PanelExportConfig.LegendMode.RIGHT);
        }
        textBackgroundCombo.setValue(qupath.ext.quiet.export.TextBackground.parse(
                QuietPreferences.getPanelTextBackground()));
        try {
            scaleBarPositionCombo.setValue(ScaleBarRenderer.Position.valueOf(
                    QuietPreferences.getPanelScaleBarPosition()));
        } catch (IllegalArgumentException e) {
            scaleBarPositionCombo.setValue(ScaleBarRenderer.Position.LOWER_RIGHT);
        }
        scaleBarLengthSpinner.getValueFactory().setValue(QuietPreferences.getPanelScaleBarLength());
        scaleBarColorPicker.setValue(parseColor(QuietPreferences.getPanelScaleBarColor(),
                Color.WHITE));
        scaleBarFontSizeSpinner.getValueFactory()
                .setValue(QuietPreferences.getPanelScaleBarFontSize());
        scaleBarBoldCheck.setSelected(QuietPreferences.isPanelScaleBarBold());
        try {
            insetSourceCombo.setValue(PanelInset.Source.valueOf(QuietPreferences.getPanelInsetSource()));
        } catch (IllegalArgumentException e) {
            insetSourceCombo.setValue(PanelInset.Source.ANNOTATION);
        }
        String insetClass = QuietPreferences.getPanelInsetSourceClass();
        insetClassCombo.setValue(insetClass == null || insetClass.isBlank() ? null : insetClass);
        refreshInsetClasses();
        insetXSpinner.getValueFactory().setValue(QuietPreferences.getPanelInsetSourceX());
        insetYSpinner.getValueFactory().setValue(QuietPreferences.getPanelInsetSourceY());
        insetWSpinner.getValueFactory().setValue(QuietPreferences.getPanelInsetSourceW());
        insetHSpinner.getValueFactory().setValue(QuietPreferences.getPanelInsetSourceH());
        insetMagnificationSpinner.getValueFactory().setValue(QuietPreferences.getPanelInsetMagnification());
        try {
            insetPositionCombo.setValue(ScaleBarRenderer.Position.valueOf(
                    QuietPreferences.getPanelInsetPosition()));
        } catch (IllegalArgumentException e) {
            insetPositionCombo.setValue(ScaleBarRenderer.Position.UPPER_RIGHT);
        }
        insetFrameColorPicker.setValue(parseColor(QuietPreferences.getPanelInsetFrameColor(), Color.YELLOW));
        insetFrameWidthSpinner.getValueFactory().setValue(QuietPreferences.getPanelInsetFrameWidth());
        insetShowCheck.setSelected(QuietPreferences.isPanelInsetShow());
        filenameField.setText(QuietPreferences.getPanelFilename());
        seededCount = QuietPreferences.getPanelSeededCount();
    }

    /**
     * Persist all panel-layout fields.
     */
    public void savePreferences() {
        QuietPreferences.setPanelRows(rowsSpinner.getValue());
        QuietPreferences.setPanelCols(colsSpinner.getValue());
        QuietPreferences.setPanelGutterX(gutterXSpinner.getValue());
        QuietPreferences.setPanelGutterY(gutterYSpinner.getValue());
        QuietPreferences.setPanelBackgroundColor(toHex(backgroundPicker.getValue()));
        QuietPreferences.setPanelCellFitMode(cellFitCombo.getValue().name());
        QuietPreferences.setPanelShowFilenameCaption(showFilenameCheck.isSelected());
        QuietPreferences.setPanelCaptionPosition(
                aboveRadio.isSelected() ? "ABOVE" : "BELOW");
        QuietPreferences.setPanelCaptionFontSize(captionFontSizeSpinner.getValue());
        QuietPreferences.setPanelCaptionColor(toHex(captionColorPicker.getValue()));
        QuietPreferences.setPanelMetadataFields(String.join(",", getSelectedMetadataFields()));
        QuietPreferences.setPanelFilename(filenameField.getText());
        QuietPreferences.setPanelSeededCount(seededCount);
        var fmt = formatCombo.getValue();
        if (fmt != null) {
            QuietPreferences.setPanelFormat(fmt.name());
        }
        if (labelStyleCombo.getValue() != null) {
            QuietPreferences.setPanelLabelStyle(labelStyleCombo.getValue().name());
        }
        if (labelPositionCombo.getValue() != null) {
            QuietPreferences.setPanelLabelPosition(labelPositionCombo.getValue().name());
        }
        QuietPreferences.setPanelLabelFontSize(labelFontSizeSpinner.getValue());
        QuietPreferences.setPanelLabelBold(labelBoldCheck.isSelected());
        QuietPreferences.setPanelLabelColor(toHex(labelColorPicker.getValue()));
        QuietPreferences.setPanelFixedCellSize(fixedCellSizeCheck.isSelected());
        QuietPreferences.setPanelCellWidth(cellWidthSpinner.getValue());
        QuietPreferences.setPanelCellHeight(cellHeightSpinner.getValue());
        QuietPreferences.setPanelMatchScale(matchScaleCheck.isSelected());
        QuietPreferences.setPanelScaleBarMode(scaleBarModeCombo.getValue().name());
        QuietPreferences.setPanelLegendMode(legendModeCombo.getValue().name());
        QuietPreferences.setPanelTextBackground(textBackgroundCombo.getValue().name());
        QuietPreferences.setPanelScaleBarPosition(scaleBarPositionCombo.getValue().name());
        QuietPreferences.setPanelScaleBarLength(scaleBarLengthSpinner.getValue());
        QuietPreferences.setPanelScaleBarColor(toHex(scaleBarColorPicker.getValue()));
        QuietPreferences.setPanelScaleBarFontSize(scaleBarFontSizeSpinner.getValue());
        QuietPreferences.setPanelScaleBarBold(scaleBarBoldCheck.isSelected());
        journalPane.save();
        QuietPreferences.setPanelInsetShow(insetShowCheck.isSelected());
        QuietPreferences.setPanelInsetSource(insetSourceCombo.getValue().name());
        QuietPreferences.setPanelInsetSourceClass(insetClassCombo.getValue());
        QuietPreferences.setPanelInsetSourceX(insetXSpinner.getValue());
        QuietPreferences.setPanelInsetSourceY(insetYSpinner.getValue());
        QuietPreferences.setPanelInsetSourceW(insetWSpinner.getValue());
        QuietPreferences.setPanelInsetSourceH(insetHSpinner.getValue());
        QuietPreferences.setPanelInsetMagnification(insetMagnificationSpinner.getValue());
        QuietPreferences.setPanelInsetPosition(insetPositionCombo.getValue().name());
        QuietPreferences.setPanelInsetFrameColor(toHex(insetFrameColorPicker.getValue()));
        QuietPreferences.setPanelInsetFrameWidth(insetFrameWidthSpinner.getValue());
    }

    /**
     * Refresh this pane for a set of selected images and a recipe.
     * Seeds the grid to near-square if the image count changed, scans for cell
     * dimensions and metadata keys in a single pass, and recomputes the size
     * feedback using the recipe's real downsample.
     *
     * @param entries        the selected image entries (panel placement order)
     * @param recipeCategory the recipe category (for format gating)
     * @param recipeConfig   the recipe's single-image config object, used for
     *                       the real per-cell downsample (may be null)
     */
    public void refreshForSelection(List<ProjectImageEntry<BufferedImage>> entries,
                                    ExportCategory recipeCategory,
                                    Object recipeConfig) {
        this.selectedEntries = entries != null ? entries : new ArrayList<>();
        this.recipeConfig = recipeConfig;
        captionEnabledUpdater.run();
        int n = selectedEntries.size();

        // Near-square re-seed if the count changed since the grid was seeded.
        if (n > 0 && n != seededCount) {
            int cols = (int) Math.ceil(Math.sqrt(n));
            int rows = (int) Math.ceil((double) n / cols);
            int prevCount = seededCount;
            colsSpinner.getValueFactory().setValue(cols);
            rowsSpinner.getValueFactory().setValue(rows);
            if (prevCount > 0 && prevCount != n) {
                reseedNoticeLabel.setText(String.format(
                        resources.getString("panel.step4.reseedNotice"),
                        prevCount, n, rows, cols));
                reseedNoticeLabel.setVisible(true);
                reseedNoticeLabel.setManaged(true);
            } else {
                reseedNoticeLabel.setVisible(false);
                reseedNoticeLabel.setManaged(false);
            }
            seededCount = n;
        }

        // The images are read off the FX thread; the estimates and the metadata field list
        // follow when the read returns, unless a newer selection has replaced this one.
        int generation = ++scanGeneration;
        var scanEntries = new ArrayList<>(selectedEntries);
        var open = ProjectScan.openImages(qupathRef);
        int channelsBefore = estimatedChannels;
        ProjectScan.run("QuIET-PanelScan", () -> scanSelection(scanEntries, open, channelsBefore), scan -> {
            if (generation != scanGeneration) {
                return;
            }
            applyScan(scan);
            rebuildMetadataFieldList(scan.metadataKeys);
            updateScaleNotice();
            rebuildFormatCombo(recipeCategory);
            updateSizeFeedback();
        }, error -> { });
        updateScaleNotice();
        if (layoutPreview != null) {
            layoutPreview.setRecipe(recipeConfig);
        }
        rebuildFormatCombo(recipeCategory);
        // Feed the visual preview. Only reset the preview's entry list when the
        // selection actually changed, so a user's drag-reorder survives a
        // return to this step with the same images.
        if (layoutPreview != null && !sameEntries(layoutPreview.getOrderedEntries(),
                selectedEntries)) {
            layoutPreview.setEntries(selectedEntries);
        }
        updateSizeFeedback();
    }

    /**
     * Whether two entry lists contain the same entries in any order (used to
     * decide if a drag-reorder should be preserved across a step revisit).
     */
    private static boolean sameEntries(List<ProjectImageEntry<BufferedImage>> a,
                                       List<ProjectImageEntry<BufferedImage>> b) {
        if (a.size() != b.size()) {
            return false;
        }
        return new java.util.HashSet<>(a).equals(new java.util.HashSet<>(b));
    }

    /**
     * The selected image entries in the user's current preview arrangement.
     * This is the order the panel figure is composed in -- the wizard uses it
     * (not the raw selection-list order) as the export's source of truth.
     *
     * @return the ordered entry list
     */
    public List<ProjectImageEntry<BufferedImage>> getOrderedEntries() {
        if (layoutPreview != null) {
            return layoutPreview.getOrderedEntries();
        }
        return new ArrayList<>(selectedEntries);
    }

    /** Result of a single image-scan pass: dimensions plus metadata keys. */
    private static final class ScanResult {
        final List<String> metadataKeys;

        final int maxWidth;
        final int maxHeight;
        final int channels;

        ScanResult(List<String> metadataKeys, int maxWidth, int maxHeight, int channels) {
            this.metadataKeys = metadataKeys;
            this.maxWidth = maxWidth;
            this.maxHeight = maxHeight;
            this.channels = channels;
        }
    }

    /**
     * Open a few images once to estimate a representative cell size and channel
     * count and collect the union of metadata keys. Best-effort -- defaults are
     * kept on failure. A single pass (previously the size scan and the metadata
     * scan opened the same images separately, doubling the I/O).
     */
    private static ScanResult scanSelection(List<ProjectImageEntry<BufferedImage>> entries, OpenImages open,
                                            int channelsBefore) {
        int[] size = {0, 0, channelsBefore};
        int scanned = 0;
        var keys = new java.util.LinkedHashSet<String>();
        for (var entry : entries) {
            if (scanned >= SCAN_LIMIT) {
                break;
            }
            try {
                open.read(entry, imageData -> {
                    var server = imageData.getServer();
                    size[0] = Math.max(size[0], server.getWidth());
                    size[1] = Math.max(size[1], server.getHeight());
                    size[2] = server.nChannels();
                    keys.addAll(PanelImageExporter.readMetadataKeys(entry, imageData));
                    return null;
                });
                scanned++;
            } catch (Exception e) {
                logger.debug("Failed to scan {}: {}",
                        entry.getImageName(), e.getMessage());
            }
        }
        return new ScanResult(new ArrayList<>(keys), size[0], size[1], size[2]);
    }

    /**
     * Set the cell size and channel estimates from a scan that read at least one image.
     *
     * @param scan the scan result
     */
    private void applyScan(ScanResult scan) {
        if (scan.maxWidth > 0 && scan.maxHeight > 0) {
            // Use the recipe's real downsample so the composed-size readout and
            // the 100 MP format gating match the actual export.
            double ds = recipeDownsample();
            estimatedCellWidth = Math.max(1, (int) Math.round(scan.maxWidth / ds));
            estimatedCellHeight = Math.max(1, (int) Math.round(scan.maxHeight / ds));
            estimatedChannels = Math.max(1, scan.channels);
        }
    }

    /**
     * The effective per-cell downsample governing the real render, taken from
     * the recipe config. Honours the RENDERED DPI-driven resolution mode.
     * Falls back to 1.0 (full resolution) when no recipe config is available.
     */
    private double recipeDownsample() {
        Object recipe = recipeConfig;
        if (recipe instanceof qupath.ext.quiet.export.RenderedExportConfig rc) {
            if (rc.getTargetDpi() > 0) {
                // Estimate from the current image's pixel size, if available.
                var imageData = qupathRef != null ? qupathRef.getImageData() : null;
                if (imageData != null) {
                    var cal = imageData.getServer().getPixelCalibration();
                    if (cal != null && cal.hasPixelSizeMicrons()) {
                        return Math.max(1.0, rc.computeEffectiveDownsample(
                                cal.getAveragedPixelSizeMicrons()));
                    }
                }
            }
            return Math.max(1.0, rc.getDownsample());
        }
        if (recipe instanceof qupath.ext.quiet.export.RawExportConfig raw) {
            return Math.max(1.0, raw.getDownsample());
        }
        if (recipe instanceof qupath.ext.quiet.export.MaskExportConfig mc) {
            return Math.max(1.0, mc.getDownsample());
        }
        if (recipe instanceof qupath.ext.quiet.export.ObjectCropConfig occ) {
            return Math.max(1.0, occ.getDownsample());
        }
        return 1.0;
    }

    private void rebuildMetadataFieldList(List<String> keys) {
        var previouslySelected = new java.util.HashSet<>(getSelectedMetadataFields());
        if (previouslySelected.isEmpty()) {
            String saved = QuietPreferences.getPanelMetadataFields();
            if (saved != null && !saved.isBlank()) {
                for (String s : saved.split(",")) {
                    if (!s.isBlank()) {
                        previouslySelected.add(s.trim());
                    }
                }
            }
        }
        var items = FXCollections.<MetadataFieldItem>observableArrayList();
        for (String key : keys) {
            var item = new MetadataFieldItem(key, previouslySelected.contains(key));
            item.selectedProperty().addListener((o, a, b) -> captionEnabledUpdater.run());
            items.add(item);
        }
        metadataFieldsList.setItems(items);
        captionEnabledUpdater.run();
    }

    /**
     * Rebuild the output-format combo. Below the 100 MP cap the standard
     * formats are offered (filtered to the recipe category's allowed set);
     * at or above the cap only OME-TIFF (pyramid) is allowed.
     */
    private void rebuildFormatCombo(ExportCategory recipeCategory) {
        long pixels = computeFigurePixels();
        var allowed = new ArrayList<OutputFormat>();
        if (pixels >= SIZE_CAP_PIXELS) {
            allowed.add(OutputFormat.OME_TIFF_PYRAMID);
            formatGatingNotice.setVisible(true);
            formatGatingNotice.setManaged(true);
        } else {
            allowed.add(OutputFormat.PNG);
            allowed.add(OutputFormat.TIFF);
            if (allowsJpeg(recipeCategory)) {
                allowed.add(OutputFormat.JPEG);
            }
            if (allowsSvg(recipeCategory)) {
                allowed.add(OutputFormat.SVG);
            }
            allowed.add(OutputFormat.OME_TIFF);
            allowed.add(OutputFormat.OME_TIFF_PYRAMID);
            formatGatingNotice.setVisible(false);
            formatGatingNotice.setManaged(false);
        }
        OutputFormat previous = formatCombo.getValue();
        formatCombo.setItems(FXCollections.observableArrayList(allowed));
        if (previous != null && allowed.contains(previous)) {
            formatCombo.setValue(previous);
        } else {
            // Try restoring the saved format, else first allowed.
            OutputFormat saved = null;
            try {
                saved = OutputFormat.valueOf(QuietPreferences.getPanelFormat());
            } catch (IllegalArgumentException ignored) {
                // fall through
            }
            formatCombo.setValue(saved != null && allowed.contains(saved)
                    ? saved : allowed.get(0));
        }
    }

    /**
     * Whether the recipe category permits JPEG output (Mask and Raw forbid it).
     */
    private static boolean allowsJpeg(ExportCategory recipeCategory) {
        return recipeCategory != ExportCategory.MASK
                && recipeCategory != ExportCategory.RAW;
    }

    /**
     * Whether the recipe category permits SVG output (Mask forbids it).
     */
    private static boolean allowsSvg(ExportCategory recipeCategory) {
        return recipeCategory != ExportCategory.MASK;
    }

    /**
     * Recompute and display the composed-figure size and a rough file-size
     * estimate. Also re-gates the format combo across the 100 MP line.
     */
    private void updateSizeFeedback() {
        // Debounce lightly by deferring to the FX queue.
        Platform.runLater(this::doUpdateSizeFeedback);
    }

    private void doUpdateSizeFeedback() {
        PanelExportConfig probe;
        try {
            probe = buildProbeConfig();
        } catch (RuntimeException e) {
            return;
        }
        int maxCaptionLines = countCaptionLines();
        int[] cell = probe.resolveCellSize(estimatedCellWidth, estimatedCellHeight);
        long[] size = PanelComposer.computeFigureSize(probe,
                cell[0], cell[1], maxCaptionLines);
        double megapixels = (size[0] * size[1]) / 1_000_000.0;
        composedSizeLabel.setText(String.format(
                resources.getString("panel.step4.composedSize"),
                size[0], size[1], megapixels));

        long bytes = estimateBytes(formatCombo.getValue(), size[0], size[1],
                estimatedChannels);
        estimatedFileSizeLabel.setText(String.format(
                resources.getString("panel.step4.estimatedFileSize"),
                humanBytes(bytes))
                + " " + resources.getString("panel.step4.estimateDisclaimer"));

        updateGridSummary();
        // Re-gate the format combo as size crosses the cap.
        long pixels = size[0] * size[1];
        boolean overCap = pixels >= SIZE_CAP_PIXELS;
        boolean noticeShown = formatGatingNotice.isVisible();
        if (overCap != noticeShown) {
            rebuildFormatCombo(lastRecipeCategory);
        }

        // Refresh the interactive visual preview with the current settings.
        if (layoutPreview != null) {
            layoutPreview.updateLayout(probe, estimatedCellWidth,
                    estimatedCellHeight, maxCaptionLines);
        }
    }

    private ExportCategory lastRecipeCategory = ExportCategory.RENDERED;

    private void updateGridSummary() {
        int n = selectedEntries.size();
        int rows = rowsSpinner.getValue();
        int cols = colsSpinner.getValue();
        int capacity = rows * cols;
        if (capacity == n) {
            gridSummaryLabel.setText(String.format(
                    resources.getString("panel.step4.gridSummaryFits"),
                    n, rows, cols, capacity));
            gridSummaryLabel.setStyle("");
        } else if (capacity > n) {
            gridSummaryLabel.setText(String.format(
                    resources.getString("panel.step4.gridSummaryEmpty"),
                    n, rows, cols, capacity, capacity - n));
            gridSummaryLabel.setStyle("");
        } else {
            // Overflow: not every image will be placed. Amber-emphasise so the
            // problem is distinguishable by colour as well as by the text.
            gridSummaryLabel.setText(String.format(
                    resources.getString("panel.step4.gridSummaryOverflow"),
                    n, rows, cols, capacity, n - capacity));
            gridSummaryLabel.setStyle("-fx-text-fill: " + ThemeColors.WARNING + "; -fx-font-weight: bold;");
        }
    }

    private long computeFigurePixels() {
        long[] size = estimatedFigureSize();
        return size[0] * size[1];
    }

    /**
     * The estimated composed-figure dimensions {@code [width, height]} from
     * the current grid / gutter / caption settings and the scanned cell size.
     * Returns {@code [0, 0]} if the probe config cannot be built.
     */
    public long[] estimatedFigureSize() {
        PanelExportConfig probe;
        try {
            probe = buildProbeConfig();
        } catch (RuntimeException e) {
            return new long[] {0, 0};
        }
        int[] cell = probe.resolveCellSize(estimatedCellWidth, estimatedCellHeight);
        return PanelComposer.computeFigureSize(probe,
                cell[0], cell[1], countCaptionLines());
    }

    private int countCaptionLines() {
        int lines = showFilenameCheck.isSelected() ? 1 : 0;
        lines += getSelectedMetadataFields().size();
        return lines;
    }

    /**
     * A probe config with a temp output dir, used purely for the size
     * arithmetic so it does not require the real output directory.
     */
    private PanelExportConfig buildProbeConfig() {
        // A layout probe -- the preview and size readout need only the grid,
        // gutters, captions and background, not the recipe config. buildForLayout
        // skips the export-only requirements (recipe config / output directory).
        return panelBuilder().buildForLayout();
    }

    private PanelExportConfig.Builder panelBuilder() {
        var builder = new PanelExportConfig.Builder()
                .recipeCategory(lastRecipeCategory)
                .recipeConfig(recipeConfig)
                .rows(rowsSpinner.getValue())
                .cols(colsSpinner.getValue())
                .gutterX(gutterXSpinner.getValue())
                .gutterY(gutterYSpinner.getValue())
                .backgroundColor(toAwt(backgroundPicker.getValue()))
                .cellFitMode(cellFitCombo.getValue())
                .showFilenameCaption(showFilenameCheck.isSelected())
                .captionPosition(aboveRadio.isSelected()
                        ? PanelExportConfig.CaptionPosition.ABOVE
                        : PanelExportConfig.CaptionPosition.BELOW)
                .metadataFields(getSelectedMetadataFields())
                .captionFontSize(captionFontSizeSpinner.getValue())
                .captionColor(toAwt(captionColorPicker.getValue()))
                .format(formatCombo.getValue() != null
                        ? formatCombo.getValue() : OutputFormat.PNG)
                .filename(filenameField.getText())
                .panelLabelStyle(labelStyleCombo.getValue() != null
                        ? labelStyleCombo.getValue()
                        : PanelLabelRenderer.PanelLabelStyle.NONE)
                .panelLabelPosition(labelPositionCombo.getValue() != null
                        ? labelPositionCombo.getValue()
                        : ScaleBarRenderer.Position.UPPER_LEFT)
                .panelLabelFontSize(labelFontSizeSpinner.getValue())
                .panelLabelBold(labelBoldCheck.isSelected())
                .panelLabelColor(toAwt(labelColorPicker.getValue()))
                .fixedCellSize(fixedCellSizeCheck.isSelected())
                .cellWidth(cellWidthSpinner.getValue())
                .cellHeight(cellHeightSpinner.getValue())
                .matchScale(matchScaleCheck.isSelected())
                .scaleBarMode(scaleBarModeCombo.getValue())
                .scaleBarPosition(scaleBarPositionCombo.getValue())
                .scaleBarLengthMicrons(scaleBarLengthSpinner.getValue())
                .scaleBarColor(toAwt(scaleBarColorPicker.getValue()))
                .scaleBarFontSize(scaleBarFontSizeSpinner.getValue())
                .scaleBarBold(scaleBarBoldCheck.isSelected())
                .legendMode(legendModeCombo.getValue())
                .textBackground(textBackgroundCombo.getValue())
                .figureDpi(journalPane.figureDpi())
                .journal(journalPane.selection())
                .inset(buildInset());
        return builder;
    }

    /**
     * Build the final {@link PanelExportConfig} for export.
     *
     * @param recipeCategory the recipe category
     * @param recipeConfig   the recipe's single-image config object
     * @param outputDir      the composed-figure output directory
     * @return a validated panel export config
     */
    public PanelExportConfig buildConfig(ExportCategory recipeCategory,
                                         Object recipeConfig, File outputDir) {
        this.lastRecipeCategory = recipeCategory;
        return panelBuilder()
                .recipeCategory(recipeCategory)
                .recipeConfig(recipeConfig)
                .outputDirectory(outputDir)
                .build();
    }

    /**
     * Set the recipe category so format gating uses the right allowed-format
     * set. Called by the wizard when entering the layout step.
     */
    public void setRecipeCategory(ExportCategory category) {
        this.lastRecipeCategory = category;
        rebuildFormatCombo(category);
    }

    /** The output directory text, or null if blank. */
    public File getOutputDirectory() {
        String text = outputDirField.getText();
        if (text == null || text.isBlank()) {
            return null;
        }
        return new File(text);
    }

    public void setOutputDirectory(String path) {
        outputDirField.setText(path);
    }

    /** The currently selected output format. */
    public OutputFormat getFormat() {
        return formatCombo.getValue();
    }

    private List<String> getSelectedMetadataFields() {
        var list = new ArrayList<String>();
        if (metadataFieldsList != null) {
            for (var item : metadataFieldsList.getItems()) {
                if (item.isSelected()) {
                    list.add(item.getKey());
                }
            }
        }
        return list;
    }

    // ------------------------------------------------------------------
    // File-size estimation
    // ------------------------------------------------------------------

    /**
     * Estimate the output file size in bytes from per-format bytes-per-pixel
     * heuristics. A rough estimate only -- the real size depends on content.
     */
    private static long estimateBytes(OutputFormat format, long width, long height,
                                       int channels) {
        long pixels = width * height;
        double bytesPerPixel = switch (format == null ? OutputFormat.PNG : format) {
            case PNG -> 1.4;
            case TIFF -> 3.0;
            case JPEG -> 0.35;
            case SVG -> 1.5;
            case OME_TIFF -> 3.0;
            case OME_TIFF_PYRAMID -> 4.0;
        };
        return Math.round(pixels * bytesPerPixel);
    }

    private static String humanBytes(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024L * 1024) {
            return String.format("%.0f KB", bytes / 1024.0);
        }
        if (bytes < 1024L * 1024 * 1024) {
            return String.format("%.1f MB", bytes / (1024.0 * 1024));
        }
        return String.format("%.1f GB", bytes / (1024.0 * 1024 * 1024));
    }

    // ------------------------------------------------------------------
    // Colour helpers
    // ------------------------------------------------------------------

    private static Color parseColor(String hex, Color fallback) {
        try {
            return Color.web(hex);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static String toHex(Color c) {
        if (c == null) {
            return "#FFFFFF";
        }
        return String.format("#%02X%02X%02X",
                (int) Math.round(c.getRed() * 255),
                (int) Math.round(c.getGreen() * 255),
                (int) Math.round(c.getBlue() * 255));
    }

    private static java.awt.Color toAwt(Color c) {
        if (c == null) {
            return java.awt.Color.WHITE;
        }
        return new java.awt.Color(
                (float) c.getRed(), (float) c.getGreen(),
                (float) c.getBlue(), (float) c.getOpacity());
    }

    /**
     * A metadata field key with a checkbox selection state, for the captions
     * field list.
     */
    public static final class MetadataFieldItem {
        private final String key;
        private final BooleanProperty selected;

        MetadataFieldItem(String key, boolean selected) {
            this.key = key;
            this.selected = new SimpleBooleanProperty(selected);
        }

        public String getKey() {
            return key;
        }

        public boolean isSelected() {
            return selected.get();
        }

        public BooleanProperty selectedProperty() {
            return selected;
        }

        @Override
        public String toString() {
            return key;
        }
    }
}
