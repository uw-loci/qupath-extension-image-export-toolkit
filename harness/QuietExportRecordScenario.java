import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;

import javafx.application.Platform;
import qupath.ext.quiet.export.BatchExportTask;
import qupath.ext.quiet.export.ExportCategory;
import qupath.ext.quiet.export.OutputFormat;
import qupath.ext.quiet.export.PanelExportConfig;
import qupath.ext.quiet.export.RenderedExportConfig;
import qupath.lib.gui.QuPathGUI;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServerMetadata;
import qupath.lib.images.servers.ImageServerProvider;
import qupath.lib.projects.Project;
import qupath.lib.projects.ProjectImageEntry;
import qupath.lib.projects.Projects;

/**
 * Real-QuPath scenario: a Rendered export and a Panel / Montage export of a two-image project
 * write export_manifest.csv beside their info files, with the display range used for each
 * image under Per-Image Saved Settings, the source file's size, time and SHA-256, the pixel
 * size marked as edited in QuPath, and a "Suggested methods text" block at the end of the
 * info file.
 *
 * <p>args: outputDir
 */
public final class QuietExportRecordScenario {

    private static int failures = 0;

    private static void check(boolean condition, String what) {
        System.out.println((condition ? "[PASS] " : "[FAIL] ") + what);
        if (!condition) failures++;
    }

    private static void note(String what) {
        System.out.println("[....] " + what);
    }

    /** A 16-bit gradient image, brighter for a larger {@code scale}. */
    private static BufferedImage gradient(int scale) {
        var img = new BufferedImage(400, 300, BufferedImage.TYPE_USHORT_GRAY);
        var raster = img.getRaster();
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                raster.setSample(x, y, 0, (x * scale) % 4000);
            }
        }
        return img;
    }

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        startFx();
        onFx(QuPathGUI::createHiddenInstance);

        Path imagesDir = Files.createDirectories(out.resolve("images"));
        Path projectDir = Files.createDirectories(out.resolve("project"));
        Project<BufferedImage> project = Projects.createProject(projectDir.toFile(), BufferedImage.class);
        for (int i = 1; i <= 2; i++) {
            File f = imagesDir.resolve("gradient_" + i + ".tif").toFile();
            ImageIO.write(gradient(5 * i), "tif", f);
            var support = ImageServerProvider.getPreferredUriImageSupport(BufferedImage.class, f.getAbsolutePath());
            var entry = project.addImage(support.getBuilders().get(0));
            entry.setImageName(f.getName());
            ImageData<BufferedImage> data = entry.readImageData();
            data.setImageType(ImageData.ImageType.FLUORESCENCE);
            var server = data.getServer();
            server.setMetadata(new ImageServerMetadata.Builder(server.getMetadata())
                    .pixelSizeMicrons(0.5, 0.5).build());
            entry.saveImageData(data);
        }
        project.syncChanges();
        List<ProjectImageEntry<BufferedImage>> entries = new ArrayList<>(project.getImageList());
        note("project with " + entries.size() + " images");

        // ---- Rendered ----
        File renderedDir = Files.createDirectories(out.resolve("rendered")).toFile();
        var rendered = new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.NONE)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED)
                .downsample(2)
                .showScaleBar(true)
                .format(OutputFormat.PNG)
                .outputDirectory(renderedDir)
                .addToWorkflow(false)
                .build();
        var task = BatchExportTask.forRendered(entries, rendered, null, null, null, false, "", "", true);
        task.setHashSources(true);
        task.run();
        var result = task.get();
        check(result.getSucceeded() == 2, "rendered export: 2 images exported (" + result.getSucceeded() + ")");
        Path manifest = renderedDir.toPath().resolve("export_manifest.csv");
        check(Files.isRegularFile(manifest), "export_manifest.csv beside export_info.txt");
        if (Files.isRegularFile(manifest)) {
            var lines = Files.readAllLines(manifest);
            lines.forEach(l -> note("manifest: " + l));
            check(lines.size() == 3, "header + one row per image (" + lines.size() + " lines)");
            for (int i = 1; i < lines.size(); i++) {
                String[] cols = lines.get(i).split(",", -1);
                check(cols[18].matches("[0-9.]+") && cols[19].matches("[0-9.]+"),
                        "row " + i + " has a display range under Per-Image Saved Settings: "
                                + cols[18] + " to " + cols[19]);
                check(cols[6].matches("[0-9a-f]{64}"), "row " + i + " has a SHA-256");
                check(cols[4].matches("[0-9]+"), "row " + i + " has the file size");
                check(cols[14].startsWith("edited in QuPath"), "row " + i + " pixel size source: " + cols[14]);
                check("1".equals(cols[13]), "row " + i + " output pixel size 1 um (" + cols[13] + ")");
            }
        }
        String info = Files.readString(renderedDir.toPath().resolve("export_info.txt"));
        System.out.println(info);
        check(info.contains("Display Scaling"), "export_info.txt states the scaling");
        check(info.contains("Suggested methods text"), "export_info.txt ends with the methods text");
        check(info.contains("Each image was displayed with its own saved display range"),
                "methods text: per-image ranges");
        check(info.contains("at 1 um/px (2x downsample of 0.5 um/px)"), "methods text: pixel sizes");
        check(info.contains("Scale bars represent"), "methods text: scale bar length");

        // ---- Panel ----
        File panelDir = Files.createDirectories(out.resolve("panels")).toFile();
        var panel = new PanelExportConfig.Builder()
                .recipeCategory(ExportCategory.RENDERED)
                .recipeConfig(RenderedExportConfig.Builder.from(rendered).showScaleBar(false).build())
                .rows(1).cols(2).matchScale(true)
                .scaleBarMode(PanelExportConfig.ScaleBarMode.LAST_CELL)
                .outputDirectory(panelDir)
                .format(OutputFormat.PNG)
                .build();
        var ptask = BatchExportTask.forPanel(entries, panel, null, null, null);
        ptask.run();
        ptask.get();
        Path pmanifest = panelDir.toPath().resolve("export_manifest.csv");
        check(Files.isRegularFile(pmanifest), "panel: export_manifest.csv beside panel_figure_info.txt");
        if (Files.isRegularFile(pmanifest)) {
            var lines = Files.readAllLines(pmanifest);
            lines.forEach(l -> note("panel manifest: " + l));
            check(lines.size() == 3, "panel: one row per cell");
            check(lines.size() > 2 && lines.get(1).split(",", -1)[1].equals("1")
                    && lines.get(2).split(",", -1)[1].equals("2"), "panel: cells numbered 1 and 2");
        }
        String pinfo = Files.readString(panelDir.toPath().resolve("panel_figure_info.txt"));
        System.out.println(pinfo);
        check(pinfo.contains("One Rendered Image recipe was applied to every cell"), "panel methods: one recipe");
        check(pinfo.contains("common scale"), "panel methods: shared scale");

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
