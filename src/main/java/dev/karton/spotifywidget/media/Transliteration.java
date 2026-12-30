package dev.karton.spotifywidget.media;

import com.ibm.icu.text.Transliterator;

import java.lang.Character.UnicodeScript;
import java.util.function.UnaryOperator;

/**
 * Spells lyrics in Latin letters, mostly with ICU, which comes with the game. The first use loads its
 * rules, so keep it off the render thread. No Minecraft classes here, so tools/TransliterationCheck.java can test it.
 */
public final class Transliteration {
    private static final Transliterator RUSSIAN = Transliterator.getInstance("Russian-Latin/BGN");
    private static final Transliterator UKRAINIAN = Transliterator.getInstance("Ukrainian-Latin/BGN");
    private static final Transliterator GREEK = Transliterator.getInstance("Greek-Latin/UNGEGN");
    private static final Transliterator REST = Transliterator.getInstance("Any-Latin; NFD; [:Mn:] Remove; NFC");

    // Korean letters in Unicode order
    private static final String[] INITIALS = "g kk n d tt r m b pp s ss - j jj ch k t p h".split(" ");
    private static final String[] VOWELS = "a ae ya yae eo e yeo ye o wa wae oe yo u wo we wi yu eu ui i".split(" ");
    /** Final consonants as they sound before another consonant or at the end of a word. */
    private static final String[] FINALS = "- k k k n n n t l k m l l l p l m p p t t ng t t k t p t".split(" ");
    /** Before a vowel: what stays, then what moves over to the next syllable. */
    private static final String[] LINKED = ("-:- -:g -:kk k:s -:n n:j -:n -:d -:r l:g l:m l:b l:s l:t l:p -:r -:m -:b p:s "
            + "-:s -:ss ng:- -:j -:ch -:k -:t -:p -:-").split(" ");
    private static final int FINAL_NH = 6;
    private static final int FINAL_LH = 15;
    private static final int FINAL_H = 27;

    private Transliteration() {
    }

    /** Spells the lines of this song. The whole text is needed to tell apart languages that share letters. */
    public static UnaryOperator<String> forSong(String song) {
        if (latin(song)) return line -> line;
        // Japanese is around half kana, while Chinese lyrics may borrow a stray の
        long kana = count(song, UnicodeScript.HIRAGANA) + count(song, UnicodeScript.KATAKANA);
        boolean japanese = kana * 5 > count(song, UnicodeScript.HAN);
        Transliterator cyrillic = song.matches("(?s).*[іїєґІЇЄҐ].*") ? UKRAINIAN : RUSSIAN;
        return line -> {
            if (latin(line)) return line;
            String text = korean(line);
            if (has(text, UnicodeScript.CYRILLIC)) {
                text = cyrillic.transliterate(text).replaceAll("\\bYA\\b", "Ya").replaceAll("[ʹʺ’”]", "");
            }
            if (has(text, UnicodeScript.GREEK)) text = GREEK.transliterate(text);
            // ICU would read kanji as Chinese
            return japanese ? Japanese.spell(text) : REST.transliterate(text);
        };
    }

    /** Revised Romanization, the way South Korea writes names. ICU goes letter by letter and misses how they join up. */
    private static String korean(String text) {
        StringBuilder out = new StringBuilder();
        String moved = null;
        for (int i = 0; i < text.length(); i++) {
            int code = text.charAt(i) - '가';
            if (code < 0 || code > '힣' - '가') {
                out.append(text.charAt(i));
                continue;
            }
            String initial = moved != null ? moved : INITIALS[code / 588];
            String vowel = VOWELS[code / 28 % 21];
            int last = code % 28;
            moved = null;

            String end = FINALS[last];
            int next = i + 1 < text.length() ? text.charAt(i + 1) - '가' : -1;
            if (last > 0 && next >= 0 && next <= '힣' - '가') {
                String following = INITIALS[next / 588];
                boolean breath = last == FINAL_H || last == FINAL_NH || last == FINAL_LH;
                if (following.equals("-")) {
                    String[] linked = LINKED[last].split(":");
                    end = linked[0];
                    moved = linked[1];
                    if (VOWELS[next / 28 % 21].equals("i")) {
                        if (moved.equals("d")) moved = "j";
                        else if (moved.equals("t")) moved = "ch";
                    }
                } else if (breath && "g d j s".contains(following)) {
                    if (last == FINAL_H) end = "-";
                    moved = switch (following) {
                        case "g" -> "k";
                        case "d" -> "t";
                        case "j" -> "ch";
                        default -> "s";
                    };
                } else if ("n m r".contains(following)) {
                    if (following.equals("r") && !end.equals("n") && !end.equals("l")) moved = "n";
                    if ((end.equals("n") && following.equals("r")) || (end.equals("l") && !following.equals("m"))) {
                        end = "l";
                        moved = "l";
                    }
                    end = switch (end) {
                        case "k" -> "ng";
                        case "t" -> "n";
                        case "p" -> "m";
                        default -> end;
                    };
                }
            }
            out.append(initial.equals("-") ? "" : initial).append(vowel).append(end.equals("-") ? "" : end);
        }
        return out.toString();
    }

    private static boolean latin(String text) {
        return text.codePoints().mapToObj(UnicodeScript::of).allMatch(script -> script == UnicodeScript.LATIN
                || script == UnicodeScript.COMMON || script == UnicodeScript.INHERITED);
    }

    private static boolean has(String text, UnicodeScript script) {
        return count(text, script) > 0;
    }

    private static long count(String text, UnicodeScript script) {
        return text.codePoints().filter(letter -> UnicodeScript.of(letter) == script).count();
    }
}
