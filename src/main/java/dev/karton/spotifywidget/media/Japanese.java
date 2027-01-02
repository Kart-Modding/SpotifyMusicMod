package dev.karton.spotifywidget.media;

import com.ibm.icu.text.Transliterator;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.Character.UnicodeScript;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Reads Japanese out in Latin letters. How a kanji sounds depends on its word, so this splits a line into the
 * likeliest words of the IPADIC dictionary, the way MeCab does. tools/build_japanese.py makes the dictionary file.
 */
final class Japanese {
    private static final String RESOURCE = "/assets/spotifywidget/japanese.bin";
    private static final Transliterator KANA = Transliterator.getInstance("Katakana-Hiragana; Hiragana-Latin; NFD; [:Mn:] Remove; NFC");

    /** Same as in tools/build_japanese.py. */
    private static final int COST_STEP = 100;
    private static final int JOINS_PREVIOUS = 1;
    private static final int JOINS_NEXT = 2;
    private static final int NUMBER = 4;

    /** IPADIC's word type and costs for a noun it does not know. */
    private static final int UNKNOWN = 1285;
    private static final int UNKNOWN_COST = 11426;
    private static final int UNKNOWN_KATAKANA_COST = 9461;

    private static final int types;
    private static final byte[] joins;
    /** What it costs for one word type to follow another. */
    private static final byte[] follows;
    /** All words in order, back to back, and where each one starts. */
    private static final char[] letters;
    private static final int[] starts;
    private static final short[] type;
    private static final short[] cost;
    private static final String[] readings;

    static {
        try (InputStream raw = Japanese.class.getResourceAsStream(RESOURCE)) {
            if (raw == null) throw new IOException("Missing " + RESOURCE);
            DataInputStream in = new DataInputStream(new GZIPInputStream(raw, 1 << 16));
            types = in.readInt();
            int count = in.readInt();
            joins = in.readNBytes(types);
            follows = in.readNBytes(types * types);
            byte[] shared = in.readNBytes(count);
            type = shorts(in.readNBytes(count * 2));
            cost = shorts(in.readNBytes(count * 2));
            String[] endings = text(in, count);
            readings = text(in, count);

            starts = new int[count + 1];
            for (int i = 0; i < count; i++) starts[i + 1] = starts[i] + shared[i] + endings[i].length();
            letters = new char[starts[count]];
            for (int i = 0; i < count; i++) {
                if (shared[i] > 0) System.arraycopy(letters, starts[i - 1], letters, starts[i], shared[i]);
                endings[i].getChars(0, endings[i].length(), letters, starts[i] + shared[i]);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A word at some place in the text, with the cheapest way to get there. */
    private record Node(int start, int type, String reading, int total, Node previous) {
    }

    private Japanese() {
    }

    /** Spells the Japanese parts of a line. A kanji that is not in the dictionary stays as it is. */
    static String spell(String line) {
        String text = Normalizer.normalize(line, Normalizer.Form.NFKC);
        StringBuilder out = new StringBuilder();
        int end;
        for (int start = 0; start < text.length(); start = end) {
            boolean japanese = japanese(text.charAt(start));
            end = start + 1;
            while (end < text.length() && japanese(text.charAt(end)) == japanese) end++;
            String part = text.substring(start, end);
            if (japanese) {
                part = KANA.transliterate(read(part)).replace("dz", "z").replaceAll("n'(?![aiueoy])", "n");
            } else {
                part = part.replace("、", ", ").replace("。", ". ").replace('・', ' ')
                        .replaceAll("[「『]", " \"").replaceAll("[」』]", "\" ");
            }
            if (out.length() > 0 && Character.isLetterOrDigit(out.charAt(out.length() - 1))
                    && Character.isLetterOrDigit(part.charAt(0))) out.append(' ');
            out.append(part);
        }
        return out.toString().replaceAll(" +", " ").replaceAll(" (?=[,.!?)])", "").strip();
    }

    private static boolean japanese(char letter) {
        UnicodeScript script = UnicodeScript.of(letter);
        return script == UnicodeScript.HIRAGANA || script == UnicodeScript.KATAKANA || script == UnicodeScript.HAN || letter == 'ー';
    }

    /** The text in kana, with spaces between the words. */
    private static String read(String text) {
        List<List<Node>> endingAt = new ArrayList<>();
        for (int i = 0; i <= text.length(); i++) endingAt.add(new ArrayList<>());
        endingAt.get(0).add(new Node(0, 0, "", 0, null));
        for (int start = 0; start < text.length(); start++) {
            List<Node> before = endingAt.get(start);
            if (before.isEmpty()) continue;
            boolean known = false;
            int low = 0;
            int high = type.length;
            for (int length = 1; start + length <= text.length(); length++) {
                char letter = text.charAt(start + length - 1);
                low = firstWord(low, high, length - 1, letter);
                high = firstWord(low, high, length - 1, (char) (letter + 1));
                if (low == high) break;
                for (int i = low; i < high && starts[i + 1] - starts[i] == length; i++) {
                    String reading = readings[i].isEmpty() ? text.substring(start, start + length) : readings[i];
                    endingAt.get(start + length).add(follow(before, start, type[i], cost[i], reading));
                    known = true;
                }
            }
            int end = start;
            while (end < text.length() && katakana(text.charAt(end))) end++;
            if (end > start) endingAt.get(end).add(follow(before, start, UNKNOWN, UNKNOWN_KATAKANA_COST, text.substring(start, end)));
            else if (!known) endingAt.get(start + 1).add(follow(before, start, UNKNOWN, UNKNOWN_COST, text.substring(start, start + 1)));
        }

        List<Node> words = new ArrayList<>();
        for (Node word = follow(endingAt.get(text.length()), text.length(), 0, 0, "").previous; word.previous != null; word = word.previous) {
            words.add(0, word);
        }
        StringBuilder out = new StringBuilder();
        int last = 0;
        for (Node word : words) {
            int join = joins[word.type];
            String reading = word.reading;
            // Repeats the kanji before it
            boolean repeat = reading.equals("々") && word.previous.previous != null;
            if (repeat) reading = word.previous.reading;
            boolean joined = (join & JOINS_PREVIOUS) != 0 || (last & JOINS_NEXT) != 0 || (join & last & NUMBER) != 0
                    || repeat || "ーぁぃぅぇぉっゃゅょァィゥェォッャュョ".indexOf(reading.charAt(0)) >= 0
                    || (out.length() > 0 && "っッ".indexOf(out.charAt(out.length() - 1)) >= 0);
            if (out.length() > 0 && !joined) out.append(' ');
            out.append(reading);
            last = join;
        }
        return out.toString();
    }

    private static boolean katakana(char letter) {
        return UnicodeScript.of(letter) == UnicodeScript.KATAKANA || letter == 'ー';
    }

    private static Node follow(List<Node> before, int start, int type, int cost, String reading) {
        Node best = null;
        int bestTotal = Integer.MAX_VALUE;
        for (Node node : before) {
            int total = node.total + follows[node.type * types + type] * COST_STEP + cost;
            if (total < bestTotal) {
                best = node;
                bestTotal = total;
            }
        }
        return new Node(start, type, reading, bestTotal, best);
    }

    /** First word in the range whose letter at this index is not below the given one. */
    private static int firstWord(int low, int high, int index, char letter) {
        while (low < high) {
            int middle = (low + high) >>> 1;
            int at = starts[middle] + index;
            if (at >= starts[middle + 1] || letters[at] < letter) low = middle + 1;
            else high = middle;
        }
        return low;
    }

    private static short[] shorts(byte[] bytes) {
        short[] result = new short[bytes.length / 2];
        for (int i = 0; i < result.length; i++) result[i] = (short) (bytes[2 * i] << 8 | bytes[2 * i + 1] & 255);
        return result;
    }

    private static String[] text(DataInputStream in, int count) throws IOException {
        String[] lines = new String(in.readNBytes(in.readInt()), StandardCharsets.UTF_8).split("\n", -1);
        if (lines.length != count) throw new IOException("Damaged " + RESOURCE);
        // Many words share a reading
        Map<String, String> seen = new HashMap<>();
        for (int i = 0; i < count; i++) lines[i] = seen.computeIfAbsent(lines[i], line -> line);
        return lines;
    }
}
