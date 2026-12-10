package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import qupath.ext.quiet.journal.TextSize;

class PanelTextSizesTest {

    private static PanelCellGeometry.Placement full(int w, int h, double um) {
        return new PanelCellGeometry.Placement(0, 0, w, h, um);
    }

    private static PanelExportConfig.Builder base() {
        return new PanelExportConfig.Builder().rows(1).cols(2)
                .showFilenameCaption(false).captionFontSize(12)
                .panelLabelStyle(PanelLabelRenderer.PanelLabelStyle.NONE)
                .scaleBarMode(PanelExportConfig.ScaleBarMode.NONE);
    }

    @Test
    void nothingDrawnMeansNoText() {
        assertTrue(PanelTextSizes.of(base().buildForLayout(), 500, 500,
                List.of(full(500, 500, 1)), false).isEmpty());
    }

    @Test
    void captionAndLegendShareTheCaptionFont() {
        var cfg = base().showFilenameCaption(true).buildForLayout();
        var both = PanelTextSizes.of(cfg, 500, 500, List.of(full(500, 500, 1)), true);
        assertEquals(List.of(new TextSize(TextSize.Kind.CAPTION_AND_LEGEND, 12)), both);
        var captionOnly = PanelTextSizes.of(cfg, 500, 500, List.of(full(500, 500, 1)), false);
        assertEquals(TextSize.Kind.CAPTION, captionOnly.get(0).kind());
        var legendOnly = PanelTextSizes.of(base().buildForLayout(), 500, 500,
                List.of(full(500, 500, 1)), true);
        assertEquals(TextSize.Kind.LEGEND, legendOnly.get(0).kind());
    }

    @Test
    void autoPanelLetterSizeMatchesWhatTheRendererDraws() {
        var cfg = base().panelLabelStyle(PanelLabelRenderer.PanelLabelStyle.UPPER)
                .panelLabelFontSize(0).buildForLayout();
        var sizes = PanelTextSizes.of(cfg, 1000, 800, List.of(full(1000, 800, 1)), false);
        assertEquals(PanelLabelRenderer.effectiveFontSize(0, 1000, 800), sizes.get(0).px());
        assertEquals(32.0, sizes.get(0).px());
    }

    @Test
    void scaleBarTextUsesTheSmallestVisibleImageForAutoSize() {
        var cfg = base().scaleBarMode(PanelExportConfig.ScaleBarMode.EVERY_CELL)
                .scaleBarFontSize(0).buildForLayout();
        var sizes = PanelTextSizes.of(cfg, 1000, 1000,
                List.of(full(1000, 1000, 1), full(1000, 500, 1)), false);
        assertEquals(1, sizes.size());
        assertEquals(TextSize.Kind.SCALE_BAR, sizes.get(0).kind());
        assertEquals(TextRenderUtils.resolveFontSize(0, 500), sizes.get(0).px());
    }

    @Test
    void scaleBarWithoutAPixelSizeDrawsNoText() {
        var cfg = base().scaleBarMode(PanelExportConfig.ScaleBarMode.EVERY_CELL).buildForLayout();
        var sizes = PanelTextSizes.of(cfg, 500, 500, List.of(full(500, 500, Double.NaN)), false);
        assertTrue(sizes.isEmpty());
    }

    @Test
    void journalAndDpiDefaultToOffAndSurviveToBuilder() {
        var cfg = base().buildForLayout();
        assertNull(cfg.getJournal());
        assertEquals(0, cfg.getFigureDpi());
        var again = base().figureDpi(300).buildForLayout().toBuilder().buildForLayout();
        assertEquals(300, again.getFigureDpi());
    }
}
