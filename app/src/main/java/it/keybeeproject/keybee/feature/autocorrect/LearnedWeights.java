package it.keybeeproject.keybee.feature.autocorrect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class LearnedWeights {

    public static final float MIN_WEIGHT = -3f;
    public static final float MAX_WEIGHT = 3f;
    public static final int MAX_ENTRIES = 2000;

    private final Map<String, Float> weights;

    public LearnedWeights() {
        this(new HashMap<String, Float>());
    }

    public LearnedWeights(Map<String, Float> weights) {
        this.weights = new HashMap<>();
        for (Map.Entry<String, Float> entry : weights.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                this.weights.put(entry.getKey().toLowerCase(Locale.ROOT), clamp(entry.getValue()));
            }
        }
    }

    public float get(String lowercaseWord) {
        Float weight = weights.get(lowercaseWord);
        if (weight == null) {
            return 0f;
        }
        return weight;
    }

    public float add(String word, float delta) {
        String key = word.toLowerCase(Locale.ROOT);
        float weight = clamp(get(key) + delta);
        weights.put(key, weight);
        prune();
        return weight;
    }

    public void set(String word, float weight) {
        weights.put(word.toLowerCase(Locale.ROOT), clamp(weight));
        prune();
    }

    public Map<String, Float> toMap() {
        return new HashMap<>(weights);
    }

    private void prune() {
        if (weights.size() <= MAX_ENTRIES) {
            return;
        }
        List<Map.Entry<String, Float>> entries = new ArrayList<>(weights.entrySet());
        Collections.sort(entries, new Comparator<Map.Entry<String, Float>>() {
            @Override
            public int compare(Map.Entry<String, Float> first, Map.Entry<String, Float> second) {
                return Float.compare(Math.abs(first.getValue()), Math.abs(second.getValue()));
            }
        });
        for (int i = 0; i < entries.size() - MAX_ENTRIES; i++) {
            weights.remove(entries.get(i).getKey());
        }
    }

    private static float clamp(float weight) {
        return Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, weight));
    }
}
