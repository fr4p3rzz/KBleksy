package it.keybeeproject.keybee.feature.autocorrect;

import android.content.res.AssetManager;
import android.view.inputmethod.InputConnection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import it.keybeeproject.keybee.utility.PrefData;
import it.keybeeproject.keybee.view.ButtonHexagon;

public final class AutoCorrector {

    private static final int SEPARATOR_LENGTH = 1;
    private static final String RULES_DIRECTORY = "autocorrect/";
    private static final String DICTIONARY_DIRECTORY = "dictionary/";
    private static final String DATA_EXTENSION = ".txt";
    private static final float HALF = 0.5f;

    private final AssetManager assets;
    private final Map<Integer, CorrectionTable> correctionTables = new HashMap<>();
    private final Map<Integer, WordDictionary> dictionaries = new ConcurrentHashMap<>();
    private final Set<Integer> requestedDictionaries = new HashSet<>();
    private final TouchTrail touchTrail = new TouchTrail();
    private ButtonHexagon[] buttons;
    private KeyLayout keyLayout;
    private ButtonHexagon touchDownButton;
    private float touchDownX;
    private float touchDownY;
    private String revertibleOriginal;
    private String revertibleCorrection;

    public AutoCorrector(AssetManager assets) {
        this.assets = assets;
    }

    public void setButtons(ButtonHexagon[] buttons) {
        this.buttons = buttons;
        invalidateKeyLayout();
    }

    public void invalidateKeyLayout() {
        keyLayout = null;
    }

    public void onTouchDown(ButtonHexagon button, float x, float y) {
        touchDownButton = button;
        touchDownX = x;
        touchDownY = y;
    }

    public void recordTouch(int position, ButtonHexagon button) {
        if (button == touchDownButton) {
            touchTrail.record(position, touchDownX, touchDownY);
            touchDownButton = null;
            return;
        }
        touchTrail.record(position, getCenterX(button), getCenterY(button));
    }

    public ArrayList<String> suggest(String typedWord, int languageLayout) {
        ArrayList<String> suggestions = new ArrayList<>();
        int wordEnd = findWordEnd(typedWord);
        String word = typedWord.substring(0, wordEnd);
        String suffix = typedWord.substring(wordEnd);
        for (String candidate : decode(word, languageLayout).getCandidates()) {
            suggestions.add(WordCase.match(word, candidate) + suffix);
        }
        return suggestions;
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
        int wordEnd = findWordEnd(typedWord);
        String word = typedWord.substring(0, wordEnd);
        String decodedCorrection = decode(word, languageLayout).getCorrection();
        if (decodedCorrection == null) {
            return null;
        }
        return WordCase.match(word, decodedCorrection) + typedWord.substring(wordEnd);
    }

    private DecodeResult decode(String word, int languageLayout) {
        if (word.isEmpty()) {
            return DecodeResult.empty();
        }
        WordDictionary dictionary = getDictionary(languageLayout);
        KeyLayout layout = getKeyLayout();
        if (dictionary == null || layout == null) {
            return DecodeResult.empty();
        }
        float[][] touches = touchTrail.getTouches(word);
        if (touches == null) {
            return DecodeResult.empty();
        }
        return TouchDecoder.decode(word, touches[0], touches[1], layout, dictionary);
    }

    private static int findWordEnd(String typedWord) {
        int wordEnd = typedWord.length();
        while (wordEnd > 0 && !Character.isLetter(typedWord.charAt(wordEnd - 1))) {
            wordEnd--;
        }
        return wordEnd;
    }

    private WordDictionary getDictionary(final int languageLayout) {
        WordDictionary dictionary = dictionaries.get(languageLayout);
        if (dictionary != null) {
            return dictionary;
        }
        final String languageCode = getLanguageCode(languageLayout);
        if (languageCode == null || !requestedDictionaries.add(languageLayout)) {
            return null;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                dictionaries.put(languageLayout,
                        WordDictionary.load(assets, DICTIONARY_DIRECTORY + languageCode + DATA_EXTENSION));
            }
        }).start();
        return null;
    }

    private KeyLayout getKeyLayout() {
        if (keyLayout == null) {
            keyLayout = createKeyLayout();
        }
        return keyLayout;
    }

    private KeyLayout createKeyLayout() {
        if (buttons == null) {
            return null;
        }
        int letterCount = 0;
        for (ButtonHexagon button : buttons) {
            if (Character.isLetter(button.getKeyCode())) {
                letterCount++;
            }
        }
        char[] letters = new char[letterCount];
        float[] centerX = new float[letterCount];
        float[] centerY = new float[letterCount];
        float keyWidth = 0f;
        int key = 0;
        for (ButtonHexagon button : buttons) {
            if (!Character.isLetter(button.getKeyCode())) {
                continue;
            }
            letters[key] = button.getKeyCode();
            centerX[key] = getCenterX(button);
            centerY[key] = getCenterY(button);
            keyWidth = Math.max(keyWidth, button.getWidth());
            key++;
        }
        if (letterCount == 0 || keyWidth <= 0f) {
            return null;
        }
        return new KeyLayout(letters, centerX, centerY, keyWidth);
    }

    private static float getCenterX(ButtonHexagon button) {
        return button.getX() + button.getWidth() * HALF;
    }

    private static float getCenterY(ButtonHexagon button) {
        return button.getY() + button.getHeight() * HALF;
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
        return CorrectionTable.load(assets, RULES_DIRECTORY + languageCode + DATA_EXTENSION);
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
