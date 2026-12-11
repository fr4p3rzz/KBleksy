package it.keybeeproject.keybee.feature.autocorrect;

import java.util.Arrays;

final class IntFloatTable {

    private static final int EMPTY_KEY = Integer.MIN_VALUE;
    private static final int INITIAL_CAPACITY = 64;
    private static final int GROWTH_FACTOR = 2;
    private static final int MAX_LOAD_DIVISOR = 2;
    private static final int HASH_SPREAD_SHIFT = 16;
    private static final int HASH_MULTIPLIER = 0x9E3779B9;

    private int[] keys = createKeys(INITIAL_CAPACITY);
    private float[] values = new float[INITIAL_CAPACITY];
    private int size;

    boolean contains(int key) {
        return keys[locate(key)] == key;
    }

    float get(int key) {
        int slot = locate(key);
        return keys[slot] == key ? values[slot] : 0f;
    }

    void put(int key, float value) {
        int slot = claim(key);
        values[slot] = value;
    }

    void add(int key, float delta) {
        int slot = claim(key);
        values[slot] += delta;
    }

    int capacity() {
        return keys.length;
    }

    boolean isUsed(int slot) {
        return keys[slot] != EMPTY_KEY;
    }

    int keyAt(int slot) {
        return keys[slot];
    }

    float valueAt(int slot) {
        return values[slot];
    }

    private int claim(int key) {
        int slot = locate(key);
        if (keys[slot] == key) {
            return slot;
        }
        if ((size + 1) * MAX_LOAD_DIVISOR > keys.length) {
            grow();
            slot = locate(key);
        }
        keys[slot] = key;
        values[slot] = 0f;
        size++;
        return slot;
    }

    private int locate(int key) {
        int mask = keys.length - 1;
        int hash = key * HASH_MULTIPLIER;
        int slot = (hash ^ (hash >>> HASH_SPREAD_SHIFT)) & mask;
        while (keys[slot] != EMPTY_KEY && keys[slot] != key) {
            slot = (slot + 1) & mask;
        }
        return slot;
    }

    private void grow() {
        int[] oldKeys = keys;
        float[] oldValues = values;
        keys = createKeys(oldKeys.length * GROWTH_FACTOR);
        values = new float[keys.length];
        for (int slot = 0; slot < oldKeys.length; slot++) {
            if (oldKeys[slot] != EMPTY_KEY) {
                int target = locate(oldKeys[slot]);
                keys[target] = oldKeys[slot];
                values[target] = oldValues[slot];
            }
        }
    }

    private static int[] createKeys(int capacity) {
        int[] keys = new int[capacity];
        Arrays.fill(keys, EMPTY_KEY);
        return keys;
    }
}
