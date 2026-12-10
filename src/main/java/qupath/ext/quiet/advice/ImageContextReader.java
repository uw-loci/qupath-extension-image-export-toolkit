package qupath.ext.quiet.advice;

import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.util.ArrayList;
import java.util.List;

import qupath.ext.quiet.export.GlobalDisplayRangeScanner;
import qupath.ext.quiet.export.RenderedExportConfig;
import qupath.ext.quiet.export.RenderedImageExporter;
import qupath.lib.display.ImageDisplay;
import qupath.lib.display.settings.DisplaySettingUtils;
import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServer;
import qupath.lib.regions.RegionRequest;

/**
 * Reads the per-image facts the advice checks need from an opened image.
 */
public final class ImageContextReader {

    /** Longest side, in pixels, of the reduced-size read used to judge empty channels. */
    static final int EMPTY_SCAN_SIDE = 512;

    private ImageContextReader() {
        // Utility class
    }

    /**
     * Read what the image file and QuPath metadata say, without reading pixels.
     *
     * @param name      the image name
     * @param imageData the opened image
     * @return the context, with pixel sizes and whether the pixel size was edited in QuPath
     */
    public static ImageContext read(String name, ImageData<BufferedImage> imageData) {
        var server = imageData.getServer();
        var metadata = server.getMetadata();
        var channelNames = new ArrayList<String>();
        var channelColors = new ArrayList<Integer>();
        for (var ch : metadata.getChannels()) {
            channelNames.add(ch.getName());
            channelColors.add(ch.getColor());
        }
        String imageType = imageData.getImageType() != null
                ? imageData.getImageType().name() : null;
        return new ImageContext(
                metadata.getPixelCalibration().hasPixelSizeMicrons(), imageType,
                channelNames, channelColors, metadata.getSizeC())
                .withName(name)
                .withPixelSizes(pixelSize(metadata.getPixelCalibration()),
                        pixelSize(server.getOriginalMetadata().getPixelCalibration()));
    }

    /**
     * Add the channels the export will draw and which of them look empty. Reads pixels
     * at a reduced size, so call it off the FX thread.
     *
     * @param context   the context from {@link #read}
     * @param imageData the same image, opened
     * @param config    the rendered export settings that decide what is drawn
     * @return the context with visible and empty channels; unchanged for RGB images,
     *         raw exports, or when the display settings cannot be resolved
     */
    public static ImageContext withDisplayAnalysis(ImageContext context,
                                                   ImageData<BufferedImage> imageData,
                                                   RenderedExportConfig config) {
        var server = imageData.getServer();
        if (server.isRGB()
                || config.getDisplaySettingsMode() == RenderedExportConfig.DisplaySettingsMode.RAW) {
            return context;
        }
        var display = RenderedImageExporter.resolveImageDisplay(imageData, config);
        if (display == null) {
            return context;
        }
        var visible = new ArrayList<ImageContext.VisibleChannel>();
        for (var ch : display.selectedChannels()) {
            int index = display.availableChannels().indexOf(ch);
            if (index >= 0 && index < server.nChannels()) {
                visible.add(new ImageContext.VisibleChannel(index,
                        server.getChannel(index).getName(), ch.getColor()));
            }
        }
        var result = context.withVisibleChannels(visible);
        try {
            return result.withEmptyVisibleChannels(findEmptyChannels(server, visible));
        } catch (Exception e) {
            return result;
        }
    }

    /**
     * Display analysis over the selected images in selection order, judging each image by
     * the channels and colors its export will draw.
     */
    public static final class DisplayAnalyzer {

        private final RenderedExportConfig config;
        private final java.util.Map<String, RenderedExportConfig> matchedByKind =
                new java.util.HashMap<>();

        /**
         * @param config the rendered export settings that decide what is drawn
         */
        public DisplayAnalyzer(RenderedExportConfig config) {
            this.config = config;
        }

        /**
         * The settings an image is drawn with. Global Matched settings are only computed at
         * export time; the export then draws every image of a kind (pixel type and channel
         * names) with the channels and colors of the first image of that kind.
         */
        private RenderedExportConfig configFor(ImageData<BufferedImage> imageData) {
            if (config.getDisplaySettingsMode() != RenderedExportConfig.DisplaySettingsMode.GLOBAL_MATCHED
                    || config.getCapturedDisplaySettings() != null) {
                return config;
            }
            String kind = GlobalDisplayRangeScanner.kindOf(imageData.getServer().getMetadata());
            return matchedByKind.computeIfAbsent(kind, k -> {
                try {
                    var display = ImageDisplay.create(imageData);
                    return RenderedExportConfig.Builder.from(config)
                            .capturedDisplaySettings(
                                    DisplaySettingUtils.displayToSettings(display, "global_matched"))
                            .build();
                } catch (Exception e) {
                    return RenderedExportConfig.Builder.from(config)
                            .displaySettingsMode(RenderedExportConfig.DisplaySettingsMode.PER_IMAGE_SAVED)
                            .build();
                }
            });
        }

        /**
         * Add the drawn channels and the empty-looking ones to one image's context. Call it
         * for the images in selection order, off the FX thread.
         *
         * @param context   the context from {@link #read}
         * @param imageData the same image, opened
         * @return the context with visible and empty channels
         */
        public ImageContext analyze(ImageContext context, ImageData<BufferedImage> imageData) {
            return withDisplayAnalysis(context, imageData, configFor(imageData));
        }
    }

    /**
     * Names of the given channels whose minimum equals their maximum on a reduced-size read.
     *
     * @param server  the image
     * @param visible the channels to judge
     * @return names of the channels that look empty
     * @throws java.io.IOException if the image cannot be read
     */
    static List<String> findEmptyChannels(ImageServer<BufferedImage> server,
                                          List<ImageContext.VisibleChannel> visible)
            throws java.io.IOException {
        if (visible.isEmpty()) {
            return List.of();
        }
        double downsample = Math.max(1.0,
                Math.max(server.getWidth(), server.getHeight()) / (double) EMPTY_SCAN_SIDE);
        var request = RegionRequest.createInstance(server.getPath(), downsample,
                0, 0, server.getWidth(), server.getHeight());
        Raster raster = server.readRegion(request).getRaster();
        var empty = new ArrayList<String>();
        for (var ch : visible) {
            if (ch.index() < raster.getNumBands() && isConstant(raster, ch.index())) {
                empty.add(ch.name());
            }
        }
        return empty;
    }

    /** Whether every finite sample of a band is the same value (or there is none). */
    static boolean isConstant(Raster raster, int band) {
        double first = Double.NaN;
        for (int y = 0; y < raster.getHeight(); y++) {
            for (int x = 0; x < raster.getWidth(); x++) {
                double v = raster.getSampleDouble(x, y, band);
                if (Double.isNaN(v)) {
                    continue;
                }
                if (Double.isNaN(first)) {
                    first = v;
                } else if (v != first) {
                    return false;
                }
            }
        }
        return true;
    }

    private static double pixelSize(qupath.lib.images.servers.PixelCalibration cal) {
        return cal.hasPixelSizeMicrons() ? cal.getAveragedPixelSizeMicrons() : Double.NaN;
    }
}
