package it.keybeeproject.keybee.feature.autocorrect;

import android.content.res.AssetManager;
import android.view.inputmethod.InputConnection;
import android.view.textservice.SentenceSuggestionsInfo;
import android.view.textservice.SuggestionsInfo;
import android.view.textservice.TextInfo;

import java.util.HashMap;
import java.util.Map;

import it.keybeeproject.keybee.utility.PrefData;

public final class AutoCorrector {

    private static final int NO_COOKIE = 0;
    private static final int SEPARATOR_LENGTH = 1;
    private static final String RULES_DIRECTORY = "autocorrect/";
    private static final String RULES_EXTENSION = ".txt";

    private final AssetManager assets;
    private final Map<Integer, CorrectionTable> correctionTables = new HashMap<>();
    private int requestSequence;
    private String requestedWord;
    private SpellCheckResult lastResult;
    private String revertibleOriginal;
    private String revertibleCorrection;

    public AutoCorrector(AssetManager assets) {
        this.assets = assets;
    }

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
        if (suggestionsInfo == null || suggestionsInfo.getSequence() != requestSequence) {
            return;
        }
        lastResult = SpellCheckResult.from(requestedWord, suggestionsInfo);
    }

    public String correct(String typedWord, int languageLayout) {
        clearRevert();
        String correction = findCorrection(typedWord, languageLayout);
        if (correction == null) {
            return null;
        }
        revertibleOriginal = typedWord;
        revertibleCorrection = correction;
        return correction;
    }

    private String findCorrection(String typedWord, int languageLayout) {
        String tableCorrection = getCorrectionTable(languageLayout).find(typedWord);
        if (tableCorrection != null) {
            return tableCorrection;
        }
        if (lastResult == null) {
            return null;
        }
        return lastResult.getCorrectionFor(typedWord);
    }

    private CorrectionTable getCorrectionTable(int languageLayout) {
        CorrectionTable correctionTable = correctionTables.get(languageLayout);
        if (correctionTable == null) {
            correctionTable = loadCorrectionTable(languageLayout);
            correctionTables.put(languageLayout, correctionTable);
        }
        return correctionTable;
    }

    private CorrectionTable loadCorrectionTable(int languageLayout) {
        String languageCode = getLanguageCode(languageLayout);
        if (languageCode == null) {
            return CorrectionTable.empty();
        }
        return CorrectionTable.load(assets, RULES_DIRECTORY + languageCode + RULES_EXTENSION);
    }

    private static String getLanguageCode(int languageLayout) {
        switch (languageLayout) {
            case PrefData.VAL_LAYOUT_ENGLISH:
                return "en";
            case PrefData.VAL_LAYOUT_ITALIAN:
                return "it";
            case PrefData.VAL_LAYOUT_SPANISH:
                return "es";
            case PrefData.VAL_LAYOUT_GERMAN:
                return "de";
            default:
                return null;
        }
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
