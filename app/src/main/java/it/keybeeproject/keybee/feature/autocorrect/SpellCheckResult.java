package it.keybeeproject.keybee.feature.autocorrect;

import android.view.textservice.SuggestionsInfo;

public final class SpellCheckResult {

    private static final int TYPO_WITH_RECOMMENDATION = SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO
            | SuggestionsInfo.RESULT_ATTR_HAS_RECOMMENDED_SUGGESTIONS;

    private final String word;
    private final int attributes;
    private final String topSuggestion;

    public SpellCheckResult(String word, int attributes, String topSuggestion) {
        this.word = word;
        this.attributes = attributes;
        this.topSuggestion = topSuggestion;
    }

    public static SpellCheckResult from(String word, SuggestionsInfo suggestionsInfo) {
        String topSuggestion = suggestionsInfo.getSuggestionsCount() > 0 ? suggestionsInfo.getSuggestionAt(0) : null;
        return new SpellCheckResult(word, suggestionsInfo.getSuggestionsAttributes(), topSuggestion);
    }

    public String getCorrectionFor(String typedWord) {
        if (!word.equals(typedWord)) {
            return null;
        }
        if ((attributes & SuggestionsInfo.RESULT_ATTR_IN_THE_DICTIONARY) != 0) {
            return null;
        }
        if ((attributes & TYPO_WITH_RECOMMENDATION) != TYPO_WITH_RECOMMENDATION) {
            return null;
        }
        if (topSuggestion == null || topSuggestion.isEmpty() || topSuggestion.equals(typedWord)) {
            return null;
        }
        return topSuggestion;
    }
}
