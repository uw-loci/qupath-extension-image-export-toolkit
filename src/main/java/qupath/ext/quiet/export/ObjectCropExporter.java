package qupath.ext.quiet.export;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import qupath.lib.images.ImageData;
import qupath.lib.images.servers.ImageServer;
import qupath.lib.images.writers.ImageWriterTools;
import qupath.lib.objects.PathCellObject;
import qupath.lib.objects.PathDetectionObject;
import qupath.lib.objects.PathObject;
import qupath.lib.objects.hierarchy.PathObjectHierarchy;
import qupath.lib.regions.RegionRequest;

/**
 * Exports small image patches (crops) centered on detection or cell objects,
 * organized by classification label.
 * <p>
 * The output structure is compatible with PyTorch ImageFolder when using
 * {@link ObjectCropConfig.LabelFormat#SUBDIRECTORY}.
 */
public class ObjectCropExporter {

    private static final Logger logger = LoggerFactory.getLogger(ObjectCropExporter.class);

    private ObjectCropExporter() {
        // Utility class
    }

    /**
     * Export object crops for a single image.
     *
     * @param imageData the image data (caller is responsible for closing)
     * @param config    the crop configuration
     * @param entryName the image entry name (used for filename generation)
     * @return the number of crops written
     * @throws Exception if any crop could not be read or written; crops
     *                   written before the failure stay on disk
     */
    public static int exportObjectCrops(ImageData<BufferedImage> imageData,
                                         ObjectCropConfig config,
                                         String entryName) throws Exception {

        var server = imageData.getServer();
        var hierarchy = imageData.getHierarchy();
        double downsample = config.getDownsample();

        // Filter objects by type
        Collection<PathObject> objects = getFilteredObjects(hierarchy, config);

        // Filter by selected classes (if any)
        if (!config.getSelectedClasses().isEmpty()) {
            var wanted = ClassNames.predicate(config.getSelectedClasses());
            objects = objects.stream().filter(wanted).collect(Collectors.toList());
        }

        if (objects.isEmpty()) {
            logger.info("No matching objects found for: {}", entryName);
            return 0;
        }

        // RGB crops are written by ImageIO; other images need QuPath's TIFF writer.
        boolean rgb = server.isRGB();
        if (!rgb) {
            requireTiffForNonRgb(server.nChannels(), server.getPixelType().getBitsPerPixel(), config.getFormat());
        }

        int serverW = server.getWidth();
        int serverH = server.getHeight();
        int halfCrop = (int) Math.round((config.getCropSize() / 2.0) * downsample);
        int paddingScaled = (int) Math.round(config.getPadding() * downsample);

        int exported = 0;
        int notRead = 0;
        String firstReadFailure = null;
        Map<String, Integer> classCounters = new HashMap<>();

        for (var obj : objects) {
            var roi = obj.getROI();
            if (roi == null) continue;

            double cx = roi.getCentroidX();
            double cy = roi.getCentroidY();

            // Compute region in full-resolution coordinates
            int regionSize = (halfCrop + paddingScaled) * 2;
            int x = (int) Math.round(cx) - halfCrop - paddingScaled;
            int y = (int) Math.round(cy) - halfCrop - paddingScaled;

            // Clamp to image bounds
            x = Math.max(0, x);
            y = Math.max(0, y);
            int w = Math.min(regionSize, serverW - x);
            int h = Math.min(regionSize, serverH - y);

            if (w <= 0 || h <= 0) continue;

            var region = RegionRequest.createInstance(
                    server.getPath(), downsample, x, y, w, h);

            if (!rgb) {
                File outputFile = nextOutputFile(config, entryName, obj, classCounters);
                try {
                    writeRegionAsTiff(server, region, outputFile);
                } catch (IOException e) {
                    logger.error("Stopped the object crop export of {} after {} crops", entryName, exported, e);
                    throw new IOException(e.getMessage() + " (" + exported + " crops written before this one)", e);
                }
                exported++;
                continue;
            }

            BufferedImage crop;
            try {
                crop = server.readRegion(region);
                if (crop == null) {
                    throw new IOException("the image returned no pixels for " + region);
                }
            } catch (Exception e) {
                notRead++;
                if (firstReadFailure == null) {
                    firstReadFailure = e.getMessage() == null ? e.toString() : e.getMessage();
                    logger.error("Could not read an object crop in {}", entryName, e);
                }
                continue;
            }

            File outputFile = nextOutputFile(config, entryName, obj, classCounters);

            String formatName = config.getFormat().getExtension();
            if ("tif".equals(formatName)) formatName = "tiff";
            try {
                writeCrop(crop, formatName, outputFile);
            } catch (IOException e) {
                logger.error("Stopped the object crop export of {} after {} crops", entryName, exported, e);
                throw new IOException(e.getMessage() + " (" + exported + " crops written before this one)", e);
            }
            exported++;
        }

        logger.info("Exported {} object crops for: {}", exported, entryName);
        if (notRead > 0) {
            throw new IOException(notRead + " of " + (exported + notRead)
                    + " object crops could not be read and were not written; first reason: " + firstReadFailure);
        }
        return exported;
    }

    /**
     * The file for the next crop of an object's class, with its folder created.
     *
     * @param config        the crop configuration
     * @param entryName     the image entry name
     * @param obj           the object being cropped
     * @param classCounters crops numbered so far, by class name; updated
     * @return the output file
     */
    private static File nextOutputFile(ObjectCropConfig config, String entryName, PathObject obj,
                                       Map<String, Integer> classCounters) {
        String className = ClassNames.displayName(obj);
        int idx = classCounters.merge(className, 1, Integer::sum);
        File outputFile = config.resolveOutputFile(entryName, className, idx);
        outputFile.getParentFile().mkdirs();
        return outputFile;
    }

    /**
     * Whether object crops of an image that is not RGB are refused in a format.
     *
     * @param format the chosen output format
     * @return true for every format except TIFF
     */
    public static boolean isRefusedForNonRgb(OutputFormat format) {
        return format != OutputFormat.TIFF;
    }

    /**
     * Refuse a format that cannot hold the crops of an image that is not RGB.
     *
     * @param nChannels    channel count of the image
     * @param bitsPerPixel bits per channel of the image
     * @param format       the chosen output format
     * @throws IOException if the format is not TIFF; the message says to pick TIFF
     */
    static void requireTiffForNonRgb(int nChannels, int bitsPerPixel, OutputFormat format) throws IOException {
        if (isRefusedForNonRgb(format)) {
            throw new IOException(format + " cannot hold the object crops of this image (" + nChannels
                    + " channels, " + bitsPerPixel + "-bit, not RGB). Choose TIFF as the format: it keeps"
                    + " every channel, the bit depth, the channel names and the pixel size.");
        }
    }

    /**
     * Write one region of an image that is not RGB as a TIFF holding every
     * channel at the image's bit depth, with channel names and pixel size.
     *
     * @param server     the image
     * @param region     the region to write
     * @param outputFile the .tif file to write
     * @throws IOException if the region cannot be read or written; a partial file is removed
     */
    static void writeRegionAsTiff(ImageServer<BufferedImage> server, RegionRequest region, File outputFile)
            throws IOException {
        try {
            ImageWriterTools.writeImageRegion(server, region, outputFile.getAbsolutePath());
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(outputFile.toPath());
            throw new IOException("Could not write a TIFF crop (" + server.nChannels() + " channels, "
                    + server.getPixelType().getBitsPerPixel() + "-bit) to " + outputFile + ": "
                    + (e.getMessage() == null ? e.toString() : e.getMessage()), e);
        }
    }

    /**
     * Write one crop, failing when no file results.
     *
     * @param crop       the pixels to write
     * @param formatName the ImageIO format name ("png", "tiff", "jpg")
     * @param outputFile the file to write
     * @throws IOException if the format cannot hold the crop or the write fails;
     *                     the message gives the channel count and bit depth
     */
    static void writeCrop(BufferedImage crop, String formatName, File outputFile) throws IOException {
        String format = formatName.toUpperCase(Locale.ROOT);
        String shape = crop.getRaster().getNumBands() + " channels, "
                + crop.getSampleModel().getSampleSize(0) + "-bit";
        boolean written;
        try {
            written = ImageIO.write(crop, formatName, outputFile);
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(outputFile.toPath());
            throw new IOException("Could not write a " + format + " crop (" + shape + ") to "
                    + outputFile + ": " + (e.getMessage() == null ? e.toString() : e.getMessage()), e);
        }
        if (!written) {
            throw new IOException(format + " cannot hold this crop (" + shape
                    + "); no file was written: " + outputFile);
        }
    }

    /**
     * Render a single representative object crop to an in-memory
     * {@link BufferedImage}, without writing any file. Used by the
     * Panel / Montage export, where one image contributes one panel cell.
     * <p>
     * The first object matching the crop configuration (object type and class
     * filter) is used. If the image contains no matching object, an
     * {@link IOException} is thrown so the caller can skip that panel cell.
     *
     * @param imageData the image data (caller is responsible for closing)
     * @param config    the crop configuration
     * @param entryName the image entry name (for error messages)
     * @return the first matching object crop
     * @throws IOException if no matching object exists or reading fails
     */
    public static BufferedImage renderToImage(ImageData<BufferedImage> imageData,
                                              ObjectCropConfig config,
                                              String entryName) throws IOException {
        var server = imageData.getServer();
        var hierarchy = imageData.getHierarchy();
        double downsample = config.getDownsample();

        Collection<PathObject> objects = getFilteredObjects(hierarchy, config);
        if (!config.getSelectedClasses().isEmpty()) {
            var wanted = ClassNames.predicate(config.getSelectedClasses());
            objects = objects.stream().filter(wanted).collect(Collectors.toList());
        }
        if (objects.isEmpty()) {
            throw new IOException("no matching objects to crop in: " + entryName);
        }

        int serverW = server.getWidth();
        int serverH = server.getHeight();
        int halfCrop = (int) Math.round((config.getCropSize() / 2.0) * downsample);
        int paddingScaled = (int) Math.round(config.getPadding() * downsample);

        for (var obj : objects) {
            var roi = obj.getROI();
            if (roi == null) {
                continue;
            }
            double cx = roi.getCentroidX();
            double cy = roi.getCentroidY();
            int regionSize = (halfCrop + paddingScaled) * 2;
            int x = Math.max(0, (int) Math.round(cx) - halfCrop - paddingScaled);
            int y = Math.max(0, (int) Math.round(cy) - halfCrop - paddingScaled);
            int w = Math.min(regionSize, serverW - x);
            int h = Math.min(regionSize, serverH - y);
            if (w <= 0 || h <= 0) {
                continue;
            }
            try {
                var region = RegionRequest.createInstance(
                        server.getPath(), downsample, x, y, w, h);
                BufferedImage crop = server.readRegion(region);
                if (crop != null) {
                    return crop;
                }
            } catch (Exception e) {
                logger.warn("Failed to read object crop in {}: {}",
                        entryName, e.getMessage());
            }
        }
        throw new IOException("could not read an object crop in: " + entryName);
    }

    /**
     * Get objects from the hierarchy filtered by the configured object type.
     */
    private static Collection<PathObject> getFilteredObjects(
            PathObjectHierarchy hierarchy, ObjectCropConfig config) {
        return switch (config.getObjectType()) {
            case DETECTIONS -> hierarchy.getDetectionObjects().stream()
                    .map(o -> (PathObject) o)
                    .collect(Collectors.toList());
            case CELLS -> hierarchy.getCellObjects().stream()
                    .map(o -> (PathObject) o)
                    .collect(Collectors.toList());
            case ANNOTATIONS -> hierarchy.getAnnotationObjects().stream()
                    .map(o -> (PathObject) o)
                    .collect(Collectors.toList());
            case ALL -> {
                var all = new java.util.ArrayList<PathObject>();
                all.addAll(hierarchy.getDetectionObjects());
                all.addAll(hierarchy.getCellObjects().stream()
                        .filter(o -> !(o instanceof PathDetectionObject))
                        .toList());
                yield all;
            }
        };
    }
}
