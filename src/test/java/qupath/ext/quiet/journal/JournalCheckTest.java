package qupath.ext.quiet.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import qupath.ext.quiet.journal.JournalCheck.Rule;
import qupath.ext.quiet.journal.JournalCheck.Status;

class JournalCheckTest {

    private static JournalSelection custom(Double col1, Double maxH, Double minPt, Double minDpi) {
        return new JournalSelection(JournalCatalog.custom(col1, null, maxH, minPt, minDpi),
                "column1");
    }

    private static JournalCheck.Result find(List<JournalCheck.Result> results, Rule rule) {
        return results.stream().filter(r -> r.rule() == rule).findFirst().orElseThrow();
    }

    @Test
    void millimetersAtDpi() {
        assertEquals(100.0, JournalCheck.mmAtDpi(1000, 254), 1e-9);
        assertEquals(25.4, JournalCheck.mmAtDpi(300, 300), 1e-9);
        assertEquals(1000.0, JournalCheck.pixelsForMm(100, 254), 1e-9);
    }

    @Test
    void pointsAtPhysicalSize() {
        assertEquals(72.0, JournalCheck.pointsAtDpi(300, 300), 1e-9);
        assertEquals(5.0, JournalCheck.pointsAtDpi(300.0 * 5 / 72, 300), 1e-9);
        assertEquals(25.0, JournalCheck.pixelsForPoints(6, 300), 1e-9);
    }

    @Test
    void widthPassesExactlyAtTheLimitAndFailsOneStepOver() {
        var sel = custom(100.0, null, null, null);
        var at = find(JournalCheck.evaluate(sel, 254, 1000, 500, List.of()), Rule.MAX_WIDTH);
        assertEquals(Status.PASS, at.status());
        var over = find(JournalCheck.evaluate(sel, 254, 1001, 500, List.of()), Rule.MAX_WIDTH);
        assertEquals(Status.FAIL, over.status());
        assertEquals(1000.0, over.needed(), 0.0);
        assertEquals(100.1, over.actual(), 1e-9);
    }

    @Test
    void natureSingleColumnBoundaryAt300Dpi() {
        JournalRules nature = shipped("nature");
        var sel = new JournalSelection(nature, "single");
        assertEquals(Status.PASS,
                find(JournalCheck.evaluate(sel, 300, 1051, 800, List.of()), Rule.MAX_WIDTH).status());
        var fail = find(JournalCheck.evaluate(sel, 300, 1052, 800, List.of()), Rule.MAX_WIDTH);
        assertEquals(Status.FAIL, fail.status());
        assertEquals(1051.0, fail.needed(), 0.0);
    }

    @Test
    void minimumWidthFailsBelowAndNamesPixelsNeeded() {
        JournalRules elife = shipped("elife");
        var sel = new JournalSelection(elife, "figure");
        var r = find(JournalCheck.evaluate(sel, 300, 1100, 800, List.of()), Rule.MIN_WIDTH);
        assertEquals(Status.FAIL, r.status());
        assertEquals(1182.0, r.needed(), 0.0);
        assertEquals(Status.PASS,
                find(JournalCheck.evaluate(sel, 300, 1182, 800, List.of()), Rule.MIN_WIDTH).status());
    }

    @Test
    void heightLimit() {
        var sel = custom(null, 50.0, null, null);
        assertEquals(Status.PASS,
                find(JournalCheck.evaluate(sel, 254, 100, 500, List.of()), Rule.MAX_HEIGHT).status());
        assertEquals(Status.FAIL,
                find(JournalCheck.evaluate(sel, 254, 100, 501, List.of()), Rule.MAX_HEIGHT).status());
    }

    @Test
    void textBoundaryAtMinimumPoints() {
        var sel = custom(null, null, 6.0, null);
        var exact = List.of(new TextSize(TextSize.Kind.CAPTION, 25));
        assertEquals(Status.PASS,
                find(JournalCheck.evaluate(sel, 300, 1000, 800, exact), Rule.MIN_TEXT).status());
        var below = List.of(new TextSize(TextSize.Kind.CAPTION, 24));
        var r = find(JournalCheck.evaluate(sel, 300, 1000, 800, below), Rule.MIN_TEXT);
        assertEquals(Status.FAIL, r.status());
        assertEquals(5.76, r.actual(), 1e-9);
        assertEquals(25.0, r.needed(), 0.0);
        assertEquals(TextSize.Kind.CAPTION, r.kind());
    }

    @Test
    void eachTextKindIsReportedOnItsOwn() {
        var sel = custom(null, null, 6.0, null);
        var texts = List.of(new TextSize(TextSize.Kind.CAPTION, 30),
                new TextSize(TextSize.Kind.SCALE_BAR, 10));
        var results = JournalCheck.evaluate(sel, 300, 1000, 800, texts).stream()
                .filter(r -> r.rule() == Rule.MIN_TEXT).toList();
        assertEquals(2, results.size());
        assertEquals(Status.PASS, results.get(0).status());
        assertEquals(Status.FAIL, results.get(1).status());
    }

    @Test
    void resolutionBoundary() {
        var sel = custom(null, null, null, 300.0);
        assertEquals(Status.PASS,
                find(JournalCheck.evaluate(sel, 300, 1000, 800, List.of()), Rule.MIN_RESOLUTION).status());
        var r = find(JournalCheck.evaluate(sel, 299, 1000, 800, List.of()), Rule.MIN_RESOLUTION);
        assertEquals(Status.FAIL, r.status());
        assertEquals(300.0, r.needed(), 0.0);
    }

    @Test
    void valuesTheJournalDoesNotStateAreSkippedNotFailed() {
        JournalRules elife = shipped("elife");
        var sel = new JournalSelection(elife, "figure");
        var texts = List.of(new TextSize(TextSize.Kind.CAPTION, 1));
        var results = JournalCheck.evaluate(sel, 300, 100000, 100000, texts);
        assertEquals(Status.NOT_STATED, find(results, Rule.MAX_HEIGHT).status());
        assertEquals(Status.NOT_STATED, find(results, Rule.MAX_WIDTH).status());
        assertEquals(Status.NOT_STATED, find(results, Rule.MIN_TEXT).status());
        assertTrue(results.stream().noneMatch(r -> r.status() == Status.FAIL
                && r.rule() != Rule.MIN_RESOLUTION));
    }

    @Test
    void withoutADpiNothingPhysicalIsChecked() {
        JournalRules nature = shipped("nature");
        var sel = new JournalSelection(nature, "single");
        var results = JournalCheck.evaluate(sel, 0, 5000, 5000,
                List.of(new TextSize(TextSize.Kind.CAPTION, 1)));
        assertEquals(Status.NEEDS_DPI, find(results, Rule.MAX_WIDTH).status());
        assertEquals(Status.NEEDS_DPI, find(results, Rule.MAX_HEIGHT).status());
        assertEquals(Status.NEEDS_DPI, find(results, Rule.MIN_TEXT).status());
        assertEquals(Status.NEEDS_DPI, find(results, Rule.MIN_RESOLUTION).status());
        assertEquals(Status.NOT_STATED, find(results, Rule.MIN_WIDTH).status());
    }

    @Test
    void noTextDrawnIsNotAFailure() {
        var sel = custom(null, null, 6.0, null);
        assertEquals(Status.NOT_APPLICABLE,
                find(JournalCheck.evaluate(sel, 300, 1000, 800, List.of()), Rule.MIN_TEXT).status());
    }

    private static JournalRules shipped(String id) {
        try {
            return JournalCatalog.load().stream().filter(j -> j.id().equals(id)).findFirst()
                    .orElseThrow();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
