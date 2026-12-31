package dev.karton.spotifywidget.config;

/** When lyrics that are still to come show up. */
public enum LyricsAppear implements Choice {
    /** The next lines are there to read before they are sung. */
    AHEAD("ahead", "Ahead of time"),
    LINE("line", "Per line"),
    /** Songs without word timing go line by line. */
    WORD("word", "Per word");

    private final String id;
    private final String label;

    LyricsAppear(String id, String label) {
        this.id = id;
        this.label = label;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String label() {
        return label;
    }
}
