package qupath.ext.quiet.advice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;

import qupath.ext.quiet.advice.PublicationAdviceChecker.PanelCell;
import qupath.ext.quiet.export.CellFitMode;
import qupath.ext.quiet.export.ExportCategory;
import qupath.ext.quiet.export.PanelExportConfig;
import qupath.ext.quiet.export.RenderedExportConfig;
import qupath.ext.quiet.journal.JournalCatalog;
import qupath.ext.quiet.journal.JournalSelection;

/** Tests for the journal figure rules advice on a Panel / Montage layout. */
class JournalAdviceTest {

    private static JournalSelection nature(String column) throws IOException {
        var n = JournalCatalog.load().stream().filter(j -> j.id().equals("nature")).findFirst()
                .orElseThrow();
        return new JournalSelection(n, column);
    }

    private static PanelExportConfig.Builder base() {
        return new PanelExportConfig.Builder()
                .rows(1).cols(1).gutterX(0).gutterY(0)
                .cellFitMode(CellFitMode.FIT_LETTERBOX)
                .showFilenameCaption(false)
                .legendMode(PanelExportConfig.LegendMode.NONE)
                .captionFontSize(10);
    }

    private static List<AdviceItem> run(PanelExportConfig config, int cellW, int cellH) {
        return PublicationAdviceChecker.checkPanel(config, cellW, cellH,
                List.of(new PanelCell("a", cellW, cellH, 0.5)));
    }

    @Test
    void noJournalAddsNothing() {
        assertTrue(run(base().buildForLayout(), 1000, 800).isEmpty());
    }

    @Test
    void withoutADpiTheAdviceAsksForOne() throws IOException {
        var items = run(base().journal(nature("single")).buildForLayout(), 1000, 800);
        assertEquals(1, items.size());
        assertEquals(AdviceSeverity.INFO, items.get(0).severity());
        assertTrue(items.get(0).title().contains("figure resolution"), items.get(0).title());
    }

    @Test
    void tooWideFigureFailsAndSaysWhatWouldPass() throws IOException {
        var cfg = base().journal(nature("single")).figureDpi(300).buildForLayout();
        var items = run(cfg, 1200, 800);
        var wide = items.stream().filter(i -> i.title().contains("wider")).findFirst().orElseThrow();
        assertEquals(AdviceSeverity.WARNING, wide.severity());
        assertTrue(wide.description().contains("101.6 mm"), wide.description());
        assertTrue(wide.suggestedAction().contains("1051 px"), wide.suggestedAction());
    }

    @Test
    void smallCaptionFailsWithTheFontSizeThatPasses() throws IOException {
        var cfg = base().showFilenameCaption(true).captionFontSize(10)
                .journal(nature("single")).figureDpi(300).buildForLayout();
        var items = run(cfg, 1000, 800);
        var text = items.stream().filter(i -> i.title().contains("Text is smaller")).findFirst()
                .orElseThrow();
        assertTrue(text.description().contains("2.4 pt"), text.description());
        assertTrue(text.suggestedAction().contains("at least 21 px"), text.suggestedAction());
    }

    @Test
    void passingFigureGetsOneInfoItemNamingWhatWasNotChecked() throws IOException {
        var cfg = base().journal(nature("single")).figureDpi(300).buildForLayout();
        var items = run(cfg, 1000, 800);
        assertEquals(1, items.size());
        assertEquals(AdviceSeverity.INFO, items.get(0).severity());
        assertTrue(items.get(0).description().contains("minimum width"), items.get(0).description());
    }

    @Test
    void lowResolutionFails() throws IOException {
        var cfg = base().journal(nature("single")).figureDpi(150).buildForLayout();
        var items = run(cfg, 500, 400);
        assertTrue(items.stream().anyMatch(i -> i.title().contains("Resolution is lower")));
    }

    private static RenderedExportConfig recipe(boolean channelLegend) {
        return new RenderedExportConfig.Builder().classifierName("t")
                .outputDirectory(new java.io.File(System.getProperty("java.io.tmpdir")))
                .showChannelLegend(channelLegend).showObjectLegend(false).build();
    }

    @Test
    void legendTextIsNotCheckedWhenTheRecipeDrawsNoLegend() throws IOException {
        var cfg = base().legendMode(PanelExportConfig.LegendMode.RIGHT)
                .recipeCategory(ExportCategory.RENDERED).recipeConfig(recipe(false))
                .journal(nature("single")).figureDpi(300).buildForLayout();
        var items = run(cfg, 1000, 800);
        assertTrue(items.stream().noneMatch(i -> i.title().contains("Text is smaller")),
                items.toString());
    }

    @Test
    void aDrawnLegendIsCheckedWithoutAHedge() throws IOException {
        var cfg = base().legendMode(PanelExportConfig.LegendMode.RIGHT)
                .recipeCategory(ExportCategory.RENDERED).recipeConfig(recipe(true))
                .journal(nature("single")).figureDpi(300).buildForLayout();
        var text = run(cfg, 1000, 800).stream()
                .filter(i -> i.title().contains("Text is smaller")).findFirst().orElseThrow();
        assertTrue(text.description().contains("the legend text is 2.4 pt"), text.description());
        assertTrue(text.suggestedAction().contains("at least 21 px"), text.suggestedAction());
    }
}
