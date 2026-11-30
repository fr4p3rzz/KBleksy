package it.keybeeproject.keybee.feature.autocorrect;

import java.util.Locale;

public final class WordCase {

    private WordCase() {
    }

    public static String match(String typedWord, String replacement) {
        if (typedWord.isEmpty() || replacement.isEmpty()) {
            return replacement;
        }
        if (typedWord.length() > 1 && typedWord.equals(typedWord.toUpperCase(Locale.ROOT))
                && !typedWord.equals(typedWord.toLowerCase(Locale.ROOT))) {
            return replacement.toUpperCase(Locale.ROOT);
        }
        if (Character.isUpperCase(typedWord.charAt(0))) {
            return Character.toUpperCase(replacement.charAt(0)) + replacement.substring(1);
        }
        return replacement;
    }
}
