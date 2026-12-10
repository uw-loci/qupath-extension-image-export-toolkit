package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import qupath.lib.images.ImageData;
import qupath.lib.images.servers.WrappedBufferedImageServer;
import qupath.lib.objects.PathObjects;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.regions.ImagePlane;
import qupath.lib.roi.ROIs;

/**
 * One inset per panel cell: source region from fixed fractions or from an annotation in each
 * image, integer nearest-neighbor magnification, framed, in a corner kept clear of the cell's
 * scale bar, labels and legend.
 */
class PanelInsetTest {

    private static final ScaleBarRenderer.Position UL = ScaleBarRenderer.Position.UPPER_LEFT;
    private static final ScaleBarRenderer.Position UR = ScaleBarRenderer.Position.UPPER_RIGHT;
    private static final ScaleBarRenderer.Position LL = ScaleBarRenderer.Position.LOWER_LEFT;
    private static final ScaleBarRenderer.Position LR = ScaleBarRenderer.Position.LOWER_RIGHT;

    /** A checkerboard with a different value in every pixel row and column. */
    private static BufferedImage pattern(int w, int h) {
        var img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                img.setRGB(x, y, ((x * 7) & 0xFF) << 16 | ((y * 5) & 0xFF) << 8 | ((x + y) % 2 == 0 ? 40 : 200));
            }
        }
        return img;
    }

    private static BufferedImage copy(BufferedImage src) {
        var out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_RGB);
        var g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    @Test
    void singleImageInsetIsNearestNeighborCopyOfTheSource() {
        // Pins the fraction-based single-image inset: source x 160..220, y 120..165, 2x, upper right
        var base = pattern(400, 300);
        var img = copy(base);
        Graphics2D g = img.createGraphics();
        InsetRenderer.drawInset(g, img, 0.4, 0.4, 0.15, 0.15, 4, UR, Color.YELLOW, 0, false);
        g.dispose();
        int ix = 270;
        int iy = 10;
        assertEquals(0xFFFF00, img.getRGB(ix, iy + 40) & 0xFFFFFF, "inset border");
        assertEquals(0xFFFF00, img.getRGB(160, 140) & 0xFFFFFF, "source frame");
        for (int dy = 4; dy < 86; dy += 3) {
            for (int dx = 4; dx < 116; dx += 3) {
                assertEquals(base.getRGB(160 + dx / 2, 120 + dy / 2), img.getRGB(ix + dx, iy + dy),
                        "inset pixel " + dx + "," + dy);
            }
        }
    }

    @Test
    void layoutOfAPixelRegionMatchesTheFractionLayout() {
        var l = InsetRenderer.layout(400, 300, 160, 120, 60, 45, 4, UR, 0, false);
        assertEquals(List.of(160, 120, 60, 45, 270, 10, 120, 90, 2, 2),
                List.of(l.sourceX(), l.sourceY(), l.sourceW(), l.sourceH(), l.insetX(), l.insetY(),
                        l.insetW(), l.insetH(), l.magnification(), l.frameWidth()));
        // A source too big for a 2x inset within half the cell gets none when asked to stay within half
        assertNull(InsetRenderer.layout(400, 300, 0, 0, 120, 120, 2, UR, 0, true));
        assertNotNull(InsetRenderer.layout(400, 300, 0, 0, 120, 120, 2, UR, 0, false));
    }

    private static PanelExportConfig.Builder panel() {
        var recipe = new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.NONE)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW)
                .outputDirectory(new File("."))
                .build();
        return new PanelExportConfig.Builder().recipeConfig(recipe).outputDirectory(new File("."));
    }

    @Test
    void keptClearNamesEveryCornerTheCellUses() {
        var recipe = new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.NONE)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW)
                .outputDirectory(new File("."))
                .showInfoLabel(true).infoLabelPosition(LL)
                .showObjectLegend(true).legendPosition(UR)
                .build();
        var config = panel().recipeConfig(recipe)
                .scaleBarMode(PanelExportConfig.ScaleBarMode.EVERY_CELL).scaleBarPosition(LR)
                .panelLabelStyle(PanelLabelRenderer.PanelLabelStyle.UPPER).panelLabelPosition(UL)
                .build();
        Map<ScaleBarRenderer.Position, String> clear = PanelInsetRenderer.keptClear(config);
        assertEquals("panel scale bar", clear.get(LR));
        assertEquals("panel letter", clear.get(UL));
        assertEquals("info label", clear.get(LL));
        assertEquals("legend", clear.get(UR));
        assertTrue(PanelInsetRenderer.keptClear(panel().build()).isEmpty());
    }

    @Test
    void cornerSkipsKeptClearCornersAndTheSourceRegion() {
        // Source in the upper right of a 400 x 300 cell; scale bar in the lower right
        var clear = Map.of(LR, "panel scale bar");
        var c = PanelInsetRenderer.chooseCorner(400, 300, 300, 20, 40, 30, 3, UR, 0, clear);
        assertEquals(UL, c.layout() == null ? null : cornerOf(c.layout(), 400, 300));
        assertTrue(c.note().contains("would cover its source"), c.note());
        var free = PanelInsetRenderer.chooseCorner(400, 300, 50, 200, 40, 30, 3, UR, 0, clear);
        assertEquals(UR, cornerOf(free.layout(), 400, 300));
        assertEquals("", free.note());
        var full = Map.of(UL, "a", UR, "b", LL, "c", LR, "d");
        var crowded = PanelInsetRenderer.chooseCorner(400, 300, 50, 200, 40, 30, 3, UR, 0, full);
        assertEquals(UR, cornerOf(crowded.layout(), 400, 300));
        assertTrue(crowded.note().contains("overlaps the b"), crowded.note());
    }

    private static ScaleBarRenderer.Position cornerOf(InsetRenderer.Layout l, int w, int h) {
        boolean left = l.insetX() < w / 2;
        boolean top = l.insetY() < h / 2;
        return top ? (left ? UL : UR) : (left ? LL : LR);
    }

    private static ImageData<BufferedImage> imageWithInsetBoxes() {
        var imageData = new ImageData<>(new WrappedBufferedImageServer("cell.tif", pattern(800, 600)));
        var plane = ImagePlane.getDefaultPlane();
        imageData.getHierarchy().addObject(PathObjects.createAnnotationObject(
                ROIs.createRectangleROI(500, 400, 60, 40, plane), PathClass.fromString("Inset")));
        imageData.getHierarchy().addObject(PathObjects.createAnnotationObject(
                ROIs.createRectangleROI(200, 100, 60, 40, plane), PathClass.fromString("Inset")));
        imageData.getHierarchy().addObject(PathObjects.createAnnotationObject(
                ROIs.createRectangleROI(10, 10, 700, 500, plane), PathClass.fromString("Tissue")));
        return imageData;
    }

    @Test
    void annotationSourceIsTheTopMostAnnotationInCellPixels() {
        var inset = new PanelInset(true, PanelInset.Source.ANNOTATION, "Inset", 0.4, 0.4, 0.15, 0.15,
                3, UR, Color.YELLOW, 0);
        // Cell shows image x 100..900 (clipped at 800), y 50..650, at downsample 2
        int[] cell = PanelInsetRenderer.sourceInCell(inset, imageWithInsetBoxes(), 350, 275,
                new int[]{100, 50, 700, 550}, 2.0);
        assertArrayEquals(new int[]{50, 25, 30, 20}, cell);
        var fixed = new PanelInset(true, PanelInset.Source.FRACTIONS, "", 0.5, 0.2, 0.1, 0.1,
                3, UR, Color.YELLOW, 0);
        assertArrayEquals(new int[]{175, 55, 35, 28},
                PanelInsetRenderer.sourceInCell(fixed, imageWithInsetBoxes(), 350, 275, null, 2.0));
        var missing = new PanelInset(true, PanelInset.Source.ANNOTATION, "Nothing", 0.4, 0.4, 0.15, 0.15,
                3, UR, Color.YELLOW, 0);
        assertNull(PanelInsetRenderer.sourceInCell(missing, imageWithInsetBoxes(), 350, 275, null, 2.0));
    }

    @Test
    void applyDrawsTheInsetAndRecordsTheSourceInImagePixels() throws Exception {
        var imageData = imageWithInsetBoxes();
        var cell = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
        var g = cell.createGraphics();
        g.drawImage(imageData.getServer().getDefaultThumbnail(0, 0), 0, 0, 400, 300, null);
        g.dispose();
        var before = copy(cell);
        var inset = new PanelInset(true, PanelInset.Source.ANNOTATION, "Inset", 0.4, 0.4, 0.15, 0.15,
                3, UR, Color.YELLOW, 0);
        var placed = PanelInsetRenderer.apply(cell, imageData, new int[]{0, 0, 800, 600}, 2.0, inset,
                Map.of(LR, "panel scale bar"), "cell.tif");
        // Source: image x 200..260, y 100..140 = cell x 100..130, y 50..70; 3x = 90 x 60, upper right
        assertEquals(UR, placed.corner());
        assertEquals(3, placed.magnification());
        assertArrayEquals(new int[]{200, 100, 60, 40}, placed.imageRegion());
        assertEquals(before.getRGB(110, 60), cell.getRGB(400 - 10 - 90 + 30, 10 + 30),
                "inset pixel is the source pixel magnified 3x");
        assertEquals("cell.tif: source x=200, y=100, w=60, h=40 (image pixels); 3x; UPPER_RIGHT",
                placed.recordLine());

        var none = PanelInsetRenderer.apply(copy(before), imageData, new int[]{0, 0, 800, 600}, 2.0,
                new PanelInset(true, PanelInset.Source.ANNOTATION, "Nothing", 0.4, 0.4, 0.15, 0.15,
                        3, UR, Color.YELLOW, 0), Map.of(), "cell.tif");
        assertNull(none.imageRegion());
        assertEquals("cell.tif: no annotation of class \"Nothing\" in the cell; no inset", none.recordLine());
    }

    @Test
    void annotationSourceWithNoClassChosenDrawsNoInset() {
        var imageData = new ImageData<>(new WrappedBufferedImageServer("cell.tif", pattern(400, 300)));
        imageData.getHierarchy().addObject(PathObjects.createAnnotationObject(
                ROIs.createRectangleROI(50, 50, 40, 40, ImagePlane.getDefaultPlane())));
        var cell = pattern(400, 300);
        var placed = PanelInsetRenderer.apply(cell, imageData, null, 1.0,
                new PanelInset(true, PanelInset.Source.ANNOTATION, "", 0.4, 0.4, 0.15, 0.15,
                        3, UR, Color.YELLOW, 0), Map.of(), "cell.tif");
        assertNull(placed.imageRegion(), "an unclassified annotation was taken as the source");
        assertEquals("cell.tif: no inset class chosen; no inset", placed.recordLine());
    }

    @Test
    void recordNamesTheSettingsAndEveryCell() {
        var inset = new PanelInset(true, PanelInset.Source.ANNOTATION, "Inset", 0.4, 0.4, 0.15, 0.15,
                4, UR, Color.YELLOW, 0);
        var placed = List.of(new PanelInsetRenderer.Placed("a.tif", new int[]{1, 2, 30, 40}, 4, UR, ""));
        var lines = PanelInsetRenderer.recordLines(inset, ExportCategory.RENDERED,
                Map.of(LR, "panel scale bar"), placed);
        assertTrue(lines.contains("Source: the annotation of class \"Inset\" in each image"
                + " (the top-most, then left-most, when there are several)"), lines.toString());
        assertTrue(lines.contains("Magnification: 4x, nearest neighbor (lowered where a cell needs it,"
                + " so the inset stays within half the cell)"), lines.toString());
        assertTrue(lines.contains("Corner: UPPER_RIGHT preferred; kept clear: LOWER_RIGHT (panel scale bar)"),
                lines.toString());
        assertTrue(lines.contains("  a.tif: source x=1, y=2, w=30, h=40 (image pixels); 4x; UPPER_RIGHT"));
        assertTrue(PanelInsetRenderer.recordLines(PanelInset.OFF, ExportCategory.RENDERED, Map.of(), List.of())
                .isEmpty());
        assertTrue(PanelInsetRenderer.recordLines(inset, ExportCategory.RAW, Map.of(), List.of())
                .contains("Inset: not drawn -- insets need a Rendered recipe"));
    }

    @Test
    void renderCellReportsItsRegionAndDownsampleAndHidesTheInsetClass() throws Exception {
        var recipe = new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.OBJECT_OVERLAY)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.RAW)
                .includeAnnotations(true).showObjectLegend(true)
                .downsample(2.0)
                .outputDirectory(new File("."))
                .hiddenAnnotationClasses(List.of("Inset"))
                .build();
        var cell = RenderedImageExporter.renderCell(imageWithInsetBoxes(), null, null, recipe, recipe, "cell.tif");
        assertArrayEquals(new int[]{0, 0, 800, 600}, cell.region());
        assertEquals(2.0, cell.downsample());
        assertEquals(List.of("Tissue"), cell.legend().objects().stream().map(LegendRenderer.Entry::name).toList());
    }

    @Test
    void panelConfigCarriesTheInsetAndDefaultsToOff() {
        assertFalse(panel().build().getInset().show());
        var inset = new PanelInset(true, PanelInset.Source.ANNOTATION, "Inset", 0.4, 0.4, 0.15, 0.15,
                5, LL, Color.CYAN, 3);
        var config = panel().inset(inset).build();
        assertEquals(inset, config.getInset());
        assertEquals(inset, config.toBuilder().build().getInset());
        assertTrue(PanelScriptGenerator.generate(config).contains("def insetSourceClass = \"Inset\""));
        assertFalse(PanelScriptGenerator.generate(panel().build()).contains("inset"));
    }
}
