package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import groovy.lang.GroovyShell;
import groovy.lang.Script;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.WrappedBufferedImageServer;
import qupath.lib.objects.PathObjects;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.regions.ImagePlane;
import qupath.lib.roi.ROIs;

/**
 * "Show names" draws each drawn object's name above it in QuIET's text style, keeping the
 * shape; detection names only at full resolution, as QuPath's viewer shows them.
 */
class ShowNamesTest {

    @TempDir
    Path tempDir;

    private Script helpers;

    @BeforeEach
    void loadHelpers() throws IOException {
        try (var in = RenderedScriptGenerator.class.getResourceAsStream("text-overlay-helpers.groovy")) {
            helpers = new GroovyShell().parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /** Black 300 x 200 image: a named "Tumor" rectangle and a named detection. */
    private static ImageData<BufferedImage> image() {
        var img = new BufferedImage(300, 200, BufferedImage.TYPE_INT_RGB);
        var imageData = new ImageData<>(new WrappedBufferedImageServer("n.tif", img));
        var plane = ImagePlane.getDefaultPlane();
        var a = PathObjects.createAnnotationObject(ROIs.createRectangleROI(50, 80, 100, 60, plane),
                PathClass.fromString("Tumor", 0xFF0000));
        a.setName("TumorRegionName");
        imageData.getHierarchy().addObject(a);
        var d = PathObjects.createDetectionObject(ROIs.createEllipseROI(220, 150, 20, 20, plane));
        d.setName("Cell7");
        imageData.getHierarchy().addObject(d);
        return imageData;
    }

    private RenderedExportConfig.Builder config(boolean names) {
        return new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.OBJECT_OVERLAY)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW)
                .downsample(1.0)
                .outputDirectory(tempDir.toFile())
                .includeAnnotations(true)
                .includeDetections(true)
                .showNames(names)
                .textBackground(TextBackground.OUTLINE)
                .textColorHex("#FFFFFF");
    }

    private static int white(BufferedImage img, int x0, int y0, int x1, int y1) {
        int n = 0;
        for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y1); y++) {
            for (int x = Math.max(0, x0); x < Math.min(img.getWidth(), x1); x++) {
                if ((img.getRGB(x, y) & 0xFFFFFF) == 0xFFFFFF) {
                    n++;
                }
            }
        }
        return n;
    }

    private static int differing(BufferedImage a, BufferedImage b) {
        int n = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) {
                    n++;
                }
            }
        }
        return n;
    }

    @Test
    void showNamesChangesTheImageAndKeepsTheShape() throws Exception {
        var off = RenderedImageExporter.renderToImage(image(), null, null, config(false).build(), "n.tif");
        var on = RenderedImageExporter.renderToImage(image(), null, null, config(true).build(), "n.tif");
        assertTrue(differing(off, on) > 0, "Show names changed no pixel");
        assertTrue(white(on, 40, 40, 160, 80) > 20, "no name above the annotation");
        assertEquals(0, white(off, 40, 40, 160, 80), "a name drawn with Show names off");
        assertNotEquals(0, on.getRGB(50, 110) & 0xFFFFFF, "the annotation's outline must still be drawn");
        assertTrue(white(on, 190, 110, 270, 152) > 10, "no name above the detection at full resolution");
    }

    @Test
    void detectionNamesOnlyAtFullResolution() throws Exception {
        var on = RenderedImageExporter.renderToImage(image(), null, null,
                config(true).downsample(2.0).build(), "n.tif");
        // Output 150 x 100: the detection sits at x 110..120, y 75..85; its name would go above it
        assertEquals(0, white(on, 90, 50, 150, 76), "a detection name drawn at downsample 2");
        assertTrue(white(on, 15, 15, 80, 41) > 10, "annotation names are drawn at any downsample");
    }

    @Test
    void panelCellDrawsNames() throws Exception {
        var cfg = config(true).regionType(RenderedExportConfig.RegionType.ALL_ANNOTATIONS)
                .selectedClassifications(List.of("Tumor")).paddingPixels(30).build();
        var cell = RenderedImageExporter.renderCell(image(), null, null, cfg, null, "n.tif").image();
        // Region x 20..180, y 50..170: the annotation's top is at cell y 30
        assertTrue(white(cell, 10, 5, 150, 30) > 20, "no name in the panel cell");
    }

    @Test
    void svgWritesNamesAsText() throws Exception {
        var cfg = config(true).format(OutputFormat.SVG).build();
        RenderedImageExporter.exportWithObjectOverlay(image(), cfg, "n.tif", 0);
        String svg = Files.readString(new File(tempDir.toFile(), cfg.buildOutputFilename("n.tif")).toPath(),
                StandardCharsets.UTF_8);
        assertTrue(svg.contains(">TumorRegionName</text>"), "the annotation name is not SVG text");
        assertTrue(svg.contains(">Cell7</text>"), "the detection name is not SVG text");
        assertTrue(svg.contains("Tumor_"), "the annotation shape is missing");
    }

    @Test
    void annotationsDrawnAsTextAreNotNamedTwice() throws Exception {
        var both = RenderedImageExporter.renderToImage(image(), null, null,
                config(true).annotationTextClass("Tumor").build(), "n.tif");
        assertEquals(0, white(both, 40, 40, 160, 80), "a text-only annotation also got a name above it");
        assertTrue(white(both, 60, 95, 140, 125) > 20, "the text-only name is missing");
    }

    @Test
    void scriptDrawsTheSamePixelsAsQuIET() {
        int checked = 0;
        for (String kind : List.of("light", "dark", "busy")) {
            var base = TextOverlayParityTest.backdrop(kind, 300, 200);
            var imageData = new ImageData<>(new WrappedBufferedImageServer("n.tif", base));
            var plane = ImagePlane.getDefaultPlane();
            for (var spot : new int[][]{{100, 80}, {280, 5}, {0, 150}}) {
                var a = PathObjects.createAnnotationObject(
                        ROIs.createRectangleROI(spot[0], spot[1], 20, 10, plane), PathClass.fromString("Tumor"));
                a.setName("Region " + spot[0]);
                imageData.getHierarchy().addObject(a);
            }
            var label = PathObjects.createAnnotationObject(ROIs.createPointsROI(150, 40, plane),
                    PathClass.fromString("Label"));
            label.setName("skip me");
            imageData.getHierarchy().addObject(label);
            var d = PathObjects.createDetectionObject(ROIs.createEllipseROI(200, 120, 10, 10, plane));
            d.setName("Cell");
            imageData.getHierarchy().addObject(d);
            for (var background : TextBackground.values()) {
                for (Color fixed : new Color[]{null, new Color(0, 0, 128)}) {
                    for (double downsample : new double[]{1.0, 2.0}) {
                        int outW = (int) Math.ceil(300 / downsample);
                        int outH = (int) Math.ceil(200 / downsample);
                        var java = new BufferedImage(outW, outH, BufferedImage.TYPE_INT_RGB);
                        Graphics2D g = java.createGraphics();
                        g.drawImage(base, 0, 0, outW, outH, null);
                        g.dispose();
                        var groovy = new BufferedImage(outW, outH, BufferedImage.TYPE_INT_RGB);
                        g = groovy.createGraphics();
                        g.drawImage(java, 0, 0, null);
                        g.dispose();

                        g = java.createGraphics();
                        var text = new RenderedExportConfig.AnnotationTextConfig("Label", 0);
                        int drawn = AnnotationTextRenderer.drawNames(g, imageData, text, List.of(), true, true,
                                0, 0, 300, 200, outW, outH, downsample, fixed, background,
                                TextRenderUtils.Backdrop.of(java));
                        g.dispose();
                        assertEquals(downsample == 1.0 ? 4 : 3, drawn);
                        g = groovy.createGraphics();
                        helpers.invokeMethod("quietDrawObjectNames", new Object[]{g, groovy, imageData,
                                Map.of("showNames", true, "includeAnnotations", true, "includeDetections", true,
                                        "annotationTextClass", "Label", "annotationTextFontSize", 0),
                                0, 0, 300, 200, outW, outH, downsample, fixed, background.name()});
                        g.dispose();
                        assertEquals(0, differing(java, groovy), kind + " " + background + " " + downsample);
                        checked++;
                    }
                }
            }
        }
        assertEquals(36, checked);
    }

    @Test
    void scriptPassesShowNamesToTheTextDrawing() {
        var script = RenderedScriptGenerator.generate(config(true).build());
        assertTrue(script.contains("showNames: showNames"), "the text settings map lacks showNames");
        assertDoesNotThrow(() -> new GroovyShell().parse(script));
    }
}
