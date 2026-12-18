import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import javax.imageio.ImageIO;

import javafx.application.Platform;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ListView;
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
import qupath.lib.projects.Project;
import qupath.lib.projects.ProjectImageEntry;
import qupath.lib.projects.Projects;
import qupath.lib.roi.ROIs;

/**
 * Real-QuPath scenario: the Image Export and Panel / Montage wizards never read a project
 * image's saved data on the JavaFX thread.
 *
 * <p>Builds a four-image project (two brightfield, two fluorescence by image type, each with
 * detections), hands QuPath a project whose entries count every {@code readImageData()} call
 * and the thread it came from, then walks both wizards through every step that scans the
 * project: opening the wizard, the guidelines panel of step 2, the channel check and a real
 * Rendered export on step 3, and the panel wizard's image filter and layout step. Each scan's
 * result is read back, so a scan that was only removed would fail too.
 *
 * <p>args: outputDir (created; the project and exports are written under it)
 */
public final class QuietProjectScanThreadScenario {

    private static int failures = 0;

    /** One line per readImageData() call made on the JavaFX thread: entry and nearest QuIET frame. */
    private static final List<String> FX_READS = Collections.synchronizedList(new ArrayList<>());

    private static final AtomicInteger BACKGROUND_READS = new AtomicInteger();

    private static void check(boolean condition, String what) {
        System.out.println((condition ? "[PASS] " : "[FAIL] ") + what);
        if (!condition) failures++;
    }

    private static void note(String what) {
        System.out.println("[....] " + what);
    }

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        startFx();
        QuPathGUI qupath = onFx(QuPathGUI::createHiddenInstance);

        Project<BufferedImage> real = buildProject(out);
        Project<BufferedImage> project = counting(real);
        onFx(() -> {
            qupath.setProject(project);
            return null;
        });
        FX_READS.clear();
        BACKGROUND_READS.set(0);

        // ---- Image Export wizard ----
        onFx(() -> {
            ExportWizard.showWizard(qupath);
            return null;
        });
        Object wizard = staticField(ExportWizard.class, "openWizard");
        Stage stage = (Stage) field(wizard, "stage");
        checkFxReads("opening the Image Export wizard");

        Object rawPane = field(wizard, "rawConfigPane");
        ListView<?> channels = (ListView<?>) field(rawPane, "channelListView");
        check(waitFor(() -> channels.getItems().size() == 3),
                "Raw step: channel list filled from the first project image ("
                        + onFx(() -> channels.getItems().size()) + " channels)");

        onFx(() -> {
            ((CategorySelectionPane) field(wizard, "categoryPane")).setSelectedCategory(ExportCategory.RENDERED);
            invoke(wizard, "goNext");
            return null;
        });
        checkFxReads("step 2 (Rendered settings and the guidelines panel)");
        Object guidelines = onFx(() -> ((javafx.scene.layout.BorderPane) field(wizard, "root")).getRight());
        check(waitFor(() -> {
            Object contexts = field(guidelines, "imageContexts");
            return contexts instanceof List<?> list && list.size() == 4;
        }), "guidelines panel: 4 project images scanned");

        ImageSelectionPane selection = (ImageSelectionPane) field(wizard, "imageSelectionPane");
        Path exportDir = Files.createDirectories(out.resolve("export"));
        onFx(() -> {
            invoke(wizard, "goNext");
            selection.setOutputDirectory(exportDir.toString());
            Method all = ImageSelectionPane.class.getDeclaredMethod("setAllImagesSelected", boolean.class);
            all.setAccessible(true);
            all.invoke(selection, true);
            return null;
        });
        check(onFx(selection::getSelectedCount) == 4, "step 3: 4 images selected");
        checkFxReads("step 3 (image selection)");

        onFx(() -> {
            invoke(wizard, "goNext");
            return null;
        });
        checkFxReads("pressing Export (channel check)");
        boolean finished = waitFor(() -> {
            Object task = field(wizard, "currentTask");
            return task != null && ((javafx.concurrent.Task<?>) task).isDone();
        });
        check(finished, "the export ran to its end");
        if (finished) {
            ExportResult result = onFx(() -> (ExportResult) ((javafx.concurrent.Task<?>) field(wizard, "currentTask"))
                    .get());
            long pngs = files(exportDir, ".png");
            note("export: " + result.getSummary().replace('\n', ' '));
            check(result.getSucceeded() == 4 && pngs == 4,
                    "4 images exported, 4 PNG files written (" + result.getSucceeded() + ", " + pngs + ")");
        }
        checkFxReads("the export");
        onFx(() -> {
            stage.close();
            return null;
        });

        // ---- Panel / Montage wizard ----
        onFx(() -> {
            ExportWizard.showPanelWizard(qupath);
            return null;
        });
        Object panelWizard = staticField(ExportWizard.class, "openWizard");
        Stage panelStage = (Stage) field(panelWizard, "stage");
        ImageSelectionPane panelSelection = (ImageSelectionPane) field(panelWizard, "imageSelectionPane");
        checkFxReads("opening the Panel / Montage wizard (image type filter)");
        @SuppressWarnings("unchecked")
        ComboBox<String> typeCombo = (ComboBox<String>) field(panelSelection, "imageTypeCombo");
        check(waitFor(() -> typeCombo.getItems().contains("BRIGHTFIELD_H_E")
                        && typeCombo.getItems().contains("FLUORESCENCE")),
                "panel wizard: image type filter lists both types " + onFx(() -> List.copyOf(typeCombo.getItems())));

        onFx(() -> {
            Method all = ImageSelectionPane.class.getDeclaredMethod("setAllImagesSelected", boolean.class);
            all.setAccessible(true);
            all.invoke(panelSelection, true);
            invoke(panelWizard, "goNext");
            invoke(panelWizard, "goNext");
            return null;
        });
        checkFxReads("panel wizard steps 2 and 3 (recipe, layout)");
        Object layout = field(panelWizard, "panelLayoutPane");
        // 600 x 400 images divided by the recipe's downsample; 512 x 512 is the unscanned default
        check(waitFor(() -> (int) field(layout, "estimatedCellWidth") * 2 == (int) field(layout, "estimatedCellHeight") * 3),
                "panel layout: cell size estimated from the images ("
                        + field(layout, "estimatedCellWidth") + " x " + field(layout, "estimatedCellHeight") + ")");
        Thread.sleep(1500);
        checkFxReads("panel wizard, settled");
        onFx(() -> {
            panelStage.close();
            return null;
        });

        note(BACKGROUND_READS.get() + " readImageData() calls were made off the JavaFX thread");
        System.out.println();
        System.out.println(failures == 0 ? "SCENARIO PASSED" : "SCENARIO FAILED (" + failures + ")");
        Platform.exit();
        System.exit(failures == 0 ? 0 : 1);
    }

    /** Report the FX-thread reads made since the last call, then forget them. */
    private static void checkFxReads(String step) throws Exception {
        // Let queued FX work of the step run before counting.
        onFx(() -> null);
        List<String> reads;
        synchronized (FX_READS) {
            reads = new ArrayList<>(FX_READS);
            FX_READS.clear();
        }
        check(reads.isEmpty(), "no readImageData() on the JavaFX thread while " + step
                + (reads.isEmpty() ? "" : ": " + reads.size() + " call(s), first " + reads.get(0)));
    }

    // ------------------------------------------------------------ project

    private static BufferedImage rgb(Color background, Color dots) {
        var img = new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB);
        var g = img.createGraphics();
        g.setColor(background);
        g.fillRect(0, 0, 600, 400);
        g.setColor(dots);
        var rnd = new java.util.Random(5);
        for (int i = 0; i < 80; i++) g.fillOval(rnd.nextInt(580), rnd.nextInt(380), 12, 12);
        g.dispose();
        return img;
    }

    private static Project<BufferedImage> buildProject(Path out) throws Exception {
        Path imagesDir = Files.createDirectories(out.resolve("images"));
        Path projectDir = Files.createDirectories(out.resolve("project"));
        Project<BufferedImage> project = Projects.createProject(projectDir.toFile(), BufferedImage.class);
        String[] names = {"he1", "he2", "fl1", "fl2"};
        for (String name : names) {
            boolean light = name.startsWith("he");
            File f = imagesDir.resolve(name + ".tif").toFile();
            ImageIO.write(light ? rgb(new Color(235, 200, 225), new Color(110, 60, 140))
                    : rgb(new Color(8, 8, 10), new Color(40, 220, 60)), "tif", f);
            var support = ImageServerProvider.getPreferredUriImageSupport(BufferedImage.class, f.getAbsolutePath());
            var entry = project.addImage(support.getBuilders().get(0));
            entry.setImageName(name);
            entry.getMetadata().put("Treatment", light ? "A" : "B");
            ImageData<BufferedImage> data = entry.readImageData();
            data.setImageType(light ? ImageData.ImageType.BRIGHTFIELD_H_E : ImageData.ImageType.FLUORESCENCE);
            for (int i = 0; i < 5; i++) {
                data.getHierarchy().addObject(PathObjects.createDetectionObject(
                        ROIs.createRectangleROI(20 + 40 * i, 30, 20, 20, null)));
            }
            entry.saveImageData(data);
            data.close();
        }
        project.syncChanges();
        note("project with " + project.getImageList().size() + " images in " + projectDir);
        return project;
    }

    /** The project, with entries that record where readImageData() is called from. */
    @SuppressWarnings("unchecked")
    private static Project<BufferedImage> counting(Project<BufferedImage> real) {
        List<ProjectImageEntry<BufferedImage>> wrapped = new ArrayList<>();
        for (var entry : real.getImageList()) {
            InvocationHandler handler = (proxy, method, methodArgs) -> {
                if ("readImageData".equals(method.getName())) {
                    if (Platform.isFxApplicationThread()) {
                        FX_READS.add(entry.getImageName() + " from " + quietFrame());
                    } else {
                        BACKGROUND_READS.incrementAndGet();
                    }
                }
                if ("equals".equals(method.getName())) return proxy == methodArgs[0];
                if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
                return call(method, entry, methodArgs);
            };
            wrapped.add((ProjectImageEntry<BufferedImage>) Proxy.newProxyInstance(
                    ProjectImageEntry.class.getClassLoader(), new Class<?>[] {ProjectImageEntry.class}, handler));
        }
        InvocationHandler handler = (proxy, method, methodArgs) -> {
            if ("getImageList".equals(method.getName())) return List.copyOf(wrapped);
            if ("getEntry".equals(method.getName())) {
                Object found = call(method, real, methodArgs);
                int i = real.getImageList().indexOf(found);
                return i < 0 ? null : wrapped.get(i);
            }
            if ("equals".equals(method.getName())) return proxy == methodArgs[0];
            if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
            return call(method, real, methodArgs);
        };
        return (Project<BufferedImage>) Proxy.newProxyInstance(
                Project.class.getClassLoader(), new Class<?>[] {Project.class}, handler);
    }

    private static Object call(Method method, Object target, Object[] methodArgs) throws Throwable {
        try {
            return method.invoke(target, methodArgs);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    private static String quietFrame() {
        for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
            if (frame.getClassName().startsWith("qupath.ext.quiet.")) {
                return frame.getClassName().substring("qupath.ext.quiet.".length()) + "." + frame.getMethodName()
                        + ":" + frame.getLineNumber();
            }
        }
        return "(no QuIET frame)";
    }

    // ------------------------------------------------------------ plumbing

    private static long files(Path dir, String suffix) throws Exception {
        try (Stream<Path> walk = Files.walk(dir)) {
            return walk.filter(p -> p.toString().endsWith(suffix)).count();
        }
    }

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
