package it.keybeeproject.keybee.feature.autocorrect;

import android.content.Context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import it.keybeeproject.keybee.utility.PrefData;

public final class PersonalDictionary {

    public static final int MAX_WORD_LENGTH = 40;

    private static final String TYPOGRAPHIC_APOSTROPHE = "’";

    private PersonalDictionary() {
    }

    public static ArrayList<String> load(Context context, int languageLayout) {
        ArrayList<String> words = new ArrayList<>();
        String preferenceKey = getPreferenceKey(languageLayout);
        if (preferenceKey == null) {
            return words;
        }
        ArrayList<String> storedWords = PrefData.getArrayListPref(context, preferenceKey);
        if (storedWords == null) {
            return words;
        }
        for (String storedWord : storedWords) {
            String word = storedWord.toLowerCase(Locale.ROOT);
            if (!words.contains(word)) {
                words.add(word);
            }
        }
        Collections.sort(words);
        return words;
    }

    public static void save(Context context, int languageLayout, List<String> words) {
        String preferenceKey = getPreferenceKey(languageLayout);
        if (preferenceKey == null) {
            return;
        }
        PrefData.setArrayListPref(context, preferenceKey, new ArrayList<>(words));
    }

    public static boolean isPreferenceKey(String preferenceKey) {
        return preferenceKey != null && preferenceKey.startsWith(PrefData.KEY_PERSONAL_WORDS_PREFIX);
    }

    public static String normalize(String input) {
        if (input == null) {
            return null;
        }
        String word = input.trim().replace(TYPOGRAPHIC_APOSTROPHE, String.valueOf(WordDictionary.APOSTROPHE))
                .toLowerCase(Locale.ROOT);
        if (word.isEmpty() || word.length() > MAX_WORD_LENGTH) {
            return null;
        }
        boolean hasLetter = false;
        for (int i = 0; i < word.length(); i++) {
            char character = word.charAt(i);
            if (Character.isLetter(character)) {
                hasLetter = true;
            } else if (character != WordDictionary.APOSTROPHE) {
                return null;
            }
        }
        if (!hasLetter) {
            return null;
        }
        return word;
    }

    public static boolean containsIgnoreCase(List<String> words, String word) {
        for (String existing : words) {
            if (existing.equalsIgnoreCase(word)) {
                return true;
            }
        }
        return false;
    }

    private static String getPreferenceKey(int languageLayout) {
        String languageCode = LanguageCode.of(languageLayout);
        if (languageCode == null) {
            return null;
        }
        return PrefData.KEY_PERSONAL_WORDS_PREFIX + languageCode;
    }
}
