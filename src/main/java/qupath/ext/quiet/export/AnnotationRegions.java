package qupath.ext.quiet.export;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import qupath.lib.common.GeneralTools;
import qupath.lib.images.ImageData;
import qupath.lib.objects.PathObject;
import qupath.lib.objects.classes.PathClass;
import qupath.lib.roi.interfaces.ROI;

/**
 * The regions a per-annotation Rendered export writes, one per matching annotation, with
 * the file-name suffix of each.
 */
final class AnnotationRegions {

    private AnnotationRegions() {}

    /**
     * Export order: top to bottom, then left to right, then class name, then object ID, so the
     * same annotations always get the same file names (the hierarchy returns them in no fixed
     * order). The generated script sorts the same way.
     */
    static final Comparator<PathObject> READING_ORDER = Comparator
            .comparingDouble((PathObject a) -> a.getROI().getBoundsY())
            .thenComparingDouble(a -> a.getROI().getBoundsX())
            .thenComparing(AnnotationRegions::className)
            .thenComparing(a -> a.getID().toString());

    /** The class name used in file names, "Unclassified" for none. */
    static String className(PathObject annotation) {
        PathClass pc = annotation.getPathClass();
        return (pc == null || pc == PathClass.NULL_CLASS) ? "Unclassified" : pc.toString();
    }

    /**
     * One annotation region.
     *
     * @param annotation the annotation
     * @param x          left, full-resolution pixels, after padding and clamping
     * @param y          top
     * @param width      width
     * @param height     height
     * @param suffix     file-name suffix, "_Class_index"
     */
    record Region(PathObject annotation, int x, int y, int width, int height, String suffix) {}

    /**
     * The annotation regions of an image, in {@link #READING_ORDER}.
     *
     * @param imageData the image
     * @param config    the rendered configuration (selected classes and padding)
     * @return the regions; empty if no annotation matches
     */
    static List<Region> list(ImageData<BufferedImage> imageData, RenderedExportConfig config) {
        var server = imageData.getServer();
        int serverW = server.getWidth();
        int serverH = server.getHeight();
        Collection<PathObject> annotations = imageData.getHierarchy()
                .getAnnotationObjects().stream()
                .map(p -> (PathObject) p)
                .toList();
        var selectedClasses = config.getSelectedClassifications();
        if (selectedClasses != null) {
            annotations = annotations.stream().filter(ClassNames.predicate(selectedClasses)).toList();
        }
        annotations = annotations.stream().filter(a -> a.getROI() != null)
                .sorted(READING_ORDER).toList();
        int padding = config.getPaddingPixels();
        Map<String, Integer> classCounters = new LinkedHashMap<>();
        var regions = new ArrayList<Region>();
        for (PathObject annotation : annotations) {
            ROI roi = annotation.getROI();
            if (roi == null) continue;

            int x = (int) roi.getBoundsX();
            int y = (int) roi.getBoundsY();
            int w = (int) Math.ceil(roi.getBoundsWidth());
            int h = (int) Math.ceil(roi.getBoundsHeight());
            if (padding > 0) {
                x -= padding;
                y -= padding;
                w += 2 * padding;
                h += 2 * padding;
            }
            x = Math.max(0, x);
            y = Math.max(0, y);
            w = Math.min(w, serverW - x);
            h = Math.min(h, serverH - y);
            if (w <= 0 || h <= 0) continue;

            String safeName = GeneralTools.stripInvalidFilenameChars(className(annotation));
            if (safeName == null || safeName.isBlank()) safeName = "Unknown";
            int idx = classCounters.merge(safeName, 1, Integer::sum) - 1;
            regions.add(new Region(annotation, x, y, w, h, "_" + safeName + "_" + idx));
        }
        return regions;
    }
}
