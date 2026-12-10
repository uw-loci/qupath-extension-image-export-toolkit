import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;

import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.Scene;
import javafx.stage.Stage;
import qupath.ext.quiet.export.BatchExportTask;
import qupath.ext.quiet.export.ExportCategory;
import qupath.ext.quiet.export.ImageMeasurementSummary;
import qupath.ext.quiet.export.OutputFormat;
import qupath.ext.quiet.export.PanelExportConfig;
import qupath.ext.quiet.export.RenderedExportConfig;
import qupath.ext.quiet.export.RepresentativeRanking;
import qupath.ext.quiet.ui.ImageSelectionPane;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServerMetadata;
import qupath.lib.images.servers.ImageServerProvider;
import qupath.lib.measurements.MeasurementList;
import qupath.lib.measurements.MeasurementListFactory;
import qupath.lib.objects.PathObjects;
import qupath.lib.projects.Project;
import qupath.lib.projects.ProjectImageEntry;
import qupath.lib.projects.Projects;
import qupath.lib.roi.ROIs;

/**
 * Real-QuPath scenario for "Suggest representative images": a project of eight images in
 * groups defined by the metadata key "Treatment", with saved detections. Opens the window
 * from the wizard's image-selection pane, reads the saved objects, ranks one measurement,
 * ticks the top image per group, then runs a Rendered export of exactly the suggested
 * images and a Panel export of a changed selection, and checks selection.csv and the
 * suggested methods text of each.
 *
 * <p>args: outputDir
 */
public final class QuietRepresentativeImagesScenario {

    private static int failures = 0;

    private static void check(boolean condition, String what) {
        System.out.println((condition ? "[PASS] " : "[FAIL] ") + what);
        if (!condition) failures++;
    }

    private static void note(String what) {
        System.out.println("[....] " + what);
    }

    private static BufferedImage gray(int value) {
        var img = new BufferedImage(200, 150, BufferedImage.TYPE_USHORT_GRAY);
        var raster = img.getRaster();
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                raster.setSample(x, y, 0, value + x);
            }
        }
        return img;
    }

    /** name, Treatment (null = no key), detection values (empty = no detections). */
    private static final Object[][] IMAGES = {
            {"a1", "A", new double[]{9, 11}},
            {"a2", "A", new double[]{11, 13}},
            {"a3", "A", new double[]{30}},
            {"e1", "A", new double[]{}},
            {"b1", "B", new double[]{50}},
            {"b2", "B", new double[]{52}},
            {"c1", "C", new double[]{70}},
            {"n1", null, new double[]{5, 7}},
    };

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        startFx();
        QuPathGUI qupath = onFx(QuPathGUI::createHiddenInstance);

        Path imagesDir = Files.createDirectories(out.resolve("images"));
        Path projectDir = Files.createDirectories(out.resolve("project"));
        Project<BufferedImage> project = Projects.createProject(projectDir.toFile(), BufferedImage.class);
        for (Object[] spec : IMAGES) {
            String name = (String) spec[0];
            File f = imagesDir.resolve(name + ".tif").toFile();
            ImageIO.write(gray(1000), "tif", f);
            var support = ImageServerProvider.getPreferredUriImageSupport(BufferedImage.class, f.getAbsolutePath());
            var entry = project.addImage(support.getBuilders().get(0));
            entry.setImageName(name);
            if (spec[1] != null) {
                entry.getMetadata().put("Treatment", (String) spec[1]);
            }
            ImageData<BufferedImage> data = entry.readImageData();
            data.setImageType(ImageData.ImageType.FLUORESCENCE);
            var server = data.getServer();
            server.setMetadata(new ImageServerMetadata.Builder(server.getMetadata())
                    .pixelSizeMicrons(0.5, 0.5).build());
            int i = 0;
            for (double v : (double[]) spec[2]) {
                MeasurementList ml = MeasurementListFactory.createMeasurementList(2,
                        MeasurementList.MeasurementListType.DOUBLE);
                ml.put("Mean intensity", v);
                ml.put("Constant", 1.0);
                data.getHierarchy().addObject(PathObjects.createDetectionObject(
                        ROIs.createRectangleROI(10 + 20 * i, 10, 15, 15, null), null, ml));
                i++;
            }
            entry.saveImageData(data);
        }
        project.syncChanges();
        note("project with " + project.getImageList().size() + " images");

        // ---- Read without the GUI ----
        var e1 = project.getImageList().stream().filter(e -> e.getImageName().equals("a1")).findFirst().orElseThrow();
        var summary = ImageMeasurementSummary.read(e1, Map.of());
        var det = summary.forType(RepresentativeRanking.ObjectType.DETECTIONS);
        check(summary.readError() == null && det.count() == 2,
                "saved hierarchy read without pixels: a1 has 2 detections (" + det.count() + ")");
        check(Math.abs(det.sums().get("Mean intensity").mean() - 10) < 1e-12,
                "a1 mean intensity 10 (" + det.sums().get("Mean intensity").mean() + ")");

        // ---- The window, from the wizard's image-selection pane ----
        onFx(() -> {
            qupath.setProject(project);
            return null;
        });
        Stage owner = onFx(() -> {
            var s = new Stage();
            s.setTitle("QuIET - Scenario Owner");
            return s;
        });
        ImageSelectionPane pane = onFx(() -> {
            var p = new ImageSelectionPane(qupath, owner);
            owner.setScene(new Scene(p, 900, 600));
            owner.show();
            p.setSimpleMode(false);
            return p;
        });
        onFx(() -> {
            Method show = ImageSelectionPane.class.getDeclaredMethod("showRepresentativeWindow");
            show.setAccessible(true);
            show.invoke(pane);
            return null;
        });
        Object window = field(pane, "representativeWindow");
        check(window != null, "window opened from the pane");
        Stage stage = (Stage) field(window, "stage");
        check("QuIET - Representative Images".equals(onFx(stage::getTitle)), "window title");
        check(onFx(() -> stage.getModality() == javafx.stage.Modality.NONE), "window is non-modal");

        // Wait for the read
        for (int i = 0; i < 120; i++) {
            Object task = field(window, "readTask");
            boolean done = onFx(() -> task != null && ((javafx.concurrent.Task<?>) task).isDone());
            if (done) break;
            Thread.sleep(250);
        }
        @SuppressWarnings("unchecked")
        var summaries = (List<ImageMeasurementSummary>) field(window, "summaries");
        check(summaries.size() == IMAGES.length, "every image read (" + summaries.size() + ")");

        // Choose the measurement
        onFx(() -> {
            Method m = window.getClass().getDeclaredMethod("checkedProperty", String.class);
            m.setAccessible(true);
            ((BooleanProperty) m.invoke(window, "Mean intensity")).set(true);
            return null;
        });
        var result = (RepresentativeRanking.Result) field(window, "result");
        check(result != null, "ranking computed after choosing a measurement");
        if (result != null) {
            for (var r : result.rows()) {
                note(r.group() + " | " + r.name() + " | n=" + r.objectCount() + " | mean="
                        + r.imageMeans().get(0) + " | group=" + r.groupMeans().get(0) + " | d="
                        + r.distance() + " | rank=" + r.rank() + " | " + r.statusText());
            }
            check(result.topIds(1).size() == 2, "top 1 per group: two ranked groups (A, B)");
            var e = result.rows().stream().filter(r -> r.name().equals("e1")).findFirst().orElseThrow();
            check(e.statusText().equals("excluded: no detections"), "e1 excluded with the reason");
            check(result.singleImageGroups().containsAll(List.of("C", RepresentativeRanking.NO_VALUE_GROUP)),
                    "C and (no value) have one image: " + result.singleImageGroups());
        }
        String notes = onFx(() -> ((javafx.scene.control.Label) field(window, "notes")).getText());
        note("notes: " + notes.replace("\n", " / "));
        check(notes.contains("saved data"), "window says the values come from saved data");

        // Screenshot the window
        onFx(() -> {
            var img = stage.getScene().snapshot(null);
            ImageIO.write(SwingFXUtils.fromFXImage(img, null), "png", out.resolve("window.png").toFile());
            return null;
        });
        note("window screenshot: " + out.resolve("window.png"));

        // Apply: replace the selection with the top image of each group
        onFx(() -> {
            Method apply = window.getClass().getDeclaredMethod("apply");
            apply.setAccessible(true);
            apply.invoke(window);
            return null;
        });
        var selected = onFx(() -> pane.getSelectedEntries().stream()
                .map(ProjectImageEntry::getImageName).collect(Collectors.toSet()));
        check(selected.equals(Set.of("a2", "b1")), "pane ticks exactly a2 and b1: " + selected);
        var applied = pane.getAppliedSuggestion();
        check(applied != null && applied.topN() == 1, "pane remembers the applied suggestion");

        // ---- Rendered export of exactly the suggested images ----
        File renderedDir = Files.createDirectories(out.resolve("rendered")).toFile();
        var rendered = new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.NONE)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED)
                .format(OutputFormat.PNG)
                .outputDirectory(renderedDir)
                .addToWorkflow(false)
                .build();
        var entries = onFx(pane::getSelectedEntries);
        var task = BatchExportTask.forRendered(entries, rendered, null, null, null, false, "", "", true);
        task.setRepresentativeSelection(applied);
        task.run();
        check(task.get().getSucceeded() == 2, "rendered: 2 images exported");
        Path csv = renderedDir.toPath().resolve("selection.csv");
        check(Files.isRegularFile(csv), "rendered: selection.csv beside export_info.txt");
        if (Files.isRegularFile(csv)) {
            var lines = Files.readAllLines(csv);
            lines.forEach(l -> note("selection.csv: " + l));
            check(lines.size() == IMAGES.length + 1, "rendered: header + every image");
            long exportedYes = lines.stream().skip(1).filter(l -> l.contains(",yes,yes,")).count();
            check(exportedYes == 2, "rendered: 2 rows suggested and exported");
        }
        String info = Files.readString(renderedDir.toPath().resolve("export_info.txt"));
        String methods = info.substring(info.indexOf("Suggested methods text"));
        System.out.println(methods);
        check(methods.contains("The images were chosen as the image closest to its group mean in each group"),
                "rendered methods: the rule");

        // ---- Panel export after the author changed the selection ----
        onFx(() -> {
            for (var item : pane.getSelectedEntries()) {
                note("still ticked: " + item.getImageName());
            }
            return null;
        });
        List<ProjectImageEntry<BufferedImage>> changed = new ArrayList<>(entries);
        changed.add(project.getImageList().stream().filter(e -> e.getImageName().equals("a3")).findFirst().orElseThrow());
        File panelDir = Files.createDirectories(out.resolve("panels")).toFile();
        var panel = new PanelExportConfig.Builder()
                .recipeCategory(ExportCategory.RENDERED)
                .recipeConfig(rendered)
                .rows(1).cols(3)
                .outputDirectory(panelDir)
                .format(OutputFormat.PNG)
                .build();
        var ptask = BatchExportTask.forPanel(changed, panel, null, null, null);
        ptask.setRepresentativeSelection(applied);
        ptask.run();
        ptask.get();
        Path pcsv = panelDir.toPath().resolve("selection.csv");
        check(Files.isRegularFile(pcsv), "panel: selection.csv beside panel_figure_info.txt");
        if (Files.isRegularFile(pcsv)) {
            var a3 = Files.readAllLines(pcsv).stream().filter(l -> l.contains(",a3,")).findFirst().orElse("");
            check(a3.contains(",no,yes,"), "panel: a3 not suggested but exported: " + a3);
        }
        String pinfo = Files.readString(panelDir.toPath().resolve("panel_figure_info.txt"));
        String pmethods = pinfo.substring(pinfo.indexOf("Suggested methods text"));
        System.out.println(pmethods);
        check(pmethods.contains("The images were chosen by the author, with a ranking"),
                "panel methods: the author's choice with the ranking as a guide");

        // ---- No suggestion: no record ----
        File plainDir = Files.createDirectories(out.resolve("plain")).toFile();
        var plainTask = BatchExportTask.forRendered(entries,
                RenderedExportConfig.Builder.from(rendered).outputDirectory(plainDir).build(),
                null, null, null, false, "", "", true);
        plainTask.run();
        plainTask.get();
        check(!Files.exists(plainDir.toPath().resolve("selection.csv")), "no suggestion: no selection.csv");
        check(!Files.readString(plainDir.toPath().resolve("export_info.txt")).contains("group mean"),
                "no suggestion: no selection sentence");

        System.out.println();
        System.out.println(failures == 0 ? "SCENARIO PASSED" : "SCENARIO FAILED (" + failures + ")");
        Platform.exit();
        System.exit(failures == 0 ? 0 : 1);
    }

    private static Object field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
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
