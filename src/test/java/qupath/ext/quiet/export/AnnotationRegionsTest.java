package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import qupath.lib.images.ImageData;
import qupath.lib.images.servers.WrappedBufferedImageServer;
import qupath.lib.objects.PathObjects;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.regions.ImagePlane;
import qupath.lib.roi.ROIs;

class AnnotationRegionsTest {

    @TempDir
    File tempDir;

    private static ImageData<BufferedImage> image(int[][] boxes) {
        var data = new ImageData<>(new WrappedBufferedImageServer("img.tif",
                new BufferedImage(200, 200, BufferedImage.TYPE_BYTE_GRAY)));
        for (int[] b : boxes) {
            data.getHierarchy().addObject(PathObjects.createAnnotationObject(
                    ROIs.createRectangleROI(b[0], b[1], 10, 10, ImagePlane.getDefaultPlane()),
                    PathClass.fromString("Tumor")));
        }
        return data;
    }

    private RenderedExportConfig config() {
        return new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.NONE)
                .regionType(RenderedExportConfig.RegionType.ALL_ANNOTATIONS)
                .outputDirectory(tempDir).build();
    }

    @Test
    void regionsAreNumberedTopToBottomThenLeftToRightWhateverTheHierarchyOrder() {
        int[][] boxes = {{150, 150}, {20, 150}, {150, 20}, {20, 20}, {80, 80}, {5, 80}};
        for (int round = 0; round < 20; round++) {
            var regions = AnnotationRegions.list(image(boxes), config());
            var got = regions.stream().map(r -> r.suffix() + "@" + r.x() + "," + r.y()).toList();
            assertEquals(List.of("_Tumor_0@20,20", "_Tumor_1@150,20", "_Tumor_2@5,80",
                    "_Tumor_3@80,80", "_Tumor_4@20,150", "_Tumor_5@150,150"), got);
        }
    }

    @Test
    void generatedScriptSortsAnnotationsTheSameWay() {
        String script = RenderedScriptGenerator.generate(config());
        assertTrue(script.contains("annotations = annotations.findAll { it.getROI() != null }.sort(false)"),
                "script does not sort annotations");
        assertTrue(script.contains("(a.getROI().getBoundsY() <=> b.getROI().getBoundsY()) ?: "
                + "(a.getROI().getBoundsX() <=> b.getROI().getBoundsX())"), "script sort keys");

        // Run the script's own sort lines and compare with the export's order
        int start = script.indexOf("        def annClass");
        int end = script.indexOf("        if (annotations.isEmpty())", start);
        String sortCode = script.substring(start, end) + "annotations";
        var data = image(new int[][]{{150, 150}, {20, 150}, {150, 20}, {20, 20}, {80, 80}, {5, 80}});
        var cc = new org.codehaus.groovy.control.CompilerConfiguration();
        cc.addCompilationCustomizers(new org.codehaus.groovy.control.customizers.ImportCustomizer()
                .addImports("qupath.lib.objects.classes.PathClass"));
        var binding = new groovy.lang.Binding();
        binding.setVariable("annotations", data.getHierarchy().getAnnotationObjects());
        @SuppressWarnings("unchecked")
        var sorted = (List<qupath.lib.objects.PathObject>) new groovy.lang.GroovyShell(binding, cc)
                .evaluate(sortCode);
        var expected = AnnotationRegions.list(data, config()).stream().map(r -> r.annotation()).toList();
        assertEquals(expected, sorted);
    }
}
