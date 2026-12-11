package it.keybeeproject.keybee.feature.autocorrect;

import java.util.Arrays;

final class Lexicon {

    private static final char SPACE = ' ';
    private static final float SPLIT_COST = EngineWeights.ZIPF_SCALE_OFFSET + EngineWeights.DELETION_COST;

    private final ElisionRules elisionRules;
    private final LearnedWeights learnedWeights;
    private final CharacterModel characterModel;
    private final WordDictionary[] dictionaries;

    Lexicon(ElisionRules elisionRules, LearnedWeights learnedWeights, CharacterModel characterModel,
            WordDictionary... dictionaries) {
        this.elisionRules = elisionRules;
        this.learnedWeights = learnedWeights;
        this.characterModel = characterModel;
        this.dictionaries = dictionaries;
    }

    boolean isBuiltFrom(LearnedWeights weights, WordDictionary... sources) {
        if (weights != learnedWeights || sources.length != dictionaries.length) {
            return false;
        }
        for (int i = 0; i < sources.length; i++) {
            if (sources[i] != dictionaries[i]) {
                return false;
            }
        }
        return true;
    }

    WordDictionary[] getDictionaries() {
        return dictionaries;
    }

    float getLearnedWeight(String key) {
        return learnedWeights.get(key);
    }

    boolean isKnown(String key) {
        return !Float.isNaN(findDictionaryZipf(key));
    }

    float score(String key) {
        float zipf = findDictionaryZipf(key);
        return (Float.isNaN(zipf) ? characterModel.score(key) : zipf) + learnedWeights.get(key);
    }

    Form findBestVariant(String key) {
        String fold = WordForm.fold(key);
        Form best = null;
        for (WordDictionary dictionary : dictionaries) {
            for (WordDictionary.Entry entry : dictionary.getVariants(fold)) {
                if (!entry.getWord().equals(key)) {
                    best = keepBetter(best, entry.getWord(), entry.getZipf());
                }
            }
        }
        for (String form : elisionRules.expand(key)) {
            best = keepBetter(best, form,
                    findExactZipf(ElisionRules.getElidedWord(form)) - EngineWeights.ELISION_PENALTY);
        }
        return best;
    }

    Form choose(String key, Form variant) {
        float keyScore = score(key);
        if (variant != null && variant.getZipf() - keyScore >= EngineWeights.SAME_KEYS_MARGIN) {
            return variant;
        }
        if (isKnown(key)) {
            return new Form(key, keyScore);
        }
        return null;
    }

    Form resolve(String key) {
        return choose(key, findBestVariant(key));
    }

    Form findKnownSplit(String key) {
        int length = key.length();
        float[] scores = new float[length + 1];
        int[] starts = new int[length + 1];
        Form[] lastWords = new Form[length + 1];
        Arrays.fill(scores, Float.NEGATIVE_INFINITY);
        scores[0] = 0f;
        for (int end = 1; end <= length; end++) {
            for (int start = 0; start < end; start++) {
                if (scores[start] == Float.NEGATIVE_INFINITY) {
                    continue;
                }
                Form word = resolve(key.substring(start, end));
                if (word == null) {
                    continue;
                }
                float score = scores[start] + word.getZipf() - (start == 0 ? 0f : SPLIT_COST);
                if (score > scores[end]) {
                    scores[end] = score;
                    starts[end] = start;
                    lastWords[end] = word;
                }
            }
        }
        if (lastWords[length] == null) {
            return null;
        }
        StringBuilder text = new StringBuilder(lastWords[length].getWord());
        for (int end = starts[length]; end > 0; end = starts[end]) {
            text.insert(0, SPACE).insert(0, lastWords[end].getWord());
        }
        return new Form(text.toString(), scores[length]);
    }

    private float findDictionaryZipf(String key) {
        float zipf = findExactZipf(key);
        if (Float.isNaN(zipf) && elisionRules.isElidedForm(key)) {
            zipf = findExactZipf(ElisionRules.getElidedWord(key)) - EngineWeights.ELISION_PENALTY;
        }
        return zipf;
    }

    private float findExactZipf(String key) {
        float zipf = Float.NaN;
        for (WordDictionary dictionary : dictionaries) {
            WordDictionary.Entry entry = dictionary.find(key);
            if (entry != null && (Float.isNaN(zipf) || entry.getZipf() > zipf)) {
                zipf = entry.getZipf();
            }
        }
        return zipf;
    }

    private Form keepBetter(Form best, String word, float zipf) {
        if (Float.isNaN(zipf)) {
            return best;
        }
        float weightedZipf = zipf + learnedWeights.get(word);
        if (best != null && weightedZipf <= best.getZipf()) {
            return best;
        }
        return new Form(word, weightedZipf);
    }

    static final class Form {

        private final String word;
        private final float zipf;

        Form(String word, float zipf) {
            this.word = word;
            this.zipf = zipf;
        }

        String getWord() {
            return word;
        }

        float getZipf() {
            return zipf;
        }
    }
}
