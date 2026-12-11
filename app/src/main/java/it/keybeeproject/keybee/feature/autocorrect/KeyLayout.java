package it.keybeeproject.keybee.feature.autocorrect;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public final class KeyLayout {

    public static final int NO_KEY = -1;

    private static final int UNRESOLVED = -2;
    private static final int DIRECT_LOOKUP_SIZE = 0x0300;

    private final int[] keyByCommonLetter = new int[DIRECT_LOOKUP_SIZE];
    private final Map<Character, Integer> keyByRareLetter = new HashMap<>();
    private final float[] centerX;
    private final float[] centerY;
    private final float keyWidth;
    private final float spaceX;
    private final float spaceY;

    public KeyLayout(char[] letters, float[] centerX, float[] centerY, float keyWidth) {
        this(letters, centerX, centerY, keyWidth, Float.NaN, Float.NaN);
    }

    public KeyLayout(char[] letters, float[] centerX, float[] centerY, float keyWidth, float spaceX, float spaceY) {
        Arrays.fill(keyByCommonLetter, UNRESOLVED);
        for (int i = 0; i < letters.length; i++) {
            store(Character.toLowerCase(letters[i]), i);
        }
        this.centerX = centerX;
        this.centerY = centerY;
        this.keyWidth = keyWidth;
        this.spaceX = spaceX;
        this.spaceY = spaceY;
    }

    public static boolean isTextKey(char keyCode) {
        return Character.isLowerCase(keyCode);
    }

    public int findKey(char letter) {
        char lowerLetter = Character.toLowerCase(letter);
        int key = lookup(lowerLetter);
        if (key != UNRESOLVED) {
            return key;
        }
        int baseKey = findBaseKey(lowerLetter);
        store(lowerLetter, baseKey);
        return baseKey;
    }

    public float getCenterX(int key) {
        return centerX[key];
    }

    public float getCenterY(int key) {
        return centerY[key];
    }

    public int getKeyCount() {
        return centerX.length;
    }

    public float getKeyWidth() {
        return keyWidth;
    }

    public boolean hasSpace() {
        return !Float.isNaN(spaceX) && !Float.isNaN(spaceY);
    }

    public float getSpaceX() {
        return spaceX;
    }

    public float getSpaceY() {
        return spaceY;
    }

    private int findBaseKey(char letter) {
        char baseLetter = WordForm.baseLetter(letter);
        if (baseLetter == letter) {
            return NO_KEY;
        }
        int baseKey = lookup(baseLetter);
        if (baseKey == UNRESOLVED) {
            return NO_KEY;
        }
        return baseKey;
    }

    private int lookup(char letter) {
        if (letter < DIRECT_LOOKUP_SIZE) {
            return keyByCommonLetter[letter];
        }
        Integer key = keyByRareLetter.get(letter);
        if (key == null) {
            return UNRESOLVED;
        }
        return key;
    }

    private void store(char letter, int key) {
        if (letter < DIRECT_LOOKUP_SIZE) {
            keyByCommonLetter[letter] = key;
            return;
        }
        keyByRareLetter.put(letter, key);
    }
}
