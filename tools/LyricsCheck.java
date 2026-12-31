import dev.karton.spotifywidget.media.Lyrics;

import java.util.List;

/**
 * Self-check for the lyrics parser. From the project root:
 * javac -d build/lyrics-check src/main/java/dev/karton/spotifywidget/media/Lyrics.java tools/LyricsCheck.java
 * java -cp build/lyrics-check LyricsCheck
 */
public final class LyricsCheck {
    public static void main(String[] args) {
        Lyrics lyrics = Lyrics.parse("[ar:Someone]\n[00:10.50]first\r\n[00:12.123] <00:12.20>sec<00:12.90>ond\n"
                + "[00:20.00]\n[00:30.00][00:05]twice\nno timestamp", 40_000);
        same(-1, lyrics.indexAt(4_999));
        same("\u266A", lyrics.text(-1));
        same("", lyrics.text(-2));
        same(0, lyrics.indexAt(5_000));
        same("twice", lyrics.text(0));
        same(10_500L, lyrics.startMs(1));
        same("first", lyrics.text(1));
        same(12_123L, lyrics.startMs(2));
        same("second", lyrics.text(2));
        same("\u266A", lyrics.text(3));
        same("twice", lyrics.text(4));
        same(4, lyrics.indexAt(99_000));
        same("", lyrics.text(5));
        same(1_623L, lyrics.lengthMs(1));
        same(10_000L, lyrics.lengthMs(4));
        same(true, Lyrics.parse("just words", 1000).isEmpty());

        Lyrics album = Lyrics.parse("[00:01.00]a", 200_000);
        Lyrics video = Lyrics.parse("[00:01.00]b", 263_000);
        same(video, Lyrics.closest(List.of(album, video), 262_000));
        same(null, Lyrics.closest(List.of(album, video), 230_000));

        String file = "version: '1.0'\nlines:\n"
                + "- text: 'I''ve been: \"here\"'\n  start_ms: 1000\n  end_ms: 3000\n  words:\n"
                + "  - text: 'I''ve '\n    start_ms: 1100\n  - text: \"been: \"\n    start_ms: 1500\n    end_ms: 1900\n"
                + "  - text: \"\\\"here\\\" \"\n    start_ms: 2000\n"
                + "- text: call\n  start_ms: 9000\n  end_ms: 9500\n  words:\n  - text: call\n    start_ms: 9000\n"
                + "plain: |\n  I've been here\n";
        Lyrics words = Lyrics.parseWords(file, 200_000);
        same("I've been: \"here\"", words.text(0));
        same(-1, words.wordAt(0, 1_050));
        same("", words.textThrough(0, -1));
        same(1, words.wordAt(0, 1_999));
        same("I've been: ", words.textThrough(0, 1));
        same(2, words.wordAt(0, 8_000));
        same(words.text(0), words.textThrough(0, 2));
        same(0.5f, words.wordProgress(0, 2, 2_500));
        // A long silence and the end of the song are breaks
        same(3_000L, words.startMs(1));
        same(false, words.hasWords(1));
        same("call", words.text(2));
        same("\u266A", words.text(3));
        // Anything unexpected is left to the LRC text
        same(null, Lyrics.parseWords(file.replace("- text: call\n  start", "- text: call\n    more\n  start"), 200_000));
        same(null, Lyrics.parseWords(file.replace("\"been: ", "\"been\\t"), 200_000));
        same(null, Lyrics.parseWords("lines: []", 200_000));
        // Right-to-left lines light up whole
        same(false, Lyrics.parseWords(file.replace("call", "\u05E9\u05DC\u05D5\u05DD"), 200_000).hasWords(2));

        // Word timing wins unless the other version fits clearly better
        same(words, Lyrics.closest(List.of(Lyrics.parse("[00:01.00]c", 200_900), words), 200_900));
        same(album, Lyrics.closest(List.of(album, Lyrics.parseWords(file, 202_000)), 200_000));

        // A word file that is late as a whole moves to where the line-timed versions agree
        StringBuilder late = new StringBuilder("lines:\n");
        StringBuilder[] lrc = {new StringBuilder(), new StringBuilder(), new StringBuilder()};
        for (int i = 0; i < 8; i++) {
            int start = 10_000 + i * 2000;
            late.append("- text: line " + i + "\n  start_ms: " + (start + 600) + "\n  end_ms: " + (start + 1600)
                    + "\n  words:\n  - text: 'line '\n    start_ms: " + (start + 600)
                    + "\n  - text: '" + i + "'\n    start_ms: " + (start + 1000) + "\n");
            // The last one is far off, which should not matter
            for (int j = 0; j < 3; j++) {
                lrc[j].append(String.format("[00:%02d.%02d]Line, %d!\n", start / 1000 + (j == 2 ? 1 : 0), j * 2, i));
            }
        }
        Lyrics lateWords = Lyrics.parseWords(late.toString(), 30_000);
        Lyrics one = Lyrics.parse(lrc[0].toString(), 30_000);
        Lyrics two = Lyrics.parse(lrc[1].toString(), 30_000);
        Lyrics off = Lyrics.parse(lrc[2].toString(), 30_000);
        Lyrics moved = Lyrics.aligned(List.of(lateWords, one, two, off)).get(0);
        same(10_020L, moved.startMs(0));
        same(10_420L, moved.wordStartMs(0, 1));
        // Copies do not count as agreement
        same(lateWords, Lyrics.aligned(List.of(lateWords, one, one, two)).get(0));

        // Crammed words light up as a line, and a file full of them loses to line timing
        Lyrics crammed = Lyrics.parseWords(file.replace("start_ms: 1500", "start_ms: 1120"), 200_000);
        same(false, crammed.hasWords(0));
        same(true, crammed.hasWords(2));
        same(album, Lyrics.closest(List.of(crammed, album), 200_000));
        // A few of them are no reason to lose the other words
        StringBuilder few = new StringBuilder("lines:\n- text: a\n  start_ms: 1000\n  end_ms: 9000\n  words:\n");
        for (int i = 0; i < 8; i++) few.append("  - text: 'a '\n    start_ms: ").append(i == 7 ? 4010 : 1000 + i * 500).append("\n");
        Lyrics mostlyFine = Lyrics.parseWords(few.toString(), 200_000);
        same(mostlyFine, Lyrics.closest(List.of(album, mostlyFine), 200_000));

        // Estimated words fill 80% of a short line, and stop early in a long one
        Lyrics guessed = Lyrics.parse("[00:01.00]one two\n[00:02.00]\u591C\u306B go\n[00:12.00]\n[00:20.00]\u05E9\u05DC\u05D5\u05DD", 30_000).estimated();
        same(2, guessed.wordCount(0));
        same("one ", guessed.textThrough(0, 0));
        same(1_400L, guessed.wordStartMs(0, 1));
        same(1f, guessed.wordProgress(0, 1, 1_800));
        same(3, guessed.wordCount(1));
        same("\u591C\u306B ", guessed.textThrough(1, 1));
        same(guessed.text(1), guessed.textThrough(1, 2));
        same(2_800L, guessed.wordStartMs(1, 2));
        same(false, guessed.hasWords(2));
        same(false, guessed.hasWords(3));
        same(guessed.wordStartMs(0, 1), guessed.estimated().wordStartMs(0, 1));
        // Real word times stay, only the crammed line is guessed
        same(true, crammed.estimated().hasWords(0));
        same(words.wordStartMs(2, 0), crammed.estimated().wordStartMs(2, 0));
        System.out.println("ok");
    }

    private static void same(Object expected, Object actual) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError("expected " + expected + " but got " + actual);
        }
    }
}
