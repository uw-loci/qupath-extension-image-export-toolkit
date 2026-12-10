package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import qupath.lib.display.ImageDisplay;
import qupath.lib.display.settings.ChannelColor;
import qupath.lib.display.settings.ChannelSettings;
import qupath.lib.display.settings.DisplaySettingUtils;
import qupath.lib.display.settings.ImageDisplaySettings;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.WrappedBufferedImageServer;

/** An export applies its display settings without changing the image's own saved display. */
class SavedDisplayUnchangedTest {

    private static final String DISPLAY_KEY = ImageDisplay.class.getName();

    @TempDir
    Path tempDir;

    /** A 100 x 100 8-bit gray image: rows 0-49 are 0, rows 50-99 are 128. */
    private static ImageData<BufferedImage> image() {
        var img = new BufferedImage(100, 100, BufferedImage.TYPE_BYTE_GRAY);
        var raster = img.getRaster();
        for (int y = 50; y < 100; y++) {
            for (int x = 0; x < 100; x++) {
                raster.setSample(x, y, 0, 128);
            }
        }
        return new ImageData<>(new WrappedBufferedImageServer("gray.tif", img),
                ImageData.ImageType.FLUORESCENCE);
    }

    private static String channelName(ImageData<BufferedImage> data) {
        String name = data.getServer().getChannel(0).getName();
        return name.contains("Channel 1") || name.endsWith(" (C1)") ? name : name + " (C1)";
    }

    private RenderedExportConfig config(ImageData<BufferedImage> data,
                                        RenderedExportConfig.DisplaySettingsMode mode) {
        var settings = ImageDisplaySettings.create("captured", 1.0, false,
                List.of(ChannelSettings.create(channelName(data), 50, 200,
                        ChannelColor.fromRGB(255, 0, 0), true)));
        return new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.NONE)
                .displaySettingsMode(mode)
                .capturedDisplaySettings(settings)
                .includeAnnotations(false)
                .includeDetections(false)
                .outputDirectory(tempDir.toFile())
                .downsample(1)
                .format(OutputFormat.PNG)
                .build();
    }

    @ParameterizedTest
    @EnumSource(value = RenderedExportConfig.DisplaySettingsMode.class,
            names = {"CURRENT_VIEWER", "SAVED_PRESET", "GLOBAL_MATCHED"})
    void imageWithoutSavedDisplayStillHasNone(RenderedExportConfig.DisplaySettingsMode mode)
            throws Exception {
        var data = image();
        var channelsBefore = data.getServer().getMetadata().getChannels();
        assertNull(data.getProperty(DISPLAY_KEY));

        var cfg = config(data, mode);
        RenderedImageExporter.exportWithObjectOverlay(data, cfg, "gray", 0);

        assertNull(data.getProperty(DISPLAY_KEY), "saved display written by " + mode);
        assertEquals(channelsBefore, data.getServer().getMetadata().getChannels());
        var out = ImageIO.read(new File(cfg.getOutputDirectory(), cfg.buildOutputFilename("gray")));
        int rgb = out.getRGB(10, 75);
        assertEquals(Math.round((128 - 50) / 150.0 * 255), (rgb >> 16) & 0xFF, 1.0,
                "the export still draws the captured range and color");
        assertEquals(0, (rgb >> 8) & 0xFF);
    }

    @ParameterizedTest
    @EnumSource(value = RenderedExportConfig.DisplaySettingsMode.class,
            names = {"CURRENT_VIEWER", "SAVED_PRESET", "GLOBAL_MATCHED"})
    void savedDisplayIsKept(RenderedExportConfig.DisplaySettingsMode mode) throws Exception {
        var data = image();
        var own = ImageDisplay.create(data);
        DisplaySettingUtils.applySettingsToDisplay(own, ImageDisplaySettings.create("own", 1.0, false,
                List.of(ChannelSettings.create(channelName(data), 10, 90, null, true))));
        own.saveChannelColorProperties();
        Object before = data.getProperty(DISPLAY_KEY);
        assertNotNull(before);

        RenderedImageExporter.exportWithObjectOverlay(data, config(data, mode), "gray", 0);

        assertEquals(before, data.getProperty(DISPLAY_KEY), "saved display changed by " + mode);
    }
}
