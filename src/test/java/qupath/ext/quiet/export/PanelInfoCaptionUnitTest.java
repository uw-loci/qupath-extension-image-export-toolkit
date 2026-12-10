package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** panel_figure_info.txt gives the caption font size in the unit it is set in. */
class PanelInfoCaptionUnitTest {

    @TempDir
    Path tempDir;

    @Test
    void captionFontSizeIsInFigurePixels() throws Exception {
        var recipe = new RenderedExportConfig.Builder().classifierName("t")
                .outputDirectory(tempDir.toFile()).build();
        var config = new PanelExportConfig.Builder()
                .rows(1).cols(1)
                .cellFitMode(CellFitMode.FIT_LETTERBOX)
                .showFilenameCaption(true)
                .captionFontSize(21)
                .recipeCategory(ExportCategory.RENDERED)
                .recipeConfig(recipe)
                .buildForLayout();
        var figure = tempDir.resolve("panel_figure.png").toFile();
        ExportMetadataWriter.writePanelInfo(config, List.of(), figure, 100, 100, 1, 0, List.of());
        String info = Files.readString(tempDir.resolve("panel_figure_info.txt"), StandardCharsets.UTF_8);
        assertTrue(info.contains("Caption font size: 21 px"), info);
        assertFalse(info.contains("Caption font size: 21 pt"), info);
    }
}
