package dev.karton.spotifywidget.config;

/** Where the lyrics are drawn. */
public enum LyricsPlace implements Choice {
    /** Below the song info, or alone in the card while the song info is hidden. */
    CARD("card", "In the card"),
    /** Centred like subtitles. */
    HOTBAR("hotbar", "Above hotbar");

    private final String id;
    private final String label;

    LyricsPlace(String id, String label) {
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
