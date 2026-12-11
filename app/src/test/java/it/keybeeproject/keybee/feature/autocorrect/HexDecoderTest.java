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

public class HexDecoderTest {

    private static final String DICTIONARY_DIRECTORY = "src/main/assets/dictionary/";
    private static final String ITALIAN_ELISIONS = "src/main/assets/elisions/it.txt";
    private static final String DATA_EXTENSION = ".txt";
    private static final String ITALIAN_SPACE_NEIGHBOURS = "ielato";
    private static final String ENGLISH_SPACE_NEIGHBOURS = "hoteas";
    private static final int SPACE_NEIGHBOUR_COUNT = 6;
    private static final long MAX_DECODE_MILLIS = 50;

    private static final KeyLayout ITALIAN_LAYOUT = HexKeyboard.layout(HexKeyboard.ITALIAN_KEYS);
    private static final KeyLayout ENGLISH_LAYOUT = HexKeyboard.layout(HexKeyboard.ENGLISH_KEYS);
    private static final Lexicon ITALIAN = createLexicon("it", readLines(ITALIAN_ELISIONS));
    private static final Lexicon ENGLISH = createLexicon("en", null);

    private static Lexicon createLexicon(String languageCode, List<String> elisionLines) {
        WordDictionary dictionary = WordDictionary.parse(readLines(DICTIONARY_DIRECTORY + languageCode + DATA_EXTENSION));
        ElisionRules elisions = elisionLines == null ? ElisionRules.empty() : ElisionRules.parse(elisionLines);
        return new Lexicon(elisions, new LearnedWeights(), CharacterModel.build(dictionary), dictionary);
    }

    private static List<String> readLines(String path) {
        try {
            return Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static TouchDecoder.Result decode(String typed, KeyLayout layout, Lexicon lexicon) {
        float[][] touches = HexKeyboard.touchesOn(layout, typed);
        return TouchDecoder.decode(typed, touches[0], touches[1], layout, lexicon);
    }

    private static String correctItalian(String typed) {
        return decode(typed, ITALIAN_LAYOUT, ITALIAN).getCorrection();
    }

    private static String correctEnglish(String typed) {
        return decode(typed, ENGLISH_LAYOUT, ENGLISH).getCorrection();
    }

    @Test
    public void findsSixLettersAroundSpace() {
        assertEquals(SPACE_NEIGHBOUR_COUNT, HexKeyboard.neighboursOfSpace(HexKeyboard.ITALIAN_KEYS).length());
        assertEquals(ITALIAN_SPACE_NEIGHBOURS, HexKeyboard.neighboursOfSpace(HexKeyboard.ITALIAN_KEYS));
        assertEquals(ENGLISH_SPACE_NEIGHBOURS, HexKeyboard.neighboursOfSpace(HexKeyboard.ENGLISH_KEYS));
    }

    @Test
    public void splitsOnEveryItalianLetterAroundSpace() {
        for (int i = 0; i < ITALIAN_SPACE_NEIGHBOURS.length(); i++) {
            assertEquals("ciao come", correctItalian("ciao" + ITALIAN_SPACE_NEIGHBOURS.charAt(i) + "come"));
        }
    }

    @Test
    public void splitsOnEveryEnglishLetterAroundSpace() {
        for (int i = 0; i < ENGLISH_SPACE_NEIGHBOURS.length(); i++) {
            assertEquals("hello there", correctEnglish("hello" + ENGLISH_SPACE_NEIGHBOURS.charAt(i) + "there"));
        }
    }

    @Test
    public void keepsTypedLettersSplitIntoKnownWords() {
        assertEquals("ciao come", correctItalian("ciaocome"));
        assertEquals("il non", correctItalian("ilnon"));
        assertEquals("ciao come stai", correctItalian("ciaocomestai"));
        assertEquals("perché non", correctItalian("perchenon"));
        assertEquals("l'amico di", correctItalian("lamicodi"));
        assertEquals("hello there", correctEnglish("hellothere"));
    }

    @Test
    public void prefersCorrectionOverUnlikelySplit() {
        assertEquals("perfettamente", correctItalian("perfetamente"));
    }

    @Test
    public void combinesSplitWithTypoAndAccent() {
        assertEquals("ciao come", correctItalian("ciaotcone"));
        assertEquals("perché non", correctItalian("perchetnon"));
    }

    @Test
    public void neverTouchesKnownWordsWithLettersAroundSpace() {
        assertNull(correctItalian("tutto"));
        assertNull(correctItalian("ancora"));
        assertNull(correctItalian("sale"));
        assertNull(correctItalian("letto"));
        assertNull(correctEnglish("those"));
        assertNull(correctEnglish("sales"));
        assertNull(correctEnglish("total"));
    }

    @Test
    public void removesExtraTaps() {
        assertEquals("multipli", correctItalian("multiplui"));
        assertEquals("incredibile", correctItalian("incredibbile"));
    }

    @Test
    public void restoresMissingTaps() {
        assertEquals("stamattina", correctItalian("stamatina"));
        assertEquals("perfettamente", correctItalian("perfetamente"));
        assertEquals("dobbiamo", correctItalian("dobbiao"));
        assertEquals("macchina", correctItalian("macchna"));
        assertEquals("telefono", correctItalian("telfono"));
        assertEquals("appuntamento", correctItalian("appuntameto"));
        assertEquals("multipli", correctItalian("multili"));
    }

    @Test
    public void correctsSeveralSubstitutions() {
        assertEquals("domani", correctItalian("domsni"));
        assertEquals("stamattina", correctItalian("stamattins"));
        assertEquals("keyboard", correctEnglish("keyboadr"));
    }

    @Test
    public void keepsSameKeysLevel() {
        assertEquals("perché", correctItalian("perche"));
        assertEquals("l'amico", correctItalian("lamico"));
        assertEquals("c'era", correctItalian("cera"));
        assertEquals("don't", correctEnglish("dont"));
    }

    @Test
    public void suggestsWithoutCorrectingAmbiguousTaps() {
        TouchDecoder.Result result = decode("ciaotcometstai", ITALIAN_LAYOUT, ITALIAN);
        assertNull(result.getCorrection());
        assertEquals("ciao come stai", result.getCandidates().get(0));
        assertTrue(result.getCandidates().contains("ciao come stati"));
    }

    @Test
    public void reusesSearchAcrossKeystrokesWithSameResult() {
        BeamDecoder shared = new BeamDecoder();
        String[] words = {"ciaotcometstai", "ciaocome", "perfetamente", "ciaz", "multiplui", "ilnon"};
        int[] lengths = {1, 2, 3, 4, 3, 2, 5, 6, 8, 14, 9, 12};
        for (String word : words) {
            float[][] touches = HexKeyboard.touchesOn(ITALIAN_LAYOUT, word);
            for (int length : lengths) {
                int taps = Math.min(length, word.length());
                String typed = word.substring(0, taps);
                float[] x = Arrays.copyOf(touches[0], taps);
                float[] y = Arrays.copyOf(touches[1], taps);
                TouchDecoder.Result expected = TouchDecoder.decode(typed, x, y, ITALIAN_LAYOUT, ITALIAN);
                TouchDecoder.Result actual = TouchDecoder.decode(typed, x, y, ITALIAN_LAYOUT, ITALIAN, shared);
                assertEquals(expected.getCandidates(), actual.getCandidates());
                assertEquals(expected.getCorrection(), actual.getCorrection());
            }
        }
    }

    @Test
    public void decodesWithinTimeBudget() {
        long start = System.nanoTime();
        correctItalian("ciaotcometstai");
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;
        assertTrue("decode took " + elapsedMillis + " ms", elapsedMillis < MAX_DECODE_MILLIS);
    }
}
