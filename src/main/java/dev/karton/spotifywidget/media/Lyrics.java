package dev.karton.spotifywidget.media;

import java.text.Bidi;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Time-synced lyrics of one recording. No Minecraft classes here, so tools/LyricsCheck.java can test it. */
public final class Lyrics {
    /** Recordings further apart than this are different versions, and their timing would not fit. */
    private static final long MAX_DURATION_GAP_MS = 3000;
    private static final Pattern TIMESTAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");
    private static final Pattern WORD_TIMESTAMP = Pattern.compile("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>");

    /** One line of the word-timed files LRCLIB has for some songs: start, end, words. */
    private static final Pattern WORD_LINE = Pattern.compile("(?m)^- text: .*\n  start_ms: (\\d+)\n  end_ms: (\\d+)\n  words:\n"
            + "((?:  - text: .*\n    start_ms: \\d+\n(?:    end_ms: \\d+\n)?)++)");
    private static final Pattern WORD = Pattern.compile("  - text: (.*)\n    start_ms: (\\d+)");
    private static final Pattern ANY_LINE = Pattern.compile("(?m)^- ");
    /** A silence this long between word-timed lines counts as an instrumental break. */
    private static final long BREAK_MS = 4000;
    /** How much closer in length a version without word timing has to be to win from one that has it. */
    private static final long WORDS_ADVANTAGE_MS = 1000;

    private record Line(long startMs, String text, List<Word> words) {
    }

    /** One word, which ends at this index in the text of its line. */
    private record Word(long startMs, long endMs, int textEnd) {
    }

    public final long durationMs;
    private final List<Line> lines;
    private final boolean wordTimed;

    private Lyrics(long durationMs, List<Line> lines) {
        this.durationMs = durationMs;
        this.lines = lines;
        this.wordTimed = lines.stream().anyMatch(line -> !line.words.isEmpty());
    }

    /** Reads LRC text. A line may carry several timestamps when it repeats. */
    public static Lyrics parse(String lrc, long durationMs) {
        List<Line> lines = new ArrayList<>();
        for (String row : lrc.split("\\R")) {
            Matcher matcher = TIMESTAMP.matcher(row);
            List<Long> starts = new ArrayList<>();
            int end = 0;
            while (matcher.find() && row.substring(end, matcher.start()).isBlank()) {
                String fraction = matcher.group(3) == null ? "0" : matcher.group(3);
                long millis = Math.round(Integer.parseInt(fraction) * Math.pow(10, 3 - fraction.length()));
                starts.add(Integer.parseInt(matcher.group(1)) * 60_000L + Integer.parseInt(matcher.group(2)) * 1000L + millis);
                end = matcher.end();
            }
            String text = WORD_TIMESTAMP.matcher(row.substring(end)).replaceAll("").trim();
            for (long start : starts) lines.add(new Line(start, text, List.of()));
        }
        lines.sort(Comparator.comparingLong(Line::startMs));
        return new Lyrics(durationMs, lines);
    }

    /**
     * Reads the YAML file with word times. Only the layout LRCLIB writes is understood: null for anything
     * else, so the plain LRC text can be used instead.
     */
    public static Lyrics parseWords(String yaml, long durationMs) {
        List<Line> lines = new ArrayList<>();
        Matcher matcher = WORD_LINE.matcher(yaml + "\n");
        long lastEnd = 0;
        int read = 0;
        while (matcher.find()) {
            long start = Long.parseLong(matcher.group(1));
            if (read++ > 0 && start - lastEnd > BREAK_MS) lines.add(new Line(lastEnd, "", List.of()));
            lastEnd = Long.parseLong(matcher.group(2));

            List<Long> starts = new ArrayList<>();
            List<Integer> ends = new ArrayList<>();
            StringBuilder joined = new StringBuilder();
            Matcher word = WORD.matcher(matcher.group(3));
            while (word.find()) {
                String value = unquote(word.group(1));
                if (value == null) return null;
                joined.append(value);
                starts.add(Long.parseLong(word.group(2)));
                ends.add(joined.length());
            }
            String text = joined.toString().stripTrailing();
            List<Word> words = new ArrayList<>();
            // Right-to-left text cannot be coloured from the left, so it lights up as a whole line
            if (!Bidi.requiresBidi(text.toCharArray(), 0, text.length())) {
                for (int i = 0; i < starts.size(); i++) {
                    words.add(new Word(starts.get(i), i + 1 < starts.size() ? starts.get(i + 1) : lastEnd,
                            Math.min(ends.get(i), text.length())));
                }
            }
            lines.add(new Line(start, text, words));
        }
        if (read == 0 || read != ANY_LINE.matcher(yaml).results().count()) return null;
        if (durationMs - lastEnd > BREAK_MS) lines.add(new Line(lastEnd, "", List.of()));
        lines.sort(Comparator.comparingLong(Line::startMs));
        return new Lyrics(durationMs, lines);
    }

    /** The same lyrics in another spelling, from a function that takes the whole text and returns one for each line. */
    public Lyrics spelled(Function<String, UnaryOperator<String>> speller) {
        UnaryOperator<String> spell = speller.apply(lines.stream().map(Line::text).collect(Collectors.joining("\n")));
        List<Line> result = new ArrayList<>();
        for (Line line : lines) {
            String text = spell.apply(line.text);
            if (text.equals(line.text)) {
                result.add(line);
                continue;
            }
            List<Word> words = new ArrayList<>();
            int end = 0;
            for (Word word : line.words) {
                // Letters can join up across words, so a part may come out a little longer than in the whole line
                int length = word.textEnd == line.text.length() ? text.length()
                        : spell.apply(line.text.substring(0, word.textEnd)).length();
                end = Math.max(end, Math.min(length, text.length()));
                words.add(new Word(word.startMs, word.endMs, end));
            }
            result.add(new Line(line.startMs, text, words));
        }
        return new Lyrics(durationMs, result);
    }

    /** Value of a one-line YAML string, or null when it has escapes other than a quote or backslash. */
    private static String unquote(String value) {
        if (value.length() < 2) return value;
        String inner = value.substring(1, value.length() - 1);
        if (value.startsWith("'")) return inner.replace("''", "'");
        if (!value.startsWith("\"")) return value;
        return inner.matches(".*\\\\[^\"\\\\].*") ? null : inner.replaceAll("\\\\([\"\\\\])", "$1");
    }

    /** The version whose length fits the playing track, or null. Prefers one with word timing. */
    public static Lyrics closest(List<Lyrics> versions, long durationMs) {
        Lyrics best = null;
        long bestScore = Long.MAX_VALUE;
        for (Lyrics version : versions) {
            long gap = Math.abs(version.durationMs - durationMs);
            long score = version.wordTimed ? gap : gap + WORDS_ADVANTAGE_MS;
            if (gap <= MAX_DURATION_GAP_MS && score < bestScore) {
                best = version;
                bestScore = score;
            }
        }
        return best;
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    /** Line being sung at this position, -1 before the first one. */
    public int indexAt(long positionMs) {
        int index = -1;
        while (index + 1 < lines.size() && lines.get(index + 1).startMs <= positionMs) index++;
        return index;
    }

    /** Text of a line: a note for an instrumental break, nothing outside the song. */
    public String text(int index) {
        if (index < -1 || index >= lines.size()) return "";
        return index == -1 || lines.get(index).text.isEmpty() ? "\u266A" : lines.get(index).text;
    }

    public long startMs(int index) {
        return index < 0 ? 0 : lines.get(index).startMs;
    }

    /** How long a line stays current. */
    public long lengthMs(int index) {
        long end = index + 1 < lines.size() ? lines.get(index + 1).startMs : durationMs;
        return Math.max(1, end - startMs(index));
    }

    public boolean hasWords(int index) {
        return index >= 0 && index < lines.size() && !lines.get(index).words.isEmpty();
    }

    public int wordCount(int index) {
        return lines.get(index).words.size();
    }

    public long wordStartMs(int index, int word) {
        return lines.get(index).words.get(word).startMs;
    }

    /** Word of a line being sung at this position, -1 before the first one. */
    public int wordAt(int index, long positionMs) {
        List<Word> words = lines.get(index).words;
        int word = -1;
        while (word + 1 < words.size() && words.get(word + 1).startMs <= positionMs) word++;
        return word;
    }

    /** Text of a line up to and including a word. */
    public String textThrough(int index, int word) {
        Line line = lines.get(index);
        return word < 0 ? "" : line.text.substring(0, line.words.get(word).textEnd);
    }

    /** How far a word is sung, 0 to 1. */
    public float wordProgress(int index, int word, long positionMs) {
        if (word < 0) return 0f;
        Word timing = lines.get(index).words.get(word);
        return Math.max(0f, Math.min(1f, (positionMs - timing.startMs) / (float) Math.max(1, timing.endMs - timing.startMs)));
    }
}
