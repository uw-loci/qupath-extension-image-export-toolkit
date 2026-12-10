package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.WrappedBufferedImageServer;
import qupath.lib.objects.PathObjects;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.regions.ImagePlane;
import qupath.lib.roi.ROIs;

/** The object classes the record says were drawn. */
class RecordedObjectClassesTest {

    @TempDir
    Path tempDir;

    private static ImageData<BufferedImage> image() {
        var data = new ImageData<>(new WrappedBufferedImageServer("img.tif",
                new BufferedImage(100, 100, BufferedImage.TYPE_BYTE_GRAY)),
                ImageData.ImageType.FLUORESCENCE);
        var plane = ImagePlane.getDefaultPlane();
        data.getHierarchy().addObjects(List.of(
                PathObjects.createAnnotationObject(ROIs.createRectangleROI(10, 10, 20, 20, plane),
                        PathClass.fromString("Tumor")),
                PathObjects.createAnnotationObject(ROIs.createRectangleROI(50, 50, 20, 20, plane),
                        PathClass.fromString("Inset"))));
        return data;
    }

    private RenderedExportConfig.Builder config() {
        return new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.OBJECT_OVERLAY)
                .includeAnnotations(true)
                .outputDirectory(tempDir.toFile())
                .format(OutputFormat.PNG);
    }

    @Test
    void hiddenAnnotationClassesAreNotListedAsDrawn() {
        var cfg = config().hiddenAnnotationClasses(List.of("Inset")).build();
        assertEquals(List.of("Tumor"),
                ExportRecorder.objectClasses(image(), cfg, new int[]{0, 0, 100, 100}, false));
    }

    @Test
    void everyDrawnClassIsListedOtherwise() {
        var classes = ExportRecorder.objectClasses(image(), config().build(),
                new int[]{0, 0, 100, 100}, false);
        assertEquals(List.of("Inset", "Tumor"), classes.stream().sorted().toList());
    }
}
