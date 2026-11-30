package it.keybeeproject.keybee.feature.autocorrect;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;

import it.keybeeproject.keybee.utility.PrefData;

public final class LearningStore {

    private static final Type WEIGHTS_TYPE = new TypeToken<HashMap<String, Float>>() {
    }.getType();

    private LearningStore() {
    }

    public static LearnedWeights load(Context context, int languageLayout) {
        String preferenceKey = getPreferenceKey(languageLayout);
        if (preferenceKey == null) {
            return new LearnedWeights();
        }
        String json = PrefData.getStringPrefs(context, preferenceKey, "");
        if (json.isEmpty()) {
            return new LearnedWeights();
        }
        try {
            Map<String, Float> weights = new Gson().fromJson(json, WEIGHTS_TYPE);
            if (weights == null) {
                return new LearnedWeights();
            }
            return new LearnedWeights(weights);
        } catch (JsonParseException e) {
            return new LearnedWeights();
        }
    }

    public static void save(Context context, int languageLayout, LearnedWeights weights) {
        String preferenceKey = getPreferenceKey(languageLayout);
        if (preferenceKey == null) {
            return;
        }
        PrefData.setStringPrefs(context, preferenceKey, new Gson().toJson(weights.toMap()));
    }

    public static void clear(Context context, int languageLayout) {
        String preferenceKey = getPreferenceKey(languageLayout);
        if (preferenceKey != null) {
            PrefData.remove(context, preferenceKey);
        }
    }

    public static void forget(Context context, int languageLayout, String word) {
        setWeight(context, languageLayout, word, LearnedWeights.MIN_WEIGHT);
    }

    public static void setWeight(Context context, int languageLayout, String word, float weight) {
        LearnedWeights weights = load(context, languageLayout);
        weights.set(word, weight);
        save(context, languageLayout, weights);
    }

    public static boolean isPreferenceKey(String preferenceKey) {
        return preferenceKey != null && preferenceKey.startsWith(PrefData.KEY_LEARNED_WEIGHTS_PREFIX);
    }

    private static String getPreferenceKey(int languageLayout) {
        String languageCode = LanguageCode.of(languageLayout);
        if (languageCode == null) {
            return null;
        }
        return PrefData.KEY_LEARNED_WEIGHTS_PREFIX + languageCode;
    }
}
