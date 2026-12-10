package qupath.ext.quiet.advice;

import java.util.List;

/**
 * Captures per-image metadata needed for publication advice checks.
 * <p>
 * Built from image server metadata without reading pixel data; the empty-channel list
 * is filled in later from a reduced-size read.
 *
 * @param hasPixelCalibration     whether the image has pixel size calibration
 * @param imageType               the QuPath image type name (e.g., "BRIGHTFIELD_H_E", "FLUORESCENCE")
 * @param channelNames            names of all channels
 * @param channelColors           packed ARGB color ints for each channel
 * @param nChannels               number of channels
 * @param name                    the image name, or null if unknown
 * @param pixelSizeMicrons        current pixel size in microns, NaN if none
 * @param originalPixelSizeMicrons pixel size the image file itself reports, NaN if none
 * @param pixelSizeEdited         whether the pixel size differs from what the file reports
 * @param visibleChannels         channels the export will draw, or null if not determined
 * @param emptyVisibleChannels    names of visible channels with minimum equal to maximum on
 *                                a reduced-size read, or null if not scanned
 */
public record ImageContext(
        boolean hasPixelCalibration,
        String imageType,
        List<String> channelNames,
        List<Integer> channelColors,
        int nChannels,
        String name,
        double pixelSizeMicrons,
        double originalPixelSizeMicrons,
        boolean pixelSizeEdited,
        List<VisibleChannel> visibleChannels,
        List<String> emptyVisibleChannels
) {

    /**
     * A channel the export will draw.
     *
     * @param index channel index in the image
     * @param name  channel name
     * @param color packed RGB color it is drawn in, or null if not known
     */
    public record VisibleChannel(int index, String name, Integer color) {
    }

    /** An image with no name, pixel size value, edit information or channel visibility. */
    public ImageContext(boolean hasPixelCalibration, String imageType,
                        List<String> channelNames, List<Integer> channelColors,
                        int nChannels) {
        this(hasPixelCalibration, imageType, channelNames, channelColors, nChannels,
                null, Double.NaN, Double.NaN, false, null, null);
    }

    /** A copy with the image name set. */
    public ImageContext withName(String newName) {
        return new ImageContext(hasPixelCalibration, imageType, channelNames, channelColors,
                nChannels, newName, pixelSizeMicrons, originalPixelSizeMicrons,
                pixelSizeEdited, visibleChannels, emptyVisibleChannels);
    }

    /** A copy with the current and file pixel sizes set; the edit flag is derived from them. */
    public ImageContext withPixelSizes(double current, double original) {
        return new ImageContext(hasPixelCalibration, imageType, channelNames, channelColors,
                nChannels, name, current, original, pixelSizeDiffers(current, original),
                visibleChannels, emptyVisibleChannels);
    }

    /** A copy with the channels the export will draw set. */
    public ImageContext withVisibleChannels(List<VisibleChannel> channels) {
        return new ImageContext(hasPixelCalibration, imageType, channelNames, channelColors,
                nChannels, name, pixelSizeMicrons, originalPixelSizeMicrons,
                pixelSizeEdited, channels, emptyVisibleChannels);
    }

    /** A copy with the names of visible channels judged empty set. */
    public ImageContext withEmptyVisibleChannels(List<String> empty) {
        return new ImageContext(hasPixelCalibration, imageType, channelNames, channelColors,
                nChannels, name, pixelSizeMicrons, originalPixelSizeMicrons,
                pixelSizeEdited, visibleChannels, empty);
    }

    /**
     * Whether two pixel sizes differ; two missing sizes (NaN) do not.
     *
     * @param a one pixel size in microns, NaN if none
     * @param b the other pixel size in microns, NaN if none
     * @return true if exactly one is missing or they differ by more than a millionth
     */
    public static boolean pixelSizeDiffers(double a, double b) {
        boolean missingA = !(a > 0);
        boolean missingB = !(b > 0);
        if (missingA || missingB) {
            return missingA != missingB;
        }
        return Math.abs(a - b) > 1e-6 * Math.max(a, b);
    }

    /**
     * Returns true if the image is a brightfield type (H&E, H-DAB, or other brightfield).
     */
    public boolean isBrightfield() {
        return imageType != null && imageType.startsWith("BRIGHTFIELD");
    }

    /**
     * Returns true if the image is fluorescence type.
     */
    public boolean isFluorescence() {
        return "FLUORESCENCE".equals(imageType);
    }
}
