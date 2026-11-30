package it.keybeeproject.keybee.feature.autocorrect;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Map;

public final class KeyLayout {

    public static final int NO_KEY = -1;

    private final Map<Character, Integer> keyByLetter = new HashMap<>();
    private final float[] centerX;
    private final float[] centerY;
    private final float keyWidth;

    public KeyLayout(char[] letters, float[] centerX, float[] centerY, float keyWidth) {
        for (int i = 0; i < letters.length; i++) {
            keyByLetter.put(Character.toLowerCase(letters[i]), i);
        }
        this.centerX = centerX;
        this.centerY = centerY;
        this.keyWidth = keyWidth;
    }

    public int findKey(char letter) {
        char lowerLetter = Character.toLowerCase(letter);
        Integer key = keyByLetter.get(lowerLetter);
        if (key != null) {
            return key;
        }
        int baseKey = findBaseKey(lowerLetter);
        keyByLetter.put(lowerLetter, baseKey);
        return baseKey;
    }

    private int findBaseKey(char letter) {
        String decomposed = Normalizer.normalize(String.valueOf(letter), Normalizer.Form.NFD);
        if (decomposed.isEmpty() || decomposed.charAt(0) == letter) {
            return NO_KEY;
        }
        Integer baseKey = keyByLetter.get(decomposed.charAt(0));
        if (baseKey == null) {
            return NO_KEY;
        }
        return baseKey;
    }

    public float getCenterX(int key) {
        return centerX[key];
    }

    public float getCenterY(int key) {
        return centerY[key];
    }

    public float getKeyWidth() {
        return keyWidth;
    }
}
