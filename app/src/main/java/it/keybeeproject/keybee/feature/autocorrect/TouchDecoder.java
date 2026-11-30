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
    private static final float ELISION_PENALTY = 1.3f;
    private static final float KNOWN_WORD_MARGIN = 3f;
    private static final float UNKNOWN_WORD_MARGIN = 0.5f;
    private static final int CANDIDATE_COUNT = 3;

    private TouchDecoder() {
    }

    public static DecodeResult decode(String typedWord, float[] touchX, float[] touchY, KeyLayout layout,
                                      ElisionRules elisionRules, LearnedWeights learnedWeights,
                                      WordDictionary... dictionaries) {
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
        boolean isTypedKnown = false;
        float typedZipf = UNKNOWN_WORD_ZIPF;
        for (WordDictionary dictionary : dictionaries) {
            if (dictionary.contains(typed)) {
                isTypedKnown = true;
                typedZipf = Math.max(typedZipf, dictionary.getZipf(typed));
            }
        }
        typedZipf += learnedWeights.get(typed);
        float typedSpatial = scoreTouches(typed, touchX, touchY, layout, distanceWeight);

        String[] bestWords = new String[CANDIDATE_COUNT];
        float[] bestScores = new float[CANDIDATE_COUNT];
        Arrays.fill(bestScores, Float.NEGATIVE_INFINITY);
        String sameKeysWord = null;
        float sameKeysZipf = Float.NEGATIVE_INFINITY;
        for (WordDictionary dictionary : dictionaries) {
            for (WordDictionary.Entry entry : dictionary.getEntries(tapCount)) {
                String word = entry.getWord();
                float zipf = entry.getZipf() + learnedWeights.get(word);
                float score = scoreTouches(word, touchX, touchY, layout, distanceWeight) + zipf;
                if (score > bestScores[CANDIDATE_COUNT - 1]) {
                    insertCandidate(bestWords, bestScores, word, score);
                }
                if (zipf > sameKeysZipf && !word.equalsIgnoreCase(typed) && hasKeys(word, typedKeys, layout)) {
                    sameKeysWord = word;
                    sameKeysZipf = zipf;
                }
            }
        }
        for (String form : elisionRules.expand(typed)) {
            float zipf = findZipf(ElisionRules.getElidedWord(form), dictionaries) - ELISION_PENALTY
                    + learnedWeights.get(form);
            if (Float.isNaN(zipf)) {
                continue;
            }
            if (typedSpatial + zipf > bestScores[CANDIDATE_COUNT - 1]) {
                insertCandidate(bestWords, bestScores, form, typedSpatial + zipf);
            }
            if (zipf > sameKeysZipf) {
                sameKeysWord = form;
                sameKeysZipf = zipf;
            }
        }

        String correction;
        String typedSpelling = findSpelling(typed, dictionaries);
        if (sameKeysWord != null && sameKeysZipf - typedZipf >= SAME_KEYS_MARGIN) {
            correction = sameKeysWord;
        } else if (typedWord.equals(typed) && typedSpelling != null && !typedSpelling.equals(typed)) {
            correction = typedSpelling;
        } else {
            correction = chooseNeighbourCorrection(typed, typedKeys, typedSpatial + typedZipf, isTypedKnown,
                    bestWords[0], bestScores[0], layout);
        }

        List<String> candidates = new ArrayList<>();
        if (correction != null) {
            candidates.add(correction);
        }
        for (String word : bestWords) {
            if (word != null && candidates.size() < CANDIDATE_COUNT && !word.equalsIgnoreCase(correction)) {
                candidates.add(word);
            }
        }
        return new DecodeResult(candidates, correction);
    }

    private static String chooseNeighbourCorrection(String typed, int[] typedKeys, float typedScore,
                                                    boolean isTypedKnown, String bestWord, float bestScore,
                                                    KeyLayout layout) {
        if (bestWord == null || bestWord.equalsIgnoreCase(typed) || hasKeys(bestWord, typedKeys, layout)) {
            return null;
        }
        float margin = isTypedKnown ? KNOWN_WORD_MARGIN : UNKNOWN_WORD_MARGIN;
        if (bestScore - typedScore < margin) {
            return null;
        }
        return bestWord;
    }

    private static String findSpelling(String word, WordDictionary[] dictionaries) {
        for (WordDictionary dictionary : dictionaries) {
            String spelling = dictionary.getSpelling(word);
            if (spelling != null) {
                return spelling;
            }
        }
        return null;
    }

    private static float findZipf(String word, WordDictionary[] dictionaries) {
        float zipf = Float.NaN;
        for (WordDictionary dictionary : dictionaries) {
            if (dictionary.contains(word) && (Float.isNaN(zipf) || dictionary.getZipf(word) > zipf)) {
                zipf = dictionary.getZipf(word);
            }
        }
        return zipf;
    }

    private static boolean hasKeys(String word, int[] keys, KeyLayout layout) {
        int tap = 0;
        for (int i = 0; i < word.length(); i++) {
            char letter = word.charAt(i);
            if (letter == WordDictionary.APOSTROPHE) {
                continue;
            }
            if (tap == keys.length || layout.findKey(letter) != keys[tap]) {
                return false;
            }
            tap++;
        }
        return tap == keys.length;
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
        int existing = indexOfIgnoreCase(bestWords, word);
        if (existing >= 0) {
            if (score <= bestScores[existing]) {
                return;
            }
            removeCandidate(bestWords, bestScores, existing);
        }
        int position = CANDIDATE_COUNT - 1;
        while (position > 0 && score > bestScores[position - 1]) {
            bestWords[position] = bestWords[position - 1];
            bestScores[position] = bestScores[position - 1];
            position--;
        }
        bestWords[position] = word;
        bestScores[position] = score;
    }

    private static int indexOfIgnoreCase(String[] words, String word) {
        for (int i = 0; i < words.length; i++) {
            if (word.equalsIgnoreCase(words[i])) {
                return i;
            }
        }
        return -1;
    }

    private static void removeCandidate(String[] bestWords, float[] bestScores, int index) {
        for (int i = index; i < CANDIDATE_COUNT - 1; i++) {
            bestWords[i] = bestWords[i + 1];
            bestScores[i] = bestScores[i + 1];
        }
        bestWords[CANDIDATE_COUNT - 1] = null;
        bestScores[CANDIDATE_COUNT - 1] = Float.NEGATIVE_INFINITY;
    }
}
