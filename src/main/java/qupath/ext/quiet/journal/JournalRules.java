package qupath.ext.quiet.journal;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A journal's figure rules as the journal's own page states them. A value the page
 * does not state is {@code null}.
 *
 * @param id             stable identifier
 * @param name           display name
 * @param url            the guideline page the values were read from, or null (Custom)
 * @param accessed       ISO date the page was read, or null (Custom)
 * @param scope          which part of the journal's instructions the values come from
 * @param columns        figure width options; at least one
 * @param maxHeightMm    maximum figure height in mm, or null
 * @param minFontPt      minimum text size in points, or null
 * @param minDpi         minimum image resolution in dpi, or null
 * @param sources        the sentence or table cell each single value came from, by field name
 * @param alsoVerifiedAt further pages that state the same values
 */
public record JournalRules(String id, String name, String url, String accessed, String scope,
                           List<ColumnType> columns, Double maxHeightMm, Double minFontPt,
                           Double minDpi, Map<String, String> sources,
                           List<String> alsoVerifiedAt) {

    /**
     * One figure width option of a journal.
     *
     * @param id         stable identifier
     * @param label      display name
     * @param minWidthMm minimum width in mm, or null
     * @param maxWidthMm maximum width in mm, or null
     * @param source     the sentence or table cell the widths came from, or null
     */
    public record ColumnType(String id, String label, Double minWidthMm, Double maxWidthMm,
                             String source) {
    }

    public JournalRules {
        columns = columns == null ? List.of() : List.copyOf(columns);
        sources = sources == null ? Map.of() : Map.copyOf(sources);
        alsoVerifiedAt = alsoVerifiedAt == null ? List.of() : List.copyOf(alsoVerifiedAt);
    }

    /**
     * The column type with the given id.
     *
     * @param columnId the id, or null
     * @return the match, else the first column, else null if the journal has none
     */
    public ColumnType column(String columnId) {
        for (var c : columns) {
            if (c.id().equals(columnId)) {
                return c;
            }
        }
        return columns.isEmpty() ? null : columns.get(0);
    }

    /**
     * The rule values this journal does not state, for the chosen column type.
     *
     * @param column the column type in use, or null
     * @return plain-language names, in a fixed order
     */
    public List<String> notStated(ColumnType column) {
        var out = new ArrayList<String>();
        if (column == null || column.minWidthMm() == null) {
            out.add("minimum width");
        }
        if (column == null || column.maxWidthMm() == null) {
            out.add("maximum width");
        }
        if (maxHeightMm == null) {
            out.add("maximum height");
        }
        if (minFontPt == null) {
            out.add("minimum text size");
        }
        if (minDpi == null) {
            out.add("minimum resolution");
        }
        return out;
    }
}
