package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServerMetadata;
import qupath.lib.images.servers.WrappedBufferedImageServer;

/**
 * With a target DPI, every file of a split export draws a scale bar whose labeled length
 * matches its pixel length at the output pixel size.
 */
class SplitScaleBarTest {

    @TempDir
    File tempDir;

    /** 0.25 um/px source; 25400 DPI asks for 1 um/px, a downsample of 4 (configured: 1). */
    private static final double SOURCE_UM = 0.25;
    private static final int DPI = 25400;
    private static final double OUTPUT_UM = 1.0;

    /** Bar lengths the renderer can choose; the label is found by matching a reference. */
    private static final double[] CANDIDATES = {1, 2, 5, 10, 20, 25, 50, 100, 200, 250, 500,
            1000, 2000, 2500, 5000};

    private static ImageData<BufferedImage> image(BufferedImage img, ImageData.ImageType type) {
        var server = new WrappedBufferedImageServer("img.tif", img);
        server.setMetadata(new ImageServerMetadata.Builder(server.getMetadata())
                .pixelSizeMicrons(SOURCE_UM, SOURCE_UM).build());
        return new ImageData<>(server, type);
    }

    private RenderedExportConfig.Builder config() {
        return new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.NONE)
                .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED)
                .downsample(1)
                .targetDpi(DPI)
                .format(OutputFormat.PNG)
                .outputDirectory(tempDir)
                .showScaleBar(true)
                .scaleBarColorHex("#FFFFFF")
                .scaleBarBackgroundBox(false)
                .textBackground(TextBackground.OUTLINE)
                .showChannelLegend(false);
    }

    /** Longest horizontal run of pure white: the bar's length in pixels. */
    private static int barPixels(BufferedImage img) {
        int best = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            int run = 0;
            for (int x = 0; x < img.getWidth(); x++) {
                run = (img.getRGB(x, y) & 0xFFFFFF) == 0xFFFFFF ? run + 1 : 0;
                best = Math.max(best, run);
            }
        }
        return best;
    }

    /**
     * The length written on the bar: the candidate whose reference drawing, a bar of
     * {@code barPx} pixels labeled with that length on the file's own background, matches the
     * file pixel for pixel; NaN if none does.
     */
    private static double labeledMicrons(BufferedImage file, int barPx) {
        for (double length : CANDIDATES) {
            var ref = new BufferedImage(file.getWidth(), file.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = ref.createGraphics();
            g.setColor(new Color(file.getRGB(0, 0)));
            g.fillRect(0, 0, ref.getWidth(), ref.getHeight());
            ScaleBarRenderer.drawScaleBar(g, ref.getWidth(), ref.getHeight(), length / barPx,
                    ScaleBarRenderer.Position.LOWER_RIGHT, Color.WHITE, 0, true,
                    TextBackground.OUTLINE, TextRenderUtils.Backdrop.of(ref), length);
            g.dispose();
            boolean same = true;
            for (int y = 0; y < ref.getHeight() && same; y++) {
                for (int x = 0; x < ref.getWidth(); x++) {
                    if ((ref.getRGB(x, y) & 0xFFFFFF) != (file.getRGB(x, y) & 0xFFFFFF)) {
                        same = false;
                        break;
                    }
                }
            }
            if (same) {
                return length;
            }
        }
        return Double.NaN;
    }

    private static void assertBarMatchesLabel(File file) throws Exception {
        BufferedImage img = ImageIO.read(file);
        assertNotNull(img, file.getName());
        assertEquals(200, img.getWidth(), "output is read at the DPI downsample: " + file.getName());
        int px = barPixels(img);
        double label = labeledMicrons(img, px);
        assertTrue(Double.isFinite(label), "no candidate label matches " + file.getName());
        assertEquals(label, px * OUTPUT_UM, OUTPUT_UM,
                file.getName() + ": bar of " + px + " px at " + OUTPUT_UM + " um/px is labeled " + label + " um");
    }

    @Test
    void splitChannelFilesSizeTheirBarFromTheDpiDownsample() throws Exception {
        var data = image(new BufferedImage(800, 600, BufferedImage.TYPE_BYTE_GRAY),
                ImageData.ImageType.FLUORESCENCE);
        var cfg = config().splitChannels(true).splitChannelColorBorder(false)
                .channelColorLegend(false).build();
        assertEquals(2, RenderedImageExporter.exportSplitChannels(data, null, null, cfg, "img", 0));
        var entries = ExportRecorder.renderedEntries(data, cfg, "img", "img.tif", 1, false, 0);
        assertEquals(2, entries.size(), "merge and channel file");
        for (var e : entries) {
            File f = new File(tempDir, e.outputFile());
            assertBarMatchesLabel(f);
            // The manifest records the same pixel size and bar length
            BufferedImage img = ImageIO.read(f);
            assertEquals(OUTPUT_UM, e.outputPixelSize(), 1e-9, e.outputFile());
            assertEquals(labeledMicrons(img, barPixels(img)), e.scaleBarMicrons(), 1e-9, e.outputFile());
        }
    }

    @Test
    void splitStainFilesSizeTheirBarFromTheDpiDownsample() throws Exception {
        var rgb = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 800, 600);
        g.dispose();
        var data = image(rgb, ImageData.ImageType.BRIGHTFIELD_H_E);
        var cfg = config().splitStains(true).splitStainsColorBorder(false)
                .splitStainsColorLegend(false).build();
        int written = RenderedImageExporter.exportSplitStains(data, cfg, "img", 0);
        assertTrue(written >= 2, "stain files written: " + written);
        var entries = ExportRecorder.renderedEntries(data, cfg, "img", "img.tif", 1, false, 0);
        assertEquals(written, entries.size());
        for (var e : entries) {
            File f = new File(tempDir, e.outputFile());
            assertBarMatchesLabel(f);
            BufferedImage img = ImageIO.read(f);
            assertEquals(OUTPUT_UM, e.outputPixelSize(), 1e-9, e.outputFile());
            assertEquals(labeledMicrons(img, barPixels(img)), e.scaleBarMicrons(), 1e-9, e.outputFile());
        }
    }

    @Test
    void mergedFileWithoutSplitSizesItsBarFromTheDpiDownsample() throws Exception {
        var data = image(new BufferedImage(800, 600, BufferedImage.TYPE_BYTE_GRAY),
                ImageData.ImageType.FLUORESCENCE);
        var cfg = config().build();
        RenderedImageExporter.exportWithObjectOverlay(data, cfg, "img", 0);
        assertBarMatchesLabel(new File(tempDir, cfg.buildOutputFilename("img")));
        var e = ExportRecorder.renderedEntries(data, cfg, "img", "img.tif", 1, false, 0).get(0);
        BufferedImage img = ImageIO.read(new File(tempDir, e.outputFile()));
        assertEquals(labeledMicrons(img, barPixels(img)), e.scaleBarMicrons(), 1e-9);
    }

    @Test
    void panelCellSizesItsBarFromTheDpiDownsample() throws Exception {
        var data = image(new BufferedImage(800, 600, BufferedImage.TYPE_BYTE_GRAY),
                ImageData.ImageType.FLUORESCENCE);
        var cell = RenderedImageExporter.renderCell(data, null, null, config().build(), null, "img");
        File f = new File(tempDir, "cell.png");
        ImageIO.write(cell.image(), "png", f);
        assertBarMatchesLabel(f);
    }
}
