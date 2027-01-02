package dev.karton.spotifywidget.config;

/** Whether lyrics in other alphabets are spelled with Latin letters, and where the original goes. */
public enum LyricsLatin implements Choice {
    OFF("off", "Off"),
    ONLY("only", "Latin only"),
    ORIGINAL_FIRST("original_first", "Original (Latin)"),
    LATIN_FIRST("latin_first", "Latin (Original)");

    private final String id;
    private final String label;

    LyricsLatin(String id, String label) {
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
