package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import qupath.lib.display.settings.ChannelSettings;
import qupath.lib.display.settings.ImageDisplaySettings;

class MethodsTextTest {

    @TempDir
    File tempDir;

    private static final MethodsText.Context CTX = new MethodsText.Context("0.7.0", "1.5.1", 1.0);

    private static ExportManifest.Source source(String name, double px, boolean brightfield,
                                                String stains) {
        return new ExportManifest.Source(name, List.of("file:/data/" + name), List.of(),
                "100", "2026-01-01T00:00:00Z", px, "image file", brightfield, stains);
    }

    private static ExportManifest.Channel ch(String name, String color, double min, double max) {
        return new ExportManifest.Channel(name, color, min, max, ExportManifest.NOT_AVAILABLE,
                Double.NaN, Double.NaN, Double.NaN, ExportManifest.NOT_AVAILABLE);
    }

    private static ExportManifest.Entry entry(String name, double px, double ds,
                                              List<ExportManifest.Channel> channels,
                                              double bar, String scaling) {
        return new ExportManifest.Entry(name + ".png", 0, source(name, px, false, null),
                new int[]{0, 0, 100, 100}, ds, px * ds, "mode", scaling, bar, channels, List.of());
    }

    private static List<ExportManifest.Entry> fluorescence(int n, boolean sameRanges) {
        var list = new ArrayList<ExportManifest.Entry>();
        for (int i = 0; i < n; i++) {
            double max = sameRanges ? 4200 : 4200 + i;
            list.add(entry("img" + i, 0.25, 2, List.of(
                    ch("DAPI", "#0000FF", 120, max), ch("CD8", "#00FF00", 90, 2600)),
                    100, "linear"));
        }
        return list;
    }

    private RenderedExportConfig.Builder base() {
        return new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.NONE)
                .outputDirectory(tempDir)
                .downsample(2)
                .format(OutputFormat.PNG);
    }

    @Test
    void currentViewerStatesRangesOnceForAllImages() {
        var config = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER).build();
        String text = MethodsText.renderedParagraph(config, fluorescence(8, true), CTX);
        assertTrue(text.startsWith("Images were exported from QuPath 0.7.0 with QuIET 1.5.1 at"
                + " 0.5 um/px (2x downsample of 0.25 um/px)."), text);
        assertTrue(text.contains("Display ranges were set once per channel from the QuPath viewer"
                + " and applied to all 8 images with linear scaling (DAPI 120-4200, CD8 90-2600)."), text);
        assertTrue(text.contains("Scale bars represent 100 um."), text);
        assertTrue(text.contains("Files were written as PNG (lossless)."), text);
        assertTrue(text.contains("Channels were shown in these colors: DAPI #0000FF, CD8 #00FF00."), text);
    }

    @Test
    void savedPresetNamesThePreset() {
        var config = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.SAVED_PRESET)
                .displayPresetName("Figure 2").build();
        String text = MethodsText.renderedParagraph(config, fluorescence(3, true), CTX);
        assertTrue(text.contains("from the saved preset \"Figure 2\" and applied to all 3 images"), text);
    }

    @Test
    void globalMatchedSaysHowRangesWereComputed() {
        var config = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.GLOBAL_MATCHED)
                .matchedDisplayPercentile(0.1).build();
        String text = MethodsText.renderedParagraph(config, fluorescence(4, true), CTX);
        assertTrue(text.contains("applied to all 4 images with linear scaling (DAPI 120-4200"), text);
        assertTrue(text.contains("leaving out 0.1% of the values at each end."), text);
    }

    @Test
    void globalMatchedWithSeveralKindsPointsToManifest() {
        var config = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.GLOBAL_MATCHED).build();
        String text = MethodsText.renderedParagraph(config, fluorescence(2, false), CTX);
        assertTrue(text.contains("for each kind of image (pixel type and channel names; 2 kinds)"), text);
        assertFalse(text.contains("applied to all"), text);
    }

    @Test
    void perImageSavedSaysEachImageHadItsOwnRange() {
        var config = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED).build();
        String text = MethodsText.renderedParagraph(config, fluorescence(5, true), CTX);
        assertTrue(text.contains("Each image was displayed with its own saved display range, with"
                + " linear scaling; the range used for each image and channel is listed in"
                + " export_manifest.csv."), text);
        assertFalse(text.contains("set once"), text);
        assertFalse(text.contains("120-4200"), text);
    }

    @Test
    void rawModeSaysNoRangeWasApplied() {
        var config = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW).build();
        var entries = List.of(entry("a", 0.25, 2,
                List.of(ch("DAPI", "#0000FF", Double.NaN, Double.NaN)), Double.NaN,
                "none (raw pixel values)"));
        String text = MethodsText.renderedParagraph(config, entries, CTX);
        assertTrue(text.contains("No display range was applied (raw pixel values)."), text);
        assertFalse(text.contains("linear"), text);
        assertFalse(text.contains("Scale bars"), text);
    }

    @Test
    void viewerGammaIsStatedAsNotApplied() {
        var config = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED).build();
        String text = MethodsText.renderedParagraph(config, fluorescence(1, true),
                new MethodsText.Context("0.7.0", "1.5.1", 1.5));
        assertTrue(text.contains("The QuPath viewer showed gamma 1.5; the export did not apply it."), text);
    }

    @Test
    void capturedGammaIsStatedWhenItDiffersFromTheViewer() {
        var settings = ImageDisplaySettings.create("captured", 2.0, false,
                List.of(ChannelSettings.create("DAPI", 120, 4200, null, true)));
        var config = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER)
                .capturedDisplaySettings(settings).build();
        String text = MethodsText.renderedParagraph(config, fluorescence(2, true), CTX);
        assertTrue(text.contains("The captured display settings record gamma 2; the export did not apply it."), text);
    }

    @Test
    void unknownFactsAreLeftOut() {
        var config = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER).build();
        var entries = List.of(entry("a", Double.NaN, 2, List.of(ch("DAPI", "#0000FF", 1, 9)),
                Double.NaN, "linear"));
        String text = MethodsText.renderedParagraph(config, entries,
                new MethodsText.Context(null, "1.5.1", Double.NaN));
        assertTrue(text.startsWith("Images were exported from QuPath with QuIET 1.5.1 at 2x downsample."), text);
        assertFalse(text.contains("um/px"), text);
        assertFalse(text.contains("gamma"), text);
        assertFalse(text.contains("Scale bar"), text);
    }

    @Test
    void brightfieldRgbStatesStainVectorsNotChannelColors() {
        var config = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED).build();
        String stains = "Hematoxylin (0.6510, 0.7010, 0.2900), Eosin (0.2160, 0.8010, 0.5480)";
        var entries = new ArrayList<ExportManifest.Entry>();
        for (int i = 0; i < 2; i++) {
            entries.add(new ExportManifest.Entry("he" + i + ".png", 0,
                    source("he" + i, 0.5, true, stains), new int[]{0, 0, 10, 10}, 1, 0.5, "mode",
                    "linear", Double.NaN,
                    List.of(new ExportManifest.Channel("Original", ExportManifest.NOT_APPLICABLE,
                            0, 255, ExportManifest.NOT_AVAILABLE, Double.NaN, Double.NaN, Double.NaN,
                            ExportManifest.NOT_APPLICABLE)),
                    List.of()));
        }
        String text = MethodsText.renderedParagraph(config, entries, CTX);
        assertTrue(text.contains("at 0.5 um/px (full resolution)"), text);
        assertTrue(text.contains("The brightfield images' stain vectors were " + stains + "."), text);
        assertFalse(text.contains("colors:"), text);
    }

    @Test
    void mapOverlayStatesSourceColormapRangeAndOpacity() {
        var map = new RenderedExportConfig.MapOverlayConfig(RenderedExportConfig.MapSource.PROJECT_DENSITY_MAP,
                "", "", RenderedExportConfig.MapRangeMode.SHARED, 0, 1, 1, 99, false, "", true)
                .withResolvedRange(0.5, 42.25);
        var config = base().renderMode(RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY)
                .densityMapName("Tumor density").colormapName("Viridis").overlayOpacity(0.6)
                .mapOverlay(map)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER).build();
        String text = MethodsText.renderedParagraph(config, fluorescence(2, true), CTX);
        assertTrue(text.contains("The project density map \"Tumor density\" was drawn with the Viridis"
                + " color map over a range of 0.5 to 42.25 shared by all images (the 1 to 99"
                + " percentile of their values), at 0.6 opacity."), text);
        assertTrue(text.contains("Map values at or below the range's minimum were left transparent."), text);
    }

    @Test
    void classifierAndObjectClassesAreNamed() {
        var config = base().renderMode(RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY)
                .classifierName("Tissue").overlayOpacity(0.5).includeAnnotations(true).includeDetections(false)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER).build();
        var e = fluorescence(1, true).get(0);
        var withClasses = new ExportManifest.Entry(e.outputFile(), 0, e.source(), e.region(),
                e.downsample(), e.outputPixelSize(), e.displayMode(), e.scaling(),
                e.scaleBarMicrons(), e.channels(), List.of("Tumor", "Stroma"));
        String text = MethodsText.renderedParagraph(config, List.of(withClasses), CTX);
        assertTrue(text.contains("The pixel classifier \"Tissue\" was drawn over the image at 0.5 opacity."), text);
        assertTrue(text.contains("Annotations were drawn; object classes drawn: Tumor, Stroma."), text);
    }

    @Test
    void jpegIsLossyAndAnnotationCropsAreDescribed() {
        var config = base().format(OutputFormat.JPEG)
                .regionType(RenderedExportConfig.RegionType.ALL_ANNOTATIONS)
                .selectedClassifications(List.of("Tumor")).paddingPixels(20)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER).build();
        String text = MethodsText.renderedParagraph(config, fluorescence(1, true), CTX);
        assertTrue(text.contains("Files were written as JPEG (lossy compression)."), text);
        assertTrue(text.contains("Each file shows one annotation of class Tumor, cropped to its"
                + " bounding box plus 20 px of padding (full-resolution pixels)."), text);
    }

    @Test
    void differingScaleBarsPointToManifest() {
        var entries = fluorescence(2, true);
        entries.set(1, new ExportManifest.Entry("b.png", 0, entries.get(1).source(),
                entries.get(1).region(), 2, 0.5, "mode", "linear", 50, entries.get(1).channels(),
                List.of()));
        assertEquals("Scale bar lengths differ between files and are listed in export_manifest.csv.",
                MethodsText.scaleBarSentence(entries));
    }

    @Test
    void panelStatesOneRecipeAndSharedScale() {
        var recipe = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER).build();
        var panel = new PanelExportConfig.Builder().recipeCategory(ExportCategory.RENDERED)
                .recipeConfig(recipe).rows(2).cols(2).matchScale(true)
                .outputDirectory(tempDir).format(OutputFormat.TIFF).build();
        var entries = new ArrayList<ExportManifest.Entry>();
        int cell = 1;
        for (var e : fluorescence(4, true)) {
            entries.add(new ExportManifest.Entry("panel_figure.tif", cell++, e.source(), e.region(),
                    e.downsample(), 0.8, e.displayMode(), e.scaling(), 200, e.channels(), List.of()));
        }
        String text = MethodsText.panelParagraph(panel, entries, CTX, 0.8);
        assertTrue(text.startsWith("The figure was composed with QuIET 1.5.1 in QuPath 0.7.0 from 4"
                + " images in a 2 x 2 grid."), text);
        assertTrue(text.contains("One Rendered Image recipe was applied to every cell, rendering each"
                + " image at 0.5 um/px (2x downsample of 0.25 um/px)."), text);
        assertTrue(text.contains("applied to all 4 images with linear scaling"), text);
        assertTrue(text.contains("Every cell was drawn at one common scale of 0.8 um per figure pixel."), text);
        assertTrue(text.contains("Scale bars represent 200 um."), text);
        assertTrue(text.contains("The figure was written as TIFF (lossless)."), text);
    }

    @Test
    void panelWithoutSharedScaleSaysSo() {
        var recipe = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED).build();
        var panel = new PanelExportConfig.Builder().recipeCategory(ExportCategory.RENDERED)
                .recipeConfig(recipe).outputDirectory(tempDir).build();
        String text = MethodsText.panelParagraph(panel, fluorescence(2, true), CTX, Double.NaN);
        assertTrue(text.contains("Each image was fitted to its cell separately, so cells do not share a scale."), text);
    }

    @Test
    void blockEndsWithWhatTheTextDoesNotCover() {
        var config = base().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER).build();
        var lines = MethodsText.forRendered(config, fluorescence(1, true), CTX);
        assertEquals("Suggested methods text", lines.get(0));
        assertTrue(lines.contains(MethodsText.NOT_COVERED));
        for (String line : lines) {
            assertTrue(line.chars().allMatch(c -> c < 128), "non-ASCII: " + line);
            assertFalse(line.matches("(?i).*\\b(appropriately|optimally|properly)\\b.*"), line);
        }
    }
}
