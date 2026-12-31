package dev.karton.spotifywidget.media;

import java.text.Bidi;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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

    // These limits did best on 90 songs, checked against the hand-reviewed word times of the AMLL TTML database
    /** Words that start this soon after the one before are crammed together, a sign of times that were guessed. */
    private static final long CRAMMED_MS = 60;
    /** A line with a larger share of crammed words lights up as a whole. */
    private static final double MAX_CRAMMED = 0.25;
    /** Added to the length gap for a file full of crammed words. At a fifth, word timing has no advantage left. */
    private static final long CRAMMED_PENALTY_MS = 5000;
    /** The same line further apart than this is more likely a repeat of it. */
    private static final long SAME_LINE_MS = 5000;
    private static final int MIN_REFERENCES = 3;
    private static final int MIN_SHARED_LINES = 8;
    /** Versions differ by less than this anyway, so a smaller shift would be a guess. */
    private static final long MIN_SHIFT_MS = 200;

    /** A word with the space after it. Chinese and Japanese have no spaces, so there it is one character. */
    private static final Pattern PART = Pattern.compile("[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}][^\\p{L}\\p{N}]*"
            + "|[^\\s\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}]+\\s*");
    // Estimated word times, fitted to the same reviewed songs
    /** Singing usually ends before the next line starts. */
    private static final double SUNG_SHARE = 0.8;
    /** Slowest singing assumed, so words do not drag on into a pause after the line. */
    private static final long MAX_LETTER_MS = 80;
    /** Short words take longer than their letters suggest. */
    private static final int WORD_EXTRA_LETTERS = 2;
    /** These characters are whole syllables. */
    private static final int SYLLABLE_LETTERS = 3;

    private record Line(long startMs, String text, List<Word> words) {
    }

    /** One word, which ends at this index in the text of its line. */
    private record Word(long startMs, long endMs, int textEnd) {
    }

    public final long durationMs;
    private final List<Line> lines;
    private final boolean wordTimed;
    /** Share of the words that are crammed together, 0 to 1. */
    private final double crammed;
    /** Made when first asked for. */
    private Lyrics estimated;
    /** What these were spelled from, with the same lines. */
    private Lyrics original;

    private Lyrics(long durationMs, List<Line> lines, double crammed) {
        this.durationMs = durationMs;
        this.lines = lines;
        this.crammed = crammed;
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
        return new Lyrics(durationMs, lines, 0);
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
        int gaps = 0;
        int crammed = 0;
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
            int close = 0;
            for (int i = 1; i < starts.size(); i++) {
                if (starts.get(i) - starts.get(i - 1) < CRAMMED_MS) close++;
            }
            gaps += starts.size() - 1;
            crammed += close;
            List<Word> words = new ArrayList<>();
            // Right-to-left text cannot be coloured from the left, so it lights up as a whole line
            if (close <= MAX_CRAMMED * (starts.size() - 1) && !Bidi.requiresBidi(text.toCharArray(), 0, text.length())) {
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
        return new Lyrics(durationMs, lines, crammed / (double) Math.max(1, gaps));
    }

    /**
     * The same versions, with word-timed ones moved to where most line-timed ones have their lines. Word files
     * are often early or late as a whole, while the line timing people sent in separately mostly agrees.
     */
    public static List<Lyrics> aligned(List<Lyrics> versions) {
        List<Lyrics> result = new ArrayList<>();
        for (Lyrics version : versions) {
            long shift = version.wordTimed ? version.shiftTo(versions) : 0;
            result.add(Math.abs(shift) < MIN_SHIFT_MS ? version : version.shifted(shift));
        }
        return result;
    }

    /** How much later the lines are in most line-timed versions of this recording, 0 with too little to compare. */
    private long shiftTo(List<Lyrics> versions) {
        // A set, because exact copies say nothing new
        Set<List<Line>> references = new LinkedHashSet<>();
        for (Lyrics version : versions) {
            if (!version.wordTimed && Math.abs(version.durationMs - durationMs) <= MAX_DURATION_GAP_MS) {
                references.add(version.lines);
            }
        }
        if (references.size() < MIN_REFERENCES) return 0;

        List<Map<String, List<Long>>> startsByText = new ArrayList<>();
        for (List<Line> reference : references) {
            Map<String, List<Long>> starts = new HashMap<>();
            for (Line line : reference) starts.computeIfAbsent(letters(line.text), text -> new ArrayList<>()).add(line.startMs);
            startsByText.add(starts);
        }
        List<Long> shifts = new ArrayList<>();
        for (Line line : lines) {
            String text = letters(line.text);
            if (text.isEmpty()) continue;
            List<Long> found = new ArrayList<>();
            for (Map<String, List<Long>> starts : startsByText) {
                starts.getOrDefault(text, List.of()).stream().map(start -> start - line.startMs)
                        .filter(shift -> Math.abs(shift) <= SAME_LINE_MS)
                        .min(Comparator.comparingLong(Math::abs)).ifPresent(found::add);
            }
            if (found.size() >= MIN_REFERENCES) shifts.add(median(found));
        }
        return shifts.size() < MIN_SHARED_LINES ? 0 : median(shifts);
    }

    private Lyrics shifted(long ms) {
        List<Line> moved = new ArrayList<>();
        for (Line line : lines) {
            moved.add(new Line(Math.max(0, line.startMs + ms), line.text, line.words.stream()
                    .map(word -> new Word(word.startMs + ms, word.endMs + ms, word.textEnd)).toList()));
        }
        return new Lyrics(durationMs, moved, crammed);
    }

    private static String letters(String text) {
        return text.replaceAll("[^\\p{L}\\p{N}]", "").toLowerCase(Locale.ROOT);
    }

    private static long median(List<Long> values) {
        List<Long> sorted = values.stream().sorted().toList();
        return (sorted.get((sorted.size() - 1) / 2) + sorted.get(sorted.size() / 2)) / 2;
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
        Lyrics spelled = new Lyrics(durationMs, result, crammed);
        spelled.original = this;
        return spelled;
    }

    /** The lyrics before spelled(), or null when these are the original. */
    public Lyrics original() {
        return original;
    }

    /** The same lyrics with a guess at the word times of lines that have none. Cheap to call every frame. */
    public Lyrics estimated() {
        if (estimated == null) {
            List<Line> result = new ArrayList<>();
            for (int i = 0; i < lines.size(); i++) {
                Line line = lines.get(i);
                boolean guess = line.words.isEmpty() && !Bidi.requiresBidi(line.text.toCharArray(), 0, line.text.length());
                result.add(guess ? new Line(line.startMs, line.text, guessWords(line, lengthMs(i))) : line);
            }
            estimated = new Lyrics(durationMs, result, crammed);
            if (original != null) estimated.original = original.estimated();
        }
        return estimated;
    }

    /** Spreads the words over the line by their length. */
    private static List<Word> guessWords(Line line, long lengthMs) {
        List<Integer> ends = new ArrayList<>();
        // Letters up to the end of each word
        List<Integer> letters = new ArrayList<>();
        int total = 0;
        Matcher part = PART.matcher(line.text);
        while (part.find()) {
            total += WORD_EXTRA_LETTERS + part.group().codePoints().filter(Character::isLetterOrDigit)
                    .map(letter -> isSyllable(letter) ? SYLLABLE_LETTERS : 1).sum();
            ends.add(part.end());
            letters.add(total);
        }
        double letterMs = Math.min(MAX_LETTER_MS, lengthMs * SUNG_SHARE / Math.max(1, total));
        List<Word> words = new ArrayList<>();
        long start = line.startMs;
        for (int i = 0; i < ends.size(); i++) {
            long end = line.startMs + Math.round(letters.get(i) * letterMs);
            words.add(new Word(start, end, ends.get(i)));
            start = end;
        }
        return words;
    }

    private static boolean isSyllable(int letter) {
        return switch (Character.UnicodeScript.of(letter)) {
            case HAN, HIRAGANA, KATAKANA, HANGUL -> true;
            default -> false;
        };
    }

    /** Value of a one-line YAML string, or null when it has escapes other than a quote or backslash. */
    private static String unquote(String value) {
        if (value.length() < 2) return value;
        String inner = value.substring(1, value.length() - 1);
        if (value.startsWith("'")) return inner.replace("''", "'");
        if (!value.startsWith("\"")) return value;
        return inner.matches(".*\\\\[^\"\\\\].*") ? null : inner.replaceAll("\\\\([\"\\\\])", "$1");
    }

    /** The version whose length fits the playing track, or null. Prefers one with good word timing. */
    public static Lyrics closest(List<Lyrics> versions, long durationMs) {
        Lyrics best = null;
        long bestScore = Long.MAX_VALUE;
        for (Lyrics version : versions) {
            long gap = Math.abs(version.durationMs - durationMs);
            long score = gap + (version.wordTimed ? Math.round(version.crammed * CRAMMED_PENALTY_MS) : WORDS_ADVANTAGE_MS);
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
