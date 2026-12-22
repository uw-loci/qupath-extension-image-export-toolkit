import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.stage.Stage;
import javafx.stage.Window;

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
 * Real-QuPath scenario: an export that includes the image open in the viewer asks what to do
 * when that image has unsaved changes.
 *
 * <p>Builds a two-image project with one saved "Tumor" annotation per image, opens the first
 * image in the viewer and adds a "Stroma" annotation without saving. A Rendered export with
 * GeoJSON and "Add to workflow" is then started four times: answered Cancel (nothing runs),
 * Export the saved copy (Stroma is not exported, nothing is written behind the viewer, the step
 * goes to the viewer's data), Save and export (the image is saved first and Stroma is
 * exported), and once more after a save, when no prompt may appear.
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

        // ---- Run 1: Cancel ----
        Path cancelDir = Files.createDirectories(out.resolve("export-cancel"));
        Object wizard1 = startExport(qupath, cancelDir);
        Stage prompt1 = waitForPrompt();
        check(prompt1 != null, "open image with unsaved changes: the export asks first (window \"" + PROMPT_TITLE + "\")");
        if (prompt1 != null) {
            var buttons = onFx(() -> buttonTexts(prompt1));
            check(buttons.equals(List.of("Save and export", "Export the saved copy", "Cancel")),
                    "the prompt offers Save and export / Export the saved copy / Cancel " + buttons);
            check(onFx(() -> defaultButtonText(prompt1)).equals("Cancel"), "Cancel is the default button");
            check(onFx(() -> prompt1.getOwner() == qupath.getStage()), "the prompt is owned by the QuPath window");
            onFx(() -> {
                var img = prompt1.getScene().snapshot(null);
                javax.imageio.ImageIO.write(javafx.embed.swing.SwingFXUtils.fromFXImage(img, null), "png",
                        out.resolve("prompt.png").toFile());
                return null;
            });
            answer(prompt1, "Cancel");
            Thread.sleep(1500);
            check(onFx(() -> field(wizard1, "currentTask") == null) && files(cancelDir) == 0,
                    "Cancel: no export started, no file written");
        }
        closeWizard(wizard1);

        // ---- Run 2: Export the saved copy ----
        Path savedDir = Files.createDirectories(out.resolve("export-saved"));
        Object wizard2 = startExport(qupath, savedDir);
        Stage prompt2 = waitForPrompt();
        check(prompt2 != null, "second export: the prompt is shown again");
        if (prompt2 != null) {
            answer(prompt2, "Export the saved copy");
        }
        ExportResult saved = finish(wizard2);
        check(saved != null && saved.getSucceeded() == 2, "saved copy: 2 images exported");
        String savedOpen = geoJson(savedDir, "open");
        check(savedOpen.contains("Tumor") && !savedOpen.contains("Stroma"),
                "saved copy: the open image is exported without the unsaved Stroma annotation");
        check(onFx(() -> hasExportStep(live)), "saved copy: the export step is added to the viewer's workflow");
        ImageData<BufferedImage> onDisk = openEntry.readImageData();
        check(onDisk.getHierarchy().getAnnotationObjects().size() == 1 && !hasExportStep(onDisk),
                "saved copy: nothing was written to the open image's data file behind the viewer");
        onDisk.close();
        closeWizard(wizard2);

        // ---- Run 3: Save and export ----
        Path exportDir = Files.createDirectories(out.resolve("export"));
        Object wizard3 = startExport(qupath, exportDir);
        Stage prompt3 = waitForPrompt();
        check(prompt3 != null, "third export: the prompt is shown again");
        if (prompt3 != null) {
            answer(prompt3, "Save and export");
        }
        ExportResult result = finish(wizard3);
        check(result != null && result.getSucceeded() == 2, "save and export: 2 images exported");
        String openText = geoJson(exportDir, "open");
        check(openText.contains("Tumor") && openText.contains("Stroma"),
                "save and export: the exported objects include the Stroma annotation");
        String closedText = geoJson(exportDir, "closed");
        check(closedText.contains("Tumor") && !closedText.contains("Stroma"),
                "image that is not open: exported from its saved data (Tumor only)");
        check(openEntry.readHierarchy().getAnnotationObjects().size() == 2,
                "save and export: the open image was saved first (2 annotations in its data file)");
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
        closeWizard(wizard3);

        // ---- Run 4: the open image has no unsaved changes ----
        openEntry.saveImageData(live);
        ImageData<BufferedImage> reread = openEntry.readImageData();
        check(hasExportStep(reread) && reread.getHierarchy().getAnnotationObjects().size() == 2,
                "after saving the open image from the viewer: step present, 2 annotations");
        reread.close();
        check(!live.isChanged(), "the open image now has no unsaved changes");
        Path cleanDir = Files.createDirectories(out.resolve("export-clean"));
        Object wizard4 = startExport(qupath, cleanDir);
        Thread.sleep(1500);
        Stage prompt4 = onFx(QuietOpenImageExportScenario::findPrompt);
        check(prompt4 == null, "open image without unsaved changes: no prompt");
        if (prompt4 != null) {
            answer(prompt4, "Cancel");
        } else {
            ExportResult clean = finish(wizard4);
            check(clean != null && clean.getSucceeded() == 2, "no unsaved changes: 2 images exported");
        }
        closeWizard(wizard4);

        onFx(() -> {
            qupath.getViewer().setImageData(null);
            return null;
        });
        System.out.println();
        System.out.println(failures == 0 ? "SCENARIO PASSED" : "SCENARIO FAILED (" + failures + ")");
        Platform.exit();
        System.exit(failures == 0 ? 0 : 1);
    }

    private static final String PROMPT_TITLE = "QuIET - Unsaved Changes in Open Image";

    /** Open the wizard on a Rendered export of every image with GeoJSON and Add to Workflow, and press Export. */
    private static Object startExport(QuPathGUI qupath, Path exportDir) throws Exception {
        onFx(() -> {
            ExportWizard.showWizard(qupath);
            return null;
        });
        Object wizard = staticField(ExportWizard.class, "openWizard");
        ImageSelectionPane selection = (ImageSelectionPane) field(wizard, "imageSelectionPane");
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
            return null;
        });
        // Not waited for: a prompt would keep this call from returning.
        Platform.runLater(() -> {
            try {
                invoke(wizard, "goNext");
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        return wizard;
    }

    private static Stage findPrompt() {
        for (Window w : Window.getWindows()) {
            if (w instanceof Stage s && s.isShowing() && PROMPT_TITLE.equals(s.getTitle())) return s;
        }
        return null;
    }

    private static Stage waitForPrompt() throws Exception {
        long end = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < end) {
            Stage s = onFx(QuietOpenImageExportScenario::findPrompt);
            if (s != null) return s;
            Thread.sleep(200);
        }
        return null;
    }

    private static List<Button> buttons(Stage prompt) {
        List<Button> found = new ArrayList<>();
        for (Node n : prompt.getScene().getRoot().lookupAll(".button")) {
            if (n instanceof Button b && b.isVisible() && b.getText() != null && !b.getText().isBlank()) found.add(b);
        }
        return found;
    }

    private static List<String> buttonTexts(Stage prompt) {
        return buttons(prompt).stream().map(Button::getText).toList();
    }

    private static String defaultButtonText(Stage prompt) {
        return buttons(prompt).stream().filter(Button::isDefaultButton).map(Button::getText).findFirst().orElse("");
    }

    private static void answer(Stage prompt, String text) throws Exception {
        onFx(() -> {
            buttons(prompt).stream().filter(b -> text.equals(b.getText())).findFirst().orElseThrow().fire();
            return null;
        });
    }

    private static ExportResult finish(Object wizard) throws Exception {
        boolean finished = waitFor(() -> {
            Object task = field(wizard, "currentTask");
            return task != null && ((javafx.concurrent.Task<?>) task).isDone();
        });
        check(finished, "the export ran to its end");
        if (!finished) return null;
        ExportResult result = onFx(() -> (ExportResult) ((javafx.concurrent.Task<?>) field(wizard, "currentTask")).get());
        // Let the step that is added on the FX thread land.
        onFx(() -> null);
        return result;
    }

    private static void closeWizard(Object wizard) throws Exception {
        onFx(() -> {
            ((Stage) field(wizard, "stage")).close();
            return null;
        });
    }

    private static String geoJson(Path dir, String prefix) throws Exception {
        try (Stream<Path> walk = Files.walk(dir)) {
            Path file = walk.filter(p -> p.getFileName().toString().startsWith(prefix)
                            && p.toString().endsWith(".geojson"))
                    .findFirst().orElse(null);
            return file == null ? "" : Files.readString(file);
        }
    }

    private static long files(Path dir) throws Exception {
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(Files::isRegularFile).count();
        }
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
