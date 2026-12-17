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
    void rgbCropsAreByteIdenticalToAPlainImageIoWrite() throws Exception {
        var img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        var random = new java.util.Random(7);
        for (int y = 0; y < 64; y++)
            for (int x = 0; x < 64; x++)
                img.setRGB(x, y, random.nextInt(0x1000000));
        var imageData = imageDataWithDetections(img, 1);
        var server = imageData.getServer();
        // Detection centroid (24, 24), crop size 16: the region the exporter reads.
        var region = qupath.lib.regions.RegionRequest.createInstance(server.getPath(), 1.0, 16, 16, 16, 16);

        for (OutputFormat format : new OutputFormat[] {OutputFormat.PNG, OutputFormat.TIFF, OutputFormat.JPEG}) {
            var cfg = config(format);
            assertEquals(1, ObjectCropExporter.exportObjectCrops(imageData, cfg, "img"));
            File written = cfg.resolveOutputFile("img", "Unclassified", 1);
            File expected = new File(tempDir, "expected." + format.getExtension());
            String name = format == OutputFormat.TIFF ? "tiff" : format.getExtension();
            assertTrue(javax.imageio.ImageIO.write(server.readRegion(region), name, expected));
            org.junit.jupiter.api.Assertions.assertArrayEquals(
                    Files.readAllBytes(expected.toPath()), Files.readAllBytes(written.toPath()), format.name());
        }
    }

    /** A 5-channel 16-bit image with named channels, a 0.5 um pixel and a distinct value per channel and pixel. */
    private static ImageData<BufferedImage> fluorescenceWithDetections(int nDetections) {
        BufferedImage img = multichannel(5);
        for (int c = 0; c < 5; c++)
            for (int y = 0; y < 64; y++)
                for (int x = 0; x < 64; x++)
                    img.getRaster().setSample(x, y, c, 1000 * (c + 1) + 64 * y + x);
        var imageData = imageDataWithDetections(img, nDetections);
        var server = imageData.getServer();
        var channels = new java.util.ArrayList<ImageChannel>();
        String[] names = {"DAPI", "CD3", "CD8", "PanCK", "Ki67"};
        for (int c = 0; c < 5; c++)
            channels.add(ImageChannel.getInstance(names[c], ImageChannel.getDefaultChannelColor(c)));
        server.setMetadata(new qupath.lib.images.servers.ImageServerMetadata.Builder(server.getMetadata())
                .channels(channels)
                .pixelSizeMicrons(0.5, 0.5)
                .build());
        return imageData;
    }

    @Test
    void fluorescenceCropsAsTiffKeepChannelsBitDepthNamesAndPixelSize() throws Exception {
        var imageData = fluorescenceWithDetections(3);
        var cfg = config(OutputFormat.TIFF);

        int exported = ObjectCropExporter.exportObjectCrops(imageData, cfg, "img");

        assertEquals(3, exported);
        assertEquals(3, filesWritten());
        File written = cfg.resolveOutputFile("img", "Unclassified", 1);
        assertTrue(written.getName().endsWith(".tif"), written.getName());
        try (var back = new qupath.imagej.images.servers.ImageJServer(written.toURI())) {
            assertEquals(5, back.nChannels());
            assertEquals(qupath.lib.images.servers.PixelType.UINT16, back.getPixelType());
            assertEquals(16, back.getWidth());
            assertEquals(16, back.getHeight());
            assertEquals(0.5, back.getPixelCalibration().getPixelWidthMicrons(), 1e-9);
            assertEquals(0.5, back.getPixelCalibration().getPixelHeightMicrons(), 1e-9);
            assertEquals(java.util.List.of("DAPI", "CD3", "CD8", "PanCK", "Ki67"),
                    back.getMetadata().getChannels().stream().map(ImageChannel::getName).toList());
            var pixels = back.readRegion(qupath.lib.regions.RegionRequest.createInstance(back)).getRaster();
            // First detection: centroid (24, 24), so the crop starts at (16, 16).
            for (int c = 0; c < 5; c++)
                for (int y = 0; y < 16; y++)
                    for (int x = 0; x < 16; x++)
                        assertEquals(1000 * (c + 1) + 64 * (y + 16) + (x + 16), pixels.getSample(x, y, c),
                                "channel " + c + " at " + x + "," + y);
        }
    }

    @Test
    void fluorescenceCropsAtADownsampleRecordTheLargerPixelSize() throws Exception {
        var imageData = fluorescenceWithDetections(1);
        var cfg = new ObjectCropConfig.Builder()
                .cropSize(16).downsample(2.0).format(OutputFormat.TIFF).outputDirectory(tempDir).build();

        assertEquals(1, ObjectCropExporter.exportObjectCrops(imageData, cfg, "img"));

        try (var back = new qupath.imagej.images.servers.ImageJServer(
                cfg.resolveOutputFile("img", "Unclassified", 1).toURI())) {
            assertEquals(16, back.getWidth());
            assertEquals(1.0, back.getPixelCalibration().getPixelWidthMicrons(), 1e-9);
        }
    }

    @Test
    void fluorescenceCropsAsPngOrJpegAreRefusedBeforeAnyCropWithAdviceToPickTiff() throws Exception {
        for (OutputFormat format : new OutputFormat[] {OutputFormat.PNG, OutputFormat.JPEG}) {
            var imageData = fluorescenceWithDetections(3);

            IOException e = assertThrows(IOException.class,
                    () -> ObjectCropExporter.exportObjectCrops(imageData, config(format), "img"));

            String msg = e.getMessage();
            assertTrue(msg.contains("TIFF"), msg);
            assertTrue(msg.contains("5 channels"), msg);
            assertTrue(msg.contains("16-bit"), msg);
            assertEquals(0, filesWritten());
            assertTrue(tempDir.list().length == 0, "no class folder is created before the refusal");
        }
    }

    @Test
    void theWizardWarningPredicateAgreesWithTheRefusalForEveryFormat() {
        for (OutputFormat format : OutputFormat.values()) {
            boolean refused;
            try {
                ObjectCropExporter.requireTiffForNonRgb(5, 16, format);
                refused = false;
            } catch (IOException e) {
                refused = true;
            }
            assertEquals(refused, ObjectCropExporter.isRefusedForNonRgb(format), format.toString());
        }
        assertTrue(ObjectCropExporter.isRefusedForNonRgb(OutputFormat.PNG));
        assertTrue(ObjectCropExporter.isRefusedForNonRgb(OutputFormat.JPEG));
        assertTrue(!ObjectCropExporter.isRefusedForNonRgb(OutputFormat.TIFF));
    }

    @Test
    void aCropTheWriterCannotHoldFailsWithTheReason() {
        File out = new File(tempDir, "five.png");

        IOException e = assertThrows(IOException.class,
                () -> ObjectCropExporter.writeCrop(multichannel(5), "png", out));

        assertTrue(e.getMessage().contains("PNG"), e.getMessage());
        assertTrue(e.getMessage().contains("5 channels"), e.getMessage());
        assertTrue(!out.exists());
    }
}
