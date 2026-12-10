package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import qupath.ext.quiet.export.RepresentativeRanking.ObjectType;

class MethodsTextSelectionTest {

    @TempDir
    File tempDir;

    private static ImageMeasurementSummary img(String name, String group, Object... nameValue) {
        var sums = new LinkedHashMap<String, ImageMeasurementSummary.Sum>();
        for (int i = 0; i < nameValue.length; i += 2) {
            sums.put((String) nameValue[i],
                    new ImageMeasurementSummary.Sum(((Number) nameValue[i + 1]).doubleValue(), 1));
        }
        return new ImageMeasurementSummary(name, name, Map.of("Treatment", group), null,
                Map.of(ObjectType.DETECTIONS, new ImageMeasurementSummary.TypeSummary(1, sums)));
    }

    private static RepresentativeRanking.Applied applied(List<String> measurements, Object[]... images) {
        var list = new java.util.ArrayList<ImageMeasurementSummary>();
        for (Object[] im : images) {
            Object[] rest = java.util.Arrays.copyOfRange(im, 2, im.length);
            list.add(img((String) im[0], (String) im[1], rest));
        }
        var result = RepresentativeRanking.rank("Treatment", ObjectType.DETECTIONS, measurements, list);
        return new RepresentativeRanking.Applied(result, 1, Set.copyOf(result.topIds(1)));
    }

    private static RepresentativeRanking.Applied oneMeasurement() {
        return applied(List.of("Area"),
                new Object[]{"a1", "A", "Area", 1}, new Object[]{"a2", "A", "Area", 2},
                new Object[]{"a3", "A", "Area", 6}, new Object[]{"b1", "B", "Area", 10},
                new Object[]{"b2", "B", "Area", 30});
    }

    @Test
    void noSuggestionMeansNoSentence() {
        assertNull(MethodsText.selectionSentence(null, Set.of("a1"), Set.of("a1")));
    }

    @Test
    void exactlyTheSuggestedImagesStateTheRule() {
        var a = oneMeasurement();
        assertEquals(Set.of("a2", "b1"), a.suggestedIds());
        String s = MethodsText.selectionSentence(a, Set.of("a2", "b1"), Set.of("b1", "a2"));
        assertEquals("The images were chosen as the image closest to its group mean in each group"
                + " (groups by the image metadata \"Treatment\"; for each image, the mean of the"
                + " detection measurement \"Area\" over its detections; distance: absolute difference"
                + " between the image mean and the group mean of \"Area\"); the ranking is listed in"
                + " selection.csv.", s);
    }

    @Test
    void severalMeasurementsNameTheZScore() {
        var a = applied(List.of("X", "Y"),
                new Object[]{"a1", "A", "X", 1, "Y", 0}, new Object[]{"a2", "A", "X", 3, "Y", 10},
                new Object[]{"a3", "A", "X", 2, "Y", 20});
        String s = MethodsText.selectionSentence(a, a.suggestedIds(), a.suggestedIds());
        assertTrue(s.contains("the means of the detection measurements \"X\" and \"Y\""), s);
        assertTrue(s.contains("z-scoring \"X\" and \"Y\" across the 3 images"), s);
    }

    @Test
    void aChangedSelectionIsTheAuthorsChoice() {
        var a = oneMeasurement();
        String s = MethodsText.selectionSentence(a, Set.of("a1", "b1"), Set.of("a1", "b1"));
        assertTrue(s.startsWith("The images were chosen by the author, with a ranking of the images"
                + " by closeness to their group mean (groups by the image metadata \"Treatment\";"), s);
        assertTrue(s.endsWith(") in selection.csv as a guide."), s);
        assertFalse(s.contains("closest to its group mean in each group"), s);
    }

    @Test
    void addedImagesAreAlsoTheAuthorsChoice() {
        var a = oneMeasurement();
        String s = MethodsText.selectionSentence(a, Set.of("a2", "b1", "a3"),
                Set.of("a2", "b1", "a3"));
        assertTrue(s.startsWith("The images were chosen by the author"), s);
    }

    @Test
    void suggestedImagesThatFailedToExportAreCounted() {
        var a = oneMeasurement();
        String s = MethodsText.selectionSentence(a, Set.of("a2", "b1"), Set.of("a2"));
        assertTrue(s.startsWith("The images were selected as the image closest to its group mean"), s);
        assertTrue(s.endsWith("Of the 2 suggested images, 1 was exported; selection.csv lists which."), s);
    }

    @Test
    void theSentenceIsAppendedToTheRenderedParagraph() {
        var config = new RenderedExportConfig.Builder()
                .renderMode(RenderedExportConfig.RenderMode.NONE).outputDirectory(tempDir).build();
        var lines = MethodsText.forRendered(config, List.of(), new MethodsText.Context("0.7.0",
                "1.5.1", 1.0), "The images were chosen by the author.");
        assertTrue(lines.get(2).endsWith(" The images were chosen by the author."), lines.get(2));
        var plain = MethodsText.forRendered(config, List.of(), new MethodsText.Context("0.7.0",
                "1.5.1", 1.0));
        assertFalse(plain.get(2).contains("chosen by the author"));
        assertTrue(lines.stream().allMatch(l -> l.chars().allMatch(c -> c < 128)));
    }
}
