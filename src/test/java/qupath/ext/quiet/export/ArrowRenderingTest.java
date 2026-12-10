package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import qupath.lib.images.ImageData;
import qupath.lib.images.servers.WrappedBufferedImageServer;
import qupath.lib.objects.PathObject;
import qupath.lib.objects.PathObjects;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.regions.ImagePlane;
import qupath.lib.roi.ROIs;

/**
 * QuPath arrows (straight line annotations with an {@code arrowhead} metadata value) keep
 * their heads in every Rendered output: raster, SVG, a panel cell and the script.
 */
class ArrowRenderingTest {

    @TempDir
    Path tempDir;

    /** A black image with one horizontal line annotation from (20, 50) to (180, 50). */
    private static ImageData<BufferedImage> imageWithLine(String arrowhead) {
        var img = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
        var imageData = new ImageData<>(new WrappedBufferedImageServer("arrow.tif", img));
        PathObject line = PathObjects.createAnnotationObject(
                ROIs.createLineROI(20, 50, 180, 50, ImagePlane.getDefaultPlane()),
                PathClass.fromString("Pointer", 0xFF0000));
        if (arrowhead != null) {
            line.getMetadata().put("arrowhead", arrowhead);
        }
        imageData.getHierarchy().addObject(line);
        return imageData;
    }

    private RenderedExportConfig.Builder config() {
        return new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.OBJECT_OVERLAY)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW)
                .downsample(1.0)
                .outputDirectory(tempDir.toFile())
                .includeAnnotations(true);
    }

    /** True if the pixel is red on the black image, as the line and its head are drawn. */
    private static boolean red(BufferedImage img, int x, int y) {
        int rgb = img.getRGB(x, y);
        return ((rgb >> 16) & 0xFF) >= 0x60 && ((rgb >> 8) & 0xFF) < 0x40;
    }

    @Test
    void rasterExportDrawsTheHeadBesideTheLineEnd() throws Exception {
        var arrow = RenderedImageExporter.renderToImage(imageWithLine(">"), null, null,
                config().build(), "arrow.tif");
        var plain = RenderedImageExporter.renderToImage(imageWithLine(null), null, null,
                config().build(), "arrow.tif");
        // 10 px back from the tip and 4 px off the line: inside the head, outside a bare line
        assertTrue(red(arrow, 170, 46) && red(arrow, 170, 54), "no arrowhead at the end");
        assertFalse(red(plain, 170, 46), "a line without an arrowhead got one");
        assertFalse(red(arrow, 30, 46), "a head was drawn at the start of a '>' arrow");
    }

    @Test
    void panelCellOfAnAnnotationRegionDrawsTheHead() throws Exception {
        var cfg = config()
                .regionType(RenderedExportConfig.RegionType.ALL_ANNOTATIONS)
                .paddingPixels(10).build();
        var cell = RenderedImageExporter.renderCell(imageWithLine("<>"), null, null, cfg, null,
                "arrow.tif").image();
        // Region is x 10..190, y 40..60 (padded line bounds): the line runs at y 10, from x 10 to 170
        assertTrue(red(cell, 160, 14), "no head at the end in the panel cell");
        assertTrue(red(cell, 20, 14), "no head at the start in the panel cell");
        assertFalse(red(cell, 90, 14), "the middle of the line is not a head");
    }

    private String exportSvg(String arrowhead) throws Exception {
        var cfg = config().format(OutputFormat.SVG).build();
        RenderedImageExporter.exportWithObjectOverlay(imageWithLine(arrowhead), cfg, "arrow.tif", 0);
        File out = new File(tempDir.toFile(), cfg.buildOutputFilename("arrow.tif"));
        return Files.readString(out.toPath(), StandardCharsets.UTF_8);
    }

    private static int count(String text, String part) {
        int n = 0;
        for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + 1)) {
            n++;
        }
        return n;
    }

    @Test
    void svgExportDrawsEachHeadAsAVectorPath() throws Exception {
        assertEquals(1, count(exportSvg(">"), "_arrowhead"), "an end arrow needs one head");
        assertEquals(2, count(exportSvg("<>"), "_arrowhead"), "a double arrow needs two heads");
        assertEquals(0, count(exportSvg(null), "_arrowhead"), "a plain line has no head");
    }

    @Test
    void svgHeadMatchesQuPathsTriangle() {
        var roi = ROIs.createLineROI(20, 50, 180, 50, ImagePlane.getDefaultPlane());
        var heads = RenderedImageExporter.arrowheadShapes(roi, ">", 1.0, 2.0);
        assertEquals(1, heads.size());
        var b = heads.get(0).getBounds2D();
        // QuPath: width 6 x stroke, length min(width, line length / 3), tip at the line end
        assertEquals(168, b.getMinX(), 1e-6);
        assertEquals(180, b.getMaxX(), 1e-6);
        assertEquals(44, b.getMinY(), 1e-6);
        assertEquals(56, b.getMaxY(), 1e-6);
        assertEquals(List.of(), RenderedImageExporter.arrowheadShapes(roi, "", 1.0, 2.0));
    }

    @Test
    void scriptPaintsAnnotationsWithQuPathsPainterWhichDrawsTheHeads() {
        var script = RenderedScriptGenerator.generate(config().build());
        assertTrue(script.contains(
                "PathObjectPainter.paintSpecifiedObjects(gCopy, paintable, overlayOptions, null, downsample)"));
        assertTrue(script.contains("o.hasROI() && ((o.isAnnotation() && includeAnnotations"));
    }
}
