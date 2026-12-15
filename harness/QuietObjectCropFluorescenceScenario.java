import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javafx.application.Platform;

import qupath.ext.quiet.export.ObjectCropConfig;
import qupath.ext.quiet.export.ObjectCropExporter;
import qupath.ext.quiet.export.OutputFormat;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageChannel;
import qupath.lib.images.servers.ImageServer;
import qupath.lib.images.servers.ImageServerProvider;
import qupath.lib.projects.Project;
import qupath.lib.projects.ProjectIO;
import qupath.lib.regions.RegionRequest;

/**
 * Real-QuPath scenario: Object Crops of a fluorescence (non-RGB) project image.
 *
 * <p>Exports every detection of the first image of a project as TIFF through
 * ObjectCropExporter.exportObjectCrops, then checks that the file count equals the reported
 * count and that a crop opened again by QuPath has the source's channel count, pixel type,
 * channel names, pixel size and pixels. Then asks for PNG and expects a refusal that says to
 * choose TIFF, with no file written. The project is only read, never saved.
 *
 * <p>args: projectDir (a project whose first image is not RGB and has detections) outputDir
 */
public final class QuietObjectCropFluorescenceScenario {

    private static int failures = 0;

    private static void check(boolean condition, String what) {
        System.out.println((condition ? "[PASS] " : "[FAIL] ") + what);
        if (!condition) failures++;
    }

    private static void note(String what) {
        System.out.println("[....] " + what);
    }

    private static long files(Path dir) throws IOException {
        if (!Files.isDirectory(dir)) return 0;
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(Files::isRegularFile).count();
        }
    }

    public static void main(String[] args) throws Exception {
        File projectFile = new File(args[0], "project.qpproj");
        Path out = Path.of(args[1]);
        Files.createDirectories(out);
        startFx();
        onFx(QuPathGUI::createHiddenInstance);

        Project<BufferedImage> project = ProjectIO.loadProject(projectFile, BufferedImage.class);
        var entry = project.getImageList().get(0);
        ImageData<BufferedImage> imageData = entry.readImageData();
        ImageServer<BufferedImage> server = imageData.getServer();
        note(entry.getImageName() + ": " + server.nChannels() + " channels, " + server.getPixelType()
                + ", RGB=" + server.isRGB() + ", " + imageData.getHierarchy().getDetectionObjects().size()
                + " detections");
        check(!server.isRGB(), "the test image is not RGB");

        // TIFF: every crop written, readable, same channels and calibration.
        Path tiffDir = out.resolve("tiff");
        var tiff = new ObjectCropConfig.Builder()
                .cropSize(32).format(OutputFormat.TIFF).outputDirectory(tiffDir.toFile()).build();
        int exported = ObjectCropExporter.exportObjectCrops(imageData, tiff, entry.getImageName());
        long written = files(tiffDir);
        check(exported > 0, "crops were exported: " + exported);
        check(exported == written, "files on disk (" + written + ") equal the reported count (" + exported + ")");

        var first = imageData.getHierarchy().getDetectionObjects().stream()
                .filter(o -> o.getROI() != null).findFirst().orElseThrow();
        String className = first.getPathClass() == null ? "Unclassified" : first.getPathClass().toString();
        File crop = tiff.resolveOutputFile(entry.getImageName(), className, 1);
        check(crop.isFile() && crop.getName().endsWith(".tif"), "first crop exists as .tif: " + crop.getName());
        try (ImageServer<BufferedImage> back =
                ImageServerProvider.buildServer(crop.toURI().toString(), BufferedImage.class)) {
            note("crop opened by " + back.getClass().getSimpleName());
            check(back.nChannels() == server.nChannels(), "channel count kept: " + back.nChannels());
            check(back.getPixelType() == server.getPixelType(), "pixel type kept: " + back.getPixelType());
            var names = server.getMetadata().getChannels().stream().map(ImageChannel::getName).toList();
            var backNames = back.getMetadata().getChannels().stream().map(ImageChannel::getName).toList();
            check(names.equals(backNames), "channel names kept: " + backNames);
            double px = server.getPixelCalibration().getPixelWidthMicrons();
            double backPx = back.getPixelCalibration().getPixelWidthMicrons();
            check(Math.abs(px - backPx) < 1e-6, "pixel size kept: " + backPx + " um (source " + px + ")");

            int x = Math.max(0, (int) Math.round(first.getROI().getCentroidX()) - 16);
            int y = Math.max(0, (int) Math.round(first.getROI().getCentroidY()) - 16);
            int w = Math.min(32, server.getWidth() - x);
            int h = Math.min(32, server.getHeight() - y);
            var expected = server.readRegion(RegionRequest.createInstance(server.getPath(), 1.0, x, y, w, h))
                    .getRaster();
            var actual = back.readRegion(RegionRequest.createInstance(back)).getRaster();
            boolean same = actual.getWidth() == w && actual.getHeight() == h;
            long nonZero = 0;
            for (int c = 0; same && c < server.nChannels(); c++) {
                for (int yy = 0; yy < h; yy++) {
                    for (int xx = 0; xx < w; xx++) {
                        double v = expected.getSampleDouble(xx, yy, c);
                        if (v != 0) nonZero++;
                        if (v != actual.getSampleDouble(xx, yy, c)) same = false;
                    }
                }
            }
            check(same, "pixels of the first crop equal the source region in every channel");
            check(nonZero > 0, "the compared region is not blank (" + nonZero + " non-zero samples)");
        }

        // PNG: refused for the whole image, before any crop.
        Path pngDir = out.resolve("png");
        var png = new ObjectCropConfig.Builder()
                .cropSize(32).format(OutputFormat.PNG).outputDirectory(pngDir.toFile()).build();
        try {
            ObjectCropExporter.exportObjectCrops(imageData, png, entry.getImageName());
            check(false, "PNG is refused for a non-RGB image");
        } catch (IOException e) {
            note(e.getMessage());
            check(e.getMessage().contains("TIFF"), "the refusal says to choose TIFF");
        }
        check(files(pngDir) == 0, "no PNG file was written");

        server.close();
        System.out.println();
        System.out.println(failures == 0 ? "SCENARIO PASSED" : "SCENARIO FAILED (" + failures + ")");
        Platform.exit();
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void startFx() throws Exception {
        CountDownLatch up = new CountDownLatch(1);
        try {
            Platform.startup(up::countDown);
        } catch (IllegalStateException alreadyRunning) {
            up.countDown();
        }
        if (!up.await(60, TimeUnit.SECONDS)) {
            throw new IllegalStateException("JavaFX did not start");
        }
        Platform.setImplicitExit(false);
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(120, TimeUnit.SECONDS);
    }
}
