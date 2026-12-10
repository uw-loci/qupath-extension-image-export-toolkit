package qupath.ext.quiet.advice;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BandedSampleModel;
import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.awt.image.Raster;
import java.io.File;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import qupath.ext.quiet.export.RenderedExportConfig;
import qupath.lib.images.ImageData;
import qupath.lib.color.ColorModelFactory;
import qupath.lib.images.servers.ImageChannel;
import qupath.lib.images.servers.PixelCalibration;
import qupath.lib.images.servers.PixelType;
import qupath.lib.images.servers.WrappedBufferedImageServer;

/** Tests for {@link ImageContextReader} on a synthetic two-channel image. */
class ImageContextReaderTest {

    @TempDir
    File tempDir;

    /** Channel A varies, channel B is constant. */
    private static WrappedBufferedImageServer twoChannel() {
        var channels = List.of(ImageChannel.getInstance("A", 0xFF0000),
                ImageChannel.getInstance("B", 0xFF0000));
        var raster = Raster.createWritableRaster(
                new BandedSampleModel(DataBuffer.TYPE_USHORT, 64, 64, 2), null);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                raster.setSample(x, y, 0, x * 10 + y);
                raster.setSample(x, y, 1, 7);
            }
        }
        var cm = ColorModelFactory.createColorModel(PixelType.UINT16, channels);
        return new WrappedBufferedImageServer("fl", new BufferedImage(cm, raster, false, null),
                channels);
    }

    private ImageData<BufferedImage> data() {
        return new ImageData<>(twoChannel(), ImageData.ImageType.FLUORESCENCE);
    }

    private RenderedExportConfig config() {
        return new RenderedExportConfig.Builder().classifierName("t")
                .outputDirectory(tempDir).build();
    }

    @Test
    void findsTheConstantChannelAndTheSharedColor() throws Exception {
        var data = data();
        var ctx = ImageContextReader.withDisplayAnalysis(
                ImageContextReader.read("img", data), data, config());
        assertEquals(List.of("B"), ctx.emptyVisibleChannels());
        assertEquals(2, ctx.visibleChannels().size());
        assertEquals(ctx.visibleChannels().get(0).color() & 0xFFFFFF,
                ctx.visibleChannels().get(1).color() & 0xFFFFFF);
        assertEquals("img", ctx.name());
    }

    @Test
    void rawExportsAreNotAnalyzed() {
        var data = data();
        var raw = new RenderedExportConfig.Builder().classifierName("t").outputDirectory(tempDir)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW).build();
        var ctx = ImageContextReader.withDisplayAnalysis(
                ImageContextReader.read("img", data), data, raw);
        assertNull(ctx.visibleChannels());
        assertNull(ctx.emptyVisibleChannels());
    }

    @Test
    void pixelSizeEditedInQuPathIsDetected() {
        var data = data();
        assertFalse(ImageContextReader.read("img", data).pixelSizeEdited());
        var server = data.getServer();
        server.setMetadata(new qupath.lib.images.servers.ImageServerMetadata.Builder(
                server.getMetadata()).pixelSizeMicrons(0.5, 0.5).build());
        var ctx = ImageContextReader.read("img", data);
        assertTrue(ctx.pixelSizeEdited());
        assertEquals(0.5, ctx.pixelSizeMicrons(), 1e-9);
        assertTrue(Double.isNaN(ctx.originalPixelSizeMicrons()));
        assertNotNull(PixelCalibration.getDefaultInstance());
    }
}
