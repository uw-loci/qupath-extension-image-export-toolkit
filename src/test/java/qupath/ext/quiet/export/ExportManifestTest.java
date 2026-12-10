package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import qupath.lib.display.settings.ChannelSettings;
import qupath.lib.display.settings.ImageDisplaySettings;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.PixelCalibration;
import qupath.lib.images.servers.WrappedBufferedImageServer;
import qupath.lib.objects.PathObjects;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.regions.ImagePlane;
import qupath.lib.roi.ROIs;

/**
 * Tests for the export manifest: CSV layout, clipping, hashing, and the entries built from
 * a real (in-memory) image.
 */
class ExportManifestTest {

    @TempDir
    Path tempDir;

    private static ExportManifest.Source source(String name, List<Path> local) {
        return new ExportManifest.Source(name,
                local.isEmpty() ? List.of("https://example.org/" + name)
                        : local.stream().map(p -> p.toUri().toString()).toList(),
                local, "12", "2026-01-01T00:00:00Z", 0.25, "image file", false, null);
    }

    @Test
    void writesOneRowPerChannelWithQuotingAndAbsentValues() {
        var src = source("a, b \"x\"", List.of());
        var rows = List.of(
                new ExportManifest.Channel("DAPI", "#0000FF", 120, 4200, ExportManifest.NOT_AVAILABLE,
                        0.01, 0.002, 4, ExportManifest.NOT_AVAILABLE),
                new ExportManifest.Channel("CD8", "#00FF00", Double.NaN, Double.NaN,
                        ExportManifest.NOT_APPLICABLE, Double.NaN, Double.NaN, Double.NaN,
                        ExportManifest.NOT_AVAILABLE));
        var entry = new ExportManifest.Entry("out.png", 0, src, new int[]{1, 2, 30, 40}, 2, 0.5,
                "Current Viewer Settings", "linear", Double.NaN, rows, List.of());
        var lines = ExportManifest.lines(List.of(entry), Map.of());
        assertEquals(3, lines.size());
        assertEquals(String.join(",", ExportManifest.COLUMNS), lines.get(0));
        assertTrue(lines.get(1).startsWith("out.png,not applicable,\"a, b \"\"x\"\"\","
                + "\"https://example.org/a, b \"\"x\"\"\",12,"), lines.get(1));
        assertTrue(lines.get(1).contains(",not available,1,2,30,40,2,0.25,0.5,image file,"
                + "Current Viewer Settings,DAPI,#0000FF,120,4200,0.01,0.002,4,linear,not applicable"),
                lines.get(1));
        assertTrue(lines.get(2).contains(",CD8,#00FF00,not applicable,not applicable,not available,"
                + "not available,not available,linear,"), lines.get(2));
    }

    @Test
    void panelCellAndHashAreWritten() {
        var src = source("img", List.of());
        var entry = new ExportManifest.Entry("panel.png", 3, src, null, 1, Double.NaN, "m", "linear",
                100, List.of(), List.of());
        var lines = ExportManifest.lines(List.of(entry), Map.of(src.key(), "abc123"));
        assertTrue(lines.get(1).startsWith("panel.png,3,img,"), lines.get(1));
        assertTrue(lines.get(1).contains(",abc123,not available,not available,not available,"
                + "not available,1,0.25,not available,"), lines.get(1));
        assertTrue(lines.get(1).endsWith(",linear,100"), lines.get(1));
    }

    @Test
    void clippingFractionsCountBelowAndAboveIgnoringNaN() {
        float[] v = {0, 10, 50, 100, 200, 250, Float.NaN, 255};
        double[] f = ExportManifest.clippingFractions(v, v.length, 50, 200);
        assertArrayEquals(new double[]{2 / 7.0, 2 / 7.0}, f, 1e-12);
    }

    @Test
    void sha256MatchesKnownDigest() throws Exception {
        Path p = tempDir.resolve("abc.txt");
        Files.writeString(p, "abc", StandardCharsets.US_ASCII);
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                ExportManifest.sha256(p, null, null));
        assertNull(ExportManifest.sha256(p, null, () -> true));
    }

    @Test
    void hashSourcesHashesLocalFilesOnlyAndOnce() throws Exception {
        Path p = tempDir.resolve("slide.tif");
        Files.writeString(p, "abc", StandardCharsets.US_ASCII);
        var local = source("slide", List.of(p));
        var remote = source("remote", List.of());
        var e1 = new ExportManifest.Entry("a.png", 0, local, null, 1, 1, "m", "linear", Double.NaN,
                List.of(), List.of());
        var e2 = new ExportManifest.Entry("b.png", 0, local, null, 1, 1, "m", "linear", Double.NaN,
                List.of(), List.of());
        var e3 = new ExportManifest.Entry("c.png", 0, remote, null, 1, 1, "m", "linear", Double.NaN,
                List.of(), List.of());
        var messages = new java.util.ArrayList<String>();
        var hashes = ExportManifest.hashSources(List.of(e1, e2, e3), messages::add, null);
        assertEquals(1, hashes.size());
        assertTrue(hashes.get(local.key()).startsWith("ba7816bf"));
        assertFalse(hashes.containsKey(remote.key()));
        assertTrue(messages.stream().allMatch(m -> m.startsWith("Hashing source 1 of 2: slide.tif")), messages.toString());
        var lines = ExportManifest.lines(List.of(e1, e3), hashes);
        assertTrue(lines.get(2).contains(",not available,"), lines.get(2));
    }

    @Test
    void pixelSizeOriginTellsFileFromEdited() {
        var none = PixelCalibration.getDefaultInstance();
        var quarter = new PixelCalibration.Builder().pixelSizeMicrons(0.25, 0.25).build();
        var half = new PixelCalibration.Builder().pixelSizeMicrons(0.5, 0.5).build();
        assertEquals("image file", ExportRecorder.pixelSizeOrigin(quarter, quarter));
        assertEquals("edited in QuPath (the file has none)", ExportRecorder.pixelSizeOrigin(quarter, none));
        assertEquals("edited in QuPath (the file says 0.5 um)", ExportRecorder.pixelSizeOrigin(quarter, half));
        assertEquals("no pixel size", ExportRecorder.pixelSizeOrigin(none, none));
    }

    /** A 100 x 100 8-bit gray image: 50 rows of 0, 25 rows of 128, 25 rows of 255. */
    private static ImageData<BufferedImage> grayImage() {
        var img = new BufferedImage(100, 100, BufferedImage.TYPE_BYTE_GRAY);
        var raster = img.getRaster();
        for (int y = 0; y < 100; y++) {
            int v = y < 50 ? 0 : y < 75 ? 128 : 255;
            for (int x = 0; x < 100; x++) {
                raster.setSample(x, y, 0, v);
            }
        }
        var server = new WrappedBufferedImageServer("gray.tif", img);
        var data = new ImageData<>(server, ImageData.ImageType.FLUORESCENCE);
        data.getHierarchy().addObject(PathObjects.createAnnotationObject(
                ROIs.createRectangleROI(10, 10, 20, 20, ImagePlane.getDefaultPlane()),
                PathClass.fromString("Tumor")));
        return data;
    }

    private RenderedExportConfig.Builder config() {
        return new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.OBJECT_OVERLAY)
                .includeAnnotations(true)
                .includeDetections(false)
                .outputDirectory(tempDir.toFile())
                .downsample(1)
                .format(OutputFormat.PNG);
    }

    private void touch(String name) throws Exception {
        Files.writeString(tempDir.resolve(name), "x");
    }

    @Test
    void entriesRecordTheRangeActuallyUsedAndItsClipping() throws Exception {
        var data = grayImage();
        String serverName = data.getServer().getChannel(0).getName();
        String channelName = serverName.contains("Channel 1") || serverName.endsWith(" (C1)")
                ? serverName : serverName + " (C1)";
        var settings = ImageDisplaySettings.create("captured", 1.0, false,
                List.of(ChannelSettings.create(channelName, 50, 200, null, true)));
        var cfg = config().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.CURRENT_VIEWER)
                .capturedDisplaySettings(settings).build();
        touch(cfg.buildOutputFilename("gray"));
        var entries = ExportRecorder.renderedEntries(data, cfg, "gray", "gray.tif", 1.0, true, 0);
        assertEquals(1, entries.size());
        var e = entries.get(0);
        assertArrayEquals(new int[]{0, 0, 100, 100}, e.region());
        assertEquals("Current Viewer Settings", e.displayMode());
        assertEquals("linear", e.scaling());
        assertEquals(List.of("Tumor"), e.objectClasses());
        var ch = e.channels().get(0);
        assertEquals(50, ch.displayMin());
        assertEquals(200, ch.displayMax());
        assertEquals(0.5, ch.fractionBelow(), 1e-12, ch.toString());
        assertEquals(0.25, ch.fractionAbove(), 1e-12);
        assertEquals(1.0, ch.measuredAt());
    }

    @Test
    void perImageSavedSettingsAlsoRecordRanges() throws Exception {
        var data = grayImage();
        var cfg = config().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED).build();
        touch(cfg.buildOutputFilename("gray"));
        var entries = ExportRecorder.renderedEntries(data, cfg, "gray", "gray.tif", 1.4, false, 0);
        var ch = entries.get(0).channels().get(0);
        assertTrue(ch.hasRange(), ch.toString());
        assertEquals("linear (viewer gamma 1.4 not applied)", entries.get(0).scaling());
        assertTrue(Double.isNaN(ch.fractionBelow()));
    }

    @Test
    void annotationRegionsGetOneEntryEachAndMissingFilesAreLeftOut() throws Exception {
        var data = grayImage();
        var cfg = config().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW)
                .regionType(RenderedExportConfig.RegionType.ALL_ANNOTATIONS).paddingPixels(5).build();
        assertTrue(ExportRecorder.renderedEntries(data, cfg, "gray", "gray.tif", 1, false, 0).isEmpty());
        touch(cfg.buildOutputFilename("gray", "_Tumor_0"));
        var entries = ExportRecorder.renderedEntries(data, cfg, "gray", "gray.tif", 1, false, 0);
        assertEquals(1, entries.size());
        assertArrayEquals(new int[]{5, 5, 30, 30}, entries.get(0).region());
        assertEquals("none (raw pixel values)", entries.get(0).scaling());
        assertEquals(ExportManifest.NOT_APPLICABLE, entries.get(0).channels().get(0).rangeAbsent());
    }

    @Test
    void filesOlderThanTheExportAreLeftOut() throws Exception {
        var data = grayImage();
        var cfg = config().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW).build();
        touch(cfg.buildOutputFilename("gray"));
        File f = tempDir.resolve(cfg.buildOutputFilename("gray")).toFile();
        assertTrue(f.setLastModified(System.currentTimeMillis() - 60_000));
        assertTrue(ExportRecorder.renderedEntries(data, cfg, "gray", "gray.tif", 1, false,
                System.currentTimeMillis()).isEmpty());
    }

    @Test
    void rgbBrightfieldGivesOneRowWithoutChannelColor() throws Exception {
        var img = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
        var data = new ImageData<>(new WrappedBufferedImageServer("he.tif", img),
                ImageData.ImageType.BRIGHTFIELD_H_E);
        var cfg = config().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED).build();
        touch(cfg.buildOutputFilename("he"));
        var e = ExportRecorder.renderedEntries(data, cfg, "he", "he.tif", 1, true, 0).get(0);
        assertEquals(1, e.channels().size());
        assertEquals(ExportManifest.NOT_APPLICABLE, e.channels().get(0).color());
        assertEquals(ExportManifest.NOT_APPLICABLE, e.channels().get(0).clipAbsent());
        assertTrue(e.source().brightfield());
        assertTrue(e.source().stains() != null && e.source().stains().startsWith("Hematoxylin"),
                String.valueOf(e.source().stains()));
    }

    @Test
    void entriesNameEveryFileTheRendererWrites() throws Exception {
        var data = grayImage();
        data.getHierarchy().addObject(PathObjects.createAnnotationObject(
                ROIs.createRectangleROI(60, 60, 50, 50, ImagePlane.getDefaultPlane()),
                PathClass.fromString("Tumor")));
        data.getHierarchy().addObject(PathObjects.createAnnotationObject(
                ROIs.createRectangleROI(0, 0, 8, 8, ImagePlane.getDefaultPlane())));
        var cfg = config().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED)
                .regionType(RenderedExportConfig.RegionType.ALL_ANNOTATIONS).paddingPixels(3).build();
        int written = RenderedImageExporter.exportPerAnnotation(data, null, null, cfg, "gray", 0);
        assertEquals(3, written);
        var entries = ExportRecorder.renderedEntries(data, cfg, "gray", "gray.tif", 1, false, 0);
        var names = entries.stream().map(ExportManifest.Entry::outputFile).sorted().toList();
        var files = java.util.Arrays.stream(tempDir.toFile().list()).sorted().toList();
        assertEquals(files, names);
        // The hierarchy returns annotations in no fixed order, so match regions as a set; the
        // second Tumor annotation is clamped to the image edge
        var regions = entries.stream().map(e -> java.util.Arrays.toString(e.region())).sorted().toList();
        assertEquals(List.of("[0, 0, 14, 14]", "[57, 57, 43, 43]", "[7, 7, 26, 26]"), regions);
        // Each file holds the region its entry names
        for (var e : entries) {
            var img = javax.imageio.ImageIO.read(tempDir.resolve(e.outputFile()).toFile());
            assertEquals(e.region()[2], img.getWidth(), e.outputFile());
            assertEquals(e.region()[3], img.getHeight(), e.outputFile());
        }
    }

    @Test
    void splitChannelEntriesNameTheMergeAndEachChannelFile() throws Exception {
        var data = grayImage();
        var cfg = config().displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED)
                .splitChannels(true).build();
        int written = RenderedImageExporter.exportSplitChannels(data, null, null, cfg, "gray", 0);
        assertEquals(2, written);
        var entries = ExportRecorder.renderedEntries(data, cfg, "gray", "gray.tif", 1, true, 0);
        var names = entries.stream().map(ExportManifest.Entry::outputFile).sorted().toList();
        var files = java.util.Arrays.stream(tempDir.toFile().list()).sorted().toList();
        assertEquals(files, names);
    }
}
