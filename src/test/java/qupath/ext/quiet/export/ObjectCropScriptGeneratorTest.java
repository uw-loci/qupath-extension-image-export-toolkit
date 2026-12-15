package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests for {@link ObjectCropScriptGenerator}.
 */
class ObjectCropScriptGeneratorTest {

    @TempDir
    File tempDir;

    @Test
    void testScriptContainsImports() {
        var config = new ObjectCropConfig.Builder()
                .outputDirectory(tempDir)
                .build();

        String script = ScriptGenerator.generate(ExportCategory.OBJECT_CROPS, config);

        assertTrue(script.contains("import javax.imageio.ImageIO"));
        assertTrue(script.contains("import qupath.lib.regions.RegionRequest"));
    }

    @Test
    void testScriptContainsConfigValues() {
        var config = new ObjectCropConfig.Builder()
                .objectType(ObjectCropConfig.ObjectType.CELLS)
                .cropSize(128)
                .padding(16)
                .downsample(2.0)
                .labelFormat(ObjectCropConfig.LabelFormat.FILENAME_PREFIX)
                .format(OutputFormat.TIFF)
                .outputDirectory(tempDir)
                .build();

        String script = ScriptGenerator.generate(ExportCategory.OBJECT_CROPS, config);

        assertTrue(script.contains("\"CELLS\""), "Script should contain object type");
        assertTrue(script.contains("def cropSize = 128"), "Script should contain crop size");
        assertTrue(script.contains("def padding = 16"), "Script should contain padding");
        assertTrue(script.contains("2.0"), "Script should contain downsample");
        assertTrue(script.contains("\"FILENAME_PREFIX\""), "Script should contain label format");
        assertTrue(script.contains("\".tif\"") || script.contains("\"tif\""),
                "Script should contain TIFF format");
    }

    @Test
    void testScriptContainsObjectSwitch() {
        var config = new ObjectCropConfig.Builder()
                .outputDirectory(tempDir)
                .build();

        String script = ScriptGenerator.generate(ExportCategory.OBJECT_CROPS, config);

        assertTrue(script.contains("getDetectionObjects()"));
        assertTrue(script.contains("getCellObjects()"));
        assertTrue(script.contains("switch (objectType)"));
    }

    @Test
    void testScriptContainsSelectedClasses() {
        var config = new ObjectCropConfig.Builder()
                .outputDirectory(tempDir)
                .selectedClasses(List.of("Tumor", "Stroma"))
                .build();

        String script = ScriptGenerator.generate(ExportCategory.OBJECT_CROPS, config);

        assertTrue(script.contains("\"Tumor\""), "Script should contain Tumor class");
        assertTrue(script.contains("\"Stroma\""), "Script should contain Stroma class");
        assertTrue(script.contains("selectedClasses"), "Script should reference selectedClasses");
    }

    @Test
    void testScriptContainsEmptyClassesDefault() {
        var config = new ObjectCropConfig.Builder()
                .outputDirectory(tempDir)
                .build();

        String script = ScriptGenerator.generate(ExportCategory.OBJECT_CROPS, config);

        assertTrue(script.contains("def selectedClasses = []"),
                "Script should contain empty classes list when none selected");
    }

    @Test
    void testScriptContainsLabelFormatLogic() {
        var config = new ObjectCropConfig.Builder()
                .outputDirectory(tempDir)
                .labelFormat(ObjectCropConfig.LabelFormat.SUBDIRECTORY)
                .build();

        String script = ScriptGenerator.generate(ExportCategory.OBJECT_CROPS, config);

        assertTrue(script.contains("SUBDIRECTORY"),
                "Script should contain SUBDIRECTORY format reference");
        assertTrue(script.contains("labelFormat"),
                "Script should use labelFormat variable");
    }

    @Test
    void testScriptContainsRegionClamping() {
        var config = new ObjectCropConfig.Builder()
                .outputDirectory(tempDir)
                .build();

        String script = ScriptGenerator.generate(ExportCategory.OBJECT_CROPS, config);

        assertTrue(script.contains("Math.max(0,"), "Script should clamp coordinates");
        assertTrue(script.contains("Math.min("), "Script should clamp to image bounds");
    }

    @Test
    void testScriptIsAsciiOnly() {
        var config = new ObjectCropConfig.Builder()
                .cropSize(256)
                .padding(32)
                .downsample(4.0)
                .selectedClasses(List.of("Tumor", "Stroma", "Necrosis"))
                .outputDirectory(tempDir)
                .build();

        String script = ScriptGenerator.generate(ExportCategory.OBJECT_CROPS, config);
        for (int i = 0; i < script.length(); i++) {
            char c = script.charAt(i);
            assertTrue(c < 128,
                    "Non-ASCII character found at index " + i + ": U+" +
                    String.format("%04X", (int) c) + " '" + c + "'");
        }
    }

    @Test
    void testScriptWithWindowsPath() {
        File windowsDir = new File("C:\\Users\\test\\crops");
        var config = new ObjectCropConfig.Builder()
                .outputDirectory(windowsDir)
                .build();

        String script = ScriptGenerator.generate(ExportCategory.OBJECT_CROPS, config);

        assertFalse(script.contains("C:\\U"), "Unescaped backslash found");
        assertTrue(script.contains("C:\\\\"), "Backslashes should be escaped");
    }

    @Test
    void testScriptContainsExportSummary() {
        var config = new ObjectCropConfig.Builder()
                .outputDirectory(tempDir)
                .build();

        String script = ScriptGenerator.generate(ExportCategory.OBJECT_CROPS, config);

        assertTrue(script.contains("Exported"),
                "Script should contain export summary");
    }

    private String script() {
        var config = new ObjectCropConfig.Builder()
                .outputDirectory(tempDir)
                .build();
        return ScriptGenerator.generate(ExportCategory.OBJECT_CROPS, config);
    }

    private static String between(String script, String startMarker, String endMarker) {
        int start = script.indexOf(startMarker);
        int end = script.indexOf(endMarker, Math.max(start, 0));
        assertTrue(start >= 0 && end > start, "block not found in the generated script: " + startMarker);
        return script.substring(start, end);
    }

    private static final String IMPORTS =
            "import javax.imageio.ImageIO\nimport qupath.lib.images.writers.ImageWriterTools\n";

    /** Runs the lines of the generated script that write one crop, from the RGB branch to the counter. */
    private void runWriteBlock(boolean rgb, java.awt.image.BufferedImage crop, Object server, Object region,
            String imageFormat, File outputFile) {
        var binding = new groovy.lang.Binding();
        binding.setVariable("rgb", rgb);
        binding.setVariable("crop", crop);
        binding.setVariable("server", server);
        binding.setVariable("region", region);
        binding.setVariable("imageFormat", imageFormat);
        binding.setVariable("outputFile", outputFile);
        binding.setVariable("exported", 0);
        new groovy.lang.GroovyShell(binding).evaluate(
                IMPORTS + between(script(), "    if (rgb) {", "    exported++"));
    }

    /** Runs the lines of the generated script that check the format before the loop. */
    private void runFormatCheck(Object server, String imageFormat, java.util.List<?> objects) {
        var binding = new groovy.lang.Binding();
        binding.setVariable("server", server);
        binding.setVariable("imageFormat", imageFormat);
        binding.setVariable("objects", objects);
        new groovy.lang.GroovyShell(binding).evaluate(
                IMPORTS + between(script(), "boolean rgb = server.isRGB()", "def outDir"));
    }

    private static qupath.lib.images.servers.WrappedBufferedImageServer fluorescenceServer() {
        return new qupath.lib.images.servers.WrappedBufferedImageServer(
                "five", ObjectCropExporterTest.multichannel(5));
    }

    @Test
    void testScriptWritesACropTheFormatCanHold() {
        File out = new File(tempDir, "rgb.png");
        runWriteBlock(true, new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_RGB),
                null, null, "png", out);
        assertTrue(out.isFile());
    }

    @Test
    void testScriptFailsWhenACropIsNotWritten() {
        File out = new File(tempDir, "five.png");
        var crop = ObjectCropExporterTest.multichannel(5);

        Exception e = assertThrows(java.io.IOException.class,
                () -> runWriteBlock(true, crop, null, null, "png", out));

        assertTrue(e.getMessage().contains("PNG"), e.getMessage());
        assertTrue(e.getMessage().contains("5 channels"), e.getMessage());
        assertTrue(e.getMessage().contains("16-bit"), e.getMessage());
        assertFalse(out.exists());
    }

    @Test
    void testScriptWritesAFluorescenceCropAsTiffWithEveryChannel() throws Exception {
        File out = new File(tempDir, "five.tif");
        var server = fluorescenceServer();
        var region = qupath.lib.regions.RegionRequest.createInstance(server.getPath(), 1.0, 8, 8, 16, 16);

        runWriteBlock(false, null, server, region, "tif", out);

        try (var back = new qupath.imagej.images.servers.ImageJServer(out.toURI())) {
            assertEquals(5, back.nChannels());
            assertEquals(qupath.lib.images.servers.PixelType.UINT16, back.getPixelType());
            assertEquals(16, back.getWidth());
        }
    }

    @Test
    void testScriptRefusesPngForAFluorescenceImageBeforeTheLoop() {
        var server = fluorescenceServer();

        Exception e = assertThrows(java.io.IOException.class,
                () -> runFormatCheck(server, "png", List.of("one object")));

        assertTrue(e.getMessage().contains("'tif'"), e.getMessage());
        assertTrue(e.getMessage().contains("5 channels"), e.getMessage());
        assertTrue(e.getMessage().contains("16-bit"), e.getMessage());
    }

    @Test
    void testScriptFormatCheckAcceptsTiffAndRgb() {
        runFormatCheck(fluorescenceServer(), "tif", List.of("one object"));
        runFormatCheck(new qupath.lib.images.servers.WrappedBufferedImageServer("rgb",
                new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_RGB)),
                "png", List.of("one object"));
    }
}
