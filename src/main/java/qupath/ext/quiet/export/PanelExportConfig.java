package qupath.ext.quiet.export;

import java.awt.Color;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import qupath.ext.quiet.journal.JournalSelection;
import qupath.lib.common.GeneralTools;

/**
 * Immutable configuration for a panel / montage export.
 * <p>
 * A panel export applies one single-image export <em>recipe</em> to every
 * selected image and composes the rendered results into a single
 * rows-by-columns figure with gutters, an optional per-cell caption, and a
 * chosen background colour.
 * <p>
 * The recipe is carried as the recipe {@link ExportCategory} plus that
 * category's existing {@code *ExportConfig} object ({@code RenderedExportConfig},
 * {@code RawExportConfig}, {@code MaskExportConfig} or {@code ObjectCropConfig}).
 * The recipe config's own output format / directory are ignored -- the panel
 * owns the single composed-figure output.
 */
public class PanelExportConfig {

    /** Where the per-image caption text band sits relative to the cell. */
    public enum CaptionPosition {
        ABOVE,
        BELOW
    }

    /** Where the montage draws scale bars, after each image is fitted into its cell. */
    public enum ScaleBarMode {
        NONE("None"),
        EVERY_CELL("Every cell"),
        LAST_CELL("Last cell only");

        private final String displayName;

        ScaleBarMode(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    /** Where a Rendered recipe's legends go: channel and object legend, color scale bar. */
    public enum LegendMode {
        EVERY_CELL("Every cell"),
        RIGHT("Once, right of the panel"),
        BELOW("Once, below the panel"),
        NONE("None");

        private final String displayName;

        LegendMode(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        /** True for the modes that draw one legend beside the grid. */
        public boolean isOnce() {
            return this == RIGHT || this == BELOW;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    private final ExportCategory recipeCategory;
    private final Object recipeConfig;
    private final int rows;
    private final int cols;
    private final int gutterX;
    private final int gutterY;
    private final Color backgroundColor;
    private final CellFitMode cellFitMode;
    private final boolean showFilenameCaption;
    private final CaptionPosition captionPosition;
    private final List<String> metadataFields;
    private final int captionFontSize;
    private final Color captionColor;
    private final OutputFormat format;
    private final File outputDirectory;
    private final String filename;
    private final PanelLabelRenderer.PanelLabelStyle panelLabelStyle;
    private final ScaleBarRenderer.Position panelLabelPosition;
    private final int panelLabelFontSize;
    private final boolean panelLabelBold;
    private final Color panelLabelColor;
    private final boolean fixedCellSize;
    private final int cellWidth;
    private final int cellHeight;
    private final boolean matchScale;
    private final ScaleBarMode scaleBarMode;
    private final ScaleBarRenderer.Position scaleBarPosition;
    private final double scaleBarLengthMicrons;
    private final Color scaleBarColor;
    private final int scaleBarFontSize;
    private final boolean scaleBarBold;
    private final LegendMode legendMode;
    private final TextBackground textBackground;
    private final int figureDpi;
    private final JournalSelection journal;
    private final PanelInset inset;

    private PanelExportConfig(Builder b) {
        this.recipeCategory = b.recipeCategory;
        this.recipeConfig = b.recipeConfig;
        this.rows = b.rows;
        this.cols = b.cols;
        this.gutterX = b.gutterX;
        this.gutterY = b.gutterY;
        this.backgroundColor = b.backgroundColor;
        this.cellFitMode = b.cellFitMode;
        this.showFilenameCaption = b.showFilenameCaption;
        this.captionPosition = b.captionPosition;
        this.metadataFields = b.metadataFields == null
                ? List.of() : List.copyOf(b.metadataFields);
        this.captionFontSize = b.captionFontSize;
        this.captionColor = b.captionColor;
        this.format = b.format;
        this.outputDirectory = b.outputDirectory;
        this.filename = b.filename;
        this.panelLabelStyle = b.panelLabelStyle;
        this.panelLabelPosition = b.panelLabelPosition;
        this.panelLabelFontSize = b.panelLabelFontSize;
        this.panelLabelBold = b.panelLabelBold;
        this.panelLabelColor = b.panelLabelColor;
        this.fixedCellSize = b.fixedCellSize;
        this.cellWidth = b.cellWidth;
        this.cellHeight = b.cellHeight;
        this.matchScale = b.matchScale;
        this.scaleBarMode = b.scaleBarMode;
        this.scaleBarPosition = b.scaleBarPosition;
        this.scaleBarLengthMicrons = b.scaleBarLengthMicrons;
        this.scaleBarColor = b.scaleBarColor;
        this.scaleBarFontSize = b.scaleBarFontSize;
        this.scaleBarBold = b.scaleBarBold;
        this.legendMode = b.legendMode;
        this.textBackground = b.textBackground;
        this.figureDpi = b.figureDpi;
        this.journal = b.journal;
        this.inset = b.inset;
    }

    public ExportCategory getRecipeCategory() {
        return recipeCategory;
    }

    /**
     * The recipe's single-image config object. Cast to the type matching
     * {@link #getRecipeCategory()}.
     */
    public Object getRecipeConfig() {
        return recipeConfig;
    }

    public int getRows() {
        return rows;
    }

    public int getCols() {
        return cols;
    }

    public int getGutterX() {
        return gutterX;
    }

    public int getGutterY() {
        return gutterY;
    }

    public Color getBackgroundColor() {
        return backgroundColor;
    }

    public CellFitMode getCellFitMode() {
        return cellFitMode;
    }

    public boolean isShowFilenameCaption() {
        return showFilenameCaption;
    }

    public CaptionPosition getCaptionPosition() {
        return captionPosition;
    }

    /** Metadata field keys drawn as caption lines (never {@code null}). */
    public List<String> getMetadataFields() {
        return metadataFields;
    }

    public int getCaptionFontSize() {
        return captionFontSize;
    }

    public Color getCaptionColor() {
        return captionColor;
    }

    public OutputFormat getFormat() {
        return format;
    }

    public File getOutputDirectory() {
        return outputDirectory;
    }

    /** The composed-figure base filename (without extension). */
    public String getFilename() {
        return filename;
    }

    /**
     * Whether any caption content is configured (filename line or >=1
     * metadata field).
     */
    public boolean hasCaption() {
        return showFilenameCaption || !metadataFields.isEmpty();
    }

    public PanelLabelRenderer.PanelLabelStyle getPanelLabelStyle() {
        return panelLabelStyle;
    }

    public ScaleBarRenderer.Position getPanelLabelPosition() {
        return panelLabelPosition;
    }

    /** Label font size in pixels; {@code 0} means auto-compute from cell size. */
    public int getPanelLabelFontSize() {
        return panelLabelFontSize;
    }

    public boolean isPanelLabelBold() {
        return panelLabelBold;
    }

    public Color getPanelLabelColor() {
        return panelLabelColor;
    }

    /** True if every cell is {@link #getCellWidth()} x {@link #getCellHeight()}; false if cells take the largest image's size. */
    public boolean isFixedCellSize() {
        return fixedCellSize;
    }

    public int getCellWidth() {
        return cellWidth;
    }

    public int getCellHeight() {
        return cellHeight;
    }

    /**
     * The cell size used for a batch of rendered images.
     *
     * @return {width, height}: the fixed size, or the largest rendered image
     */
    public int[] resolveCellSize(int largestWidth, int largestHeight) {
        return fixedCellSize
                ? new int[] {cellWidth, cellHeight}
                : new int[] {Math.max(1, largestWidth), Math.max(1, largestHeight)};
    }

    /** True if every image is drawn at one microns-per-pixel. */
    public boolean isMatchScale() {
        return matchScale;
    }

    public ScaleBarMode getScaleBarMode() {
        return scaleBarMode;
    }

    public boolean hasScaleBar() {
        return scaleBarMode != null && scaleBarMode != ScaleBarMode.NONE;
    }

    public ScaleBarRenderer.Position getScaleBarPosition() {
        return scaleBarPosition;
    }

    /** Scale bar length in microns; {@code 0} means pick one from the cell width. */
    public double getScaleBarLengthMicrons() {
        return scaleBarLengthMicrons;
    }

    public Color getScaleBarColor() {
        return scaleBarColor;
    }

    /** Scale bar font size in pixels; {@code 0} means auto-compute from cell size. */
    public int getScaleBarFontSize() {
        return scaleBarFontSize;
    }

    public boolean isScaleBarBold() {
        return scaleBarBold;
    }

    /** Whether per-cell labels (A,B,C / a,b,c / 1,2,3) should be drawn. */
    /** Where a Rendered recipe's legends go. */
    public LegendMode getLegendMode() {
        return legendMode;
    }

    /** How the panel letters and the montage's scale bars are kept readable. */
    public TextBackground getTextBackground() {
        return textBackground;
    }

    /** The resolution the figure is meant to be printed at; 0 means not set. */
    public int getFigureDpi() {
        return figureDpi;
    }

    /** The journal rules the figure is checked against, or null for none. */
    public JournalSelection getJournal() {
        return journal;
    }

    /** The inset drawn in every cell; {@link PanelInset#OFF} by default. */
    public PanelInset getInset() {
        return inset;
    }

    public boolean hasPanelLabel() {
        return panelLabelStyle != null
                && panelLabelStyle != PanelLabelRenderer.PanelLabelStyle.NONE;
    }

    /**
     * Build the sanitized output filename for the composed figure, including
     * the format extension. Uses {@link GeneralTools#stripInvalidFilenameChars}
     * plus a Windows reserved-name guard.
     */
    public String buildOutputFilename() {
        String base = GeneralTools.stripInvalidFilenameChars(filename);
        if (base == null || base.isBlank()) {
            base = "panel_figure";
        }
        if (isWindowsReservedName(base)) {
            base = base + "_figure";
        }
        return base + "." + format.getExtension();
    }

    /**
     * Returns true if {@code name} (case-insensitive, extension ignored)
     * matches a Windows reserved device name.
     */
    static boolean isWindowsReservedName(String name) {
        if (name == null) {
            return false;
        }
        String stem = name;
        int dot = stem.indexOf('.');
        if (dot >= 0) {
            stem = stem.substring(0, dot);
        }
        stem = stem.trim().toUpperCase(Locale.ROOT);
        if (stem.equals("CON") || stem.equals("PRN") || stem.equals("AUX")
                || stem.equals("NUL")) {
            return true;
        }
        for (int i = 1; i <= 9; i++) {
            if (stem.equals("COM" + i) || stem.equals("LPT" + i)) {
                return true;
            }
        }
        return false;
    }

    /** A builder holding every setting of this configuration. */
    public Builder toBuilder() {
        return new Builder()
                .recipeCategory(recipeCategory)
                .recipeConfig(recipeConfig)
                .rows(rows)
                .cols(cols)
                .gutterX(gutterX)
                .gutterY(gutterY)
                .backgroundColor(backgroundColor)
                .cellFitMode(cellFitMode)
                .showFilenameCaption(showFilenameCaption)
                .captionPosition(captionPosition)
                .metadataFields(metadataFields)
                .captionFontSize(captionFontSize)
                .captionColor(captionColor)
                .format(format)
                .outputDirectory(outputDirectory)
                .filename(filename)
                .panelLabelStyle(panelLabelStyle)
                .panelLabelPosition(panelLabelPosition)
                .panelLabelFontSize(panelLabelFontSize)
                .panelLabelBold(panelLabelBold)
                .panelLabelColor(panelLabelColor)
                .fixedCellSize(fixedCellSize)
                .cellWidth(cellWidth)
                .cellHeight(cellHeight)
                .matchScale(matchScale)
                .scaleBarMode(scaleBarMode)
                .scaleBarPosition(scaleBarPosition)
                .scaleBarLengthMicrons(scaleBarLengthMicrons)
                .scaleBarColor(scaleBarColor)
                .scaleBarFontSize(scaleBarFontSize)
                .scaleBarBold(scaleBarBold)
                .legendMode(legendMode)
                .textBackground(textBackground)
                .figureDpi(figureDpi)
                .journal(journal)
                .inset(inset);
    }

    /**
     * Builder for {@link PanelExportConfig}.
     */
    public static class Builder {

        private ExportCategory recipeCategory = ExportCategory.RENDERED;
        private Object recipeConfig;
        private int rows = 2;
        private int cols = 2;
        private int gutterX = 10;
        private int gutterY = 10;
        private Color backgroundColor = Color.WHITE;
        private CellFitMode cellFitMode = CellFitMode.FIT_LETTERBOX;
        private boolean showFilenameCaption = false;
        private CaptionPosition captionPosition = CaptionPosition.BELOW;
        private List<String> metadataFields = new ArrayList<>();
        private int captionFontSize = 14;
        private Color captionColor = Color.BLACK;
        private OutputFormat format = OutputFormat.PNG;
        private File outputDirectory;
        private String filename = "panel_figure";
        private PanelLabelRenderer.PanelLabelStyle panelLabelStyle =
                PanelLabelRenderer.PanelLabelStyle.NONE;
        private ScaleBarRenderer.Position panelLabelPosition =
                ScaleBarRenderer.Position.UPPER_LEFT;
        private int panelLabelFontSize = 0;
        private boolean panelLabelBold = true;
        private Color panelLabelColor = Color.WHITE;
        private boolean fixedCellSize = false;
        private int cellWidth = 800;
        private int cellHeight = 800;
        private boolean matchScale = false;
        private ScaleBarMode scaleBarMode = ScaleBarMode.NONE;
        private ScaleBarRenderer.Position scaleBarPosition = ScaleBarRenderer.Position.LOWER_RIGHT;
        private double scaleBarLengthMicrons = 0;
        private Color scaleBarColor = Color.WHITE;
        private int scaleBarFontSize = 0;
        private boolean scaleBarBold = true;
        private LegendMode legendMode = LegendMode.RIGHT;
        private TextBackground textBackground = TextBackground.AUTO;
        private int figureDpi = 0;
        private JournalSelection journal;
        private PanelInset inset = PanelInset.OFF;

        /** The inset drawn in every cell; null for none. */
        public Builder inset(PanelInset inset) {
            this.inset = inset != null ? inset : PanelInset.OFF;
            return this;
        }

        public Builder recipeCategory(ExportCategory c) {
            this.recipeCategory = c;
            return this;
        }

        public Builder recipeConfig(Object config) {
            this.recipeConfig = config;
            return this;
        }

        public Builder rows(int r) {
            this.rows = r;
            return this;
        }

        public Builder cols(int c) {
            this.cols = c;
            return this;
        }

        public Builder gutterX(int g) {
            this.gutterX = g;
            return this;
        }

        public Builder gutterY(int g) {
            this.gutterY = g;
            return this;
        }

        public Builder backgroundColor(Color c) {
            this.backgroundColor = c;
            return this;
        }

        public Builder cellFitMode(CellFitMode m) {
            this.cellFitMode = m;
            return this;
        }

        public Builder showFilenameCaption(boolean b) {
            this.showFilenameCaption = b;
            return this;
        }

        public Builder captionPosition(CaptionPosition p) {
            this.captionPosition = p;
            return this;
        }

        public Builder metadataFields(List<String> fields) {
            this.metadataFields = fields;
            return this;
        }

        public Builder captionFontSize(int size) {
            this.captionFontSize = size;
            return this;
        }

        public Builder captionColor(Color c) {
            this.captionColor = c;
            return this;
        }

        public Builder format(OutputFormat f) {
            this.format = f;
            return this;
        }

        public Builder outputDirectory(File dir) {
            this.outputDirectory = dir;
            return this;
        }

        public Builder filename(String name) {
            this.filename = name;
            return this;
        }

        public Builder panelLabelStyle(PanelLabelRenderer.PanelLabelStyle s) {
            this.panelLabelStyle = s;
            return this;
        }

        public Builder panelLabelPosition(ScaleBarRenderer.Position p) {
            this.panelLabelPosition = p;
            return this;
        }

        public Builder panelLabelFontSize(int size) {
            this.panelLabelFontSize = size;
            return this;
        }

        public Builder panelLabelBold(boolean bold) {
            this.panelLabelBold = bold;
            return this;
        }

        public Builder panelLabelColor(Color c) {
            this.panelLabelColor = c;
            return this;
        }

        public Builder fixedCellSize(boolean fixed) {
            this.fixedCellSize = fixed;
            return this;
        }

        public Builder cellWidth(int w) {
            this.cellWidth = w;
            return this;
        }

        public Builder cellHeight(int h) {
            this.cellHeight = h;
            return this;
        }

        public Builder matchScale(boolean match) {
            this.matchScale = match;
            return this;
        }

        public Builder scaleBarMode(ScaleBarMode mode) {
            this.scaleBarMode = mode;
            return this;
        }

        public Builder scaleBarPosition(ScaleBarRenderer.Position p) {
            this.scaleBarPosition = p;
            return this;
        }

        public Builder scaleBarLengthMicrons(double microns) {
            this.scaleBarLengthMicrons = microns;
            return this;
        }

        public Builder scaleBarColor(Color c) {
            this.scaleBarColor = c;
            return this;
        }

        public Builder scaleBarFontSize(int size) {
            this.scaleBarFontSize = size;
            return this;
        }

        public Builder scaleBarBold(boolean bold) {
            this.scaleBarBold = bold;
            return this;
        }

        public Builder legendMode(LegendMode mode) {
            this.legendMode = mode;
            return this;
        }

        public Builder figureDpi(int dpi) {
            this.figureDpi = Math.max(0, dpi);
            return this;
        }

        public Builder journal(JournalSelection selection) {
            this.journal = selection;
            return this;
        }

        public Builder textBackground(TextBackground background) {
            this.textBackground = background;
            return this;
        }

        /**
         * Build the panel export configuration, validating and clamping fields.
         *
         * @return a new PanelExportConfig
         * @throws IllegalArgumentException if a required field is missing
         */
        public PanelExportConfig build() {
            if (outputDirectory == null) {
                throw new IllegalArgumentException("Output directory is required");
            }
            if (recipeCategory == null) {
                throw new IllegalArgumentException("Recipe category is required");
            }
            if (recipeCategory == ExportCategory.TILED
                    || recipeCategory == ExportCategory.PANEL) {
                throw new IllegalArgumentException(
                        "Panel recipe category must be a single-image category");
            }
            if (recipeConfig == null) {
                throw new IllegalArgumentException("Recipe configuration is required");
            }
            if (format == null) {
                throw new IllegalArgumentException("Output format is required");
            }
            if (cellFitMode == null) {
                throw new IllegalArgumentException("Cell fit mode is required");
            }
            return buildForLayout();
        }

        /**
         * Build a configuration for layout / preview computation only.
         * <p>
         * Unlike {@link #build()} this does NOT require a recipe configuration,
         * output directory or format: the composed-figure size and the visual
         * layout preview depend only on the grid, gutters, captions, cell-fit
         * mode and background colour. Grid and gutter values are clamped the
         * same way. Never use the result for an actual export -- it lacks the
         * recipe configuration needed to render cells.
         *
         * @return a PanelExportConfig valid for layout / size computation
         */
        public PanelExportConfig buildForLayout() {
            // Clamp grid and gutters to sane ranges (also guards untrusted input).
            rows = Math.max(1, Math.min(rows, 100));
            cols = Math.max(1, Math.min(cols, 100));
            gutterX = Math.max(0, Math.min(gutterX, 1000));
            gutterY = Math.max(0, Math.min(gutterY, 1000));
            captionFontSize = Math.max(6, Math.min(captionFontSize, 96));
            if (backgroundColor == null) {
                backgroundColor = Color.WHITE;
            }
            if (captionColor == null) {
                captionColor = Color.BLACK;
            }
            if (captionPosition == null) {
                captionPosition = CaptionPosition.BELOW;
            }
            if (cellFitMode == null) {
                cellFitMode = CellFitMode.FIT_LETTERBOX;
            }
            if (panelLabelStyle == null) {
                panelLabelStyle = PanelLabelRenderer.PanelLabelStyle.NONE;
            }
            if (panelLabelPosition == null) {
                panelLabelPosition = ScaleBarRenderer.Position.UPPER_LEFT;
            }
            if (panelLabelColor == null) {
                panelLabelColor = Color.WHITE;
            }
            panelLabelFontSize = Math.max(0, Math.min(panelLabelFontSize, 200));
            cellWidth = Math.max(16, Math.min(cellWidth, 20000));
            cellHeight = Math.max(16, Math.min(cellHeight, 20000));
            if (scaleBarMode == null) {
                scaleBarMode = ScaleBarMode.NONE;
            }
            if (scaleBarPosition == null) {
                scaleBarPosition = ScaleBarRenderer.Position.LOWER_RIGHT;
            }
            if (scaleBarColor == null) {
                scaleBarColor = Color.WHITE;
            }
            if (!(scaleBarLengthMicrons >= 0) || Double.isInfinite(scaleBarLengthMicrons)) {
                scaleBarLengthMicrons = 0;
            }
            scaleBarFontSize = Math.max(0, Math.min(scaleBarFontSize, 200));
            if (legendMode == null) {
                legendMode = LegendMode.RIGHT;
            }
            if (textBackground == null) {
                textBackground = TextBackground.AUTO;
            }
            return new PanelExportConfig(this);
        }
    }
}
