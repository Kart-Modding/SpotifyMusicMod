package dev.karton.spotifywidget.loader.fabric;

import dev.karton.spotifywidget.SpotifyWidgetClient;
import dev.karton.spotifywidget.compat.Canvas;
import dev.karton.spotifywidget.compat.Screens;
import dev.karton.spotifywidget.config.Choice;
import dev.karton.spotifywidget.config.ConfigScreen;
import dev.karton.spotifywidget.config.DisplayMode;
import dev.karton.spotifywidget.config.HudConfig;
import dev.karton.spotifywidget.config.HudCorner;
import dev.karton.spotifywidget.config.LongText;
import dev.karton.spotifywidget.config.LyricsAppear;
import dev.karton.spotifywidget.config.LyricsLatin;
import dev.karton.spotifywidget.config.LyricsPlace;
import dev.karton.spotifywidget.config.Placement;
import dev.karton.spotifywidget.config.PopupStyle;
import dev.karton.spotifywidget.config.TextCase;
import dev.karton.spotifywidget.config.ThemeMode;
import dev.karton.spotifywidget.config.WidgetLayout;
import dev.karton.spotifywidget.hud.Theme;
import dev.karton.spotifywidget.hud.WidgetRenderer;
import kotlin.Unit;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import org.polyfrost.oneconfig.api.config.v1.CompatSnapshots;
import org.polyfrost.oneconfig.api.config.v1.ConfigEntrypoint;
import org.polyfrost.oneconfig.api.config.v1.Properties;
import org.polyfrost.oneconfig.api.config.v1.Property;
import org.polyfrost.oneconfig.api.config.v1.SliderBounds;
import org.polyfrost.oneconfig.api.config.v1.Tree;
import org.polyfrost.oneconfig.api.config.v1.ValueFormatter;
import org.polyfrost.oneconfig.api.config.v1.Visualizer;
import org.polyfrost.oneconfig.api.event.v1.EventManager;
import org.polyfrost.oneconfig.api.hud.v1.OneConfigHudWrapper;
import org.polyfrost.oneconfig.api.hud.v1.events.HudEditorToggleEvent;
import org.polyfrost.oneconfig.internal.ui.hud.CompatOverlayRenderer;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Settings and HUD editor support for OneConfig. Only loaded when OneConfig is installed, so nothing
 * outside this class may use it. {@link HudConfig} stays the one place the settings live.
 */
public class OneConfigIntegration implements ConfigEntrypoint {
    private final HudConfig config = HudConfig.get();
    private final HudConfig defaults = new HudConfig();
    private final Tree tree = Tree.tree(SpotifyWidgetClient.MOD_ID);
    private final Part widget = new WidgetPart();
    private final Part lyrics = new LyricsPart();
    private String category;
    private String subcategory;
    private boolean hudsRegistered;
    private boolean drawFailed;

    @Override
    public void registerConfigs(Context context) {
        context.originalScreen(() -> Screens.open(new ConfigScreen(null)));
        tree.setTitle("Spoty Widget");
        tree.addMetadata("custom_save", (Runnable) this::save);
        tree.addMetadata("custom_reset", (Runnable) config::reset);
        tree.addMetadata("no_cache", true);
        tree.addMetadata("oc_compat_owner", SpotifyWidgetClient.MOD_ID);
        addSettings();
        // Some rows depend on others
        tree.onAllProps((id, property) -> property.addCallback(value -> {
            refresh();
            return false;
        }));
        CompatSnapshots.register(tree);

        // OneConfig only takes HUDs once it has finished starting, which is after this method
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (hudsRegistered) return;
            hudsRegistered = true;
            try {
                registerHuds();
            } catch (LinkageError | RuntimeException e) {
                SpotifyWidgetClient.LOGGER.error("Could not add the widget to the OneConfig HUD editor", e);
            }
        });
    }

    private void refresh() {
        tree.onAllProps((id, property) -> property.revaluateDisplay());
    }

    /** Also hands OneConfig the values that changed without it, such as a position, for its profiles. */
    private void save() {
        config.save();
        CompatSnapshots.capture(tree);
        refresh();
    }

    // --- HUD editor ------------------------------------------------------------

    private void registerHuds() {
        widget.measure();
        lyrics.measure();
        widget.register();
        lyrics.register();
        CompatOverlayRenderer.register(context -> {
            draw(new Canvas(context));
            return Unit.INSTANCE;
        });
        WidgetRenderer.setExternalEditor(CompatOverlayRenderer::oneConfigScreenOpen);
        EventManager.register(HudEditorToggleEvent.class, (Consumer<HudEditorToggleEvent>) event -> {
            widget.measure();
            lyrics.measure();
            if (!event.open) save();
        });
    }

    private void draw(Canvas canvas) {
        try {
            widget.measure();
            lyrics.measure();
            if (config.enabled) WidgetRenderer.drawInPlace(canvas);
        } catch (RuntimeException e) {
            // OneConfig would swallow this
            if (!drawFailed) SpotifyWidgetClient.LOGGER.error("Could not draw the widget in the OneConfig HUD editor", e);
            drawFailed = true;
        }
    }

    private static int screenWidth() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    private static int screenHeight() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }

    private static float clampScale(float scale) {
        return Math.round(Math.max(0.5f, Math.min(2f, scale)) * 100f) / 100f;
    }

    /** A part of the HUD that can be moved by itself. OneConfig reads the box several times a frame, so it is kept. */
    private abstract class Part implements OneConfigHudWrapper {
        protected int[] box = new int[4];
        private String id;
        private String name;

        Part(String id, String name) {
            this.id = id;
            this.name = name;
        }

        abstract void measure();

        @Override
        public String getId() {
            return id;
        }

        @Override
        public void setId(String id) {
            this.id = id;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public void setName(String name) {
            this.name = name;
        }

        @Override
        public String getModId() {
            return SpotifyWidgetClient.MOD_ID;
        }

        /** The position is saved with the other settings. */
        @Override
        public boolean getOwnsPlacement() {
            return true;
        }

        @Override
        public float getX() {
            return box[0];
        }

        @Override
        public float getY() {
            return box[1];
        }

        @Override
        public float getScaledWidth() {
            return box[2] - box[0];
        }

        @Override
        public void setScaledWidth(float width) {
            // Follows from the scale
        }

        @Override
        public float getScaledHeight() {
            return box[3] - box[1];
        }

        @Override
        public void setScaledHeight(float height) {
            // Follows from the scale
        }

        @Override
        public void onDragEnd() {
            OneConfigIntegration.this.save();
        }

        @Override
        public void save() {
            OneConfigIntegration.this.save();
        }
    }

    private class WidgetPart extends Part {
        WidgetPart() {
            super("spotifywidget_song", "Spoty Widget");
        }

        @Override
        void measure() {
            box = WidgetRenderer.box(screenWidth(), screenHeight());
        }

        @Override
        public void setX(float x) {
            Placement.widgetX(config, box, x, screenWidth());
            measure();
        }

        @Override
        public void setY(float y) {
            Placement.widgetY(config, box, y, screenHeight());
            measure();
        }

        @Override
        public float getScale() {
            return config.scale;
        }

        @Override
        public void setScale(float scale) {
            config.scale = clampScale(scale);
            measure();
        }

        @Override
        public boolean getHidden() {
            return !config.enabled;
        }

        @Override
        public void setHidden(boolean hidden) {
            config.enabled = !hidden;
        }
    }

    /** Lyrics outside the card. Inside it they move with the widget, and showing this part takes them out. */
    private class LyricsPart extends Part {
        LyricsPart() {
            super("spotifywidget_lyrics", "Spoty Widget lyrics");
        }

        @Override
        void measure() {
            box = WidgetRenderer.lyricsBox(screenWidth(), screenHeight());
        }

        @Override
        public void setX(float x) {
            Placement.lyricsX(config, box, x, screenWidth());
            measure();
        }

        @Override
        public void setY(float y) {
            Placement.lyricsY(config, box, y, screenHeight());
            measure();
        }

        @Override
        public float getScale() {
            return config.lyricsScale;
        }

        @Override
        public void setScale(float scale) {
            config.lyricsScale = clampScale(scale);
            measure();
        }

        @Override
        public boolean getHidden() {
            return !config.enabled || !config.lyrics || config.lyricsInCard();
        }

        @Override
        public void setHidden(boolean hidden) {
            config.lyrics = !hidden;
            if (hidden) return;
            config.enabled = true;
            if (config.lyricsInCard()) config.lyricsPlace = LyricsPlace.HOTBAR;
        }
    }

    // --- settings, the same as in ConfigScreen ---------------------------------

    private void addSettings() {
        BooleanSupplier themed = () -> config.layout.themed();
        BooleanSupplier cornered = () -> config.layout != WidgetLayout.HOTBAR;
        BooleanSupplier timed = () -> config.displayMode.timed() || (config.lyrics && config.lyricsDisplay.timed());
        BooleanSupplier animated = () -> config.animations;
        BooleanSupplier longText = () -> config.layout.card() || config.layout == WidgetLayout.COMPACT;
        BooleanSupplier scrolling = () -> longText.getAsBoolean() && config.longText == LongText.SCROLL;
        BooleanSupplier lyricsOn = () -> config.lyrics;
        BooleanSupplier lyricsApart = () -> config.lyrics && !config.lyricsInCard();
        ValueFormatter plain = v -> String.valueOf(v.intValue());
        ValueFormatter pixels = v -> v.intValue() + " px";
        ValueFormatter times = v -> String.format(Locale.ROOT, "%.2fx", v.floatValue());

        section("General", "General");
        toggle("enabled", "Widget", "Turns the whole widget on or off.", () -> config.enabled, v -> config.enabled = v, defaults.enabled);
        toggle("spotifyAppOnly", "Spotify only", "Ignores browsers and other media apps.",
                () -> config.spotifyAppOnly, v -> config.spotifyAppOnly = v, defaults.spotifyAppOnly);
        whole("systemPollMillis", "Refresh", "How often the mod reads the player.", 250, 3000, 250,
                () -> config.systemPollMillis, v -> config.systemPollMillis = v, v -> v.intValue() + " ms", defaults.systemPollMillis);

        section("General", "When to show");
        choice("displayMode", "Display", "How long the widget stays on screen.", DisplayMode.values(),
                () -> config.displayMode, v -> config.displayMode = v, defaults.displayMode);
        when(timed, toggle("showOnSongStart", "Song start", "Pop up when a song starts.",
                () -> config.showOnSongStart, v -> config.showOnSongStart = v, defaults.showOnSongStart));
        when(timed, toggle("showOnSongEnd", "Song end", "Pop up near the end of a song.",
                () -> config.showOnSongEnd, v -> config.showOnSongEnd = v, defaults.showOnSongEnd));
        toggle("hidePaused", "Hide when paused", "Hides the widget while paused.", () -> config.hidePaused, v -> config.hidePaused = v, defaults.hidePaused);
        toggle("hideWithGui", "Hide in menus", "Hides it in chat, inventory and menus.", () -> config.hideWithGui, v -> config.hideWithGui = v, defaults.hideWithGui);
        toggle("dimPaused", "Dim when paused", "Fades the widget while paused.", () -> config.dimPaused, v -> config.dimPaused = v, defaults.dimPaused);
        toggle("hideIdle", "Hide when idle", "Hides it after a long pause.", () -> config.hideIdle, v -> config.hideIdle = v, defaults.hideIdle);
        when(() -> config.hideIdle, whole("idleMinutes", "Idle after", "Minutes paused before it hides.", 1, 15, 1,
                () -> config.idleMinutes, v -> config.idleMinutes = v, v -> v.intValue() + " min", defaults.idleMinutes));

        section("General", "Animation");
        toggle("animations", "Animations", "Turns all widget and lyrics animations on or off.", () -> config.animations, v -> config.animations = v, defaults.animations);
        when(animated, choice("popupStyle", "Pop-up style", "How the widget appears.", PopupStyle.values(),
                () -> config.popupStyle, v -> config.popupStyle = v, defaults.popupStyle));
        when(animated, decimal("animationTime", "Duration", "How long the pop-up takes.", 0.1f, 1.5f, 0.05f,
                () -> config.animationTime, v -> config.animationTime = v, v -> String.format(Locale.ROOT, "%.2f s", v.floatValue()), defaults.animationTime));

        section("General", "Jukebox");
        toggle("jukeboxWidget", "Show jukebox", "Shows a nearby record in the widget.", () -> config.jukeboxWidget, v -> config.jukeboxWidget = v, defaults.jukeboxWidget);
        when(() -> config.jukeboxWidget, toggle("pauseForJukebox", "Pause for jukebox", "Pauses the player while a record plays.",
                () -> config.pauseForJukebox, v -> config.pauseForJukebox = v, defaults.pauseForJukebox));

        section("Appearance", "Design");
        choice("layout", "Design", "Shape of the widget.", WidgetLayout.values(), () -> config.layout, v -> config.layout = v, defaults.layout);
        toggle("roundCorners", "Round corners", "On: smooth, truly round corners. Off: Minecraft pixel steps.",
                () -> config.roundCorners, v -> config.roundCorners = v, defaults.roundCorners);
        toggle("showAlbumArt", "Album art", "Shows the album cover.", () -> config.showAlbumArt, v -> config.showAlbumArt = v, defaults.showAlbumArt);
        toggle("showTimestamps", "Timestamps", "Shows elapsed and total time.", () -> config.showTimestamps, v -> config.showTimestamps = v, defaults.showTimestamps);
        when(() -> !longText.getAsBoolean(), toggle("showWaveform", "Equaliser bars", "Small animated bars.",
                () -> config.showWaveform, v -> config.showWaveform = v, defaults.showWaveform));
        whole("maxWidth", "Max width", "Longest the widget may get. Longer names are cut or scrolled.", 100, 480, 5,
                () -> config.maxWidth, v -> config.maxWidth = v, pixels, defaults.maxWidth);
        whole("backgroundOpacity", "Background", "Opacity of the widget background.", 0, 100, 1,
                () -> config.backgroundOpacity, v -> config.backgroundOpacity = v, v -> v.intValue() + "%", defaults.backgroundOpacity);

        section("Appearance", "Colours");
        when(themed, choice("theme", "Theme", "Default is the standard look. From album picks colours from each cover.", ThemeMode.values(),
                () -> config.theme, v -> config.theme = v, defaults.theme));
        List<String> palettes = List.copyOf(Theme.PALETTES.keySet());
        // No default: resetting it would fill in the colours and change the theme
        when(themed, dropdown("palette", "Start from", "Fills the colours below from a preset.", palettes, palettes,
                () -> config.palette, this::startFrom));
        when(themed, colour("colorPanel", "Background colour", () -> config.colorPanel, v -> config.colorPanel = v, defaults.colorPanel));
        when(themed, colour("colorTitle", "Song text", () -> config.colorTitle, v -> config.colorTitle = v, defaults.colorTitle));
        when(themed, colour("colorArtist", "Artist text", () -> config.colorArtist, v -> config.colorArtist = v, defaults.colorArtist));
        when(themed, colour("colorBarStart", "Progress start", () -> config.colorBarStart, v -> config.colorBarStart = v, defaults.colorBarStart));
        when(themed, colour("colorBarEnd", "Progress end", () -> config.colorBarEnd, v -> config.colorBarEnd = v, defaults.colorBarEnd));
        when(themed, colour("colorDetails", "Details", () -> config.colorDetails, v -> config.colorDetails = v, defaults.colorDetails));

        section("Appearance", "Position");
        when(cornered, choice("corner", "Corner", "Which screen corner the widget sits in.", HudCorner.values(),
                () -> config.corner, v -> config.corner = v, defaults.corner));
        decimal("scale", "Scale", "Size of the widget.", 0.5f, 2f, 0.05f, () -> config.scale, v -> config.scale = v, times, defaults.scale);
        when(cornered, bounds(() -> 0, () -> Math.max(100, screenWidth()), whole("offsetX", "Offset X", "Distance from the screen edge.", 0, 100, 1,
                () -> config.offsetX, v -> config.offsetX = v, plain, defaults.offsetX)));
        when(() -> !cornered.getAsBoolean(), bounds(() -> -halfWidth(), OneConfigIntegration::halfWidth,
                whole("hotbarShift", "Hotbar shift", "Sideways distance from the middle of the screen.", -100, 100, 1,
                        () -> config.hotbarShift, v -> config.hotbarShift = v, plain, defaults.hotbarShift)));
        bounds(() -> -12, () -> Math.max(100, screenHeight()), whole("offsetY", "Offset Y", "Distance from the screen edge.", -12, 100, 1,
                () -> config.offsetY, v -> config.offsetY = v, plain, defaults.offsetY));

        section("Appearance", "Text");
        choice("textCase", "Case", "Text style for song and artist.", TextCase.values(), () -> config.textCase, v -> config.textCase = v, defaults.textCase);
        when(longText, choice("longText", "Long text", "What happens when a name does not fit.", LongText.values(),
                () -> config.longText, v -> config.longText = v, defaults.longText));
        when(scrolling, whole("scrollSpeed", "Scroll speed", "How fast long text moves.", 6, 40, 1,
                () -> config.scrollSpeed, v -> config.scrollSpeed = v, v -> v.intValue() + " px/s", defaults.scrollSpeed));
        when(scrolling, decimal("scrollHold", "Wait at ends", "Pause at each end of the scroll.", 0f, 5f, 0.5f,
                () -> config.scrollHold, v -> config.scrollHold = v, v -> String.format(Locale.ROOT, "%.1f s", v.floatValue()), defaults.scrollHold));

        section("Lyrics", "Lyrics");
        toggle("lyrics", "Show lyrics", "Lyrics in time with the song. Looks up the song and artist on lrclib.net.",
                () -> config.lyrics, v -> config.lyrics = v, defaults.lyrics);
        when(lyricsOn, choice("lyricsDisplay", "Lyrics display", "How long the lyrics stay while a song plays. If the song info hides first, they take its place.",
                DisplayMode.values(), () -> config.lyricsDisplay, v -> config.lyricsDisplay = v, defaults.lyricsDisplay));
        when(lyricsOn, choice("lyricsAppear", "Lyrics appear", "Show the next lines early, or show each line or word only once it is sung. Songs without word timing go line by line.",
                LyricsAppear.values(), () -> config.lyricsAppear, v -> config.lyricsAppear = v, defaults.lyricsAppear));
        when(() -> config.lyrics && config.lyricsAppear != LyricsAppear.WORD,
                toggle("lyricsWords", "Word by word", "Lights up each word as it is sung. Songs without word timing light up line by line.",
                        () -> config.lyricsWords, v -> config.lyricsWords = v, defaults.lyricsWords));
        when(() -> config.lyrics && (config.lyricsWords || config.lyricsAppear == LyricsAppear.WORD),
                toggle("lyricsEstimate", "Estimate words", "Guesses when each word is sung if a song has no word timing. Some words will be early or late.",
                        () -> config.lyricsEstimate, v -> config.lyricsEstimate = v, defaults.lyricsEstimate));
        when(lyricsOn, choice("lyricsLatin", "Transliterate", "Spells Japanese, Korean, Chinese, Russian and more with Latin letters, alone or next to the original. Raise Lyrics width to fit both.",
                LyricsLatin.values(), () -> config.lyricsLatin, v -> config.lyricsLatin = v, defaults.lyricsLatin));
        when(lyricsOn, whole("lyricsOffset", "Lyrics timing", "Raise it when lyrics come late, lower it when they come early.", -3000, 3000, 50,
                () -> config.lyricsOffset, v -> config.lyricsOffset = v, v -> String.format(Locale.ROOT, "%+.2f s", v.floatValue() / 1000), defaults.lyricsOffset));

        section("Lyrics", "Size and place");
        when(() -> config.lyrics && cornered.getAsBoolean(), choice("lyricsPlace", "Lyrics place", "Part of the widget, or in the middle like subtitles.",
                LyricsPlace.values(), () -> config.lyricsPlace, v -> config.lyricsPlace = v, defaults.lyricsPlace));
        when(lyricsOn, whole("lyricsLines", "Lines", "How many lines to show at once.", 1, 5, 1,
                () -> config.lyricsLines, v -> config.lyricsLines = v, plain, defaults.lyricsLines));
        when(lyricsOn, decimal("lyricsScale", "Lyrics size", "Size of the lyrics.", 0.5f, 2f, 0.05f,
                () -> config.lyricsScale, v -> config.lyricsScale = v, times, defaults.lyricsScale));
        when(lyricsOn, whole("lyricsWidth", "Lyrics width", "Room for each line. Longer lines scroll. Card large keeps its own width.", 100, 480, 5,
                () -> config.lyricsWidth, v -> config.lyricsWidth = v, pixels, defaults.lyricsWidth));
        when(lyricsApart, toggle("lyricsBackground", "Lyrics panel", "Draws the widget background behind the lyrics.",
                () -> config.lyricsBackground, v -> config.lyricsBackground = v, defaults.lyricsBackground));
        when(lyricsApart, bounds(() -> -WidgetRenderer.lyricsBase(config), () -> Math.max(100, screenHeight()),
                whole("lyricsHeight", "Lyrics height", "Moves the lyrics up, or down below zero.", -76, 100, 1,
                        () -> config.lyricsHeight, v -> config.lyricsHeight = v, plain, defaults.lyricsHeight)));
        when(lyricsApart, bounds(() -> -halfWidth(), OneConfigIntegration::halfWidth,
                whole("lyricsShift", "Lyrics shift", "Moves the lyrics left or right.", -100, 100, 1,
                        () -> config.lyricsShift, v -> config.lyricsShift = v, plain, defaults.lyricsShift)));
    }

    private static int halfWidth() {
        return Math.max(100, screenWidth() / 2);
    }

    private void startFrom(String name) {
        config.palette = name;
        Theme palette = Theme.PALETTES.get(name);
        // A profile being loaded brings its own theme and colours
        if (palette == null || CompatSnapshots.isApplying()) return;
        config.theme = ThemeMode.CUSTOM;
        config.colorPanel = palette.panel;
        config.colorTitle = palette.title;
        config.colorArtist = palette.artist;
        config.colorBarStart = palette.barStart;
        config.colorBarEnd = palette.barEnd;
        config.colorDetails = palette.details;
    }

    private void section(String category, String subcategory) {
        this.category = category;
        this.subcategory = subcategory;
    }

    private <T> Property<T> add(String id, String label, String tip, Class<T> type, Class<?> visualizer, Supplier<T> get, Consumer<T> set) {
        Property<T> property = Properties.functional(get, set, id, label, tip, type);
        property.addMetadata("visualizer", visualizer);
        property.addMetadata("category", category);
        property.addMetadata("subcategory", subcategory);
        tree.put(property);
        return property;
    }

    private void when(BooleanSupplier condition, Property<?> property) {
        Supplier<Property.Display> display = () -> condition.getAsBoolean() ? Property.Display.SHOWN : Property.Display.DISABLED;
        property.addDisplayCondition(display);
    }

    private Property<Boolean> toggle(String id, String label, String tip, Supplier<Boolean> get, Consumer<Boolean> set, boolean fallback) {
        Property<Boolean> property = add(id, label, tip, Boolean.class, Visualizer.SwitchVisualizer.class, get, set);
        property.addMetadata("default", fallback);
        return property;
    }

    private Property<Integer> whole(String id, String label, String tip, int min, int max, int step,
                                    Supplier<Integer> get, Consumer<Integer> set, ValueFormatter format, int fallback) {
        return slider(add(id, label, tip, Integer.class, Visualizer.SliderVisualizer.class, get, set), min, max, step, format, fallback);
    }

    private Property<Float> decimal(String id, String label, String tip, float min, float max, float step,
                                    Supplier<Float> get, Consumer<Float> set, ValueFormatter format, float fallback) {
        return slider(add(id, label, tip, Float.class, Visualizer.SliderVisualizer.class, get, set), min, max, step, format, fallback);
    }

    private static <T> Property<T> slider(Property<T> property, float min, float max, float step, ValueFormatter format, T fallback) {
        property.addMetadata("min", min);
        property.addMetadata("max", max);
        property.addMetadata("step", step);
        property.addMetadata("formatter", format);
        property.addMetadata("default", fallback);
        return property;
    }

    /** A range that follows the size of the screen. */
    private static Property<Integer> bounds(IntSupplier min, IntSupplier max, Property<Integer> property) {
        property.addMetadata("bounds", new SliderBounds() {
            @Override
            public float min(float annotated) {
                return min.getAsInt();
            }

            @Override
            public float max(float annotated) {
                return max.getAsInt();
            }
        });
        return property;
    }

    private <T extends Choice> Property<String> choice(String id, String label, String tip, T[] values, Supplier<T> get, Consumer<T> set, T fallback) {
        Property<String> property = dropdown(id, label, tip, Arrays.stream(values).map(Choice::label).toList(),
                Arrays.stream(values).map(Choice::id).toList(), () -> get.get().id(), v -> set.accept(Choice.byId(values, v, fallback)));
        property.addMetadata("default", fallback.id());
        return property;
    }

    private Property<String> dropdown(String id, String label, String tip, List<String> labels, List<String> ids, Supplier<String> get, Consumer<String> set) {
        Property<String> property = add(id, label, tip, String.class, Visualizer.DropdownVisualizer.class, get, set);
        property.addMetadata("options", labels);
        property.addMetadata("optionValues", ids);
        return property;
    }

    private Property<Integer> colour(String id, String label, IntSupplier get, IntConsumer set, int fallback) {
        Property<Integer> property = add(id, label, "Changing it sets Theme to Custom.", Integer.class, Visualizer.ColorVisualizer.class,
                () -> 0xFF000000 | get.getAsInt(), argb -> {
                    int rgb = argb & 0xFFFFFF;
                    set.accept(rgb);
                    // Not when a profile is loaded or the colour is reset: those also set the theme
                    if (rgb != fallback && !CompatSnapshots.isApplying()) config.theme = ThemeMode.CUSTOM;
                });
        property.addMetadata("noAlpha", true);
        property.addMetadata("default", 0xFF000000 | fallback);
        return property;
    }
}
