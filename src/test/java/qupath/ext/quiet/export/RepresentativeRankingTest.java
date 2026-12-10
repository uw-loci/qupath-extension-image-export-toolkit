package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import qupath.ext.quiet.export.RepresentativeRanking.ObjectType;
import qupath.ext.quiet.export.RepresentativeRanking.Row;
import qupath.ext.quiet.export.RepresentativeRanking.Status;
import qupath.lib.measurements.MeasurementList;
import qupath.lib.measurements.MeasurementListFactory;
import qupath.lib.objects.PathObject;
import qupath.lib.objects.PathObjects;
import qupath.lib.roi.ROIs;

class RepresentativeRankingTest {

    private static final double EPS = 1e-12;

    /** An image whose detections give the means; every detection has every value. */
    private static ImageMeasurementSummary img(String name, String group, int count,
                                               Object... nameValue) {
        var sums = new LinkedHashMap<String, ImageMeasurementSummary.Sum>();
        for (int i = 0; i < nameValue.length; i += 2) {
            double mean = ((Number) nameValue[i + 1]).doubleValue();
            sums.put((String) nameValue[i], new ImageMeasurementSummary.Sum(mean * count, count));
        }
        Map<String, String> meta = group == null ? Map.of() : Map.of("Treatment", group);
        return new ImageMeasurementSummary("id-" + name, name, meta, null,
                Map.of(ObjectType.DETECTIONS, new ImageMeasurementSummary.TypeSummary(count, sums)));
    }

    private static Row row(RepresentativeRanking.Result r, String name) {
        return r.rows().stream().filter(x -> x.name().equals(name)).findFirst().orElseThrow();
    }

    private static List<String> names(RepresentativeRanking.Result r) {
        return r.rows().stream().map(Row::name).toList();
    }

    @Test
    void oneMeasurementRanksByAbsoluteDifferenceFromGroupMean() {
        var r = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS, List.of("Area"),
                List.of(img("a1", "A", 5, "Area", 1), img("a2", "A", 5, "Area", 2),
                        img("a3", "A", 5, "Area", 6), img("b1", "B", 5, "Area", 10),
                        img("b2", "B", 5, "Area", 30)));
        assertEquals(List.of("a2", "a1", "a3", "b1", "b2"), names(r));
        assertEquals(3.0, row(r, "a1").groupMeans().get(0), EPS);
        assertEquals(1.0, row(r, "a2").distance(), EPS);
        assertEquals(2.0, row(r, "a1").distance(), EPS);
        assertEquals(3, row(r, "a3").rank());
        assertEquals(20.0, row(r, "b2").groupMeans().get(0), EPS);
        assertEquals(List.of("Area"), r.used());
        assertTrue(r.distanceRule().contains("absolute difference"), r.distanceRule());
    }

    @Test
    void tiesAreBrokenByImageName() {
        // Equal distances (0.1 from 0.2) that differ in the last bit of floating point
        var r = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS, List.of("X"),
                List.of(img("zeta", "A", 1, "X", 0.3), img("alpha", "A", 1, "X", 0.1)));
        assertEquals(1, row(r, "alpha").rank());
        assertEquals(2, row(r, "zeta").rank());
    }

    @Test
    void severalMeasurementsAreZScoredBeforeTheEuclideanDistance() {
        // X sample SD 1, Y sample SD 10: raw distances would be 10.05, 1 and 10
        var r = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS, List.of("X", "Y"),
                List.of(img("a1", "A", 3, "X", 1, "Y", 0), img("a2", "A", 3, "X", 3, "Y", 10),
                        img("a3", "A", 3, "X", 2, "Y", 20)));
        assertEquals(Math.sqrt(2), row(r, "a1").distance(), EPS);
        assertEquals(1.0, row(r, "a2").distance(), EPS);
        assertEquals(1.0, row(r, "a3").distance(), EPS);
        assertEquals(List.of("a2", "a3", "a1"), names(r));
        assertEquals(10.0, row(r, "a1").groupMeans().get(1), EPS);
        assertTrue(r.distanceRule().contains("z-scor"), r.distanceRule());
    }

    @Test
    void zScoresUseEveryCandidateImageAcrossGroups() {
        // X pooled over a1, a2, b1, b2 = 0, 2, 10, 12: sample SD sqrt(104/3)
        var r = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS, List.of("X", "Y"),
                List.of(img("a1", "A", 1, "X", 0, "Y", 1), img("a2", "A", 1, "X", 2, "Y", 1),
                        img("b1", "B", 1, "X", 10, "Y", 1), img("b2", "B", 1, "X", 12, "Y", 2)));
        double sdX = Math.sqrt(104.0 / 3);
        double sdY = 0.5;
        double expected = Math.hypot(1 / sdX, 0 / sdY);
        assertEquals(expected, row(r, "a1").distance(), EPS);
        assertEquals(Math.hypot(1 / sdX, 0.5 / sdY), row(r, "b1").distance(), EPS);
    }

    @Test
    void imagesWithoutObjectsOrAValueAreExcludedWithTheReason() {
        var noY = new ImageMeasurementSummary("id-a5", "a5", Map.of("Treatment", "A"), null,
                Map.of(ObjectType.DETECTIONS, new ImageMeasurementSummary.TypeSummary(4,
                        Map.of("X", new ImageMeasurementSummary.Sum(8, 4),
                                "Y", new ImageMeasurementSummary.Sum(0, 0)))));
        var unread = ImageMeasurementSummary.failed("id-a6", "a6", Map.of("Treatment", "A"),
                "file missing");
        var r = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS, List.of("X", "Y"),
                List.of(img("a1", "A", 2, "X", 1, "Y", 1), img("a2", "A", 2, "X", 3, "Y", 5),
                        img("a3", "A", 0), img("a4", "A", 2, "X", 100), noY, unread));
        assertEquals(Status.NO_OBJECTS, row(r, "a3").status());
        assertEquals("excluded: no detections", row(r, "a3").statusText());
        assertEquals(Status.MISSING_MEASUREMENT, row(r, "a4").status());
        assertEquals("excluded: no value for Y", row(r, "a4").statusText());
        assertEquals(Status.MISSING_MEASUREMENT, row(r, "a5").status());
        assertEquals(Status.READ_FAILED, row(r, "a6").status());
        assertTrue(row(r, "a6").statusText().contains("file missing"));
        for (String n : List.of("a3", "a4", "a5", "a6")) {
            assertEquals(0, row(r, n).rank(), n);
            assertTrue(Double.isNaN(row(r, n).distance()), n);
        }
        assertTrue(Double.isNaN(row(r, "a4").imageMeans().get(1)));
        // Excluded images do not move the group mean
        assertEquals(2.0, row(r, "a1").groupMeans().get(0), EPS);
        assertEquals(2, r.candidateCount());
        assertEquals(List.of("a1", "a2", "a3", "a4", "a5", "a6"), names(r));
    }

    @Test
    void aGroupWithOneImageHasNothingToRankAgainst() {
        var r = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS, List.of("X"),
                List.of(img("a1", "A", 1, "X", 1), img("a2", "A", 1, "X", 3),
                        img("c1", "C", 1, "X", 7), img("c2", "C", 0)));
        assertEquals(Status.ONLY_IMAGE, row(r, "c1").status());
        assertEquals(0, row(r, "c1").rank());
        assertEquals(7.0, row(r, "c1").groupMeans().get(0), EPS);
        assertEquals(List.of("C"), r.singleImageGroups());
        assertEquals(List.of("id-a1"), r.topIds(1));
    }

    @Test
    void aMeasurementWithZeroVarianceIsDroppedFromTheDistance() {
        var r = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS, List.of("X", "Z"),
                List.of(img("a1", "A", 1, "X", 1, "Z", 0.1), img("a2", "A", 1, "X", 4, "Z", 0.1),
                        img("a3", "A", 1, "X", 2, "Z", 0.1)));
        assertEquals(List.of("Z"), r.dropped());
        assertEquals(List.of("X"), r.used());
        // X: values 1, 4, 2, mean 7/3, sample SD sqrt(7/3)
        double sd = Math.sqrt(7.0 / 3);
        assertEquals(Math.abs(2 - 7.0 / 3) / sd, row(r, "a3").distance(), EPS);
        assertEquals(1, row(r, "a3").rank());
        assertTrue(r.distanceRule().contains("Z"), r.distanceRule());
    }

    @Test
    void whenNoMeasurementVariesNothingIsRanked() {
        var r = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS, List.of("X"),
                List.of(img("a1", "A", 1, "X", 2), img("a2", "A", 1, "X", 2)));
        assertEquals(List.of("X"), r.dropped());
        assertEquals(Status.NOTHING_VARIES, row(r, "a1").status());
        assertEquals(0, row(r, "a1").rank());
        assertTrue(r.topIds(1).isEmpty());
    }

    @Test
    void imagesWithoutTheKeyFormANamedGroupListedLast() {
        var r = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS, List.of("X"),
                List.of(img("n1", null, 1, "X", 1), img("z1", "Z", 1, "X", 1),
                        img("n2", " ", 1, "X", 5), img("z2", "Z", 1, "X", 2)));
        assertEquals(RepresentativeRanking.NO_VALUE_GROUP, row(r, "n1").group());
        assertEquals(RepresentativeRanking.NO_VALUE_GROUP, row(r, "n2").group());
        assertEquals(List.of("Z", RepresentativeRanking.NO_VALUE_GROUP), r.groups());
    }

    @Test
    void topIdsTakeTheFirstNOfEachGroup() {
        var r = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS, List.of("X"),
                List.of(img("a1", "A", 1, "X", 1), img("a2", "A", 1, "X", 2),
                        img("a3", "A", 1, "X", 9), img("b1", "B", 1, "X", 5),
                        img("b2", "B", 1, "X", 6)));
        assertEquals(List.of("id-a2", "id-b1"), r.topIds(1));
        assertEquals(List.of("id-a2", "id-a1", "id-b1", "id-b2"), r.topIds(2));
    }

    @Test
    void annotationsAreReadWhenChosen() {
        var ann = new ImageMeasurementSummary("id-a1", "a1", Map.of("Treatment", "A"), null,
                Map.of(ObjectType.ANNOTATIONS, new ImageMeasurementSummary.TypeSummary(1,
                        Map.of("X", new ImageMeasurementSummary.Sum(3, 1)))));
        var r = RepresentativeRanking.rank("Treatment", ObjectType.ANNOTATIONS, List.of("X"),
                List.of(ann, img("a2", "A", 1, "X", 1)));
        assertEquals(Status.NO_OBJECTS, row(r, "a2").status());
        assertEquals("excluded: no annotations", row(r, "a2").statusText());
        assertEquals(3.0, row(r, "a1").imageMeans().get(0), EPS);
    }

    @Test
    void csvWritesRootLocaleNumbersAndNotAvailable() {
        Locale before = Locale.getDefault();
        Locale.setDefault(Locale.GERMANY);
        try {
            var r = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS,
                    List.of("Area, um^2"),
                    List.of(img("a1", "A", 2, "Area, um^2", 1.5), img("a2", "A", 2, "Area, um^2", 2.5),
                            img("a3", "A", 0)));
            List<String> lines = RepresentativeRanking.csvLines(r, Set.of("id-a1"),
                    Set.of("id-a1", "id-a2"));
            assertEquals("group_key,group,image,image_id,object_type,n_objects,"
                    + "\"Area, um^2: image mean\",\"Area, um^2: objects with a value\","
                    + "\"Area, um^2: group mean\",distance,rank,status,suggested,exported,"
                    + "distance_rule", lines.get(0));
            assertEquals(4, lines.size());
            String a1 = lines.get(1);
            assertTrue(a1.startsWith("Treatment,A,a1,id-a1,detections,2,1.5,2,2,0.5,1,ranked,yes,yes,"),
                    a1);
            String a3 = lines.get(3);
            assertTrue(a3.startsWith("Treatment,A,a3,id-a3,detections,0,not available,"
                    + "0,2,not available,not available,excluded: no detections,no,no,"), a3);

            List<String> noExport = RepresentativeRanking.csvLines(r, Set.of(), null);
            assertFalse(noExport.get(0).contains("exported"));
            assertTrue(noExport.get(1).contains(",ranked,no,"), noExport.get(1));
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test
    void theRecordListsSuggestedAndExportedImagesBesideTheInfoFile(@TempDir File dir)
            throws Exception {
        var r = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS, List.of("X"),
                List.of(img("a1", "A", 1, "X", 1), img("a2", "A", 1, "X", 2),
                        img("a3", "A", 1, "X", 9)));
        var applied = new RepresentativeRanking.Applied(r, 1, Set.copyOf(r.topIds(1)));
        File file = RepresentativeRanking.writeRecord(dir, applied, Set.of("id-a2", "id-a3"));
        assertEquals(new File(dir, "selection.csv"), file);
        List<String> lines = Files.readAllLines(file.toPath());
        assertEquals(4, lines.size());
        assertTrue(lines.get(0).contains(",suggested,exported,"), lines.get(0));
        assertTrue(lines.get(1).startsWith("Treatment,A,a2,id-a2,") && lines.get(1).contains(",yes,yes,"),
                lines.get(1));
        assertTrue(lines.get(3).startsWith("Treatment,A,a3,") && lines.get(3).contains(",no,yes,"),
                lines.get(3));
        assertTrue(Files.readString(file.toPath()).contains("\r\n"));
    }

    @Test
    void summaryAveragesOnlyTheObjectsWithAValue() {
        var objects = new ArrayList<PathObject>();
        for (double v : new double[]{1, 3, Double.NaN}) {
            MeasurementList ml = MeasurementListFactory.createMeasurementList(2,
                    MeasurementList.MeasurementListType.DOUBLE);
            ml.put("A", v);
            objects.add(PathObjects.createDetectionObject(
                    ROIs.createRectangleROI(0, 0, 5, 5, null), null, ml));
        }
        objects.add(PathObjects.createDetectionObject(ROIs.createRectangleROI(0, 0, 5, 5, null)));
        var s = ImageMeasurementSummary.of("id", "img", Map.of(), objects, List.of());
        var det = s.forType(ObjectType.DETECTIONS);
        assertEquals(4, det.count());
        assertEquals(2.0, det.sums().get("A").mean(), EPS);
        assertEquals(2, det.sums().get("A").count());
        assertEquals(0, s.forType(ObjectType.ANNOTATIONS).count());
    }
}
