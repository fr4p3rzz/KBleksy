package it.keybeeproject.keybee.feature.autocorrect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class CharacterModel {

    private static final int START = 0;
    private static final int END = 1;
    private static final int UNSEEN = 2;
    private static final int FIRST_LETTER = 3;
    private static final int SYMBOL_BITS = 6;
    private static final int MAX_SYMBOLS = 1 << SYMBOL_BITS;
    private static final int LENGTH_SHIFT = 24;
    private static final int DIRECT_LOOKUP_SIZE = 0x0300;
    private static final int NOT_INDEXED = -1;
    private static final int DISCOUNT_SECOND_ORDER_FACTOR = 2;

    private final int order;
    private final int[] symbolByCommonLetter;
    private final Map<Character, Integer> symbolByRareLetter;
    private final IntFloatTable probabilities;
    private final IntFloatTable backoffs;
    private final float uniformProbability;
    private final float calibration;
    private final float maxZipf;

    private CharacterModel(int order, int[] symbolByCommonLetter, Map<Character, Integer> symbolByRareLetter,
                           IntFloatTable probabilities, IntFloatTable backoffs, float uniformProbability,
                           float calibration, float maxZipf) {
        this.order = order;
        this.symbolByCommonLetter = symbolByCommonLetter;
        this.symbolByRareLetter = symbolByRareLetter;
        this.probabilities = probabilities;
        this.backoffs = backoffs;
        this.uniformProbability = uniformProbability;
        this.calibration = calibration;
        this.maxZipf = maxZipf;
    }

    static CharacterModel build(WordDictionary dictionary) {
        int order = EngineWeights.CHARACTER_ORDER;
        List<WordDictionary.Entry> entries = dictionary.getAllEntries();
        float heldOutZipf = findHeldOutZipf(entries);
        List<WordDictionary.Entry> training = new ArrayList<>();
        List<WordDictionary.Entry> heldOut = new ArrayList<>();
        for (WordDictionary.Entry entry : entries) {
            if (entry.getZipf() > heldOutZipf) {
                training.add(entry);
            } else {
                heldOut.add(entry);
            }
        }
        CharacterModel heldOutModel = train(training, order, 0f, Float.POSITIVE_INFINITY);
        double deviation = 0d;
        for (WordDictionary.Entry entry : heldOut) {
            deviation += entry.getZipf() - heldOutModel.log10Probability(entry.getWord());
        }
        return train(entries, order, heldOut.isEmpty() ? 0f : (float) (deviation / heldOut.size()),
                heldOutZipf);
    }

    private static float findHeldOutZipf(List<WordDictionary.Entry> entries) {
        if (entries.isEmpty()) {
            return Float.NEGATIVE_INFINITY;
        }
        float[] zipfs = new float[entries.size()];
        for (int i = 0; i < zipfs.length; i++) {
            zipfs[i] = entries.get(i).getZipf();
        }
        Arrays.sort(zipfs);
        return zipfs[(int) (zipfs.length * EngineWeights.CHARACTER_HELD_OUT_FRACTION)];
    }

    private static CharacterModel train(List<WordDictionary.Entry> entries, int order, float calibration,
                                        float maxZipf) {
        int[] symbolByCommonLetter = new int[DIRECT_LOOKUP_SIZE];
        Arrays.fill(symbolByCommonLetter, NOT_INDEXED);
        Map<Character, Integer> symbolByRareLetter = new HashMap<>();
        int[][] sequences = new int[entries.size()][];
        int symbolCount = FIRST_LETTER;
        for (int i = 0; i < sequences.length; i++) {
            String fold = WordForm.fold(entries.get(i).getWord());
            for (int j = 0; j < fold.length(); j++) {
                char letter = fold.charAt(j);
                if (symbolCount < MAX_SYMBOLS
                        && findSymbol(symbolByCommonLetter, symbolByRareLetter, letter) == UNSEEN) {
                    storeSymbol(symbolByCommonLetter, symbolByRareLetter, letter, symbolCount);
                    symbolCount++;
                }
            }
            sequences[i] = toSymbols(fold, order, symbolByCommonLetter, symbolByRareLetter);
        }
        IntFloatTable[] counts = countHighestOrder(sequences, order);
        addContinuationCounts(counts, order);
        IntFloatTable probabilities = new IntFloatTable();
        IntFloatTable backoffs = new IntFloatTable();
        float uniformProbability = 1f / symbolCount;
        CharacterModel model = new CharacterModel(order, symbolByCommonLetter, symbolByRareLetter, probabilities,
                backoffs, uniformProbability, calibration, maxZipf);
        for (int length = 1; length <= order; length++) {
            model.smooth(counts[length], length);
        }
        return model;
    }

    float score(String word) {
        return Math.min(log10Probability(word) + calibration, maxZipf);
    }

    private float log10Probability(String word) {
        int[] symbols = toSymbols(WordForm.fold(word), order, symbolByCommonLetter, symbolByRareLetter);
        float log10Probability = 0f;
        for (int end = order; end <= symbols.length; end++) {
            log10Probability += (float) Math.log10(probability(symbols, end - order, order));
        }
        return log10Probability;
    }

    private float probability(int[] symbols, int start, int length) {
        if (length == 0) {
            return uniformProbability;
        }
        int key = encode(symbols, start, length);
        if (probabilities.contains(key)) {
            return probabilities.get(key);
        }
        int contextKey = encode(symbols, start, length - 1);
        float backoff = backoffs.contains(contextKey) ? backoffs.get(contextKey) : 1f;
        return backoff * probability(symbols, start + 1, length - 1);
    }

    private void smooth(IntFloatTable counts, int length) {
        IntFloatTable totals = new IntFloatTable();
        IntFloatTable types = new IntFloatTable();
        int singletons = 0;
        int doubletons = 0;
        for (int slot = 0; slot < counts.capacity(); slot++) {
            if (!counts.isUsed(slot)) {
                continue;
            }
            float count = counts.valueAt(slot);
            int contextKey = contextOf(counts.keyAt(slot), length);
            totals.add(contextKey, count);
            types.add(contextKey, 1f);
            if (count == 1f) {
                singletons++;
            } else if (count == 2f) {
                doubletons++;
            }
        }
        int denominator = singletons + DISCOUNT_SECOND_ORDER_FACTOR * doubletons;
        float discount = denominator == 0 ? 0f : (float) singletons / denominator;
        int[] symbols = new int[length];
        for (int slot = 0; slot < counts.capacity(); slot++) {
            if (!counts.isUsed(slot)) {
                continue;
            }
            int key = counts.keyAt(slot);
            int contextKey = contextOf(key, length);
            decode(key, symbols, length);
            float total = totals.get(contextKey);
            float lower = probability(symbols, 1, length - 1);
            float backoff = discount * types.get(contextKey) / total;
            probabilities.put(key, Math.max(counts.valueAt(slot) - discount, 0f) / total + backoff * lower);
            backoffs.put(contextKey, backoff);
        }
    }

    private static IntFloatTable[] countHighestOrder(int[][] sequences, int order) {
        IntFloatTable[] counts = new IntFloatTable[order + 1];
        for (int length = 1; length <= order; length++) {
            counts[length] = new IntFloatTable();
        }
        for (int[] symbols : sequences) {
            for (int end = order; end <= symbols.length; end++) {
                counts[order].add(encode(symbols, end - order, order), 1f);
            }
        }
        return counts;
    }

    private static void addContinuationCounts(IntFloatTable[] counts, int order) {
        int[] symbols = new int[order];
        for (int length = order; length > 1; length--) {
            for (int slot = 0; slot < counts[length].capacity(); slot++) {
                if (!counts[length].isUsed(slot)) {
                    continue;
                }
                decode(counts[length].keyAt(slot), symbols, length);
                counts[length - 1].add(encode(symbols, 1, length - 1), 1f);
            }
        }
    }

    private static int[] toSymbols(String fold, int order, int[] symbolByCommonLetter,
                                   Map<Character, Integer> symbolByRareLetter) {
        int[] symbols = new int[order - 1 + fold.length() + 1];
        Arrays.fill(symbols, 0, order - 1, START);
        for (int i = 0; i < fold.length(); i++) {
            symbols[order - 1 + i] = findSymbol(symbolByCommonLetter, symbolByRareLetter, fold.charAt(i));
        }
        symbols[symbols.length - 1] = END;
        return symbols;
    }

    private static int encode(int[] symbols, int start, int length) {
        int key = length << LENGTH_SHIFT;
        for (int i = 0; i < length; i++) {
            key |= symbols[start + i] << (SYMBOL_BITS * i);
        }
        return key;
    }

    private static void decode(int key, int[] symbols, int length) {
        for (int i = 0; i < length; i++) {
            symbols[i] = (key >>> (SYMBOL_BITS * i)) & (MAX_SYMBOLS - 1);
        }
    }

    private static int contextOf(int key, int length) {
        int contextSymbols = key & ((1 << (SYMBOL_BITS * (length - 1))) - 1);
        return ((length - 1) << LENGTH_SHIFT) | contextSymbols;
    }

    private static int findSymbol(int[] symbolByCommonLetter, Map<Character, Integer> symbolByRareLetter, char letter) {
        if (letter < DIRECT_LOOKUP_SIZE) {
            int symbol = symbolByCommonLetter[letter];
            return symbol == NOT_INDEXED ? UNSEEN : symbol;
        }
        Integer symbol = symbolByRareLetter.get(letter);
        return symbol == null ? UNSEEN : symbol;
    }

    private static void storeSymbol(int[] symbolByCommonLetter, Map<Character, Integer> symbolByRareLetter, char letter,
                                    int symbol) {
        if (letter < DIRECT_LOOKUP_SIZE) {
            symbolByCommonLetter[letter] = symbol;
            return;
        }
        symbolByRareLetter.put(letter, symbol);
    }
}
