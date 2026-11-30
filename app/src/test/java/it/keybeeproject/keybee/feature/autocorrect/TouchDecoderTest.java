package it.keybeeproject.keybee.feature.autocorrect;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class TouchDecoderTest {

    private static final String[] ROWS = {"qwertyuiop", "asdfghjkl", "zxcvbnm"};
    private static final float[] ROW_OFFSETS = {0f, 0.5f, 1.5f};
    private static final float KEY_WIDTH = 1f;
    private static final String ITALIAN_DICTIONARY = "src/main/assets/dictionary/it.txt";
    private static final long MAX_DECODE_MILLIS = 50;

    private static final KeyLayout LAYOUT = createLayout();
    private static final WordDictionary DICTIONARY = WordDictionary.parse(Arrays.asList(
            "ciao\t533",
            "perché\t618",
            "perche\t495",
            "e\t746",
            "è\t710",
            "casa\t560",
            "cosa\t620",
            "l'ho\t500",
            "lho\t268"));

    private static KeyLayout createLayout() {
        int keyCount = 0;
        for (String row : ROWS) {
            keyCount += row.length();
        }
        char[] letters = new char[keyCount];
        float[] centerX = new float[keyCount];
        float[] centerY = new float[keyCount];
        int key = 0;
        for (int row = 0; row < ROWS.length; row++) {
            for (int column = 0; column < ROWS[row].length(); column++) {
                letters[key] = ROWS[row].charAt(column);
                centerX[key] = ROW_OFFSETS[row] + column * KEY_WIDTH;
                centerY[key] = row * KEY_WIDTH;
                key++;
            }
        }
        return new KeyLayout(letters, centerX, centerY, KEY_WIDTH);
    }

    private static float[][] touchesOn(String letters) {
        float[][] touches = new float[2][letters.length()];
        for (int i = 0; i < letters.length(); i++) {
            int key = LAYOUT.findKey(letters.charAt(i));
            touches[0][i] = LAYOUT.getCenterX(key);
            touches[1][i] = LAYOUT.getCenterY(key);
        }
        return touches;
    }

    private static DecodeResult decodeCenters(String typed, WordDictionary dictionary) {
        float[][] touches = touchesOn(typed);
        return TouchDecoder.decode(typed, touches[0], touches[1], LAYOUT, dictionary);
    }

    @Test
    public void keepsExactKnownWord() {
        DecodeResult result = decodeCenters("ciao", DICTIONARY);
        assertNull(result.getCorrection());
        assertEquals("ciao", result.getCandidates().get(0));
    }

    @Test
    public void correctsNeighbourKey() {
        assertEquals("ciao", decodeCenters("ciap", DICTIONARY).getCorrection());
        assertEquals("ciao", decodeCenters("ciai", DICTIONARY).getCorrection());
    }

    @Test
    public void correctsTouchBetweenKeys() {
        float[][] touches = touchesOn("ciap");
        touches[0][3] -= 0.45f;
        assertEquals("ciao", TouchDecoder.decode("ciap", touches[0], touches[1], LAYOUT, DICTIONARY).getCorrection());
    }

    @Test
    public void ignoresTouchesFarFromEveryWord() {
        assertNull(decodeCenters("pppp", DICTIONARY).getCorrection());
    }

    @Test
    public void correctsSeveralNeighbourKeys() {
        assertEquals("cosa", decodeCenters("ciaz", DICTIONARY).getCorrection());
    }

    @Test
    public void restoresAccentByFrequency() {
        assertEquals("perché", decodeCenters("perche", DICTIONARY).getCorrection());
    }

    @Test
    public void keepsAmbiguousAccent() {
        assertNull(decodeCenters("e", DICTIONARY).getCorrection());
    }

    @Test
    public void restoresApostrophe() {
        assertEquals("l'ho", decodeCenters("lho", DICTIONARY).getCorrection());
    }

    @Test
    public void protectsKnownWordAgainstSmallGain() {
        assertNull(decodeCenters("casa", DICTIONARY).getCorrection());
    }

    @Test
    public void returnsRankedCandidates() {
        List<String> candidates = decodeCenters("cosa", DICTIONARY).getCandidates();
        assertEquals("cosa", candidates.get(0));
        assertTrue(candidates.contains("casa"));
    }

    @Test
    public void returnsEmptyWhenTouchesDoNotMatchWord() {
        float[][] touches = touchesOn("cia");
        DecodeResult result = TouchDecoder.decode("ciao", touches[0], touches[1], LAYOUT, DICTIONARY);
        assertTrue(result.getCandidates().isEmpty());
        assertNull(result.getCorrection());
    }

    @Test
    public void returnsEmptyForUnmappableWord() {
        float[][] touches = touchesOn("cia");
        assertTrue(TouchDecoder.decode("ci4", touches[0], touches[1], LAYOUT, DICTIONARY).getCandidates().isEmpty());
    }

    @Test
    public void decodesWithRealItalianDictionary() throws IOException {
        List<String> lines = Files.readAllLines(Paths.get(ITALIAN_DICTIONARY), StandardCharsets.UTF_8);
        WordDictionary dictionary = WordDictionary.parse(lines);
        assertEquals("ciao", decodeCenters("ciap", dictionary).getCorrection());
        assertEquals("perché", decodeCenters("perche", dictionary).getCorrection());
        assertEquals("più", decodeCenters("piu", dictionary).getCorrection());
        assertNull(decodeCenters("e", dictionary).getCorrection());
        assertNull(decodeCenters("ciao", dictionary).getCorrection());
        long start = System.nanoTime();
        decodeCenters("qualcosa", dictionary);
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;
        assertTrue("decode took " + elapsedMillis + " ms", elapsedMillis < MAX_DECODE_MILLIS);
    }
}
