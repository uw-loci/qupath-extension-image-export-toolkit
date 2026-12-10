package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** When the "Record SHA-256 of each source file" box applies to an export. */
class HashSourcesTest {

    @Test
    void boxTickedInAdvancedStillAppliesInSimpleMode() {
        assertTrue(ExportManifest.hashSourcesApplies(true, true, true));
        assertTrue(ExportManifest.hashSourcesApplies(true, false, true));
    }

    @Test
    void untickedOrNoManifestMeansNoChecksums() {
        assertFalse(ExportManifest.hashSourcesApplies(true, true, false));
        assertFalse(ExportManifest.hashSourcesApplies(false, false, true));
        assertFalse(ExportManifest.hashSourcesApplies(false, true, true));
    }
}
