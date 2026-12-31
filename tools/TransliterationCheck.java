import dev.karton.spotifywidget.media.Lyrics;
import dev.karton.spotifywidget.media.Transliteration;

/**
 * Self-check for the spelling in Latin letters. From the project root, with the icu4j jar of any game version:
 * javac -encoding UTF-8 -cp icu4j.jar -d build/lyrics-check src/main/java/dev/karton/spotifywidget/media/Lyrics.java
 *     src/main/java/dev/karton/spotifywidget/media/Transliteration.java
 *     src/main/java/dev/karton/spotifywidget/media/Japanese.java tools/TransliterationCheck.java
 * java -cp "icu4j.jar;build/lyrics-check;src/main/resources" TransliterationCheck
 */
public final class TransliterationCheck {
    public static void main(String[] args) {
        String[][] lines = {
                {"안녕하세요 사랑해", "annyeonghaseyo saranghae"},
                {"좋아 같이 독립", "joa gachi dongnip"},
                {"강남스타일", "gangnamseutail"},
                {"한잔의 여유를 아는", "hanjanui yeoyureul aneun"},
                {"보고 싶다 너의 꿈", "bogo sipda neoui kkum"},
                {"좋고 않다 없어 읽다", "joko anta eopseo ikda"},
                {"신라 설날 입니다 몰라", "silla seollal imnida molla"},
                {"oh 진짜 baby", "oh jinjja baby"},
                {"Я люблю тебя, ещё", "Ya lyublyu tebya, yeshche"},
                {"Україна їжак", "Ukrayina yizhak"},
                {"Σ'αγαπώ", "S'agapo"},
                {"你好 我爱你", "ni hao wo ai ni"},
                {"ありがとう", "arigatou"},
                {"どこか 消えた あのぬくもりを", "doko ka kieta ano nukumori wo"},
                {"追いかけ 続けて 見失う \"Restart!\"", "oikake tsuzukete miushinau \"Restart!\""},
                {"こんにちは。今日はいい天気ですね", "konnichiwa. kyou wa ii tenki desu ne"},
                {"僕らは「さよなら」を告げた", "bokura wa \"sayonara\" wo tsugeta"},
                {"君とDanceしよう コーヒー", "kimi to Dance shiyou koohii"},
                {"一人で二人を待ってる", "hitori de futari wo matteru"},
                {"二人だけの空 十二人", "futari dake no sora juuninin"},
                {"我々の本屋は時々", "wareware no hon'ya wa tokidoki"},
                {"昏い夜に失くした", "kurai yoru ni nakushita"},
                {"我爱你 你的の心", "wo ai ni ni deno xin"},
                {"Café déjà vu", "Café déjà vu"},
        };
        for (String[] line : lines) same(line[1], Transliteration.forSong(line[0]).apply(line[0]));

        String file = "- text: '좋아 사랑해'\n  start_ms: 1000\n  end_ms: 3000\n  words:\n"
                + "  - text: '좋아 '\n    start_ms: 1000\n  - text: '사랑해'\n    start_ms: 2000\n";
        Lyrics original = Lyrics.parseWords(file, 3000);
        Lyrics latin = original.spelled(Transliteration::forSong);
        same("좋아 사랑해", original.text(0));
        same("joa saranghae", latin.text(0));
        same("joa ", latin.textThrough(0, 0));
        same("joa saranghae", latin.textThrough(0, 1));
        same(1, latin.wordAt(0, 2_500));
        // The original stays available next to it, also with estimated words
        same(original, latin.original());
        Lyrics plain = Lyrics.parse("[00:01.00]좋아 사랑해", 3000).spelled(Transliteration::forSong).estimated();
        same("joa saranghae", plain.text(0));
        same("좋아 사랑해", plain.original().text(0));
        same("좋아 ", plain.original().textThrough(0, 0));
        System.out.println("ok");
    }

    private static void same(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("expected " + expected + " but got " + actual);
    }
}
