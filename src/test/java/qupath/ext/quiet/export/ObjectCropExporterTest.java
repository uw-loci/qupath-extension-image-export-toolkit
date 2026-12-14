package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BandedSampleModel;
import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.awt.image.Raster;
import java.awt.image.WritableRaster;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import qupath.lib.color.ColorModelFactory;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageChannel;
import qupath.lib.images.servers.WrappedBufferedImageServer;
import qupath.lib.objects.PathObjects;
import qupath.lib.roi.ROIs;

/**
 * Object crops written by {@link ObjectCropExporter}: every crop counted as
 * exported exists on disk, and a format that cannot hold the image is an
 * error that names the reason.
 */
class ObjectCropExporterTest {

    @TempDir
    File tempDir;

    /** A 16-bit image with one band per channel, as a fluorescence server returns it. */
    static BufferedImage multichannel(int nChannels) {
        var sampleModel = new BandedSampleModel(DataBuffer.TYPE_USHORT, 64, 64, nChannels);
        WritableRaster raster = Raster.createWritableRaster(sampleModel, null);
        var colorModel = ColorModelFactory.createColorModel(
                qupath.lib.images.servers.PixelType.UINT16, ImageChannel.getDefaultChannelList(nChannels));
        return new BufferedImage(colorModel, raster, false, null);
    }

    private static ImageData<BufferedImage> imageDataWithDetections(BufferedImage img, int nDetections) {
        var server = new WrappedBufferedImageServer("crops", img);
        var imageData = new ImageData<>(server);
        for (int i = 0; i < nDetections; i++) {
            imageData.getHierarchy().addObject(PathObjects.createDetectionObject(
                    ROIs.createRectangleROI(20 + i, 20 + i, 8, 8, null)));
        }
        return imageData;
    }

    private long filesWritten() throws IOException {
        try (Stream<java.nio.file.Path> walk = Files.walk(tempDir.toPath())) {
            return walk.filter(Files::isRegularFile).count();
        }
    }

    private ObjectCropConfig config(OutputFormat format) {
        return new ObjectCropConfig.Builder()
                .cropSize(16)
                .format(format)
                .outputDirectory(tempDir)
                .build();
    }

    @Test
    void rgbCropsAreAllWritten() throws Exception {
        var img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        var imageData = imageDataWithDetections(img, 3);

        int exported = ObjectCropExporter.exportObjectCrops(imageData, config(OutputFormat.PNG), "img");

        assertEquals(3, exported);
        assertEquals(3, filesWritten());
    }

    @Test
    void cropsTheFormatCannotHoldFailWithTheReason() throws Exception {
        var imageData = imageDataWithDetections(multichannel(5), 3);

        IOException e = assertThrows(IOException.class,
                () -> ObjectCropExporter.exportObjectCrops(imageData, config(OutputFormat.PNG), "img"));

        String msg = e.getMessage();
        assertTrue(msg.contains("PNG"), msg);
        assertTrue(msg.contains("5 channels"), msg);
        assertTrue(msg.contains("16-bit"), msg);
        assertEquals(0, filesWritten());
    }

    @Test
    void cropsWhoseWriterThrowsFailWithTheReasonAndLeaveNoFile() throws Exception {
        // The Java TIFF writer rejects QuPath's multichannel color model with an exception.
        var imageData = imageDataWithDetections(multichannel(5), 3);

        IOException e = assertThrows(IOException.class,
                () -> ObjectCropExporter.exportObjectCrops(imageData, config(OutputFormat.TIFF), "img"));

        String msg = e.getMessage();
        assertTrue(msg.contains("TIFF"), msg);
        assertTrue(msg.contains("5 channels"), msg);
        assertEquals(0, filesWritten());
    }
}
