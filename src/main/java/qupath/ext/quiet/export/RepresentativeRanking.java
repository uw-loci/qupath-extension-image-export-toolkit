package qupath.ext.quiet.export;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.math.MathContext;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Ranks images within groups by how close each image's measurement means are to its group's
 * means, to help choose representative example images. A descriptive ranking, not a test.
 */
public final class RepresentativeRanking {

    /** File name of the ranking table. */
    public static final String FILE_NAME = "selection.csv";

    /** Group of the images without a value for the grouping key. */
    public static final String NO_VALUE_GROUP = "(no value)";

    private RepresentativeRanking() {}

    /** The object type whose measurements are averaged per image. */
    public enum ObjectType {
        DETECTIONS("detections", "detection"),
        ANNOTATIONS("annotations", "annotation");

        private final String plural;
        private final String singular;

        ObjectType(String plural, String singular) {
            this.plural = plural;
            this.singular = singular;
        }

        /** "detections" or "annotations". */
        public String plural() {
            return plural;
        }

        /** "detection" or "annotation". */
        public String singular() {
            return singular;
        }
    }

    /** Why an image has, or has not, a rank. */
    public enum Status {
        /** Ranked within its group. */
        RANKED,
        /** The only image of its group with values: nothing to rank against. */
        ONLY_IMAGE,
        /** No chosen measurement varies between images, so there is no distance. */
        NOTHING_VARIES,
        /** The image has no objects of the chosen type. */
        NO_OBJECTS,
        /** No object of the image has a value for a chosen measurement. */
        MISSING_MEASUREMENT,
        /** The image's saved data could not be read. */
        READ_FAILED
    }

    /**
     * One image of the ranking.
     *
     * @param group       the image's group
     * @param id          the project entry ID
     * @param name        the image name
     * @param objectCount objects of the chosen type; -1 when the data could not be read
     * @param imageMeans  each measurement's mean over the image's objects; NaN where absent
     * @param valueCounts each measurement's number of objects with a value; -1 when unknown
     * @param groupMeans  each measurement's group mean over the group's ranked images; NaN where absent
     * @param distance    distance from the group mean; NaN when not ranked
     * @param rank        1 for the closest image of its group; 0 when not ranked
     * @param status      why the image has or has not a rank
     * @param statusText  the status as written in the table
     */
    public record Row(String group, String id, String name, int objectCount,
                      List<Double> imageMeans, List<Integer> valueCounts, List<Double> groupMeans,
                      double distance, int rank, Status status, String statusText) {

        public Row {
            imageMeans = List.copyOf(imageMeans);
            valueCounts = List.copyOf(valueCounts);
            groupMeans = List.copyOf(groupMeans);
        }

        /** True when the image takes part in the ranking (has every value). */
        public boolean isCandidate() {
            return status == Status.RANKED || status == Status.ONLY_IMAGE
                    || status == Status.NOTHING_VARIES;
        }
    }

    /**
     * A ranking.
     *
     * @param groupKey       the metadata key defining the groups
     * @param type           the object type the values come from
     * @param measurements   the chosen measurements, in order
     * @param used           the measurements in the distance
     * @param dropped        the measurements left out because every candidate image has the same value
     * @param candidateCount images with a value for every chosen measurement
     * @param rows           every image: groups in order, then rank, then the others by name
     */
    public record Result(String groupKey, ObjectType type, List<String> measurements,
                         List<String> used, List<String> dropped, int candidateCount,
                         List<Row> rows) {

        public Result {
            measurements = List.copyOf(measurements);
            used = List.copyOf(used);
            dropped = List.copyOf(dropped);
            rows = List.copyOf(rows);
        }

        /**
         * The IDs of the images ranked 1 to {@code n} in each group.
         *
         * @param n how many per group
         * @return the IDs, in row order
         */
        public List<String> topIds(int n) {
            var ids = new ArrayList<String>();
            for (var r : rows) {
                if (r.status() == Status.RANKED && r.rank() >= 1 && r.rank() <= n) {
                    ids.add(r.id());
                }
            }
            return ids;
        }

        /** The groups, in row order. */
        public List<String> groups() {
            var groups = new LinkedHashSet<String>();
            for (var r : rows) {
                groups.add(r.group());
            }
            return List.copyOf(groups);
        }

        /** Groups whose only image with values has nothing to rank against. */
        public List<String> singleImageGroups() {
            var groups = new LinkedHashSet<String>();
            for (var r : rows) {
                if (r.status() == Status.ONLY_IMAGE) {
                    groups.add(r.group());
                }
            }
            return List.copyOf(groups);
        }

        /** How the distance was computed, in one sentence fragment. */
        public String distanceRule() {
            String left = dropped.isEmpty() ? ""
                    : "; left out because every image has the same value: " + quoted(dropped);
            if (used.isEmpty()) {
                return "none: no chosen measurement varies between the images" + left;
            }
            if (measurements.size() == 1) {
                return "absolute difference between the image mean and the group mean of "
                        + quoted(used);
            }
            return "Euclidean distance to the group mean after z-scoring " + quoted(used)
                    + " across the " + candidateCount + " images with every value"
                    + " (sample standard deviation)" + left;
        }
    }

    /**
     * The applied suggestion: a ranking and the images it ticked.
     *
     * @param result       the ranking
     * @param topN         images per group that were ticked
     * @param suggestedIds the IDs of the ticked images
     */
    public record Applied(Result result, int topN, Set<String> suggestedIds) {

        public Applied {
            suggestedIds = Collections.unmodifiableSet(new LinkedHashSet<>(suggestedIds));
        }
    }

    /**
     * Rank the images.
     *
     * @param groupKey     the metadata key defining the groups
     * @param type         the object type the values come from
     * @param measurements the chosen measurements (at least one)
     * @param images       the candidate images
     * @return the ranking
     */
    public static Result rank(String groupKey, ObjectType type, List<String> measurements,
                              List<ImageMeasurementSummary> images) {
        int m = measurements.size();
        if (m == 0) {
            throw new IllegalArgumentException("Choose at least one measurement");
        }
        // Each image's values, and which images have every value
        var drafts = new ArrayList<Draft>();
        for (var image : images) {
            drafts.add(draft(groupKey, type, measurements, image));
        }
        var candidates = drafts.stream().filter(d -> d.status == null).toList();

        // Measurements with one value across the candidates cannot be z-scored
        var used = new ArrayList<Integer>();
        var dropped = new ArrayList<String>();
        double[] sd = new double[m];
        for (int j = 0; j < m; j++) {
            double min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            for (var d : candidates) {
                min = Math.min(min, d.means[j]);
                max = Math.max(max, d.means[j]);
            }
            if (candidates.size() < 2 || min == max) {
                dropped.add(measurements.get(j));
            } else {
                used.add(j);
                sd[j] = sampleSd(candidates, j);
            }
        }
        boolean zScore = m > 1;

        // Group means over each group's candidates
        var byGroup = new LinkedHashMap<String, List<Draft>>();
        for (var d : drafts) {
            byGroup.computeIfAbsent(d.group, k -> new ArrayList<>()).add(d);
        }
        var groupNames = new ArrayList<>(byGroup.keySet());
        groupNames.sort(GROUP_ORDER);

        var rows = new ArrayList<Row>();
        for (String group : groupNames) {
            var members = byGroup.get(group);
            var groupCandidates = members.stream().filter(d -> d.status == null).toList();
            double[] groupMeans = new double[m];
            for (int j = 0; j < m; j++) {
                double sum = 0;
                for (var d : groupCandidates) {
                    sum += d.means[j];
                }
                groupMeans[j] = groupCandidates.isEmpty() ? Double.NaN : sum / groupCandidates.size();
            }
            for (var d : groupCandidates) {
                if (groupCandidates.size() == 1) {
                    d.status = Status.ONLY_IMAGE;
                } else if (used.isEmpty()) {
                    d.status = Status.NOTHING_VARIES;
                } else {
                    d.status = Status.RANKED;
                    double sumSq = 0;
                    for (int j : used) {
                        double diff = d.means[j] - groupMeans[j];
                        if (zScore) {
                            diff /= sd[j];
                        }
                        sumSq += diff * diff;
                    }
                    d.distance = Math.sqrt(sumSq);
                }
            }
            var ranked = new ArrayList<>(groupCandidates.stream()
                    .filter(d -> d.status == Status.RANKED).toList());
            ranked.sort(Comparator.comparingDouble((Draft d) -> sortKey(d.distance))
                    .thenComparing(d -> d.name)
                    .thenComparing(d -> d.id));
            var others = new ArrayList<>(members.stream()
                    .filter(d -> d.status != Status.RANKED).toList());
            others.sort(Comparator.comparingInt((Draft d) -> d.status.ordinal())
                    .thenComparing(d -> d.name)
                    .thenComparing(d -> d.id));
            int rank = 0;
            for (var d : ranked) {
                rows.add(d.toRow(++rank, groupMeans, type, measurements));
            }
            for (var d : others) {
                rows.add(d.toRow(0, groupMeans, type, measurements));
            }
        }
        var usedNames = used.stream().map(measurements::get).toList();
        return new Result(groupKey, type, measurements, usedNames, dropped, candidates.size(), rows);
    }

    /** Group order: by name, with the no-value group last. */
    private static final Comparator<String> GROUP_ORDER = (a, b) -> {
        boolean na = NO_VALUE_GROUP.equals(a);
        boolean nb = NO_VALUE_GROUP.equals(b);
        if (na != nb) {
            return na ? 1 : -1;
        }
        return a.compareTo(b);
    };

    /** A distance rounded to 12 significant digits, so last-bit differences tie. */
    private static double sortKey(double distance) {
        if (distance == 0 || !Double.isFinite(distance)) {
            return distance;
        }
        return new BigDecimal(distance).round(new MathContext(12)).doubleValue();
    }

    private static double sampleSd(List<Draft> candidates, int j) {
        double mean = 0;
        for (var d : candidates) {
            mean += d.means[j];
        }
        mean /= candidates.size();
        double ss = 0;
        for (var d : candidates) {
            double diff = d.means[j] - mean;
            ss += diff * diff;
        }
        return Math.sqrt(ss / (candidates.size() - 1));
    }

    /** One image while it is being ranked. */
    private static final class Draft {
        String group;
        String id;
        String name;
        int objectCount;
        double[] means;
        int[] counts;
        Status status;
        String reason;
        double distance = Double.NaN;

        Row toRow(int rank, double[] groupMeans, ObjectType type, List<String> measurements) {
            var im = new ArrayList<Double>();
            var vc = new ArrayList<Integer>();
            var gm = new ArrayList<Double>();
            for (int j = 0; j < means.length; j++) {
                im.add(means[j]);
                vc.add(counts[j]);
                gm.add(groupMeans[j]);
            }
            return new Row(group, id, name, objectCount, im, vc, gm, distance, rank, status,
                    statusText(type, measurements));
        }

        String statusText(ObjectType type, List<String> measurements) {
            return switch (status) {
                case RANKED -> "ranked";
                case ONLY_IMAGE -> "only image in its group: nothing to rank against";
                case NOTHING_VARIES -> "not ranked: no chosen measurement varies between images";
                case NO_OBJECTS -> "excluded: no " + type.plural();
                case MISSING_MEASUREMENT -> "excluded: no value for " + reason;
                case READ_FAILED -> "excluded: could not read saved data (" + reason + ")";
            };
        }
    }

    private static Draft draft(String groupKey, ObjectType type, List<String> measurements,
                               ImageMeasurementSummary image) {
        int m = measurements.size();
        var d = new Draft();
        String value = image.metadata().get(groupKey);
        d.group = value == null || value.isBlank() ? NO_VALUE_GROUP : value.trim();
        d.id = image.id();
        d.name = image.name();
        d.means = new double[m];
        d.counts = new int[m];
        java.util.Arrays.fill(d.means, Double.NaN);
        if (image.readError() != null) {
            java.util.Arrays.fill(d.counts, -1);
            d.objectCount = -1;
            d.status = Status.READ_FAILED;
            d.reason = image.readError();
            return d;
        }
        var summary = image.forType(type);
        d.objectCount = summary.count();
        var missing = new ArrayList<String>();
        for (int j = 0; j < m; j++) {
            var sum = summary.sums().get(measurements.get(j));
            d.counts[j] = sum == null ? 0 : sum.count();
            d.means[j] = sum == null ? Double.NaN : sum.mean();
            if (!Double.isFinite(d.means[j])) {
                missing.add(measurements.get(j));
            }
        }
        if (summary.count() == 0) {
            d.status = Status.NO_OBJECTS;
        } else if (!missing.isEmpty()) {
            d.status = Status.MISSING_MEASUREMENT;
            d.reason = String.join(", ", missing);
        }
        return d;
    }

    static String quoted(List<String> names) {
        var parts = new ArrayList<String>();
        for (String n : names) {
            parts.add("\"" + n + "\"");
        }
        if (parts.size() <= 2) {
            return String.join(" and ", parts);
        }
        return String.join(", ", parts.subList(0, parts.size() - 1)) + " and "
                + parts.get(parts.size() - 1);
    }

    /**
     * The table's lines: a header, then one line per image.
     *
     * @param result    the ranking
     * @param suggested IDs of the suggested images
     * @param exported  IDs of the exported images; null to leave the column out
     * @return the CSV lines without line endings
     */
    public static List<String> csvLines(Result result, Set<String> suggested,
                                        Set<String> exported) {
        var header = new ArrayList<String>(List.of("group_key", "group", "image", "image_id",
                "object_type", "n_objects"));
        for (String m : result.measurements()) {
            header.add(m + ": image mean");
            header.add(m + ": objects with a value");
            header.add(m + ": group mean");
        }
        header.addAll(List.of("distance", "rank", "status", "suggested"));
        if (exported != null) {
            header.add("exported");
        }
        header.add("distance_rule");
        var lines = new ArrayList<String>();
        lines.add(join(header));
        String na = ExportManifest.NOT_AVAILABLE;
        String rule = result.distanceRule();
        for (var r : result.rows()) {
            var row = new ArrayList<String>();
            row.add(result.groupKey());
            row.add(r.group());
            row.add(r.name());
            row.add(r.id());
            row.add(result.type().plural());
            row.add(r.objectCount() < 0 ? na : String.valueOf(r.objectCount()));
            for (int j = 0; j < result.measurements().size(); j++) {
                row.add(ExportManifest.number(r.imageMeans().get(j), na));
                int c = r.valueCounts().get(j);
                row.add(c < 0 ? na : String.valueOf(c));
                row.add(ExportManifest.number(r.groupMeans().get(j), na));
            }
            row.add(ExportManifest.number(r.distance(), na));
            row.add(r.rank() > 0 ? String.valueOf(r.rank()) : na);
            row.add(r.statusText());
            row.add(suggested != null && suggested.contains(r.id()) ? "yes" : "no");
            if (exported != null) {
                row.add(exported.contains(r.id()) ? "yes" : "no");
            }
            row.add(rule);
            lines.add(join(row));
        }
        return lines;
    }

    private static String join(List<String> fields) {
        return String.join(",", fields.stream().map(ExportManifest::csv).toList());
    }

    /**
     * Write the record of an applied suggestion, {@value #FILE_NAME}, beside an export's info file.
     *
     * @param dir      the folder of the export's info file
     * @param applied  the applied suggestion
     * @param exported IDs of the images the export wrote
     * @return the file written
     * @throws IOException if the file cannot be written
     */
    public static File writeRecord(File dir, Applied applied, Set<String> exported)
            throws IOException {
        File file = new File(dir, FILE_NAME);
        write(file, applied.result(), applied.suggestedIds(), exported == null ? Set.of() : exported);
        return file;
    }

    /**
     * Write the table.
     *
     * @param file      the file to write
     * @param result    the ranking
     * @param suggested IDs of the suggested images
     * @param exported  IDs of the exported images; null to leave the column out
     * @throws IOException if the file cannot be written
     */
    public static void write(File file, Result result, Set<String> suggested,
                             Set<String> exported) throws IOException {
        try (var pw = new PrintWriter(file, StandardCharsets.UTF_8)) {
            for (String line : csvLines(result, suggested, exported)) {
                pw.print(line);
                pw.print("\r\n");
            }
        }
    }
}
