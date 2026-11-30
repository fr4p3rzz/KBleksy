package it.keybeeproject.keybee.feature.autocorrect;

import java.util.Collections;
import java.util.List;

public final class DecodeResult {

    private static final DecodeResult EMPTY = new DecodeResult(Collections.<String>emptyList(), null);

    private final List<String> candidates;
    private final String correction;

    public DecodeResult(List<String> candidates, String correction) {
        this.candidates = Collections.unmodifiableList(candidates);
        this.correction = correction;
    }

    public static DecodeResult empty() {
        return EMPTY;
    }

    public List<String> getCandidates() {
        return candidates;
    }

    public String getCorrection() {
        return correction;
    }
}
