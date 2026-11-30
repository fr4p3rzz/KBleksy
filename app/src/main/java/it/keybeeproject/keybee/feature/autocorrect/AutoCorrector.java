package it.keybeeproject.keybee.feature.autocorrect;

import android.content.Context;
import android.view.inputmethod.InputConnection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import it.keybeeproject.keybee.view.ButtonHexagon;

public final class AutoCorrector {

    private static final int SEPARATOR_LENGTH = 1;
    private static final String ELISIONS_DIRECTORY = "elisions/";
    private static final String DICTIONARY_DIRECTORY = "dictionary/";
    private static final String DATA_EXTENSION = ".txt";
    private static final float HALF = 0.5f;
    private static final float PERSONAL_WORD_ZIPF = 6f;
    private static final float ACCEPT_WEIGHT = 0.3f;
    private static final float COMMIT_WEIGHT = 0.5f;
    private static final float PICK_WEIGHT = 1f;
    private static final float REVERT_WEIGHT = 1.5f;
    private static final float PROMOTION_WEIGHT = 1.5f;

    private final Context context;
    private final Map<Integer, WordDictionary> personalDictionaries = new HashMap<>();
    private final Map<Integer, ElisionRules> elisionRules = new HashMap<>();
    private final Map<Integer, LearnedWeights> learnedWeights = new HashMap<>();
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
    private int revertibleLayout;
    private String pendingWord;
    private float pendingWeight;
    private int pendingLayout;

    public AutoCorrector(Context context) {
        this.context = context;
    }

    public void setButtons(ButtonHexagon[] buttons) {
        this.buttons = buttons;
        invalidateKeyLayout();
    }

    public void invalidateKeyLayout() {
        keyLayout = null;
    }

    public void invalidatePersonalWords() {
        personalDictionaries.clear();
    }

    public void invalidateLearnedWeights() {
        learnedWeights.clear();
    }

    public void onTouchDown(ButtonHexagon button, float x, float y) {
        touchDownButton = button;
        touchDownX = x;
        touchDownY = y;
    }

    public void recordTouch(int position, ButtonHexagon button) {
        if (position == 0) {
            confirmPending();
        }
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
        confirmPending();
        String correction = findCorrection(typedWord, languageLayout);
        if (correction == null) {
            String word = toLearnableWord(typedWord);
            if (word != null && !isKnown(word, languageLayout)) {
                setPending(word, COMMIT_WEIGHT, languageLayout);
            }
            return null;
        }
        revertibleOriginal = typedWord;
        revertibleCorrection = correction;
        revertibleLayout = languageLayout;
        String correctedWord = toLearnableWord(correction);
        if (correctedWord != null) {
            setPending(correctedWord, ACCEPT_WEIGHT, languageLayout);
        }
        return correction;
    }

    public void onSuggestionPicked(String suggestion, int languageLayout) {
        clearRevert();
        pendingWord = null;
        String word = toLearnableWord(suggestion);
        if (word != null) {
            learn(languageLayout, word, PICK_WEIGHT);
        }
    }

    private void setPending(String word, float weight, int languageLayout) {
        pendingWord = word;
        pendingWeight = weight;
        pendingLayout = languageLayout;
    }

    private void confirmPending() {
        if (pendingWord == null) {
            return;
        }
        String word = pendingWord;
        pendingWord = null;
        learn(pendingLayout, word, pendingWeight);
    }

    private void learn(int languageLayout, String word, float delta) {
        LearnedWeights weights = getLearnedWeights(languageLayout);
        float weight = weights.add(word, delta);
        LearningStore.save(context, languageLayout, weights);
        if (weight >= PROMOTION_WEIGHT) {
            promote(languageLayout, word);
        }
    }

    private void promote(int languageLayout, String word) {
        WordDictionary dictionary = getDictionary(languageLayout);
        if (dictionary == null || dictionary.contains(word) || getPersonalDictionary(languageLayout).contains(word)) {
            return;
        }
        ArrayList<String> personalWords = PersonalDictionary.load(context, languageLayout);
        personalWords.add(word);
        PersonalDictionary.save(context, languageLayout, personalWords);
    }

    private boolean isKnown(String word, int languageLayout) {
        WordDictionary dictionary = getDictionary(languageLayout);
        return dictionary == null || dictionary.contains(word) || getPersonalDictionary(languageLayout).contains(word);
    }

    private static String toLearnableWord(String text) {
        return PersonalDictionary.normalize(text.substring(0, findWordEnd(text)));
    }

    private LearnedWeights getLearnedWeights(int languageLayout) {
        LearnedWeights weights = learnedWeights.get(languageLayout);
        if (weights == null) {
            weights = LearningStore.load(context, languageLayout);
            learnedWeights.put(languageLayout, weights);
        }
        return weights;
    }

    private String findCorrection(String typedWord, int languageLayout) {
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
        return TouchDecoder.decode(word, touches[0], touches[1], layout, getElisionRules(languageLayout),
                getLearnedWeights(languageLayout), dictionary, getPersonalDictionary(languageLayout));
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
        final String languageCode = LanguageCode.of(languageLayout);
        if (languageCode == null || !requestedDictionaries.add(languageLayout)) {
            return null;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                dictionaries.put(languageLayout,
                        WordDictionary.load(context.getAssets(), DICTIONARY_DIRECTORY + languageCode + DATA_EXTENSION));
            }
        }).start();
        return null;
    }

    private WordDictionary getPersonalDictionary(int languageLayout) {
        WordDictionary personalDictionary = personalDictionaries.get(languageLayout);
        if (personalDictionary == null) {
            personalDictionary = WordDictionary.fromWords(PersonalDictionary.load(context, languageLayout),
                    PERSONAL_WORD_ZIPF);
            personalDictionaries.put(languageLayout, personalDictionary);
        }
        return personalDictionary;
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

    private ElisionRules getElisionRules(int languageLayout) {
        ElisionRules rules = elisionRules.get(languageLayout);
        if (rules == null) {
            String languageCode = LanguageCode.of(languageLayout);
            rules = languageCode == null ? ElisionRules.empty()
                    : ElisionRules.load(context.getAssets(), ELISIONS_DIRECTORY + languageCode + DATA_EXTENSION);
            elisionRules.put(languageLayout, rules);
        }
        return rules;
    }

    public boolean revert(InputConnection inputConnection) {
        pendingWord = null;
        if (revertibleCorrection == null || inputConnection == null) {
            return false;
        }
        String original = revertibleOriginal;
        String correction = revertibleCorrection;
        int languageLayout = revertibleLayout;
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
        learnRevert(languageLayout, original, correction);
        return true;
    }

    private void learnRevert(int languageLayout, String original, String correction) {
        String correctedWord = toLearnableWord(correction);
        if (correctedWord != null) {
            learn(languageLayout, correctedWord, -REVERT_WEIGHT);
        }
        String originalWord = toLearnableWord(original);
        if (originalWord != null) {
            learn(languageLayout, originalWord, REVERT_WEIGHT);
        }
    }

    public void clearRevert() {
        revertibleOriginal = null;
        revertibleCorrection = null;
    }
}
