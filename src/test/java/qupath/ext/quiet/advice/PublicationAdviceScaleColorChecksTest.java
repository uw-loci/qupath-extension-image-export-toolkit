package qupath.ext.quiet.advice;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import qupath.ext.quiet.advice.PublicationAdviceChecker.PanelCell;
import qupath.ext.quiet.export.CellFitMode;
import qupath.ext.quiet.export.ExportCategory;
import qupath.ext.quiet.export.PanelExportConfig;
import qupath.ext.quiet.export.RenderedExportConfig;
import qupath.lib.common.ColorTools;

/** Tests for the scale, channel color, empty channel and pixel size advice checks. */
class PublicationAdviceScaleColorChecksTest {

    @TempDir
    File tempDir;

    private static final int GREEN = ColorTools.packRGB(0, 255, 0);
    private static final int BLUE = ColorTools.packRGB(0, 0, 255);

    // ---- helpers ----

    private static PanelExportConfig panel(boolean matchScale,
                                           PanelExportConfig.ScaleBarMode bar, double barLength) {
        return new PanelExportConfig.Builder()
                .cellFitMode(CellFitMode.FIT_LETTERBOX)
                .matchScale(matchScale)
                .scaleBarMode(bar)
                .scaleBarLengthMicrons(barLength)
                .buildForLayout();
    }

    private static List<AdviceItem> panelItems(PanelExportConfig config, List<PanelCell> cells) {
        return PublicationAdviceChecker.checkPanel(config, 500, 500, cells);
    }

    private static PanelCell cell(String name, double um) {
        return new PanelCell(name, 1000, 1000, um);
    }

    private static ImageContext fluorescence(String name, List<ImageContext.VisibleChannel> visible) {
        return new ImageContext(true, "FLUORESCENCE", List.of("A", "B"), List.of(GREEN, BLUE), 2)
                .withName(name).withVisibleChannels(visible);
    }

    private RenderedExportConfig.Builder rendered() {
        return new RenderedExportConfig.Builder().classifierName("t").outputDirectory(tempDir);
    }

    private static boolean has(List<AdviceItem> items, String titlePart) {
        return items.stream().anyMatch(i -> i.title().toLowerCase(java.util.Locale.ROOT)
                .contains(titlePart));
    }

    // ---- 1a: panel scale ----

    @Test
    void panelDifferentScalesNamesTheCellsThatDiffer() {
        var cells = List.of(cell("a", 0.5), cell("b", 0.5), cell("far", 1.0));
        var items = panelItems(panel(false, PanelExportConfig.ScaleBarMode.NONE, 0), cells);
        var item = items.stream().filter(i -> i.title().contains("different scales"))
                .findFirst().orElseThrow();
        assertEquals(AdviceSeverity.WARNING, item.severity());
        assertTrue(item.description().contains("far"), item.description());
        assertFalse(item.description().contains("a ("), item.description());
        assertNull(item.quarepRef());
    }

    @Test
    void panelMatchedScaleGivesNoScaleWarning() {
        var cells = List.of(cell("a", 0.5), cell("b", 1.0), cell("c", 0.25));
        var items = panelItems(panel(true, PanelExportConfig.ScaleBarMode.NONE, 0), cells);
        assertFalse(has(items, "different scales"), items.toString());
    }

    @Test
    void panelWithinFivePercentIsFine() {
        var cells = List.of(cell("a", 0.5), cell("b", 0.5 * 1.04), cell("c", 0.5 * 0.97));
        var items = panelItems(panel(false, PanelExportConfig.ScaleBarMode.NONE, 0), cells);
        assertFalse(has(items, "different scales"), items.toString());
    }

    @Test
    void panelImageWithoutPixelSizeStopsMatching() {
        var cells = List.of(cell("a", 0.5), cell("b", 1.0), cell("nosize", Double.NaN));
        var items = panelItems(panel(true, PanelExportConfig.ScaleBarMode.NONE, 0), cells);
        var item = items.stream().filter(i -> i.title().contains("different scales"))
                .findFirst().orElseThrow();
        assertTrue(item.description().contains("nosize"), item.description());
        assertTrue(item.description().contains("no pixel size"), item.description());
    }

    @Test
    void panelLongListIsCapped() {
        var cells = new ArrayList<PanelCell>();
        for (int i = 0; i < 10; i++) cells.add(cell("same" + i, 0.5));
        for (int i = 0; i < 8; i++) cells.add(cell("odd" + i, 2.0));
        var items = panelItems(panel(false, PanelExportConfig.ScaleBarMode.NONE, 0), cells);
        var item = items.stream().filter(i -> i.title().contains("different scales"))
                .findFirst().orElseThrow();
        assertTrue(item.description().contains("and 3 more"), item.description());
    }

    // ---- 5: panel scale bar length ----

    @Test
    void panelFixedBarTooShortWarnsWithSuggestion() {
        // 1 um per figure pixel in a 500 px cell: a 5 um bar is 1 % of the width
        var cells = List.of(new PanelCell("img1", 500, 500, 1.0), new PanelCell("img2", 500, 500, 1.0));
        var items = panelItems(panel(true, PanelExportConfig.ScaleBarMode.EVERY_CELL, 5), cells);
        var item = items.stream().filter(i -> i.title().contains("too short"))
                .findFirst().orElseThrow();
        assertEquals(AdviceSeverity.WARNING, item.severity());
        assertTrue(item.description().contains("img1"), item.description());
        assertTrue(item.description().contains("50 \u00B5m"), item.description());
        assertEquals("IA-3", item.quarepRef());
    }

    @Test
    void panelAutomaticOrAdequateOrHiddenBarIsFine() {
        var cells = List.of(new PanelCell("img1", 500, 500, 1.0));
        assertFalse(has(panelItems(panel(true, PanelExportConfig.ScaleBarMode.EVERY_CELL, 0), cells),
                "too short"));
        assertFalse(has(panelItems(panel(true, PanelExportConfig.ScaleBarMode.EVERY_CELL, 50), cells),
                "too short"));
        assertFalse(has(panelItems(panel(true, PanelExportConfig.ScaleBarMode.NONE, 5), cells),
                "too short"));
    }

    @Test
    void panelLastCellModeOnlyJudgesTheLastCell() {
        var cells = List.of(new PanelCell("first", 500, 500, 1.0),
                new PanelCell("last", 5000, 5000, 1.0));
        // matched scale: both drawn at 10 um per figure pixel; a 5 um bar is under 1 px
        var items = panelItems(panel(true, PanelExportConfig.ScaleBarMode.LAST_CELL, 100), cells);
        var item = items.stream().filter(i -> i.title().contains("too short")).findFirst();
        assertTrue(item.isPresent());
        assertTrue(item.get().description().contains("last"), item.get().description());
        assertFalse(item.get().description().contains("first"), item.get().description());
    }

    // ---- 2: same color ----

    @Test
    void sameColorVisibleChannelsWarn() {
        var visible = List.of(new ImageContext.VisibleChannel(0, "FITC", GREEN),
                new ImageContext.VisibleChannel(1, "GFP", GREEN));
        var items = PublicationAdviceChecker.check(ExportCategory.RENDERED, rendered().build(),
                List.of(fluorescence("slide7", visible)));
        var item = items.stream().filter(i -> i.title().contains("same color"))
                .findFirst().orElseThrow();
        assertEquals(AdviceSeverity.WARNING, item.severity());
        assertTrue(item.description().contains("slide7"), item.description());
        assertTrue(item.description().contains("FITC") && item.description().contains("GFP"));
    }

    @Test
    void distinctColorsOrUnknownVisibilityDoNotWarn() {
        var visible = List.of(new ImageContext.VisibleChannel(0, "A", GREEN),
                new ImageContext.VisibleChannel(1, "B", BLUE));
        assertFalse(has(PublicationAdviceChecker.check(ExportCategory.RENDERED, rendered().build(),
                List.of(fluorescence("x", visible))), "same color"));
        assertFalse(has(PublicationAdviceChecker.check(ExportCategory.RENDERED, rendered().build(),
                List.of(fluorescence("x", null))), "same color"));
    }

    // ---- 3: empty channel ----

    @Test
    void emptyVisibleChannelIsInformationalAndSaysReducedRead() {
        var ctx = fluorescence("slide9", List.of(new ImageContext.VisibleChannel(0, "A", GREEN)))
                .withEmptyVisibleChannels(List.of("A"));
        var items = PublicationAdviceChecker.check(ExportCategory.RENDERED, rendered().build(),
                List.of(ctx));
        var item = items.stream().filter(i -> i.title().contains("empty"))
                .findFirst().orElseThrow();
        assertEquals(AdviceSeverity.INFO, item.severity());
        assertTrue(item.description().contains("reduced-size"), item.description());
        assertTrue(item.description().contains("slide9"), item.description());
    }

    @Test
    void notScannedGivesNoEmptyAdvice() {
        var ctx = fluorescence("s", List.of(new ImageContext.VisibleChannel(0, "A", GREEN)));
        assertFalse(has(PublicationAdviceChecker.check(ExportCategory.RENDERED, rendered().build(),
                List.of(ctx)), "empty"));
    }

    // ---- 1b: mixed pixel sizes in a rendered batch ----

    private static ImageContext sized(String name, double um) {
        return new ImageContext(true, "FLUORESCENCE", List.of("A"), List.of(GREEN), 1)
                .withName(name).withPixelSizes(um, um);
    }

    @Test
    void mixedPixelSizesWithOneDownsampleIsInfo() {
        var items = PublicationAdviceChecker.check(ExportCategory.RENDERED, rendered().build(),
                List.of(sized("a", 0.5), sized("b", 0.25)));
        var item = items.stream().filter(i -> i.title().contains("Pixel sizes differ"))
                .findFirst().orElseThrow();
        assertEquals(AdviceSeverity.INFO, item.severity());
        assertTrue(item.description().contains("0.5") && item.description().contains("0.25"),
                item.description());
    }

    @Test
    void samePixelSizeOrTargetDpiGivesNoMixedAdvice() {
        assertFalse(has(PublicationAdviceChecker.check(ExportCategory.RENDERED, rendered().build(),
                List.of(sized("a", 0.5), sized("b", 0.5))), "pixel sizes differ"));
        assertFalse(has(PublicationAdviceChecker.check(ExportCategory.RENDERED,
                rendered().targetDpi(300).build(),
                List.of(sized("a", 0.5), sized("b", 0.25))), "pixel sizes differ"));
    }

    // ---- 4: edited pixel size ----

    @Test
    void editedPixelSizeIsInfoAndNamesTheImage() {
        var edited = sized("a", 0.5).withPixelSizes(0.5, 0.25).withName("edited1");
        var items = PublicationAdviceChecker.check(ExportCategory.RENDERED, rendered().build(),
                List.of(sized("fine", 0.5), edited));
        var item = items.stream().filter(i -> i.title().contains("edited in QuPath"))
                .findFirst().orElseThrow();
        assertEquals(AdviceSeverity.INFO, item.severity());
        assertTrue(item.description().contains("edited1"), item.description());
        assertFalse(item.description().contains("fine"), item.description());
        assertTrue(item.description().contains("real pixel size"), item.description());
    }

    @Test
    void pixelSizeDiffersHandlesMissingValues() {
        assertFalse(ImageContext.pixelSizeDiffers(Double.NaN, Double.NaN));
        assertTrue(ImageContext.pixelSizeDiffers(0.5, Double.NaN));
        assertTrue(ImageContext.pixelSizeDiffers(Double.NaN, 0.5));
        assertFalse(ImageContext.pixelSizeDiffers(0.5, 0.5));
        assertTrue(ImageContext.pixelSizeDiffers(0.5, 0.25));
    }
}
