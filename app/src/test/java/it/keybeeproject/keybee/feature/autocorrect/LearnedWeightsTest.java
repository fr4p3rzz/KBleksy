package it.keybeeproject.keybee.feature.autocorrect;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LearnedWeightsTest {

    private static final float DELTA = 0.0001f;

    @Test
    public void accumulatesIgnoringCase() {
        LearnedWeights weights = new LearnedWeights();
        weights.add("Ciao", 0.5f);
        weights.add("CIAO", 0.5f);
        assertEquals(1f, weights.get("ciao"), DELTA);
    }

    @Test
    public void clampsWeights() {
        LearnedWeights weights = new LearnedWeights();
        weights.add("ciao", 100f);
        weights.add("cosa", -100f);
        assertEquals(LearnedWeights.MAX_WEIGHT, weights.get("ciao"), DELTA);
        assertEquals(LearnedWeights.MIN_WEIGHT, weights.get("cosa"), DELTA);
    }

    @Test
    public void returnsZeroForUnknownWord() {
        assertEquals(0f, new LearnedWeights().get("ciao"), DELTA);
    }

    @Test
    public void restoresFromMap() {
        Map<String, Float> stored = new HashMap<>();
        stored.put("Ciao", 1.2f);
        stored.put("cosa", 50f);
        LearnedWeights weights = new LearnedWeights(stored);
        assertEquals(1.2f, weights.get("ciao"), DELTA);
        assertEquals(LearnedWeights.MAX_WEIGHT, weights.get("cosa"), DELTA);
    }

    @Test
    public void prunesWeakestEntries() {
        LearnedWeights weights = new LearnedWeights();
        weights.add("forte", 2f);
        for (int i = 0; i < LearnedWeights.MAX_ENTRIES + 10; i++) {
            weights.add("parola" + i, 0.1f);
        }
        assertTrue(weights.toMap().size() <= LearnedWeights.MAX_ENTRIES);
        assertEquals(2f, weights.get("forte"), DELTA);
    }
}
