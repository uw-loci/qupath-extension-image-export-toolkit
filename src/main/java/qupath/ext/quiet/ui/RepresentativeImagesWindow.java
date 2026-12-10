package qupath.ext.quiet.ui;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.CheckBoxListCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import qupath.ext.quiet.export.ImageMeasurementSummary;
import qupath.ext.quiet.export.RepresentativeRanking;
import qupath.ext.quiet.export.RepresentativeRanking.ObjectType;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.projects.ProjectImageEntry;

/**
 * Non-modal window that ranks the images shown in the wizard's list by closeness to their
 * group's measurement means and ticks the closest ones in the wizard.
 */
class RepresentativeImagesWindow {

    private static final Logger logger = LoggerFactory.getLogger(RepresentativeImagesWindow.class);
    private static final ResourceBundle resources =
            ResourceBundle.getBundle("qupath.ext.quiet.ui.strings");

    /** Receives an applied suggestion. */
    interface ApplyHandler {
        /**
         * @param applied the ranking and the IDs to tick
         * @param replace true to untick every other image
         */
        void apply(RepresentativeRanking.Applied applied, boolean replace);
    }

    private final QuPathGUI qupath;
    private final List<ProjectImageEntry<BufferedImage>> entries;
    private final ApplyHandler handler;
    private final Stage stage;

    private final ComboBox<String> keyCombo = new ComboBox<>();
    private final ComboBox<ObjectType> typeCombo = new ComboBox<>();
    private final TextField measurementFilter = new TextField();
    private final ListView<String> measurementList = new ListView<>();
    private final javafx.collections.ObservableList<String> measurementNames =
            FXCollections.observableArrayList();
    private final FilteredList<String> filteredMeasurements = new FilteredList<>(measurementNames);
    private final Map<String, BooleanProperty> checked = new LinkedHashMap<>();
    private final TableView<RepresentativeRanking.Row> table = new TableView<>();
    private final Label notes = new Label();
    private final Label status = new Label();
    private final ProgressBar progress = new ProgressBar(0);
    private final Button readButton = new Button(resources.getString("representative.button.read"));
    private final Button cancelButton = new Button(resources.getString("representative.button.cancel"));
    private final Spinner<Integer> topSpinner = new Spinner<>(1, 1000, 1);
    private final ComboBox<String> modeCombo = new ComboBox<>();
    private final Button applyButton = new Button(resources.getString("representative.button.apply"));
    private final Button saveButton = new Button(resources.getString("representative.button.save"));

    private List<ImageMeasurementSummary> summaries = List.of();
    private RepresentativeRanking.Result result;
    private Task<List<ImageMeasurementSummary>> readTask;

    /**
     * @param owner   the wizard window
     * @param entries the images to rank (those shown in the wizard's list)
     * @param handler receives an applied suggestion
     */
    RepresentativeImagesWindow(QuPathGUI qupath, Window owner,
                               List<ProjectImageEntry<BufferedImage>> entries,
                               ApplyHandler handler) {
        this.qupath = qupath;
        this.entries = List.copyOf(entries);
        this.handler = handler;
        this.stage = new Stage();
        stage.initModality(Modality.NONE);
        stage.initOwner(owner);
        stage.setTitle(resources.getString("representative.window.title"));
        stage.setScene(new Scene(buildUI(), 1100, 720));
        stage.setOnHidden(e -> {
            if (readTask != null) {
                readTask.cancel();
            }
        });
    }

    /** Show the window and start reading the images' saved objects. */
    void show() {
        stage.show();
        startRead();
    }

    /** Bring the window to the front. */
    void toFront() {
        stage.setIconified(false);
        stage.toFront();
        stage.requestFocus();
    }

    boolean isShowing() {
        return stage.isShowing();
    }

    void close() {
        stage.close();
    }

    private VBox buildUI() {
        var disclaimer = new Label(resources.getString("representative.disclaimer"));
        disclaimer.setWrapText(true);
        disclaimer.setStyle("-fx-font-weight: bold;");

        // Grouping key and object type
        var keys = new TreeSet<String>();
        for (var entry : entries) {
            for (var e : metadataOf(entry).entrySet()) {
                if (e.getKey() != null) {
                    keys.add(e.getKey());
                }
            }
        }
        keyCombo.getItems().setAll(keys);
        if (!keys.isEmpty()) {
            keyCombo.getSelectionModel().selectFirst();
        }
        keyCombo.valueProperty().addListener((o, a, b) -> updateRanking());
        typeCombo.getItems().setAll(ObjectType.values());
        typeCombo.setConverter(new javafx.util.StringConverter<>() {
            @Override
            public String toString(ObjectType t) {
                return t == null ? "" : resources.getString(t == ObjectType.DETECTIONS
                        ? "representative.objectType.detections"
                        : "representative.objectType.annotations");
            }

            @Override
            public ObjectType fromString(String s) {
                return null;
            }
        });
        typeCombo.getSelectionModel().select(ObjectType.DETECTIONS);
        typeCombo.valueProperty().addListener((o, a, b) -> {
            rebuildMeasurements();
            updateRanking();
        });
        var chooseRow = new HBox(8,
                new Label(resources.getString("representative.label.groupKey")), keyCombo,
                new Label(resources.getString("representative.label.objectType")), typeCombo);
        chooseRow.setAlignment(Pos.CENTER_LEFT);

        // Measurements
        measurementFilter.setPromptText(resources.getString("representative.measurementFilter.prompt"));
        measurementFilter.textProperty().addListener((o, a, b) -> {
            String f = b == null ? "" : b.toLowerCase(Locale.ROOT).trim();
            filteredMeasurements.setPredicate(
                    n -> f.isEmpty() || n.toLowerCase(Locale.ROOT).contains(f));
        });
        measurementList.setItems(filteredMeasurements);
        measurementList.setCellFactory(lv -> new CheckBoxListCell<>(this::checkedProperty));
        measurementList.setPrefHeight(150);
        var measurementBox = new VBox(4,
                new Label(resources.getString("representative.label.measurements")),
                measurementFilter, measurementList);

        // Reading
        progress.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(progress, Priority.ALWAYS);
        readButton.setOnAction(e -> startRead());
        cancelButton.setOnAction(e -> {
            if (readTask != null) {
                readTask.cancel();
            }
        });
        cancelButton.setDisable(true);
        var readRow = new HBox(8, readButton, cancelButton, progress);
        readRow.setAlignment(Pos.CENTER_LEFT);
        status.setWrapText(true);
        notes.setWrapText(true);
        for (var label : List.of(disclaimer, status, notes)) {
            label.setMinHeight(Region.USE_PREF_SIZE);
        }
        notes.setStyle("-fx-text-fill: " + ThemeColors.MUTED + ";");

        // Table
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label(resources.getString("representative.note.chooseMeasurement")));
        VBox.setVgrow(table, Priority.ALWAYS);

        // Actions
        topSpinner.setEditable(true);
        topSpinner.setPrefWidth(80);
        topSpinner.valueProperty().addListener((o, a, b) -> table.refresh());
        modeCombo.getItems().setAll(resources.getString("representative.mode.replace"),
                resources.getString("representative.mode.add"));
        modeCombo.getSelectionModel().selectFirst();
        applyButton.setOnAction(e -> apply());
        saveButton.setOnAction(e -> save());
        var closeButton = new Button(resources.getString("representative.button.close"));
        closeButton.setOnAction(e -> stage.close());
        var spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        var actionRow = new HBox(8, new Label(resources.getString("representative.label.top")),
                topSpinner, new Label(resources.getString("representative.label.perGroup")),
                modeCombo, applyButton, spacer, saveButton, closeButton);
        actionRow.setAlignment(Pos.CENTER_LEFT);

        var root = new VBox(8, disclaimer, chooseRow, measurementBox, readRow, status, notes,
                table, actionRow);
        root.setPadding(new Insets(10));
        updateActions();
        return root;
    }

    private BooleanProperty checkedProperty(String name) {
        return checked.computeIfAbsent(name, n -> {
            var p = new SimpleBooleanProperty(false);
            p.addListener((o, a, b) -> updateRanking());
            return p;
        });
    }

    private static Map<String, String> metadataOf(ProjectImageEntry<BufferedImage> entry) {
        try {
            var meta = entry.getMetadata();
            return meta == null ? Map.of() : new LinkedHashMap<>(meta);
        } catch (Exception e) {
            return Map.of();
        }
    }

    /** Read every image's saved objects off the FX thread. */
    private void startRead() {
        if (readTask != null && readTask.isRunning()) {
            return;
        }
        var snapshot = new ArrayList<ProjectImageEntry<BufferedImage>>(entries);
        var metadata = new ArrayList<Map<String, String>>();
        for (var entry : snapshot) {
            metadata.add(metadataOf(entry));
        }
        summaries = List.of();
        result = null;
        updateTable();
        updateNotes();
        updateActions();
        readTask = new Task<>() {
            @Override
            protected List<ImageMeasurementSummary> call() {
                var list = new ArrayList<ImageMeasurementSummary>();
                int total = snapshot.size();
                for (int i = 0; i < total; i++) {
                    if (isCancelled()) {
                        return null;
                    }
                    var entry = snapshot.get(i);
                    updateMessage(String.format(resources.getString("representative.status.reading"),
                            i + 1, total, entry.getImageName()));
                    updateProgress(i, total);
                    list.add(ImageMeasurementSummary.read(entry, metadata.get(i)));
                }
                updateProgress(total, total);
                return list;
            }
        };
        status.textProperty().bind(readTask.messageProperty());
        progress.progressProperty().bind(readTask.progressProperty());
        setBusy(true);
        readTask.setOnSucceeded(e -> {
            finishRead();
            var list = readTask.getValue();
            if (list == null) {
                showCancelled();
                return;
            }
            summaries = list;
            long failed = list.stream().filter(s -> s.readError() != null).count();
            String text = String.format(resources.getString("representative.status.read"), list.size());
            if (failed > 0) {
                text += " " + String.format(resources.getString("representative.status.readFailed"), failed);
                list.stream().filter(s -> s.readError() != null).forEach(s ->
                        logger.warn("Could not read saved data of {}: {}", s.name(), s.readError()));
            }
            status.setText(text);
            rebuildMeasurements();
            updateRanking();
        });
        readTask.setOnCancelled(e -> {
            finishRead();
            showCancelled();
        });
        readTask.setOnFailed(e -> {
            finishRead();
            logger.error("Reading measurements failed", readTask.getException());
            status.setText(String.valueOf(readTask.getException()));
        });
        var thread = new Thread(readTask, "quiet-representative-read");
        thread.setDaemon(true);
        thread.start();
    }

    private void showCancelled() {
        double p = progress.getProgress();
        int done = p > 0 ? (int) Math.round(p * entries.size()) : 0;
        status.setText(String.format(resources.getString("representative.status.cancelled"),
                done, entries.size()));
        updateNotes();
    }

    private void finishRead() {
        status.textProperty().unbind();
        progress.progressProperty().unbind();
        setBusy(false);
    }

    private void setBusy(boolean busy) {
        readButton.setDisable(busy);
        cancelButton.setDisable(!busy);
        progress.setVisible(busy);
        if (stage.getScene() != null) {
            stage.getScene().setCursor(busy ? Cursor.WAIT : Cursor.DEFAULT);
        }
        updateActions();
    }

    /** Fill the measurement list with the chosen object type's measurement names. */
    private void rebuildMeasurements() {
        var type = typeCombo.getValue();
        var names = new LinkedHashSet<String>();
        for (var s : summaries) {
            names.addAll(s.forType(type).sums().keySet());
        }
        measurementNames.setAll(names);
    }

    private List<String> chosenMeasurements() {
        var chosen = new ArrayList<String>();
        var available = new HashSet<String>(measurementNames);
        for (var e : checked.entrySet()) {
            if (e.getValue().get() && available.contains(e.getKey())) {
                chosen.add(e.getKey());
            }
        }
        return chosen;
    }

    /** Recompute the ranking from the read values and the current choices. */
    private void updateRanking() {
        String key = keyCombo.getValue();
        var measurements = chosenMeasurements();
        if (summaries.isEmpty() || key == null || measurements.isEmpty()) {
            result = null;
        } else {
            result = RepresentativeRanking.rank(key, typeCombo.getValue(), measurements, summaries);
        }
        updateTable();
        updateNotes();
        updateActions();
    }

    private void updateTable() {
        table.getColumns().clear();
        if (result == null) {
            table.getItems().clear();
            return;
        }
        table.getColumns().add(textColumn("representative.col.group", r -> r.group()));
        table.getColumns().add(textColumn("representative.col.image", r -> r.name()));
        table.getColumns().add(textColumn("representative.col.objects",
                r -> r.objectCount() < 0 ? ""
                        : String.valueOf(r.objectCount())));
        var measurements = result.measurements();
        for (int j = 0; j < measurements.size(); j++) {
            final int k = j;
            table.getColumns().add(column(String.format(
                    resources.getString("representative.col.imageMean"), measurements.get(j)),
                    r -> number(r.imageMeans().get(k))));
            table.getColumns().add(column(String.format(
                    resources.getString("representative.col.groupMean"), measurements.get(j)),
                    r -> number(r.groupMeans().get(k))));
        }
        table.getColumns().add(textColumn("representative.col.distance", r -> number(r.distance())));
        table.getColumns().add(textColumn("representative.col.rank",
                r -> r.rank() > 0 ? String.valueOf(r.rank()) : ""));
        table.getColumns().add(textColumn("representative.col.suggested",
                r -> r.status() == RepresentativeRanking.Status.RANKED
                        && r.rank() <= topSpinner.getValue() ? "yes" : ""));
        var statusColumn = textColumn("representative.col.status", r -> r.statusText());
        statusColumn.setPrefWidth(330);
        table.getColumns().add(statusColumn);
        table.getItems().setAll(result.rows());
    }

    private TableColumn<RepresentativeRanking.Row, String> textColumn(
            String key, java.util.function.Function<RepresentativeRanking.Row, String> value) {
        return column(resources.getString(key), value);
    }

    private TableColumn<RepresentativeRanking.Row, String> column(
            String title, java.util.function.Function<RepresentativeRanking.Row, String> value) {
        var column = new TableColumn<RepresentativeRanking.Row, String>(title);
        column.setCellValueFactory(c -> new SimpleStringProperty(value.apply(c.getValue())));
        column.setSortable(false);
        return column;
    }

    /** A value to 5 significant digits, without trailing zeros; empty when absent. */
    private static String number(double v) {
        if (!Double.isFinite(v)) {
            return "";
        }
        return new java.math.BigDecimal(v).round(new java.math.MathContext(5))
                .stripTrailingZeros().toPlainString();
    }

    private void updateNotes() {
        var lines = new ArrayList<String>();
        lines.add(resources.getString("representative.note.savedData"));
        var open = openImageNames();
        if (!open.isEmpty()) {
            lines.add(String.format(resources.getString("representative.note.openImages"),
                    String.join(", ", open)));
        }
        if (keyCombo.getItems().isEmpty()) {
            lines.add(resources.getString("representative.note.noKeys"));
        }
        if (result != null) {
            lines.add(String.format(resources.getString("representative.note.rule"),
                    result.distanceRule()));
            if (!result.dropped().isEmpty() && !result.used().isEmpty()) {
                lines.add(String.format(resources.getString("representative.note.dropped"),
                        String.join(", ", result.dropped())));
            }
            if (!result.singleImageGroups().isEmpty()) {
                lines.add(String.format(resources.getString("representative.note.single"),
                        String.join(", ", result.singleImageGroups())));
            }
            long excluded = result.rows().stream().filter(r -> !r.isCandidate()).count();
            if (excluded > 0) {
                lines.add(String.format(resources.getString("representative.note.excluded"), excluded));
            }
        } else if (!summaries.isEmpty() && !keyCombo.getItems().isEmpty()) {
            lines.add(resources.getString("representative.note.chooseMeasurement"));
        }
        notes.setText(String.join("\n", lines));
    }

    /** Names of the images in the list that are open in a viewer. */
    private List<String> openImageNames() {
        var names = new ArrayList<String>();
        var project = qupath.getProject();
        if (project == null) {
            return names;
        }
        var ids = new HashSet<String>();
        for (var e : entries) {
            ids.add(e.getID());
        }
        for (var viewer : qupath.getAllViewers()) {
            var data = viewer.getImageData();
            if (data == null) {
                continue;
            }
            var entry = project.getEntry(data);
            if (entry != null && ids.contains(entry.getID()) && !names.contains(entry.getImageName())) {
                names.add(entry.getImageName());
            }
        }
        return names;
    }

    private void updateActions() {
        boolean busy = readTask != null && readTask.isRunning();
        boolean ready = result != null && !busy;
        applyButton.setDisable(!ready);
        saveButton.setDisable(!ready);
    }

    private void apply() {
        if (result == null) {
            return;
        }
        int n = topSpinner.getValue();
        var ids = result.topIds(n);
        if (ids.isEmpty()) {
            status.setText(resources.getString("representative.status.nothingToApply"));
            return;
        }
        boolean replace = modeCombo.getSelectionModel().getSelectedIndex() == 0;
        handler.apply(new RepresentativeRanking.Applied(result, n, new LinkedHashSet<>(ids)), replace);
        status.setText(String.format(resources.getString("representative.status.applied"),
                ids.size(), n));
    }

    private void save() {
        if (result == null) {
            return;
        }
        var chooser = new FileChooser();
        chooser.setTitle(resources.getString("representative.save.title"));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
        chooser.setInitialFileName(RepresentativeRanking.FILE_NAME);
        File file = chooser.showSaveDialog(stage);
        if (file == null) {
            return;
        }
        Set<String> top = new LinkedHashSet<>(result.topIds(topSpinner.getValue()));
        try {
            RepresentativeRanking.write(file, result, top, null);
            status.setText(String.format(resources.getString("representative.save.done"),
                    file.getAbsolutePath()));
        } catch (Exception e) {
            logger.error("Could not save the ranking table", e);
            status.setText(String.format(resources.getString("representative.save.failed"),
                    e.getMessage()));
        }
    }
}
