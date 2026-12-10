package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageChannel;
import qupath.lib.images.servers.PixelCalibration;

/** export_info.txt states the resolution a target DPI actually gave. */
class ExportInfoTargetDpiTest {

    @TempDir
    Path tempDir;

    private String write(int targetDpi) throws Exception {
        var group = new ExportMetadataWriter.ChannelGroup(
                List.of(ImageChannel.getInstance("DAPI", 0xFFFFFF)),
                ImageData.ImageType.FLUORESCENCE, null,
                new PixelCalibration.Builder().pixelSizeMicrons(0.5, 0.5).build(),
                List.of("a.png"), null);
        var config = new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.NONE)
                .outputDirectory(tempDir.toFile())
                .downsample(4)
                .targetDpi(targetDpi)
                .format(OutputFormat.PNG)
                .build();
        ExportMetadataWriter.writeExportInfo(List.of(group), config.getDownsample(),
                ExportCategory.RENDERED, config, null, tempDir.toFile(), true);
        return Files.readString(tempDir.resolve("export_info.txt"), StandardCharsets.UTF_8);
    }

    @Test
    void targetDpiStatesTheResolvedDownsampleNotTheConfiguredOne() throws Exception {
        String info = write(1200);
        assertFalse(info.contains("Downsample: 4x"), info);
        assertFalse(info.contains("2 um/px"), info);
        assertTrue(info.contains("Resolution: set by target DPI 1200"), info);
        assertTrue(info.contains("Pixel Size: 21.1667 um/px (downsample 42.3333x from 0.5 um/px)"), info);
    }

    @Test
    void downsampleModeIsUnchanged() throws Exception {
        String info = write(0);
        assertTrue(info.contains("Downsample: 4x"), info);
        assertTrue(info.contains("Pixel Size: 2 um/px (downsample 4x from 0.5 um/px)"), info);
    }
}
