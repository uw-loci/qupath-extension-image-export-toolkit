package qupath.ext.quiet.export;

import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import qupath.lib.objects.PathObject;
import qupath.lib.objects.hierarchy.PathObjectHierarchy;
import qupath.lib.projects.ProjectImageEntry;

/**
 * The measurement sums of one project image's saved objects, per object type, read from
 * the saved hierarchy without opening the image's pixels.
 *
 * @param id        the project entry ID
 * @param name      the project image name
 * @param metadata  the entry's metadata (key to value); never null
 * @param readError why the saved data could not be read; null when it was read
 * @param types     the summary of each object type; empty when the data could not be read
 */
public record ImageMeasurementSummary(String id, String name, Map<String, String> metadata,
                                      String readError,
                                      Map<RepresentativeRanking.ObjectType, TypeSummary> types) {

    /**
     * The sum and count of one measurement's finite values over an image's objects.
     *
     * @param sum   sum of the finite values
     * @param count number of objects with a finite value
     */
    public record Sum(double sum, int count) {

        /** The mean of the finite values; NaN when there are none. */
        public double mean() {
            return count > 0 ? sum / count : Double.NaN;
        }
    }

    /**
     * One object type's objects in an image.
     *
     * @param count number of objects of the type
     * @param sums  each measurement name's sum, in first-seen order
     */
    public record TypeSummary(int count, Map<String, Sum> sums) {

        /** A summary with no objects. */
        public static final TypeSummary EMPTY = new TypeSummary(0, Map.of());

        public TypeSummary {
            sums = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(sums));
        }
    }

    public ImageMeasurementSummary {
        metadata = metadata == null ? Map.of()
                : java.util.Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
        var copy = new EnumMap<RepresentativeRanking.ObjectType, TypeSummary>(
                RepresentativeRanking.ObjectType.class);
        if (types != null) {
            copy.putAll(types);
        }
        types = java.util.Collections.unmodifiableMap(copy);
    }

    /**
     * The summary of an image whose objects are given.
     *
     * @param detections  the image's detection objects
     * @param annotations the image's annotation objects
     * @return the summary
     */
    public static ImageMeasurementSummary of(String id, String name, Map<String, String> metadata,
                                             Collection<? extends PathObject> detections,
                                             Collection<? extends PathObject> annotations) {
        var types = new EnumMap<RepresentativeRanking.ObjectType, TypeSummary>(
                RepresentativeRanking.ObjectType.class);
        types.put(RepresentativeRanking.ObjectType.DETECTIONS, summarize(detections));
        types.put(RepresentativeRanking.ObjectType.ANNOTATIONS, summarize(annotations));
        return new ImageMeasurementSummary(id, name, metadata, null, types);
    }

    /**
     * The summary of an image whose saved data could not be read.
     *
     * @param reason why it could not be read
     * @return the summary, holding no values
     */
    public static ImageMeasurementSummary failed(String id, String name,
                                                 Map<String, String> metadata, String reason) {
        return new ImageMeasurementSummary(id, name, metadata,
                reason == null || reason.isBlank() ? "unknown error" : reason, Map.of());
    }

    /**
     * Read a project entry's saved hierarchy and summarize it. The hierarchy is not kept.
     *
     * @param entry    the project entry
     * @param metadata the entry's metadata
     * @return the summary; a failed summary if the saved data cannot be read
     */
    public static ImageMeasurementSummary read(ProjectImageEntry<?> entry,
                                               Map<String, String> metadata) {
        String id = entry.getID();
        String name = entry.getImageName();
        try {
            if (!entry.hasImageData()) {
                return failed(id, name, metadata, "no saved data");
            }
            PathObjectHierarchy hierarchy = entry.readHierarchy();
            if (hierarchy == null) {
                return failed(id, name, metadata, "no saved data");
            }
            return of(id, name, metadata, hierarchy.getDetectionObjects(),
                    hierarchy.getAnnotationObjects());
        } catch (Exception e) {
            return failed(id, name, metadata, e.getMessage());
        }
    }

    /**
     * Sum each measurement's finite values over the objects.
     *
     * @param objects the objects; may be null
     * @return the type summary
     */
    static TypeSummary summarize(Collection<? extends PathObject> objects) {
        if (objects == null || objects.isEmpty()) {
            return TypeSummary.EMPTY;
        }
        var sums = new LinkedHashMap<String, double[]>();
        for (var object : objects) {
            var ml = object.getMeasurementList();
            List<String> names = ml.getNames();
            for (String m : names) {
                double v = ml.get(m);
                double[] acc = sums.computeIfAbsent(m, k -> new double[2]);
                if (Double.isFinite(v)) {
                    acc[0] += v;
                    acc[1] += 1;
                }
            }
        }
        var result = new LinkedHashMap<String, Sum>();
        for (var e : sums.entrySet()) {
            result.put(e.getKey(), new Sum(e.getValue()[0], (int) e.getValue()[1]));
        }
        return new TypeSummary(objects.size(), result);
    }

    /**
     * The summary of one object type; an empty summary when the type has no objects.
     *
     * @param type the object type
     * @return the type summary, never null
     */
    public TypeSummary forType(RepresentativeRanking.ObjectType type) {
        var s = types.get(type);
        return s == null ? TypeSummary.EMPTY : s;
    }
}
