package dev.karton.spotifywidget.config;

/** Where the lyrics are drawn. */
public enum LyricsPlace implements Choice {
    /** Under the widget, or over it when the widget sits at the bottom of the screen. */
    WIDGET("widget", "By the widget"),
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
