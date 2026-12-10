package qupath.ext.quiet.advice;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import qupath.ext.quiet.export.ExportCategory;
import qupath.ext.quiet.export.RenderedExportConfig;

/** The per-image advice checks read up to a stated cap and say when the cap applies. */
class AdviceImageCapTest {

    @TempDir
    File tempDir;

    private RenderedExportConfig config() {
        return new RenderedExportConfig.Builder().classifierName("t").outputDirectory(tempDir).build();
    }

    private static List<ImageContext> images(int n) {
        var list = new ArrayList<ImageContext>();
        for (int i = 0; i < n; i++) {
            list.add(new ImageContext(true, "FLUORESCENCE", List.of("A"), List.of(0xFF0000), 1)
                    .withName("img" + i).withPixelSizes(0.5, 0.5));
        }
        return list;
    }

    @Test
    void capIsTheDuplicateCheckCap() {
        assertEquals(DuplicateImageChecker.MAX_IMAGES, PublicationAdviceChecker.MAX_IMAGES);
    }

    @Test
    void selectionOverTheCapIsReported() {
        int cap = PublicationAdviceChecker.MAX_IMAGES;
        var items = PublicationAdviceChecker.check(ExportCategory.RENDERED, config(),
                images(cap), cap + 10);
        var capItem = items.stream().filter(i -> i.title().contains("only part")).findFirst();
        assertTrue(capItem.isPresent(), items.toString());
        assertTrue(capItem.get().description().contains(
                "the first " + cap + " of " + (cap + 10) + " selected images"),
                capItem.get().description());
    }

    @Test
    void selectionWithinTheCapHasNoCapItem() {
        var items = PublicationAdviceChecker.check(ExportCategory.RENDERED, config(), images(3), 3);
        assertTrue(items.stream().noneMatch(i -> i.title().contains("only part")), items.toString());
    }
}
