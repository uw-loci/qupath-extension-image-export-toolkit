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

    /** Channel A varies, channel B is constant; both red. */
    private static WrappedBufferedImageServer twoChannel() {
        return twoChannel(0xFF0000, 0xFF0000);
    }

    /** Channel A varies, channel B is constant, in the given colors. */
    private static WrappedBufferedImageServer twoChannel(int colorA, int colorB) {
        var channels = List.of(ImageChannel.getInstance("A", colorA),
                ImageChannel.getInstance("B", colorB));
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

    @Test
    void globalMatchedJudgesTheColorsOfTheFirstImageOfItsKind() {
        var first = new ImageData<>(twoChannel(0xFF0000, 0x00FF00), ImageData.ImageType.FLUORESCENCE);
        var second = new ImageData<>(twoChannel(0x00FF00, 0x00FF00), ImageData.ImageType.FLUORESCENCE);
        var matched = new RenderedExportConfig.Builder().classifierName("t").outputDirectory(tempDir)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.GLOBAL_MATCHED).build();
        var analyzer = new ImageContextReader.DisplayAnalyzer(matched);
        analyzer.analyze(ImageContextReader.read("first", first), first);
        var ctx = analyzer.analyze(ImageContextReader.read("second", second), second);
        assertEquals(List.of(0xFF0000, 0x00FF00), ctx.visibleChannels().stream()
                .map(c -> c.color() & 0xFFFFFF).toList(),
                "the export draws the second image in the first image's colors");
        assertEquals(List.of("B"), ctx.emptyVisibleChannels());
    }
}
