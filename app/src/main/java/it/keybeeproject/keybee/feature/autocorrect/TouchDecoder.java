package it.keybeeproject.keybee.feature.autocorrect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class TouchDecoder {

    private static final float TOUCH_SPREAD = 0.5f;
    private static final float LN_10 = (float) Math.log(10);
    private static final float UNKNOWN_WORD_ZIPF = 1f;
    private static final float SAME_KEYS_MARGIN = 1f;
    private static final float KNOWN_WORD_MARGIN = 3f;
    private static final float UNKNOWN_WORD_MARGIN = 0.5f;
    private static final int CANDIDATE_COUNT = 3;

    private TouchDecoder() {
    }

    public static DecodeResult decode(String typedWord, float[] touchX, float[] touchY,
                                      KeyLayout layout, WordDictionary dictionary) {
        String typed = typedWord.toLowerCase(Locale.ROOT);
        int tapCount = touchX.length;
        if (tapCount == 0 || touchY.length != tapCount || WordDictionary.countTaps(typed) != tapCount) {
            return DecodeResult.empty();
        }
        int[] typedKeys = findKeys(typed, layout, tapCount);
        if (typedKeys == null) {
            return DecodeResult.empty();
        }
        float spread = TOUCH_SPREAD * layout.getKeyWidth();
        float distanceWeight = 1f / (2f * spread * spread * LN_10);
        boolean isTypedKnown = dictionary.contains(typed);
        float typedScore = scoreTouches(typed, touchX, touchY, layout, distanceWeight)
                + (isTypedKnown ? dictionary.getZipf(typed) : UNKNOWN_WORD_ZIPF);

        String[] bestWords = new String[CANDIDATE_COUNT];
        float[] bestScores = new float[CANDIDATE_COUNT];
        Arrays.fill(bestScores, Float.NEGATIVE_INFINITY);
        for (WordDictionary.Entry entry : dictionary.getEntries(tapCount)) {
            float score = scoreTouches(entry.getWord(), touchX, touchY, layout, distanceWeight) + entry.getZipf();
            if (score > bestScores[CANDIDATE_COUNT - 1]) {
                insertCandidate(bestWords, bestScores, entry.getWord(), score);
            }
        }

        List<String> candidates = new ArrayList<>();
        for (String word : bestWords) {
            if (word != null) {
                candidates.add(word);
            }
        }
        return new DecodeResult(candidates, chooseCorrection(typed, typedKeys, typedScore, isTypedKnown,
                bestWords[0], bestScores[0], layout));
    }

    private static String chooseCorrection(String typed, int[] typedKeys, float typedScore, boolean isTypedKnown,
                                           String bestWord, float bestScore, KeyLayout layout) {
        if (bestWord == null || bestWord.equals(typed)) {
            return null;
        }
        float margin;
        if (Arrays.equals(typedKeys, findKeys(bestWord, layout, typedKeys.length))) {
            margin = SAME_KEYS_MARGIN;
        } else if (isTypedKnown) {
            margin = KNOWN_WORD_MARGIN;
        } else {
            margin = UNKNOWN_WORD_MARGIN;
        }
        if (bestScore - typedScore < margin) {
            return null;
        }
        return bestWord;
    }

    private static float scoreTouches(String word, float[] touchX, float[] touchY, KeyLayout layout,
                                      float distanceWeight) {
        float score = 0f;
        int tap = 0;
        for (int i = 0; i < word.length(); i++) {
            char letter = word.charAt(i);
            if (letter == WordDictionary.APOSTROPHE) {
                continue;
            }
            int key = layout.findKey(letter);
            if (key == KeyLayout.NO_KEY) {
                return Float.NEGATIVE_INFINITY;
            }
            float dx = touchX[tap] - layout.getCenterX(key);
            float dy = touchY[tap] - layout.getCenterY(key);
            score -= (dx * dx + dy * dy) * distanceWeight;
            tap++;
        }
        return score;
    }

    private static int[] findKeys(String word, KeyLayout layout, int tapCount) {
        int[] keys = new int[tapCount];
        int tap = 0;
        for (int i = 0; i < word.length(); i++) {
            char letter = word.charAt(i);
            if (letter == WordDictionary.APOSTROPHE) {
                continue;
            }
            int key = layout.findKey(letter);
            if (key == KeyLayout.NO_KEY || tap == tapCount) {
                return null;
            }
            keys[tap] = key;
            tap++;
        }
        if (tap != tapCount) {
            return null;
        }
        return keys;
    }

    private static void insertCandidate(String[] bestWords, float[] bestScores, String word, float score) {
        int position = CANDIDATE_COUNT - 1;
        while (position > 0 && score > bestScores[position - 1]) {
            bestWords[position] = bestWords[position - 1];
            bestScores[position] = bestScores[position - 1];
            position--;
        }
        bestWords[position] = word;
        bestScores[position] = score;
    }
}
