import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import qupath.ext.quiet.export.ExportCategory;
import qupath.ext.quiet.export.OutputFormat;
import qupath.ext.quiet.ui.CategorySelectionPane;
import qupath.ext.quiet.ui.ExportWizard;
import qupath.ext.quiet.ui.ObjectCropConfigPane;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.gui.prefs.QuPathStyleManager;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServer;
import qupath.lib.images.servers.WrappedBufferedImageServer;
import qupath.lib.projects.Project;
import qupath.lib.projects.ProjectIO;

/**
 * Real-QuPath scenario: the Object Crops step of the Image Export wizard warns, under the
 * Output Format control, when the open image is not RGB and PNG or JPEG is chosen.
 *
 * <p>Opens the first image of a project (not RGB) in the hidden QuPath's viewer, opens the
 * real wizard on its Object Crops step and checks the warning for PNG, TIFF and JPEG, then
 * with an RGB image open, with no image open, and with the non-RGB image open again. The
 * wizard is rendered to PNG files with and without the warning in the light and dark themes.
 * The project is only read, never set on the GUI or saved.
 *
 * <p>args: projectDir (a project whose first image is not RGB) outputDir
 */
public final class QuietObjectCropFormatWarningScenario {

    private static int failures = 0;

    private static void check(boolean condition, String what) {
        System.out.println((condition ? "[PASS] " : "[FAIL] ") + what);
        if (!condition) failures++;
    }

    private static void note(String what) {
        System.out.println("[....] " + what);
    }

    public static void main(String[] args) throws Exception {
        File projectFile = new File(args[0], "project.qpproj");
        Path out = Path.of(args[1]);
        Files.createDirectories(out);
        startFx();
        QuPathGUI qupath = onFx(QuPathGUI::createHiddenInstance);

        Project<BufferedImage> project = ProjectIO.loadProject(projectFile, BufferedImage.class);
        var entry = project.getImageList().get(0);
        ImageData<BufferedImage> fluorescence = entry.readImageData();
        ImageServer<BufferedImage> server = fluorescence.getServer();
        note(entry.getImageName() + ": " + server.nChannels() + " channels, " + server.getPixelType()
                + ", RGB=" + server.isRGB());
        check(!server.isRGB(), "the project image is not RGB");

        var rgbServer = new WrappedBufferedImageServer("rgb_brightfield.tif",
                new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB));
        ImageData<BufferedImage> brightfield = new ImageData<>(rgbServer, ImageData.ImageType.BRIGHTFIELD_H_E);
        check(rgbServer.isRGB(), "the second image is RGB");

        onFx(() -> {
            qupath.getViewer().setImageData(fluorescence);
            return null;
        });

        // The real wizard, on its Object Crops step.
        onFx(() -> {
            ExportWizard.showWizard(qupath);
            return null;
        });
        Object wizard = staticField(ExportWizard.class, "openWizard");
        Stage stage = (Stage) field(wizard, "stage");
        ObjectCropConfigPane pane = (ObjectCropConfigPane) field(wizard, "objectCropConfigPane");
        onFx(() -> {
            ((CategorySelectionPane) field(wizard, "categoryPane")).setSelectedCategory(ExportCategory.OBJECT_CROPS);
            Method next = ExportWizard.class.getDeclaredMethod("goNext");
            next.setAccessible(true);
            next.invoke(wizard);
            return null;
        });
        @SuppressWarnings("unchecked")
        ComboBox<OutputFormat> format = (ComboBox<OutputFormat>) field(pane, "formatCombo");
        check(onFx(() -> pane.getScene() == stage.getScene()), "the Object Crops step is showing in the wizard");

        theme("Modena Light");
        setFormat(format, OutputFormat.PNG);
        String png = warningText(pane);
        note("PNG: " + png);
        check(png != null, "non-RGB image + PNG: a warning is shown under Output Format");
        check(png != null && png.contains("TIFF") && png.contains("PNG"),
                "the warning names the format and says to choose TIFF");
        check(png != null && png.contains(server.nChannels() + " channels"),
                "the warning gives the open image's channel count");
        snapshot(stage, out.resolve("light-png-warning.png"));

        setFormat(format, OutputFormat.TIFF);
        check(warningText(pane) == null, "non-RGB image + TIFF: no warning");
        snapshot(stage, out.resolve("light-tiff-no-warning.png"));

        setFormat(format, OutputFormat.JPEG);
        String jpeg = warningText(pane);
        note("JPEG: " + jpeg);
        check(jpeg != null && jpeg.contains("JPEG"), "non-RGB image + JPEG: a warning naming JPEG");

        // The open image changes while the wizard stays open.
        onFx(() -> {
            qupath.getViewer().setImageData(brightfield);
            return null;
        });
        check(warningText(pane) == null, "RGB image opened + JPEG: the warning goes away");
        setFormat(format, OutputFormat.PNG);
        check(warningText(pane) == null, "RGB image + PNG: no warning");
        onFx(() -> {
            qupath.getViewer().setImageData(null);
            return null;
        });
        check(warningText(pane) == null, "no image open + PNG: no warning");
        onFx(() -> {
            qupath.getViewer().setImageData(fluorescence);
            return null;
        });
        check(warningText(pane) != null, "non-RGB image opened again + PNG: the warning comes back");

        // The same two states in the dark theme.
        theme("Modena Dark");
        snapshot(stage, out.resolve("dark-png-warning.png"));
        setFormat(format, OutputFormat.TIFF);
        snapshot(stage, out.resolve("dark-tiff-no-warning.png"));
        note("renders in " + out);

        onFx(() -> {
            qupath.getViewer().setImageData(null);
            stage.close();
            return null;
        });
        server.close();
        System.out.println();
        System.out.println(failures == 0 ? "SCENARIO PASSED" : "SCENARIO FAILED (" + failures + ")");
        Platform.exit();
        System.exit(failures == 0 ? 0 : 1);
    }

    private static void theme(String name) throws Exception {
        boolean found = onFx(() -> {
            for (var opt : QuPathStyleManager.availableStylesProperty()) {
                if (name.equals(opt.getName())) {
                    QuPathStyleManager.selectedStyleProperty().set(opt);
                    return true;
                }
            }
            return false;
        });
        check(found, "theme " + name + " selected");
        Thread.sleep(1500);
    }

    private static void setFormat(ComboBox<OutputFormat> combo, OutputFormat format) throws Exception {
        onFx(() -> {
            combo.setValue(format);
            return null;
        });
    }

    /** Text of the format warning when it is laid out and visible, otherwise null. */
    private static String warningText(ObjectCropConfigPane pane) throws Exception {
        return onFx(() -> {
            pane.applyCss();
            pane.layout();
            Node node = pane.lookup("#objectCropFormatWarning");
            if (!(node instanceof Label label) || !label.isVisible() || !label.isManaged()) return null;
            String text = label.getText();
            return text == null || text.isBlank() ? null : text;
        });
    }

    private static void snapshot(Stage stage, Path png) throws Exception {
        onFx(() -> {
            stage.getScene().getRoot().applyCss();
            stage.getScene().getRoot().layout();
            var img = stage.getScene().snapshot(null);
            javax.imageio.ImageIO.write(javafx.embed.swing.SwingFXUtils.fromFXImage(img, null), "png", png.toFile());
            return null;
        });
    }

    private static Object field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private static Object staticField(Class<?> type, String name) throws Exception {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(null);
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
