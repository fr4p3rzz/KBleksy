package it.keybeeproject.keybee.feature.autocorrect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class TouchDecoder {

    private static final float LN_10 = (float) Math.log(10);
    private static final int CANDIDATE_COUNT = 3;

    private TouchDecoder() {
    }

    static Result decode(String typedWord, float[] touchX, float[] touchY, KeyLayout layout, Lexicon lexicon) {
        return decode(typedWord, touchX, touchY, layout, lexicon, new BeamDecoder());
    }

    static Result decode(String typedWord, float[] touchX, float[] touchY, KeyLayout layout, Lexicon lexicon,
                         BeamDecoder beamDecoder) {
        String typed = WordForm.key(typedWord);
        int tapCount = touchX.length;
        int[] typedKeys = new int[tapCount];
        if (tapCount == 0 || touchY.length != tapCount || !findKeys(typed, layout, typedKeys)) {
            return Result.empty();
        }
        float spread = EngineWeights.TOUCH_SPREAD * layout.getKeyWidth();
        float distanceWeight = 1f / (2f * spread * spread * LN_10);
        float typedSpatial = scoreKeys(typedKeys, touchX, touchY, layout, distanceWeight);

        CandidateRanking ranking = new CandidateRanking();
        List<BeamDecoder.Hypothesis> hypotheses = beamDecoder.decode(touchX, touchY, layout, lexicon, distanceWeight);
        for (BeamDecoder.Hypothesis hypothesis : hypotheses) {
            ranking.offer(hypothesis.getText(), hypothesis.getScore());
        }
        Lexicon.Form variant = lexicon.findBestVariant(typed);
        if (variant != null) {
            ranking.offer(variant.getWord(), typedSpatial + variant.getZipf());
        }

        String correction;
        if (lexicon.isKnown(typed)) {
            correction = chooseSameKeysCorrection(typed, lexicon.choose(typed, variant));
        } else {
            float typedScore = typedSpatial + lexicon.score(typed);
            correction = chooseUnknownWordCorrection(typedScore, ranking, hypotheses,
                    variant == null ? null : new BeamDecoder.Hypothesis(variant.getWord(), typedSpatial + variant.getZipf()));
            correction = keepKnownSplit(lexicon.findKnownSplit(typed), typedSpatial, typedScore, ranking, correction);
        }
        return new Result(ranking.toCandidates(correction), correction);
    }

    private static String keepKnownSplit(Lexicon.Form split, float typedSpatial, float typedScore,
                                         CandidateRanking ranking, String correction) {
        if (split == null) {
            return correction;
        }
        float splitScore = typedSpatial + split.getZipf();
        if (splitScore - typedScore < EngineWeights.UNKNOWN_WORD_MARGIN) {
            return correction;
        }
        float bestScore = ranking.getBestScore();
        ranking.offer(split.getWord(), splitScore);
        if (correction != null && bestScore - splitScore >= EngineWeights.KNOWN_SPLIT_MARGIN) {
            return correction;
        }
        return split.getWord();
    }

    private static String chooseSameKeysCorrection(String typed, Lexicon.Form sameKeysForm) {
        if (sameKeysForm == null || sameKeysForm.getWord().equals(typed)) {
            return null;
        }
        return sameKeysForm.getWord();
    }

    private static String chooseUnknownWordCorrection(float typedScore, CandidateRanking ranking,
                                                      List<BeamDecoder.Hypothesis> hypotheses,
                                                      BeamDecoder.Hypothesis variant) {
        String bestWord = ranking.getBestWord();
        if (bestWord == null) {
            return null;
        }
        String bestFold = WordForm.fold(bestWord);
        float bestScore = ranking.getBestScore();
        double alternatives = relativeProbability(typedScore, bestScore);
        if (variant != null && !WordForm.fold(variant.getText()).equals(bestFold)) {
            alternatives += relativeProbability(variant.getScore(), bestScore);
        }
        for (BeamDecoder.Hypothesis hypothesis : hypotheses) {
            if (!WordForm.fold(hypothesis.getText()).equals(bestFold)) {
                alternatives += relativeProbability(hypothesis.getScore(), bestScore);
            }
        }
        if (-Math.log10(alternatives) < EngineWeights.UNKNOWN_WORD_MARGIN) {
            return null;
        }
        return bestWord;
    }

    private static double relativeProbability(float score, float referenceScore) {
        return Math.pow(10d, score - referenceScore);
    }

    private static boolean findKeys(String word, KeyLayout layout, int[] keys) {
        int tap = 0;
        for (int i = 0; i < word.length(); i++) {
            char letter = word.charAt(i);
            if (letter == WordForm.APOSTROPHE) {
                continue;
            }
            if (tap == keys.length) {
                return false;
            }
            int key = layout.findKey(letter);
            if (key == KeyLayout.NO_KEY) {
                return false;
            }
            keys[tap] = key;
            tap++;
        }
        return tap == keys.length;
    }

    private static float scoreKeys(int[] keys, float[] touchX, float[] touchY, KeyLayout layout,
                                   float distanceWeight) {
        float score = 0f;
        for (int tap = 0; tap < keys.length; tap++) {
            float dx = touchX[tap] - layout.getCenterX(keys[tap]);
            float dy = touchY[tap] - layout.getCenterY(keys[tap]);
            score -= (dx * dx + dy * dy) * distanceWeight;
        }
        return score;
    }

    private static final class CandidateRanking {

        private static final int NOT_FOUND = -1;

        private final String[] words = new String[CANDIDATE_COUNT];
        private final float[] scores = new float[CANDIDATE_COUNT];

        CandidateRanking() {
            Arrays.fill(scores, Float.NEGATIVE_INFINITY);
        }

        void offer(String word, float score) {
            if (score <= scores[CANDIDATE_COUNT - 1]) {
                return;
            }
            int existing = indexOf(word);
            if (existing != NOT_FOUND) {
                if (score <= scores[existing]) {
                    return;
                }
                remove(existing);
            }
            int position = CANDIDATE_COUNT - 1;
            while (position > 0 && score > scores[position - 1]) {
                words[position] = words[position - 1];
                scores[position] = scores[position - 1];
                position--;
            }
            words[position] = word;
            scores[position] = score;
        }

        String getBestWord() {
            return words[0];
        }

        float getBestScore() {
            return scores[0];
        }

        List<String> toCandidates(String first) {
            List<String> candidates = new ArrayList<>();
            if (first != null) {
                candidates.add(first);
            }
            for (String word : words) {
                if (word != null && candidates.size() < CANDIDATE_COUNT && !word.equals(first)) {
                    candidates.add(word);
                }
            }
            return candidates;
        }

        private int indexOf(String word) {
            for (int i = 0; i < CANDIDATE_COUNT; i++) {
                if (word.equals(words[i])) {
                    return i;
                }
            }
            return NOT_FOUND;
        }

        private void remove(int index) {
            for (int i = index; i < CANDIDATE_COUNT - 1; i++) {
                words[i] = words[i + 1];
                scores[i] = scores[i + 1];
            }
            words[CANDIDATE_COUNT - 1] = null;
            scores[CANDIDATE_COUNT - 1] = Float.NEGATIVE_INFINITY;
        }
    }

    public static final class Result {

        private static final Result EMPTY = new Result(Collections.<String>emptyList(), null);

        private final List<String> candidates;
        private final String correction;

        Result(List<String> candidates, String correction) {
            this.candidates = Collections.unmodifiableList(candidates);
            this.correction = correction;
        }

        public static Result empty() {
            return EMPTY;
        }

        public List<String> getCandidates() {
            return candidates;
        }

        public String getCorrection() {
            return correction;
        }
    }
}
