package qupath.ext.quiet.export;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TiffDescriptionTest {

    @TempDir
    File tempDir;

    private static final String DESCRIPTION = "Some map. Pixel type: float32; NaN = no data.\n"
            + "Channels:\n"
            + "  [0] name=Fiber coverage (%); unit=%\n"
            + "  [1] name=HDM\n"
            + "  [2] name=Legacy; scale=0.5; offset=1; unit=um\n"
            + "  [3] name=Pixel positive: Channel 1 &gt; 2000; unit=fraction\n";

    /** A TIFF holding only an IFD with an ImageDescription tag. */
    private File writeTiff(String name, boolean big, ByteOrder order, String text) throws IOException {
        return writeTiff(tempDir, name, big, order, text);
    }

    /** A TIFF in {@code dir} holding only an IFD with an ImageDescription tag. */
    static File writeTiff(File dir, String name, boolean big, ByteOrder order, String text) throws IOException {
        byte[] desc = (text + "\0").getBytes(StandardCharsets.UTF_8);
        ByteBuffer b = ByteBuffer.allocate(64 + desc.length).order(order);
        b.put(order == ByteOrder.LITTLE_ENDIAN ? (byte) 'I' : (byte) 'M');
        b.put(order == ByteOrder.LITTLE_ENDIAN ? (byte) 'I' : (byte) 'M');
        if (big) {
            b.putShort((short) 43).putShort((short) 8).putShort((short) 0).putLong(16);
            b.position(16);
            b.putLong(1);                       // entry count
            b.putShort((short) 270).putShort((short) 2).putLong(desc.length).putLong(64);
            b.putLong(0);                       // next IFD
        } else {
            b.putShort((short) 42).putInt(8);
            b.putShort((short) 1);              // entry count
            b.putShort((short) 270).putShort((short) 2).putInt(desc.length).putInt(64);
            b.putInt(0);
        }
        b.position(64);
        b.put(desc);
        File f = new File(dir, name);
        Files.write(f.toPath(), b.array());
        return f;
    }

    @Test
    void readsClassicAndBigTiff() throws IOException {
        for (var order : new ByteOrder[]{ByteOrder.LITTLE_ENDIAN, ByteOrder.BIG_ENDIAN}) {
            assertEquals(DESCRIPTION, TiffDescription.read(writeTiff("c.tif", false, order, DESCRIPTION)));
            assertEquals(DESCRIPTION, TiffDescription.read(writeTiff("b.tif", true, order, DESCRIPTION)));
        }
    }

    @Test
    void notATiffGivesNull() throws IOException {
        File f = new File(tempDir, "x.txt");
        Files.writeString(f.toPath(), "hello world, not a tiff");
        assertNull(TiffDescription.read(f));
        assertNull(TiffDescription.read(new File(tempDir, "missing.tif")));
    }

    @Test
    void parsesChannelUnits() {
        var units = TiffDescription.channelUnits(DESCRIPTION);
        assertEquals("%", units.get(0));
        assertNull(units.get(1));
        assertEquals("um", units.get(2));
        assertEquals("fraction", units.get(3));
        assertTrue(TiffDescription.channelUnits(null).isEmpty());
    }

    @Test
    void onlyOldFiberAnalysisMapsAreClockwise() {
        String old = "FiberAnalysis density map. Pixel type: float32\n"
                + "Channels:\n  [5] name=Mean angle (deg); unit=deg; axial=180\n";
        assertTrue(TiffDescription.hasClockwiseAngles(old));
        assertFalse(TiffDescription.hasClockwiseAngles(old.replace("Channels:",
                "Angles: counterclockwise from horizontal, 0 to 180 deg\nChannels:")));
        assertFalse(TiffDescription.hasClockwiseAngles(old.replace("FiberAnalysis", "Another tool's")),
                "another tool's angles are drawn as written");
        assertFalse(TiffDescription.hasClockwiseAngles(null));
    }

    @Test
    void parsesAxialPeriods() {
        String d = "Channels:\n"
                + "  [0] name=Fiber coverage (%); unit=%\n"
                + "  [5] name=Mean angle (deg); unit=deg; axial=180\n"
                + "  [6] name=Phase; axial=6.2832\n"
                + "  [7] name=Order parameter\n";
        var periods = TiffDescription.channelAxialPeriods(d);
        assertEquals(2, periods.size());
        assertEquals(180.0, periods.get(5));
        assertEquals(6.2832, periods.get(6));
        assertEquals("deg", TiffDescription.channelUnits(d).get(5), "the axial mark does not end up in the unit");
        assertTrue(TiffDescription.channelAxialPeriods(null).isEmpty());
    }
}
