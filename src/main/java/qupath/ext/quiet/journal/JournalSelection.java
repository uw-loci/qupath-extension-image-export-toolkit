package qupath.ext.quiet.journal;

/**
 * The journal and column type a panel figure is checked against.
 *
 * @param rules    the journal's rules
 * @param columnId the chosen column type id, or null for the journal's first
 */
public record JournalSelection(JournalRules rules, String columnId) {

    /** The chosen column type, or null if the journal has none. */
    public JournalRules.ColumnType column() {
        return rules.column(columnId);
    }
}
