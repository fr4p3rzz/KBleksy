package it.keybeeproject.keybee.feature.autocorrect;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static org.junit.Assert.assertTrue;

public class DecoderQualityTest {

    private static final String ITALIAN_DICTIONARY = "src/main/assets/dictionary/it.txt";
    private static final String ITALIAN_ELISIONS = "src/main/assets/elisions/it.txt";
    private static final long SEED = 20261211L;
    private static final int SAMPLES_PER_CASE = 250;
    private static final int MAX_ATTEMPTS_PER_CASE = SAMPLES_PER_CASE * 20;
    private static final int LAST_TARGET_RANK = 30000;
    private static final int EXAMPLE_COUNT = 5;
    private static final int OUT_OF_VOCABULARY_RANK = 90000;
    private static final int MIN_TARGET_LENGTH = 2;
    private static final int MIN_SINGLE_TARGET_LENGTH = 4;
    private static final int MIN_OUT_OF_VOCABULARY_LENGTH = 5;
    private static final float TOUCH_NOISE = 0.2f;
    private static final float SPACE_MISS_DISTANCE = 0.6f;
    private static final float MIN_CORRECT_RATE = 0.35f;
    private static final float MAX_FALSE_CORRECTION_RATE = 0.15f;
    private static final float MIN_UTILITY = 0.45f;
    private static final String NEW_CASE = "neighbour";
    private static final float WRONG_CORRECTION_COST = 2f;
    private static final String[] ELISION_PREFIXES = {"l", "l", "l", "dell", "c", "un", "all", "nell", "d"};

    private final KeyLayout layout = HexKeyboard.layout(HexKeyboard.ITALIAN_KEYS);
    private final Random random = new Random(SEED);
    private final List<String> lines = readLines(ITALIAN_DICTIONARY);
    private final ElisionRules elisions = ElisionRules.parse(readLines(ITALIAN_ELISIONS));
    private final WordDictionary dictionary = WordDictionary.parse(lines);
    private final Lexicon lexicon = new Lexicon(elisions, new LearnedWeights(), CharacterModel.build(dictionary), dictionary);
    private final List<String> targets = new ArrayList<>();
    private final List<Double> cumulativeFrequencies = new ArrayList<>();
    private final boolean areTargetsCollected = collectTargets();
    private final List<Float> touchX = new ArrayList<>();
    private final List<Float> touchY = new ArrayList<>();
    private final StringBuilder typed = new StringBuilder();
    private float lastCorrectRate;
    private float lastWrongRate;

    private enum ErrorCase { SUBSTITUTION, EXTRA_TAP, MISSING_TAP, SPACE_HIT, SPACE_MISSING, SPACE_AND_LETTER, ELISION }

    @Test
    public void measuresCorrectionQuality() {
        System.out.println(String.format(Locale.ROOT, "QUALITY %-17s %7s %9s %7s %6s %6s", "case", "correct", "suggested",
                "wrong", "none", "ms"));
        float worstRate = 1f;
        float utility = 0f;
        for (ErrorCase errorCase : ErrorCase.values()) {
            worstRate = Math.min(worstRate, measure(errorCase));
            utility += lastCorrectRate - WRONG_CORRECTION_COST * lastWrongRate;
        }
        float falseCorrectionRate = measureOutOfVocabulary();
        utility = (utility - WRONG_CORRECTION_COST * falseCorrectionRate) / (ErrorCase.values().length + 1);
        System.out.println(String.format(Locale.ROOT, "QUALITY UTILITY %.3f", utility));
        assertTrue("utility " + utility, utility >= MIN_UTILITY);
        assertTrue("worst correct rate " + worstRate, worstRate >= MIN_CORRECT_RATE);
        assertTrue("false corrections " + falseCorrectionRate, falseCorrectionRate <= MAX_FALSE_CORRECTION_RATE);
    }

    private float measure(ErrorCase errorCase) {
        int samples = 0;
        int correct = 0;
        int suggested = 0;
        int wrong = 0;
        long nanos = 0;
        List<String> wrongExamples = new ArrayList<>();
        List<String> missedExamples = new ArrayList<>();
        for (int attempt = 0; attempt < MAX_ATTEMPTS_PER_CASE && samples < SAMPLES_PER_CASE; attempt++) {
            String expected = generate(errorCase);
            if (expected == null) {
                continue;
            }
            String typedWord = typed.toString();
            if (typedWord.equals(expected) || lexicon.isKnown(typedWord)) {
                continue;
            }
            samples++;
            long start = System.nanoTime();
            TouchDecoder.Result result = TouchDecoder.decode(typedWord, toArray(touchX), toArray(touchY), layout, lexicon);
            nanos += System.nanoTime() - start;
            if (expected.equals(result.getCorrection())) {
                correct++;
                continue;
            }
            String example = typedWord + "→" + result.getCorrection() + "(" + expected + ")";
            if (result.getCorrection() != null) {
                wrong++;
                addExample(wrongExamples, example);
            } else if (result.getCandidates().contains(expected)) {
                suggested++;
            } else {
                addExample(missedExamples, example);
            }
        }
        System.out.println(String.format(Locale.ROOT, "QUALITY %-17s %6.1f%% %8.1f%% %6.1f%% %5.1f%% %6.2f  %s", errorCase,
                percent(correct, samples), percent(suggested, samples), percent(wrong, samples),
                percent(samples - correct - suggested - wrong, samples), nanos / 1e6 / Math.max(samples, 1), "wrong " + wrongExamples + " missed " + missedExamples));
        lastCorrectRate = samples == 0 ? 0f : (float) correct / samples;
        lastWrongRate = samples == 0 ? 0f : (float) wrong / samples;
        return lastCorrectRate;
    }

    private float measureOutOfVocabulary() {
        WordDictionary known = WordDictionary.parse(lines.subList(0, OUT_OF_VOCABULARY_RANK));
        Lexicon reduced = new Lexicon(elisions, new LearnedWeights(), CharacterModel.build(known), known);
        int samples = 0;
        int corrected = 0;
        List<String> examples = new ArrayList<>();
        for (int rank = OUT_OF_VOCABULARY_RANK; rank < lines.size() && samples < SAMPLES_PER_CASE * 2; rank++) {
            String word = lines.get(rank).split("\t")[0];
            if (word.length() < MIN_OUT_OF_VOCABULARY_LENGTH || !isPlainTypable(word) || reduced.isKnown(word)) {
                continue;
            }
            samples++;
            float[][] touches = HexKeyboard.touchesOn(layout, word);
            String correction = TouchDecoder.decode(word, touches[0], touches[1], layout, reduced).getCorrection();
            if (correction != null) {
                corrected++;
                if (examples.size() < 8) {
                    examples.add(word + "→" + correction);
                }
            }
        }
        float rate = samples == 0 ? 0f : (float) corrected / samples;
        System.out.println(String.format(Locale.ROOT, "QUALITY %-17s false corrections %.1f%% of %d  %s", "OUT_OF_VOCABULARY",
                rate * 100f, samples, examples));
        return rate;
    }

    private String generate(ErrorCase errorCase) {
        clearTaps();
        String first = pickTarget(errorCase == ErrorCase.SUBSTITUTION || errorCase == ErrorCase.EXTRA_TAP
                || errorCase == ErrorCase.MISSING_TAP ? MIN_SINGLE_TARGET_LENGTH : MIN_TARGET_LENGTH);
        switch (errorCase) {
            case SUBSTITUTION:
                return tapWord(first, true) ? first : null;
            case EXTRA_TAP:
                return tapWordWithExtraTap(first) ? first : null;
            case MISSING_TAP:
                return tapWordWithMissingTap(first) ? first : null;
            case SPACE_HIT:
            case SPACE_MISSING:
            case SPACE_AND_LETTER:
                String second = pickTarget(MIN_TARGET_LENGTH);
                boolean isLetterTypo = errorCase == ErrorCase.SPACE_AND_LETTER;
                boolean isSpaceHit = errorCase == ErrorCase.SPACE_HIT || isLetterTypo && random.nextBoolean();
                if (!tapWord(first, isLetterTypo && random.nextBoolean())) {
                    return null;
                }
                if (isSpaceHit && !tapSpaceOnNeighbour()) {
                    return null;
                }
                if (!(isLetterTypo ? tapWordWithMissingTapOrNoise(second) : tapWord(second, false))) {
                    return null;
                }
                return first + " " + second;
            case ELISION:
                String prefix = ELISION_PREFIXES[random.nextInt(ELISION_PREFIXES.length)];
                if (!elisions.isElidedForm(prefix + WordForm.APOSTROPHE + first)) {
                    return null;
                }
                return tapWord(prefix + first, false) ? prefix + WordForm.APOSTROPHE + first : null;
            default:
                return null;
        }
    }

    private boolean tapWord(String word, boolean isNoisy) {
        for (int i = 0; i < word.length(); i++) {
            if (!tapLetter(word.charAt(i), isNoisy ? TOUCH_NOISE : 0f)) {
                return false;
            }
        }
        return true;
    }

    private boolean tapWordWithExtraTap(String word) {
        int extraBefore = 1 + random.nextInt(word.length() - 1);
        for (int i = 0; i < word.length(); i++) {
            if (i == extraBefore && !tapNeighbourOf(word.charAt(i))) {
                return false;
            }
            if (!tapLetter(word.charAt(i), TOUCH_NOISE)) {
                return false;
            }
        }
        return true;
    }

    private boolean tapWordWithMissingTap(String word) {
        int missing = 1 + random.nextInt(word.length() - 1);
        for (int i = 0; i < word.length(); i++) {
            if (i != missing && !tapLetter(word.charAt(i), TOUCH_NOISE)) {
                return false;
            }
        }
        return true;
    }

    private boolean tapWordWithMissingTapOrNoise(String word) {
        if (word.length() >= MIN_SINGLE_TARGET_LENGTH && random.nextBoolean()) {
            return tapWordWithMissingTap(word);
        }
        return tapWord(word, true);
    }

    private boolean tapLetter(char letter, float noise) {
        int key = layout.findKey(letter);
        float width = layout.getKeyWidth();
        return tapAt(layout.getCenterX(key) + (float) random.nextGaussian() * noise * width,
                layout.getCenterY(key) + (float) random.nextGaussian() * noise * width);
    }

    private boolean tapNeighbourOf(char letter) {
        int key = layout.findKey(letter);
        int neighbour = nearestOtherKey(layout.getCenterX(key), layout.getCenterY(key), key);
        return tapAt(layout.getCenterX(neighbour), layout.getCenterY(neighbour));
    }

    private boolean tapSpaceOnNeighbour() {
        double angle = random.nextDouble() * 2d * Math.PI;
        float distance = SPACE_MISS_DISTANCE * layout.getKeyWidth();
        return tapAt(layout.getSpaceX() + (float) Math.cos(angle) * distance,
                layout.getSpaceY() + (float) Math.sin(angle) * distance);
    }

    private boolean tapAt(float x, float y) {
        int key = nearestOtherKey(x, y, KeyLayout.NO_KEY);
        float keyDistance = squaredDistance(x, y, layout.getCenterX(key), layout.getCenterY(key));
        if (squaredDistance(x, y, layout.getSpaceX(), layout.getSpaceY()) < keyDistance) {
            return false;
        }
        typed.append(letterOf(key));
        touchX.add(x);
        touchY.add(y);
        return true;
    }

    private int nearestOtherKey(float x, float y, int excludedKey) {
        int nearest = KeyLayout.NO_KEY;
        float nearestDistance = Float.MAX_VALUE;
        for (int key = 0; key < layout.getKeyCount(); key++) {
            float distance = squaredDistance(x, y, layout.getCenterX(key), layout.getCenterY(key));
            if (key != excludedKey && distance < nearestDistance) {
                nearest = key;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private char letterOf(int key) {
        for (char letter = 'a'; letter <= 'z'; letter++) {
            if (layout.findKey(letter) == key) {
                return letter;
            }
        }
        throw new IllegalStateException(NEW_CASE);
    }

    private static void addExample(List<String> examples, String example) {
        if (examples.size() < EXAMPLE_COUNT) {
            examples.add(example);
        }
    }

    private String pickTarget(int minLength) {
        double total = cumulativeFrequencies.get(cumulativeFrequencies.size() - 1);
        while (true) {
            double point = random.nextDouble() * total;
            int low = 0;
            int high = cumulativeFrequencies.size() - 1;
            while (low < high) {
                int middle = (low + high) >>> 1;
                if (cumulativeFrequencies.get(middle) < point) {
                    low = middle + 1;
                } else {
                    high = middle;
                }
            }
            String target = targets.get(low);
            if (target.length() >= minLength) {
                return target;
            }
        }
    }

    private boolean collectTargets() {
        double cumulative = 0d;
        for (int rank = 0; rank < LAST_TARGET_RANK; rank++) {
            String[] fields = lines.get(rank).split("\t");
            String word = fields[0];
            Lexicon.Form resolved = lexicon.resolve(word);
            if (word.length() >= MIN_TARGET_LENGTH && isPlainTypable(word) && resolved != null
                    && resolved.getWord().equals(word)) {
                cumulative += Math.pow(10d, Integer.parseInt(fields[1]) / 100d);
                targets.add(word);
                cumulativeFrequencies.add(cumulative);
            }
        }
        return true;
    }

    private boolean isPlainTypable(String word) {
        for (int i = 0; i < word.length(); i++) {
            char letter = word.charAt(i);
            if (letter < 'a' || letter > 'z' || layout.findKey(letter) == KeyLayout.NO_KEY) {
                return false;
            }
        }
        return true;
    }

    private void clearTaps() {
        typed.setLength(0);
        touchX.clear();
        touchY.clear();
    }

    private static float squaredDistance(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    private static float[] toArray(List<Float> values) {
        float[] array = new float[values.size()];
        for (int i = 0; i < array.length; i++) {
            array[i] = values.get(i);
        }
        return array;
    }

    private static float percent(int count, int total) {
        return total == 0 ? 0f : count * 100f / total;
    }

    private static List<String> readLines(String path) {
        try {
            return Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
