package qupath.ext.quiet.journal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;

import org.junit.jupiter.api.Test;

class JournalCatalogTest {

    private static JournalRules get(List<JournalRules> all, String id) {
        return all.stream().filter(j -> j.id().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void shippedFileLoadsWithTheDocumentedJournals() throws IOException {
        var all = JournalCatalog.load();
        assertEquals(List.of("nature", "plos", "elife"), all.stream().map(JournalRules::id).toList());
    }

    @Test
    void everyJournalNamesItsPageAndAccessDate() throws IOException {
        for (var j : JournalCatalog.load()) {
            assertTrue(j.url().startsWith("https://"), j.id());
            assertEquals("2026-12-10", j.accessed(), j.id());
            assertTrue(!j.columns().isEmpty(), j.id());
        }
    }

    @Test
    void everyStatedValueCarriesTheSentenceItCameFrom() throws IOException {
        for (var j : JournalCatalog.load()) {
            if (j.maxHeightMm() != null) {
                assertNotNull(j.sources().get("maxHeightMm"), j.id() + " height");
            }
            if (j.minFontPt() != null) {
                assertNotNull(j.sources().get("minFontPt"), j.id() + " font");
            }
            if (j.minDpi() != null) {
                assertNotNull(j.sources().get("minDpi"), j.id() + " dpi");
            }
            for (var c : j.columns()) {
                assertNotNull(c.source(), j.id() + " " + c.id());
            }
        }
    }

    @Test
    void absentValuesStayAbsent() throws IOException {
        var elife = get(JournalCatalog.load(), "elife");
        assertNull(elife.maxHeightMm());
        assertNull(elife.minFontPt());
        assertEquals(List.of("maximum width", "maximum height", "minimum text size"),
                elife.notStated(elife.column("figure")));
        var nature = get(JournalCatalog.load(), "nature");
        assertEquals(Double.valueOf(89), nature.column("single").maxWidthMm());
        assertEquals(Double.valueOf(5), nature.minFontPt());
    }

    @Test
    void unknownColumnIdFallsBackToTheFirst() throws IOException {
        var nature = get(JournalCatalog.load(), "nature");
        assertEquals("single", nature.column("nonsense").id());
        assertEquals("single", nature.column(null).id());
    }

    @Test
    void customRulesHaveNoLinkAndOnlyTheValuesTyped() {
        var c = JournalCatalog.custom(85.0, null, null, 7.0, null);
        assertNull(c.url());
        assertNull(c.accessed());
        assertEquals(Double.valueOf(85), c.column("column1").maxWidthMm());
        assertNull(c.column("column2").maxWidthMm());
        assertNull(c.maxHeightMm());
        assertNull(c.minDpi());
    }

    @Test
    void brokenFileIsReported() {
        assertThrows(IOException.class, () -> JournalCatalog.parse(new StringReader("{}")));
    }
}
