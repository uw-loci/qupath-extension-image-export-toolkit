package qupath.ext.quiet.ui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import javafx.util.StringConverter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import qupath.ext.quiet.journal.JournalCatalog;
import qupath.ext.quiet.journal.JournalRules;
import qupath.ext.quiet.journal.JournalSelection;
import qupath.ext.quiet.preferences.QuietPreferences;
import qupath.lib.gui.QuPathGUI;

/**
 * Controls that choose a journal's figure rules for the Panel / Montage check.
 * Advanced mode only; with no journal chosen the check is off.
 */
class JournalFigurePane extends VBox {

    private static final Logger logger = LoggerFactory.getLogger(JournalFigurePane.class);
    private static final ResourceBundle resources =
            ResourceBundle.getBundle("qupath.ext.quiet.ui.strings");

    /** Value of the journal combo meaning no journal. */
    private static final String NONE = "";

    private final List<JournalRules> journals = new ArrayList<>();
    private final ComboBox<String> journalCombo = new ComboBox<>();
    private final ComboBox<String> columnCombo = new ComboBox<>();
    private final Spinner<Integer> dpiSpinner = new Spinner<>(
            new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 2400, 0, 50));
    private final Hyperlink link = new Hyperlink();
    private final Label accessedLabel = new Label();
    private final Label changeLabel = new Label(resources.getString("panel.step4.journalChange"));
    private final Label notStatedLabel = new Label();
    private final Label customNote = new Label(resources.getString("panel.step4.journalCustomNote"));
    private final TextField column1Field = new TextField();
    private final TextField column2Field = new TextField();
    private final TextField maxHeightField = new TextField();
    private final TextField minFontField = new TextField();
    private final TextField minDpiField = new TextField();
    private final List<Label> columnLabels = new ArrayList<>();
    private final GridPane grid = new GridPane();
    private final VBox customBox = new VBox(4);
    private final VBox linkBox = new VBox(2);

    private Runnable onChange = () -> { };
    private boolean simple = true;
    private boolean updating;

    JournalFigurePane() {
        super(6);
        setPadding(new Insets(5));
        try {
            journals.addAll(JournalCatalog.load());
        } catch (IOException e) {
            logger.error("Could not load the journal rules: {}", e.getMessage(), e);
        }
        buildControls();
        restore();
        refresh();
    }

    private void buildControls() {
        var note = new Label(resources.getString("panel.step4.journalNote"));
        note.setWrapText(true);
        note.setStyle("-fx-text-fill: " + ThemeColors.MUTED + ";");

        var ids = new ArrayList<String>();
        ids.add(NONE);
        journals.forEach(j -> ids.add(j.id()));
        ids.add(JournalCatalog.CUSTOM_ID);
        journalCombo.setItems(FXCollections.observableArrayList(ids));
        journalCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(String id) {
                if (id == null || id.isEmpty()) {
                    return resources.getString("panel.step4.journalNone");
                }
                var rules = find(id);
                return rules != null ? rules.name() : "Custom";
            }

            @Override
            public String fromString(String s) {
                return NONE;
            }
        });
        journalCombo.setTooltip(tip("tooltip.panel.journal"));
        columnCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(String id) {
                var rules = currentRules();
                if (rules == null || id == null) {
                    return "";
                }
                for (var c : rules.columns()) {
                    if (c.id().equals(id)) {
                        return c.label();
                    }
                }
                return id;
            }

            @Override
            public String fromString(String s) {
                return s;
            }
        });
        dpiSpinner.setEditable(true);
        dpiSpinner.setPrefWidth(90);
        dpiSpinner.setTooltip(tip("tooltip.panel.figureDpi"));
        dpiSpinner.focusedProperty().addListener((o, was, focused) -> {
            if (!focused) {
                commit(dpiSpinner);
            }
        });
        var dpiNote = new Label(resources.getString("panel.step4.journalDpiNote"));
        dpiNote.setWrapText(true);
        dpiNote.setStyle("-fx-text-fill: " + ThemeColors.MUTED + ";");

        grid.setHgap(8);
        grid.setVgap(6);
        grid.add(new Label(resources.getString("panel.step4.journalLabel")), 0, 0);
        grid.add(journalCombo, 1, 0);
        var columnLabel = new Label(resources.getString("panel.step4.journalColumnLabel"));
        columnLabels.add(columnLabel);
        grid.add(columnLabel, 0, 1);
        grid.add(columnCombo, 1, 1);
        grid.add(new Label(resources.getString("panel.step4.journalDpiLabel")), 0, 2);
        grid.add(dpiSpinner, 1, 2);

        link.setOnAction(e -> {
            if (link.getUserData() instanceof String url) {
                QuPathGUI.openInBrowser(url);
            }
        });
        link.setWrapText(true);
        accessedLabel.setWrapText(true);
        changeLabel.setWrapText(true);
        changeLabel.setStyle("-fx-text-fill: " + ThemeColors.MUTED + ";");
        notStatedLabel.setWrapText(true);
        linkBox.getChildren().addAll(
                new Label(resources.getString("panel.step4.journalLinkLabel")), link,
                accessedLabel, changeLabel, notStatedLabel);

        var customGrid = new GridPane();
        customGrid.setHgap(8);
        customGrid.setVgap(4);
        addCustomRow(customGrid, 0, "panel.step4.journalCustom.column1", column1Field);
        addCustomRow(customGrid, 1, "panel.step4.journalCustom.column2", column2Field);
        addCustomRow(customGrid, 2, "panel.step4.journalCustom.maxHeight", maxHeightField);
        addCustomRow(customGrid, 3, "panel.step4.journalCustom.minFont", minFontField);
        addCustomRow(customGrid, 4, "panel.step4.journalCustom.minDpi", minDpiField);
        customNote.setWrapText(true);
        customBox.getChildren().addAll(customNote, customGrid);

        journalCombo.valueProperty().addListener((o, a, b) -> {
            if (!updating) {
                refresh();
                onChange.run();
            }
        });
        columnCombo.valueProperty().addListener((o, a, b) -> {
            if (!updating) {
                refresh();
                onChange.run();
            }
        });
        dpiSpinner.valueProperty().addListener((o, a, b) -> onChange.run());
        for (var f : List.of(column1Field, column2Field, maxHeightField, minFontField,
                minDpiField)) {
            f.textProperty().addListener((o, a, b) -> {
                refresh();
                onChange.run();
            });
        }
        getChildren().addAll(note, grid, dpiNote, customBox, linkBox);
    }

    private void addCustomRow(GridPane g, int row, String key, TextField field) {
        field.setPrefColumnCount(6);
        g.add(new Label(resources.getString(key)), 0, row);
        g.add(field, 1, row);
    }

    private static Tooltip tip(String key) {
        var tip = new Tooltip(resources.getString(key));
        tip.setWrapText(true);
        tip.setMaxWidth(400);
        tip.setShowDuration(Duration.seconds(30));
        return tip;
    }

    private static void commit(Spinner<Integer> spinner) {
        String text = spinner.getEditor().getText();
        var factory = spinner.getValueFactory();
        try {
            factory.setValue(factory.getConverter().fromString(text));
        } catch (RuntimeException e) {
            spinner.getEditor().setText(factory.getConverter().toString(factory.getValue()));
        }
    }

    /** The shipped journal with the id, or null. */
    private JournalRules find(String id) {
        for (var j : journals) {
            if (j.id().equals(id)) {
                return j;
            }
        }
        return null;
    }

    private boolean isCustom() {
        return JournalCatalog.CUSTOM_ID.equals(journalCombo.getValue());
    }

    /** The rules of the chosen journal, Custom from the typed values, or null for None. */
    private JournalRules currentRules() {
        String id = journalCombo.getValue();
        if (id == null || id.isEmpty()) {
            return null;
        }
        if (JournalCatalog.CUSTOM_ID.equals(id)) {
            return JournalCatalog.custom(parse(column1Field), parse(column2Field),
                    parse(maxHeightField), parse(minFontField), parse(minDpiField));
        }
        return find(id);
    }

    /** A positive number typed in the field, or null if empty or not a number. */
    private static Double parse(TextField field) {
        String text = field.getText();
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            double v = Double.parseDouble(text.trim().replace(',', '.'));
            return v > 0 && Double.isFinite(v) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Update which controls show for the chosen journal. */
    private void refresh() {
        updating = true;
        try {
            var rules = currentRules();
            boolean has = rules != null && !simple;
            var column = rules == null ? null : rules.column(columnCombo.getValue());
            if (rules != null) {
                var ids = new ArrayList<String>();
                rules.columns().forEach(c -> ids.add(c.id()));
                if (!ids.equals(columnCombo.getItems())) {
                    columnCombo.setItems(FXCollections.observableArrayList(ids));
                }
                if (column != null && !column.id().equals(columnCombo.getValue())) {
                    columnCombo.setValue(column.id());
                }
            }
            boolean severalColumns = rules != null && rules.columns().size() > 1;
            columnCombo.setVisible(severalColumns);
            columnCombo.setManaged(severalColumns);
            columnLabels.forEach(l -> {
                l.setVisible(severalColumns);
                l.setManaged(severalColumns);
            });
            show(customBox, has && isCustom());
            show(linkBox, has);
            if (has) {
                boolean url = rules.url() != null;
                link.setVisible(url);
                link.setManaged(url);
                link.setText(rules.url());
                link.setUserData(rules.url());
                accessedLabel.setText(rules.accessed() == null ? ""
                        : String.format(resources.getString("panel.step4.journalAccessed"),
                                rules.accessed()));
                accessedLabel.setVisible(rules.accessed() != null);
                accessedLabel.setManaged(rules.accessed() != null);
                var missing = rules.notStated(column);
                notStatedLabel.setText(missing.isEmpty() ? "" : String.format(
                        resources.getString("panel.step4.journalNotStated"),
                        String.join(", ", missing)));
                show(notStatedLabel, !missing.isEmpty());
            }
        } finally {
            updating = false;
        }
    }

    private static void show(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    private void restore() {
        updating = true;
        try {
            String id = QuietPreferences.getPanelJournal();
            boolean known = id.isEmpty() || JournalCatalog.CUSTOM_ID.equals(id) || find(id) != null;
            journalCombo.setValue(known ? id : NONE);
            columnCombo.setValue(QuietPreferences.getPanelJournalColumn());
            dpiSpinner.getValueFactory().setValue(QuietPreferences.getPanelFigureDpi());
            column1Field.setText(QuietPreferences.getPanelCustomJournalColumn1());
            column2Field.setText(QuietPreferences.getPanelCustomJournalColumn2());
            maxHeightField.setText(QuietPreferences.getPanelCustomJournalMaxHeight());
            minFontField.setText(QuietPreferences.getPanelCustomJournalMinFont());
            minDpiField.setText(QuietPreferences.getPanelCustomJournalMinDpi());
        } finally {
            updating = false;
        }
    }

    /** Save the choices as preferences. */
    void save() {
        QuietPreferences.setPanelJournal(journalCombo.getValue());
        QuietPreferences.setPanelJournalColumn(columnCombo.getValue());
        QuietPreferences.setPanelFigureDpi(dpiSpinner.getValue() == null ? 0 : dpiSpinner.getValue());
        QuietPreferences.setPanelCustomJournalColumn1(column1Field.getText());
        QuietPreferences.setPanelCustomJournalColumn2(column2Field.getText());
        QuietPreferences.setPanelCustomJournalMaxHeight(maxHeightField.getText());
        QuietPreferences.setPanelCustomJournalMinFont(minFontField.getText());
        QuietPreferences.setPanelCustomJournalMinDpi(minDpiField.getText());
    }

    /** True in Simple mode, where the check is off. */
    boolean isSimple() {
        return simple;
    }

    /** Called whenever a choice changes. */
    void setOnChange(Runnable listener) {
        this.onChange = listener;
    }

    /** Switch between Simple mode (the check is off) and Advanced mode. */
    void setSimpleMode(boolean simpleMode) {
        this.simple = simpleMode;
        refresh();
        onChange.run();
    }

    /** The journal check to apply, or null when none is chosen or in Simple mode. */
    JournalSelection selection() {
        var rules = simple ? null : currentRules();
        return rules == null ? null : new JournalSelection(rules, columnCombo.getValue());
    }

    /** The figure resolution for the check; 0 when no journal check applies or none is set. */
    int figureDpi() {
        return selection() == null || dpiSpinner.getValue() == null ? 0 : dpiSpinner.getValue();
    }
}
