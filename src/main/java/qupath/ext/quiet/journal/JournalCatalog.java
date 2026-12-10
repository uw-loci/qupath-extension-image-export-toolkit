package qupath.ext.quiet.journal;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Loads the journal rules shipped with QuIET and builds the user's Custom rules.
 */
public final class JournalCatalog {

    /** Resource holding the journals' rules. */
    public static final String RESOURCE = "/qupath/ext/quiet/journal/journals.json";

    /** Id of the user-defined journal. */
    public static final String CUSTOM_ID = "custom";

    private JournalCatalog() {
        // Utility class
    }

    /**
     * Load the shipped journals.
     *
     * @return the journals in file order
     * @throws IOException if the resource is missing or is not valid
     */
    public static List<JournalRules> load() throws IOException {
        try (InputStream in = JournalCatalog.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IOException("Missing resource " + RESOURCE);
            }
            return parse(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    /**
     * Parse a journals file.
     *
     * @param reader the JSON text
     * @return the journals in file order
     * @throws IOException if the text is not a valid journals file
     */
    public static List<JournalRules> parse(Reader reader) throws IOException {
        try {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            var out = new ArrayList<JournalRules>();
            for (JsonElement e : root.getAsJsonArray("journals")) {
                out.add(parseJournal(e.getAsJsonObject()));
            }
            return out;
        } catch (RuntimeException e) {
            throw new IOException("Invalid journals file: " + e.getMessage(), e);
        }
    }

    private static JournalRules parseJournal(JsonObject o) {
        var columns = new ArrayList<JournalRules.ColumnType>();
        for (JsonElement e : o.getAsJsonArray("columns")) {
            JsonObject c = e.getAsJsonObject();
            columns.add(new JournalRules.ColumnType(string(c, "id"), string(c, "label"),
                    number(c, "minWidthMm"), number(c, "maxWidthMm"), string(c, "source")));
        }
        var sources = new java.util.LinkedHashMap<String, String>();
        if (o.has("sources")) {
            for (Map.Entry<String, JsonElement> s : o.getAsJsonObject("sources").entrySet()) {
                sources.put(s.getKey(), s.getValue().getAsString());
            }
        }
        var also = new ArrayList<String>();
        if (o.has("alsoVerifiedAt")) {
            o.getAsJsonArray("alsoVerifiedAt").forEach(x -> also.add(x.getAsString()));
        }
        return new JournalRules(string(o, "id"), string(o, "name"), string(o, "url"),
                string(o, "accessed"), string(o, "scope"), columns, number(o, "maxHeightMm"),
                number(o, "minFontPt"), number(o, "minDpi"), sources, also);
    }

    private static String string(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? null : e.getAsString();
    }

    private static Double number(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e == null || e.isJsonNull() ? null : e.getAsDouble();
    }

    /**
     * The user's own rules. A null value is "not set" and is never checked.
     *
     * @param column1Mm  maximum width of the first column type, in mm
     * @param column2Mm  maximum width of the second column type, in mm
     * @param maxHeightMm maximum height in mm
     * @param minFontPt  minimum text size in points
     * @param minDpi     minimum resolution in dpi
     * @return the rules, with no link and no access date
     */
    public static JournalRules custom(Double column1Mm, Double column2Mm, Double maxHeightMm,
                                      Double minFontPt, Double minDpi) {
        return new JournalRules(CUSTOM_ID, "Custom", null, null, "Values typed by the user",
                List.of(new JournalRules.ColumnType("column1", "Column 1", null, column1Mm, null),
                        new JournalRules.ColumnType("column2", "Column 2", null, column2Mm, null)),
                maxHeightMm, minFontPt, minDpi, Map.of(), List.of());
    }
}
