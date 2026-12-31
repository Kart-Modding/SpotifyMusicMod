package dev.karton.spotifywidget.media;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.karton.spotifywidget.SpotifyWidgetClient;
import dev.karton.spotifywidget.config.HudConfig;
import dev.karton.spotifywidget.config.LyricsLatin;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Finds time-synced lyrics on LRCLIB, which needs no key or login. Only the current song is kept. */
public final class LyricsLookup {
    private static final long RETRY_NANOS = 30_000_000_000L;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "spotify-widget-lyrics-lookup");
        thread.setDaemon(true);
        return thread;
    });

    private static final class Request {
        final String key;
        final long startedAt = System.nanoTime();
        volatile List<Lyrics> versions = List.of();
        /** The same versions in Latin letters, once asked for. */
        volatile List<Lyrics> latin = List.of();
        volatile boolean spelling;
        volatile boolean failed;

        Request(String key) {
            this.key = key;
        }
    }

    private static volatile Request current;

    private LyricsLookup() {
    }

    /** Lyrics for a track, or null while loading and when there are none. Cheap enough to call every frame. */
    public static Lyrics get(Track track) {
        // Jukebox records and the settings sample have no art key, and no lyrics to find
        if (track.artKey == null || track.durationMs <= 0) return null;
        Request request = current;
        if (request == null || !request.key.equals(track.id)
                || (request.failed && System.nanoTime() - request.startedAt > RETRY_NANOS)) {
            request = new Request(track.id);
            current = request;
            Request started = request;
            WORKER.submit(() -> load(started, track));
        }
        Lyrics lyrics = matching(request, track.durationMs);
        return lyrics != null && HudConfig.get().lyricsEstimate ? lyrics.estimated() : lyrics;
    }

    private static Lyrics matching(Request request, long durationMs) {
        // Matched here, not in the search: players can report the old length for a moment after a skip
        if (HudConfig.get().lyricsLatin == LyricsLatin.OFF) return Lyrics.closest(request.versions, durationMs);
        // Only when switched on, since the Japanese dictionary takes some memory
        if (!request.spelling && !request.versions.isEmpty()) {
            request.spelling = true;
            WORKER.submit(() -> spell(request));
        }
        return Lyrics.closest(request.latin, durationMs);
    }

    private static void spell(Request request) {
        try {
            request.latin = request.versions.stream().map(lyrics -> lyrics.spelled(Transliteration::forSong)).toList();
        } catch (Exception | LinkageError e) {
            request.latin = request.versions;
            SpotifyWidgetClient.LOGGER.warn("Could not transliterate the lyrics", e);
        }
    }

    private static void load(Request request, Track track) {
        // Skipped past while waiting in the queue
        if (current != request) return;
        try {
            request.versions = search(track);
        } catch (Exception e) {
            request.failed = true;
            SpotifyWidgetClient.LOGGER.debug("Lyrics lookup failed", e);
        }
    }

    private static List<Lyrics> search(Track track) throws Exception {
        String shortTitle = CoverLookup.simplify(track.title);
        Set<String> queries = new LinkedHashSet<>();
        queries.add(query(track.title, track.artist));
        queries.add(query(shortTitle, track.artist));
        // Players join several artists with commas or semicolons, the database often lists only the first
        queries.add(query(shortTitle, track.artist.split("[,;]")[0].trim()));

        List<Lyrics> found = new ArrayList<>();
        for (String query : queries) {
            String body = CoverLookup.get("https://lrclib.net/api/search?" + query);
            if (body == null) throw new IOException("LRCLIB did not answer the search");
            for (JsonElement element : JsonParser.parseString(body).getAsJsonArray()) {
                JsonObject song = element.getAsJsonObject();
                if (!has(song, "duration")) continue;
                long durationMs = Math.round(song.get("duration").getAsDouble() * 1000);
                Lyrics words = has(song, "lyricsfile")
                        ? Lyrics.parseWords(song.get("lyricsfile").getAsString(), durationMs) : null;
                if (words != null) found.add(words);
                // Also next to word timing, to compare it with and to use when the words are off
                Lyrics lines = has(song, "syncedLyrics")
                        ? Lyrics.parse(song.get("syncedLyrics").getAsString(), durationMs) : null;
                if (lines != null && !lines.isEmpty()) found.add(lines);
            }
            if (Lyrics.closest(found, track.durationMs) != null) break;
        }
        return Lyrics.aligned(found);
    }

    private static String query(String title, String artist) {
        return "track_name=" + CoverLookup.encode(title) + "&artist_name=" + CoverLookup.encode(artist);
    }

    private static boolean has(JsonObject json, String key) {
        return json.has(key) && !json.get(key).isJsonNull();
    }
}
