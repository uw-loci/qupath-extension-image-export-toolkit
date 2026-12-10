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
import qupath.ext.quiet.preferences.QuietPreferences;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.WrappedBufferedImageServer;
import qupath.lib.objects.PathObject;
import qupath.lib.objects.PathObjects;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.regions.ImagePlane;
import qupath.lib.roi.ROIs;

/**
 * Annotations of a chosen class are drawn as their name only, centered on the annotation,
 * in the readable-text style; their shape and legend row are left out.
 */
class AnnotationTextTest {

    @TempDir
    Path tempDir;

    private Script helpers;

    @BeforeEach
    void loadHelpers() throws IOException {
        try (var in = RenderedScriptGenerator.class.getResourceAsStream("text-overlay-helpers.groovy")) {
            helpers = new GroovyShell().parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    /** Black 300 x 200 image: a "Label" rectangle named "Tumor" and a "Stroma" rectangle. */
    private static ImageData<BufferedImage> image(String labelName) {
        var img = new BufferedImage(300, 200, BufferedImage.TYPE_INT_RGB);
        var imageData = new ImageData<>(new WrappedBufferedImageServer("text.tif", img));
        var plane = ImagePlane.getDefaultPlane();
        PathObject label = PathObjects.createAnnotationObject(
                ROIs.createRectangleROI(100, 80, 60, 40, plane), PathClass.fromString("Label", 0x00FF00));
        label.setName(labelName);
        imageData.getHierarchy().addObject(label);
        imageData.getHierarchy().addObject(PathObjects.createAnnotationObject(
                ROIs.createRectangleROI(20, 20, 40, 40, plane), PathClass.fromString("Stroma", 0xFF0000)));
        return imageData;
    }

    private RenderedExportConfig.Builder config() {
        return new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.OBJECT_OVERLAY)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW)
                .downsample(1.0)
                .outputDirectory(tempDir.toFile())
                .includeAnnotations(true)
                .textBackground(TextBackground.OUTLINE)
                .textColorHex("#FFFFFF");
    }

    private static boolean dark(BufferedImage img, int x, int y) {
        return (img.getRGB(x, y) & 0xFFFFFF) == 0;
    }

    private static int whitePixels(BufferedImage img, int x0, int y0, int x1, int y1) {
        int n = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                if ((img.getRGB(x, y) & 0xFFFFFF) == 0xFFFFFF) {
                    n++;
                }
            }
        }
        return n;
    }

    @Test
    void offByDefaultTheShapeIsDrawnAndNoText() throws Exception {
        var img = RenderedImageExporter.renderToImage(image("Tumor"), null, null, config().build(), "text.tif");
        assertFalse(dark(img, 100, 100), "the Label rectangle's left edge should be drawn");
        assertEquals(0, whitePixels(img, 105, 85, 155, 115), "no text without the option");
    }

    @Test
    void labelClassIsDrawnAsItsNameOnly() throws Exception {
        var cfg = config().annotationTextClass("Label").build();
        var img = RenderedImageExporter.renderToImage(image("Tumor"), null, null, cfg, "text.tif");
        for (int y = 80; y <= 120; y++) {
            assertTrue(dark(img, 100, y) && dark(img, 160, y), "the Label shape was drawn at y " + y);
        }
        assertTrue(whitePixels(img, 105, 85, 155, 115) > 20, "the name is not drawn");
        assertFalse(dark(img, 20, 40), "the Stroma rectangle must still be drawn");
    }

    @Test
    void unnamedLabelDrawsNothing() throws Exception {
        var cfg = config().annotationTextClass("Label").build();
        var img = RenderedImageExporter.renderToImage(image(null), null, null, cfg, "text.tif");
        assertEquals(0, whitePixels(img, 90, 70, 170, 130));
        assertTrue(dark(img, 100, 100));
    }

    @Test
    void svgWritesTheNameAsTextAndNoShape() throws Exception {
        var cfg = config().annotationTextClass("Label").format(OutputFormat.SVG).build();
        var imageData = image("Tumor");
        String id = imageData.getHierarchy().getAnnotationObjects().stream()
                .filter(o -> "Tumor".equals(o.getName())).findFirst().orElseThrow().getID().toString();
        RenderedImageExporter.exportWithObjectOverlay(imageData, cfg, "text.tif", 0);
        String svg = Files.readString(new File(tempDir.toFile(), cfg.buildOutputFilename("text.tif")).toPath(),
                StandardCharsets.UTF_8);
        assertTrue(svg.contains(">Tumor</text>"), "the name is not SVG text");
        assertFalse(svg.contains(id), "the Label annotation was drawn as a shape");
        assertTrue(svg.contains("Stroma_"), "the Stroma annotation is missing");
    }

    @Test
    void objectLegendLeavesTheLabelClassOut() throws Exception {
        var cfg = config().annotationTextClass("Label").showObjectLegend(true).build();
        var legend = RenderedImageExporter.legendContent(image("Tumor"), null, cfg, 0, 0, 300, 200, 1.0, true);
        assertEquals(List.of("Stroma"), legend.objects().stream().map(LegendRenderer.Entry::name).toList());
    }

    @Test
    void labelNearTheEdgeStaysInsideTheImage() {
        var img = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        AnnotationTextRenderer.drawCentered(g, "Necrosis", 199, 99, 16, 200, 100,
                Color.WHITE, TextBackground.OUTLINE, TextRenderUtils.Backdrop.of(img));
        g.dispose();
        assertTrue(whitePixels(img, 100, 60, 200, 100) > 20, "text clamped into the lower right corner");
    }

    @Test
    void scriptDrawsTheSamePixelsAsQuIET() {
        int checked = 0;
        for (String kind : List.of("light", "dark", "busy")) {
            var base = TextOverlayParityTest.backdrop(kind, 300, 200);
            var imageData = new ImageData<>(new WrappedBufferedImageServer("text.tif", base));
            var plane = ImagePlane.getDefaultPlane();
            for (var spot : new int[][]{{100, 80}, {280, 190}, {0, 0}}) {
                var a = PathObjects.createAnnotationObject(
                        ROIs.createRectangleROI(spot[0], spot[1], 20, 10, plane), PathClass.fromString("Label"));
                a.setName("Tumor " + spot[0]);
                imageData.getHierarchy().addObject(a);
            }
            imageData.getHierarchy().addObject(PathObjects.createAnnotationObject(
                    ROIs.createPointsROI(150, 40, plane), PathClass.fromString("Label")));
            for (var background : TextBackground.values()) {
                for (Color fixed : new Color[]{null, new Color(0, 0, 128)}) {
                    for (int fontSize : new int[]{0, 22}) {
                        var cfg = new RenderedExportConfig.AnnotationTextConfig("Label", fontSize);
                        var java = copy(base);
                        Graphics2D g = java.createGraphics();
                        int drawn = AnnotationTextRenderer.draw(g, imageData, cfg, 0, 0, 300, 200, 300, 200, 1.0,
                                fixed, background, TextRenderUtils.Backdrop.of(java));
                        g.dispose();
                        assertEquals(3, drawn, "three named labels");
                        var groovy = copy(base);
                        g = groovy.createGraphics();
                        helpers.invokeMethod("quietDrawAnnotationText", new Object[]{g, groovy, imageData,
                                Map.of("annotationTextClass", "Label", "annotationTextFontSize", fontSize),
                                0, 0, 300, 200, 300, 200, 1.0d, fixed, background.name()});
                        g.dispose();
                        assertEquals(0, differing(java, groovy), kind + " " + background + " " + fixed);
                        checked++;
                    }
                }
            }
        }
        assertEquals(36, checked);
    }

    @Test
    void scriptLeavesTheLabelClassOutOfTheLegend() {
        var imageData = image("Tumor");
        var java = LegendContent.objectEntries(imageData, 0, 0, 300, 200, true, false, false,
                AnnotationTextRenderer.drawnAsText(new RenderedExportConfig.AnnotationTextConfig("Label", 0)));
        @SuppressWarnings("unchecked")
        var groovy = (List<Map<String, Object>>) helpers.invokeMethod("quietObjectEntries",
                new Object[]{imageData, 0, 0, 300, 200, true, false, false, "Label"});
        assertEquals(1, java.size());
        assertEquals(java.size(), groovy.size());
        assertEquals("Stroma", groovy.get(0).get("name"));
    }

    @Test
    void generatedScriptCarriesTheSettingAndSkipsTheShapes() {
        var script = RenderedScriptGenerator.generate(config().annotationTextClass("Label")
                .annotationTextFontSize(18).build());
        assertTrue(script.contains("def annotationTextClass = \"Label\""), script.lines()
                .filter(l -> l.contains("annotationText")).toList().toString());
        assertTrue(script.contains("def annotationTextFontSize = 18"));
        assertTrue(script.contains("!quietIsAnnotationText(o, annotationTextClass)"));
        var off = RenderedScriptGenerator.generate(config().build());
        assertTrue(off.contains("def annotationTextClass = null"));
    }

    @Test
    void generatedScriptsWithAnnotationTextCompile() {
        var objects = config().annotationTextClass("Label").build();
        var classifier = RenderedExportConfig.Builder.from(objects)
                .renderMode(RenderedExportConfig.RenderMode.CLASSIFIER_OVERLAY).classifierName("c").build();
        var perAnnotation = RenderedExportConfig.Builder.from(objects)
                .regionType(RenderedExportConfig.RegionType.ALL_ANNOTATIONS).build();
        var density = RenderedExportConfig.Builder.from(objects)
                .renderMode(RenderedExportConfig.RenderMode.DENSITY_MAP_OVERLAY).densityMapName("d").build();
        for (var cfg : List.of(objects, classifier, perAnnotation, density)) {
            String script = RenderedScriptGenerator.generate(cfg);
            assertDoesNotThrow(() -> new GroovyShell().parse(script), cfg.getRenderMode().name());
        }
    }

    @Test
    void exportRecordNamesTheSettingOnlyWhenItIsOn() {
        var on = ExportMetadataWriter.textOverlayLines(config().annotationTextClass("Label").build());
        assertTrue(on.contains("Annotation text: annotations of class \"Label\" drawn as their name only,"
                + " centered on each annotation, font auto"), on.toString());
        var off = ExportMetadataWriter.textOverlayLines(config().build());
        assertTrue(off.stream().noneMatch(l -> l.startsWith("Annotation text")));
    }

    @Test
    void recipeWithoutTheSettingLoadsItsDefault() {
        var filled = QuietPreferences.withRecipeDefaults(Map.of("quiet.rendered.downsample", "2"));
        assertEquals("", filled.get("quiet.rendered.annotationTextClass"));
        assertEquals("0", filled.get("quiet.rendered.annotationTextFontSize"));
        assertEquals("2", filled.get("quiet.rendered.downsample"));
        var kept = QuietPreferences.withRecipeDefaults(Map.of("quiet.rendered.annotationTextClass", "Label"));
        assertEquals("Label", kept.get("quiet.rendered.annotationTextClass"));
    }

    private static BufferedImage copy(BufferedImage src) {
        var out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        var g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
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
}
