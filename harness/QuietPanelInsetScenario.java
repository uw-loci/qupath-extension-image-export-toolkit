import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

import qupath.ext.quiet.export.ExportCategory;
import qupath.ext.quiet.export.ExportMetadataWriter;
import qupath.ext.quiet.export.OutputFormat;
import qupath.ext.quiet.export.PanelExportConfig;
import qupath.ext.quiet.export.PanelImageExporter;
import qupath.ext.quiet.export.PanelInset;
import qupath.ext.quiet.export.RenderedExportConfig;
import qupath.ext.quiet.export.ScaleBarRenderer;
import qupath.lib.images.servers.ImageServerProvider;
import qupath.lib.objects.PathObjects;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.projects.ProjectImageEntry;
import qupath.lib.projects.Projects;
import qupath.lib.regions.ImagePlane;
import qupath.lib.roi.ROIs;

/**
 * Real-QuPath scenario: a Panel / Montage export from a real project, through
 * PanelImageExporter.exportPanel, with an inset whose source is an annotation in each image,
 * and an annotation drawn as text.
 *
 * <p>Two 600 x 400 images; the first has an "Inset" rectangle, the second none. The panel
 * keeps the lower right clear for its scale bar, so the inset, asked for there, moves.
 * Checks the composed figure's pixels and panel_figure_info.txt.
 *
 * <p>args: outputDir
 */
public final class QuietPanelInsetScenario {

    private static int failures = 0;

    private static void check(boolean condition, String what) {
        System.out.println((condition ? "[PASS] " : "[FAIL] ") + what);
        if (!condition) failures++;
    }

    private static void note(String what) {
        System.out.println("[....] " + what);
    }

    private static BufferedImage field(int seed) {
        var img = new BufferedImage(600, 400, BufferedImage.TYPE_INT_RGB);
        var rnd = new java.util.Random(seed);
        for (int y = 0; y < 400; y++) {
            for (int x = 0; x < 600; x++) {
                int v = rnd.nextInt(30);
                img.setRGB(x, y, new Color(60 + v, 40 + (x / 10) % 40, 90 + v).getRGB());
            }
        }
        return img;
    }

    /** Pixels of exactly the frame color inside a rectangle of the figure. */
    private static int yellow(BufferedImage fig, int x0, int y0, int x1, int y1) {
        int n = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                if ((fig.getRGB(x, y) & 0xFFFFFF) == 0xFFFF00) n++;
            }
        }
        return n;
    }

    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "quiet-panel-inset-out");
        File projectDir = new File(out, "project");
        File imageDir = new File(out, "images");
        File figureDir = new File(out, "figure");
        projectDir.mkdirs();
        imageDir.mkdirs();
        figureDir.mkdirs();

        var project = Projects.createProject(projectDir, BufferedImage.class);
        var entries = new ArrayList<ProjectImageEntry<BufferedImage>>();
        var plane = ImagePlane.getDefaultPlane();
        for (int i = 0; i < 2; i++) {
            File f = new File(imageDir, "field_" + i + ".png");
            ImageIO.write(field(i), "png", f);
            var support = ImageServerProvider.getPreferredUriImageSupport(BufferedImage.class, f.toURI().toString());
            var entry = project.addImage(support.getBuilders().get(0));
            entry.setImageName(f.getName());
            var imageData = entry.readImageData();
            var h = imageData.getHierarchy();
            h.addObject(PathObjects.createAnnotationObject(ROIs.createRectangleROI(20, 20, 560, 360, plane),
                    PathClass.fromString("Tissue", 0x00FF00)));
            var word = PathObjects.createAnnotationObject(ROIs.createPointsROI(300, 330, plane),
                    PathClass.fromString("Label"));
            word.setName("Tumor");
            h.addObject(word);
            if (i == 0) {
                // Lower right of the image: the corner the panel asks for
                h.addObject(PathObjects.createAnnotationObject(ROIs.createRectangleROI(420, 260, 60, 40, plane),
                        PathClass.fromString("Inset", 0xFF0000)));
            }
            entry.saveImageData(imageData);
            entries.add(entry);
        }
        project.syncChanges();
        note("project with " + entries.size() + " images at " + projectDir);

        var recipe = new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.OBJECT_OVERLAY)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW)
                .includeAnnotations(true).includeDetections(false)
                .showObjectLegend(true).legendPosition(ScaleBarRenderer.Position.UPPER_LEFT)
                .annotationTextClass("Label")
                .downsample(1.0)
                .outputDirectory(figureDir)
                .build();
        var inset = new PanelInset(true, PanelInset.Source.ANNOTATION, "Inset", 0.4, 0.4, 0.15, 0.15,
                3, ScaleBarRenderer.Position.LOWER_RIGHT, Color.YELLOW, 2);
        var config = new PanelExportConfig.Builder()
                .recipeCategory(ExportCategory.RENDERED)
                .recipeConfig(recipe)
                .rows(1).cols(2).gutterX(10).gutterY(10)
                .scaleBarMode(PanelExportConfig.ScaleBarMode.EVERY_CELL)
                .scaleBarPosition(ScaleBarRenderer.Position.LOWER_RIGHT)
                .legendMode(PanelExportConfig.LegendMode.EVERY_CELL)
                .format(OutputFormat.PNG)
                .outputDirectory(figureDir)
                .filename("inset_figure")
                .inset(inset)
                .build();

        var result = PanelImageExporter.exportPanel(entries, config, null, null, null, null);
        ExportMetadataWriter.writePanelInfo(config, entries, result.getOutputFile(),
                result.getFigureWidth(), result.getFigureHeight(), result.getComposedCells(),
                result.getSkipped(), result.getRecordLines());
        note("figure " + result.getOutputFile() + ", " + result.getSummary());

        var fig = ImageIO.read(result.getOutputFile());
        check(fig.getWidth() == 1230 && fig.getHeight() == 420, "the figure is two 600 x 400 cells with gutters");
        // Cell 1 spans x 10..610: inset 180 x 120 in the upper right (x 420..600, y 20..140)
        int insetFrame = yellow(fig, 10 + 400, 10 + 5, 10 + 595, 10 + 135);
        int lowerRight = yellow(fig, 10 + 400, 10 + 270, 10 + 595, 10 + 395);
        check(insetFrame > 400, "cell 1 has a framed inset in the upper right (" + insetFrame + " frame pixels)");
        check(yellow(fig, 10 + 418, 10 + 258, 10 + 482, 10 + 302) > 100,
                "the source region in cell 1 is framed");
        check(lowerRight < 400, "the inset is not in the lower right, kept for the scale bar (" + lowerRight + ")");
        check(yellow(fig, 620, 10, 1220, 410) == 0, "cell 2, with no Inset annotation, has no inset");
        int red = 0;
        for (int y = 10 + 255; y < 10 + 305; y++) {
            for (int x = 10 + 415; x < 10 + 485; x++) {
                int rgb = fig.getRGB(x, y);
                if (((rgb >> 16) & 0xFF) > 100 && ((rgb >> 8) & 0xFF) < 60 && (rgb & 0xFF) < 60) red++;
            }
        }
        check(red == 0, "the Inset annotation's own outline is not drawn (" + red + " red pixels)");

        String info = Files.readString(new File(figureDir, "panel_figure_info.txt").toPath(), StandardCharsets.UTF_8);
        check(info.contains("Source: the annotation of class \"Inset\" in each image"), "info file names the source class");
        check(info.contains("kept clear: LOWER_RIGHT (panel scale bar)"), "info file names the kept-clear corner");
        check(info.contains("field_0.png: source x=420, y=260, w=60, h=40 (image pixels); 3x; UPPER_RIGHT"),
                "info file records cell 1's source region and corner");
        check(info.contains("field_1.png: no annotation of class \"Inset\" in the cell; no inset"),
                "info file says cell 2 has no inset");
        note(info.lines().filter(l -> l.contains("Inset") || l.contains("Corner") || l.contains("Magnification")
                || l.contains("field_")).reduce("", (a, b) -> a + "\n           " + b));

        System.out.println(failures == 0 ? "SCENARIO PASSED" : "SCENARIO FAILED (" + failures + ")");
        System.exit(failures == 0 ? 0 : 1);
    }
}
