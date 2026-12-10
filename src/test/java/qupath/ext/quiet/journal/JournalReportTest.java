package qupath.ext.quiet.journal;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;

class JournalReportTest {

    private static JournalSelection nature() throws IOException {
        var n = JournalCatalog.load().stream().filter(j -> j.id().equals("nature")).findFirst()
                .orElseThrow();
        return new JournalSelection(n, "single");
    }

    @Test
    void recordNamesRulesLinkDateAndEachResult() throws IOException {
        var lines = JournalReport.recordLines(nature(), 300, 1200, 800,
                List.of(new TextSize(TextSize.Kind.CAPTION, 10)));
        String text = String.join("\n", lines);
        assertTrue(text.contains("Journal: Nature - Single column"), text);
        assertTrue(text.contains("width <= 89 mm"), text);
        assertTrue(text.contains("https://www.nature.com/nature/for-authors/final-submission"), text);
        assertTrue(text.contains("Accessed: 2026-12-10"), text);
        assertTrue(text.contains("Maximum width: FAIL (101.6 mm, limit 89 mm; needs at most 1051 px)"), text);
        assertTrue(text.contains("Smallest caption text: FAIL"), text);
        assertTrue(text.contains("Minimum width: not stated by the journal, not checked"), text);
        assertTrue(text.contains("Resolution: pass (300 dpi, limit 300 dpi)"), text);
    }

    @Test
    void recordSaysSoWhenNoResolutionIsSet() throws IOException {
        String text = String.join("\n", JournalReport.recordLines(nature(), 0, 1200, 800, List.of()));
        assertTrue(text.contains("not set; size, text and resolution were not checked"), text);
        assertTrue(text.contains("Maximum width: not checked, no figure resolution set"), text);
    }

    @Test
    void recordIsAscii() throws IOException {
        for (String line : JournalReport.recordLines(nature(), 300, 1200, 800,
                List.of(new TextSize(TextSize.Kind.SCALE_BAR, 10)))) {
            assertTrue(line.chars().allMatch(c -> c < 128), line);
        }
    }

    @Test
    void recordSaysWhenRecipeTextIsNotMeasured() throws IOException {
        String with = String.join("\n", JournalReport.recordLines(nature(), 300, 1000, 800,
                List.of(), true));
        assertTrue(with.contains("Not measured: object names and annotation text"), with);
        String without = String.join("\n", JournalReport.recordLines(nature(), 300, 1000, 800,
                List.of()));
        assertTrue(!without.contains("Not measured"), without);
    }
}
