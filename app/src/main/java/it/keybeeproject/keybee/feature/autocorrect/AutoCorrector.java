package it.keybeeproject.keybee.feature.autocorrect;

import android.util.Log;
import android.view.inputmethod.InputConnection;
import android.view.textservice.SentenceSuggestionsInfo;
import android.view.textservice.SuggestionsInfo;
import android.view.textservice.TextInfo;

public final class AutoCorrector {

    private static final String TAG = AutoCorrector.class.getSimpleName();
    private static final int NO_COOKIE = 0;
    private static final int SEPARATOR_LENGTH = 1;

    private int requestSequence;
    private String requestedWord;
    private SpellCheckResult lastResult;
    private String revertibleOriginal;
    private String revertibleCorrection;

    public TextInfo createRequest(String word) {
        requestSequence++;
        requestedWord = word;
        return new TextInfo(word, NO_COOKIE, requestSequence);
    }

    public void onSentenceResults(SentenceSuggestionsInfo[] results) {
        if (results == null || results.length != 1 || results[0] == null) {
            return;
        }
        SentenceSuggestionsInfo sentenceSuggestionsInfo = results[0];
        if (sentenceSuggestionsInfo.getSuggestionsCount() != 1) {
            return;
        }
        SuggestionsInfo suggestionsInfo = sentenceSuggestionsInfo.getSuggestionsInfoAt(0);
        if (suggestionsInfo == null) {
            return;
        }
        Log.d(TAG, "requested=" + requestSequence + " '" + requestedWord + "' received=" + suggestionsInfo.getSequence()
                + " attributes=" + suggestionsInfo.getSuggestionsAttributes()
                + " top=" + (suggestionsInfo.getSuggestionsCount() > 0 ? suggestionsInfo.getSuggestionAt(0) : null));
        if (suggestionsInfo.getSequence() != requestSequence) {
            return;
        }
        lastResult = SpellCheckResult.from(requestedWord, suggestionsInfo);
    }

    public String correct(String typedWord) {
        clearRevert();
        if (lastResult == null) {
            return null;
        }
        String correction = lastResult.getCorrectionFor(typedWord);
        if (correction == null) {
            return null;
        }
        revertibleOriginal = typedWord;
        revertibleCorrection = correction;
        return correction;
    }

    public boolean revert(InputConnection inputConnection) {
        if (revertibleCorrection == null || inputConnection == null) {
            return false;
        }
        String original = revertibleOriginal;
        String correction = revertibleCorrection;
        clearRevert();
        int revertLength = correction.length() + SEPARATOR_LENGTH;
        CharSequence textBeforeCursor = inputConnection.getTextBeforeCursor(revertLength, 0);
        if (textBeforeCursor == null || textBeforeCursor.length() != revertLength
                || !textBeforeCursor.toString().startsWith(correction)) {
            return false;
        }
        inputConnection.beginBatchEdit();
        inputConnection.deleteSurroundingText(revertLength, 0);
        inputConnection.commitText(original, 1);
        inputConnection.endBatchEdit();
        return true;
    }

    public void clearRevert() {
        revertibleOriginal = null;
        revertibleCorrection = null;
    }
}
