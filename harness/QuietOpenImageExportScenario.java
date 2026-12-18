import java.awt.Color;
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
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import javafx.application.Platform;
import javafx.scene.control.CheckBox;
import javafx.stage.Stage;

import qupath.ext.quiet.export.ExportCategory;
import qupath.ext.quiet.export.ExportResult;
import qupath.ext.quiet.ui.CategorySelectionPane;
import qupath.ext.quiet.ui.ExportWizard;
import qupath.ext.quiet.ui.ImageSelectionPane;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServerProvider;
import qupath.lib.objects.PathObjects;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.projects.Project;
import qupath.lib.projects.Projects;
import qupath.lib.regions.RegionRequest;
import qupath.lib.roi.ROIs;

/**
 * Real-QuPath scenario: an export of the image that is open in the viewer uses the viewer's
 * image data, so unsaved objects are exported and the workflow step is not lost.
 *
 * <p>Builds a two-image project with one saved "Tumor" annotation per image, opens the first
 * image in the viewer and adds a "Stroma" annotation without saving. A Rendered export with
 * GeoJSON and "Add to workflow" then must write both annotations for the open image, add the
 * step to the viewer's image data without saving it or closing its server, and still record
 * the step in the saved data of the image that is not open.
 *
 * <p>args: outputDir (created; the project and exports are written under it)
 */
public final class QuietOpenImageExportScenario {

    private static int failures = 0;

    private static void check(boolean condition, String what) {
        System.out.println((condition ? "[PASS] " : "[FAIL] ") + what);
        if (!condition) failures++;
    }

    private static void note(String what) {
        System.out.println("[....] " + what);
    }

    private static boolean hasExportStep(ImageData<BufferedImage> data) {
        return data.getHistoryWorkflow().getSteps().stream().anyMatch(s -> s.getName().contains("Export"));
    }

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        startFx();
        QuPathGUI qupath = onFx(QuPathGUI::createHiddenInstance);

        Path imagesDir = Files.createDirectories(out.resolve("images"));
        Path projectDir = Files.createDirectories(out.resolve("project"));
        Project<BufferedImage> project = Projects.createProject(projectDir.toFile(), BufferedImage.class);
        for (String name : new String[] {"open", "closed"}) {
            File f = imagesDir.resolve(name + ".tif").toFile();
            var img = new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB);
            var g = img.createGraphics();
            g.setColor(new Color(235, 200, 225));
            g.fillRect(0, 0, 600, 400);
            g.dispose();
            ImageIO.write(img, "tif", f);
            var support = ImageServerProvider.getPreferredUriImageSupport(BufferedImage.class, f.getAbsolutePath());
            var entry = project.addImage(support.getBuilders().get(0));
            entry.setImageName(name);
            ImageData<BufferedImage> data = entry.readImageData();
            data.setImageType(ImageData.ImageType.BRIGHTFIELD_H_E);
            data.getHierarchy().addObject(PathObjects.createAnnotationObject(
                    ROIs.createRectangleROI(50, 50, 100, 100, null), PathClass.fromString("Tumor")));
            entry.saveImageData(data);
            data.close();
        }
        project.syncChanges();
        var openEntry = project.getImageList().get(0);
        var closedEntry = project.getImageList().get(1);

        ImageData<BufferedImage> live = openEntry.readImageData();
        onFx(() -> {
            qupath.setProject(project);
            qupath.getViewer().setImageData(live);
            live.getHierarchy().addObject(PathObjects.createAnnotationObject(
                    ROIs.createRectangleROI(300, 200, 120, 80, null), PathClass.fromString("Stroma")));
            return null;
        });
        check(project.getEntry(live) != null, "the viewer's image belongs to the project");
        check(openEntry.readHierarchy().getAnnotationObjects().size() == 1,
                "before the export the saved data of the open image holds 1 annotation; the viewer holds "
                        + live.getHierarchy().getAnnotationObjects().size());

        onFx(() -> {
            ExportWizard.showWizard(qupath);
            return null;
        });
        Object wizard = staticField(ExportWizard.class, "openWizard");
        Stage stage = (Stage) field(wizard, "stage");
        ImageSelectionPane selection = (ImageSelectionPane) field(wizard, "imageSelectionPane");
        Path exportDir = Files.createDirectories(out.resolve("export"));
        onFx(() -> {
            ((CategorySelectionPane) field(wizard, "categoryPane")).setSelectedCategory(ExportCategory.RENDERED);
            invoke(wizard, "goNext");
            invoke(wizard, "goNext");
            selection.setOutputDirectory(exportDir.toString());
            Method all = ImageSelectionPane.class.getDeclaredMethod("setAllImagesSelected", boolean.class);
            all.setAccessible(true);
            all.invoke(selection, true);
            ((CheckBox) field(selection, "exportGeoJsonCheck")).setSelected(true);
            ((CheckBox) field(selection, "addToWorkflowCheck")).setSelected(true);
            invoke(wizard, "goNext");
            return null;
        });
        boolean finished = waitFor(() -> {
            Object task = field(wizard, "currentTask");
            return task != null && ((javafx.concurrent.Task<?>) task).isDone();
        });
        check(finished, "the export ran to its end");
        ExportResult result = onFx(() -> (ExportResult) ((javafx.concurrent.Task<?>) field(wizard, "currentTask")).get());
        check(result.getSucceeded() == 2, "2 images exported (" + result.getSummary().replace('\n', ' ') + ")");
        // Let the step that is added on the FX thread land.
        onFx(() -> null);

        Path openJson;
        Path closedJson;
        try (Stream<Path> walk = Files.walk(exportDir)) {
            var jsons = walk.filter(p -> p.toString().endsWith(".geojson")).toList();
            note("GeoJSON files: " + jsons.stream().map(p -> p.getFileName().toString()).toList());
            openJson = jsons.stream().filter(p -> p.getFileName().toString().startsWith("open")).findFirst().orElseThrow();
            closedJson = jsons.stream().filter(p -> p.getFileName().toString().startsWith("closed")).findFirst().orElseThrow();
        }
        String openText = Files.readString(openJson);
        check(openText.contains("Tumor") && openText.contains("Stroma"),
                "open image: the exported objects include the unsaved Stroma annotation");
        String closedText = Files.readString(closedJson);
        check(closedText.contains("Tumor") && !closedText.contains("Stroma"),
                "image that is not open: exported from its saved data (Tumor only)");

        check(onFx(() -> hasExportStep(live)), "open image: the export step is in the viewer's workflow");
        check(openEntry.readHierarchy().getAnnotationObjects().size() == 1,
                "open image: its saved data was not written behind the viewer (still 1 annotation)");
        var region = RegionRequest.createInstance(live.getServer().getPath(), 1.0, 0, 0, 50, 50);
        boolean readable;
        try {
            readable = live.getServer().readRegion(region) != null;
        } catch (Exception e) {
            note("viewer server after the export: " + e);
            readable = false;
        }
        check(readable, "open image: the viewer's server still reads pixels after the export");
        check(onFx(() -> qupath.getViewer().getImageData() == live), "the viewer still shows the same image data");

        ImageData<BufferedImage> closedSaved = closedEntry.readImageData();
        check(hasExportStep(closedSaved), "image that is not open: the export step is in its saved data");
        closedSaved.close();

        // The user saves the open image afterwards: the step must survive.
        openEntry.saveImageData(live);
        ImageData<BufferedImage> reread = openEntry.readImageData();
        check(hasExportStep(reread) && reread.getHierarchy().getAnnotationObjects().size() == 2,
                "after saving the open image from the viewer: step present, 2 annotations ("
                        + hasExportStep(reread) + ", " + reread.getHierarchy().getAnnotationObjects().size() + ")");
        reread.close();

        onFx(() -> {
            stage.close();
            qupath.getViewer().setImageData(null);
            return null;
        });
        System.out.println();
        System.out.println(failures == 0 ? "SCENARIO PASSED" : "SCENARIO FAILED (" + failures + ")");
        Platform.exit();
        System.exit(failures == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------ plumbing

    private static boolean waitFor(Callable<Boolean> condition) throws Exception {
        long end = System.currentTimeMillis() + 60_000;
        while (System.currentTimeMillis() < end) {
            if (onFx(condition)) return true;
            Thread.sleep(200);
        }
        return false;
    }

    private static void invoke(Object target, String name) throws Exception {
        Method m = target.getClass().getDeclaredMethod(name);
        m.setAccessible(true);
        m.invoke(target);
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
        return task.get(180, TimeUnit.SECONDS);
    }
}
