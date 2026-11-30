package it.keybeeproject.keybee.feature.autocorrect;

import android.view.textservice.SuggestionsInfo;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class SpellCheckResultTest {

    private static final int TYPO = SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO;
    private static final int RECOMMENDED = SuggestionsInfo.RESULT_ATTR_HAS_RECOMMENDED_SUGGESTIONS;
    private static final int IN_DICTIONARY = SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY;

    @Test
    public void correctsTypoWithRecommendation() {
        SpellCheckResult result = new SpellCheckResult("ciaoo", TYPO | RECOMMENDED, "ciao");
        assertEquals("ciao", result.getCorrectionFor("ciaoo"));
    }

    @Test
    public void ignoresResultForDifferentWord() {
        SpellCheckResult result = new SpellCheckResult("cia", TYPO | RECOMMENDED, "ciao");
        assertNull(result.getCorrectionFor("ciaoo"));
    }

    @Test
    public void ignoresWordInDictionary() {
        SpellCheckResult result = new SpellCheckResult("casa", IN_DICTIONARY | TYPO | RECOMMENDED, "cassa");
        assertNull(result.getCorrectionFor("casa"));
    }

    @Test
    public void ignoresTypoWithoutRecommendation() {
        SpellCheckResult result = new SpellCheckResult("ciaoo", TYPO, "ciao");
        assertNull(result.getCorrectionFor("ciaoo"));
    }

    @Test
    public void ignoresRecommendationWithoutTypo() {
        SpellCheckResult result = new SpellCheckResult("ciaoo", RECOMMENDED, "ciao");
        assertNull(result.getCorrectionFor("ciaoo"));
    }

    @Test
    public void ignoresMissingSuggestion() {
        SpellCheckResult result = new SpellCheckResult("ciaoo", TYPO | RECOMMENDED, null);
        assertNull(result.getCorrectionFor("ciaoo"));
    }

    @Test
    public void ignoresSuggestionEqualToTypedWord() {
        SpellCheckResult result = new SpellCheckResult("ciaoo", TYPO | RECOMMENDED, "ciaoo");
        assertNull(result.getCorrectionFor("ciaoo"));
    }
}
