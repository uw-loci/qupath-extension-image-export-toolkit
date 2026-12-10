package qupath.ext.quiet.journal;

/**
 * The size of one kind of text QuIET draws on a figure.
 *
 * @param kind which text
 * @param px   font size in figure pixels
 */
public record TextSize(Kind kind, double px) {

    /** The text QuIET draws on a panel figure. */
    public enum Kind {
        CAPTION("caption text"),
        CAPTION_AND_LEGEND("caption and legend text"),
        LEGEND("legend text"),
        PANEL_LABEL("panel letters"),
        SCALE_BAR("scale bar labels");

        private final String description;

        Kind(String description) {
            this.description = description;
        }

        /** Plain-language name. */
        public String description() {
            return description;
        }
    }
}
