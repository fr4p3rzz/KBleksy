package it.keybeeproject.keybee.feature.autocorrect;

import android.content.res.AssetManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CorrectionTable {

    private static final String FIELD_SEPARATOR = "\t";
    private static final int FIELD_COUNT = 2;

    private final Map<String, String> replacements;

    private CorrectionTable(Map<String, String> replacements) {
        this.replacements = replacements;
    }

    public static CorrectionTable empty() {
        return new CorrectionTable(Collections.<String, String>emptyMap());
    }

    public static CorrectionTable load(AssetManager assets, String path) {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(assets.open(path), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        } catch (IOException e) {
            return empty();
        }
        return parse(lines);
    }

    public static CorrectionTable parse(List<String> lines) {
        Map<String, String> replacements = new HashMap<>();
        for (String line : lines) {
            String[] fields = line.split(FIELD_SEPARATOR);
            if (fields.length != FIELD_COUNT) {
                continue;
            }
            String typed = fields[0].trim().toLowerCase(Locale.ROOT);
            String replacement = fields[1].trim();
            if (typed.isEmpty() || replacement.isEmpty()) {
                continue;
            }
            replacements.put(typed, replacement);
        }
        return new CorrectionTable(replacements);
    }

    public String find(String typedWord) {
        int wordStart = 0;
        int wordEnd = typedWord.length();
        while (wordStart < wordEnd && !Character.isLetter(typedWord.charAt(wordStart))) {
            wordStart++;
        }
        while (wordEnd > wordStart && !Character.isLetter(typedWord.charAt(wordEnd - 1))) {
            wordEnd--;
        }
        if (wordStart == wordEnd) {
            return null;
        }
        String word = typedWord.substring(wordStart, wordEnd);
        String replacement = replacements.get(word.toLowerCase(Locale.ROOT));
        if (replacement == null) {
            return null;
        }
        return typedWord.substring(0, wordStart) + matchCase(word, replacement) + typedWord.substring(wordEnd);
    }

    private static String matchCase(String word, String replacement) {
        if (word.length() > 1 && word.equals(word.toUpperCase(Locale.ROOT))) {
            return replacement.toUpperCase(Locale.ROOT);
        }
        if (Character.isUpperCase(word.charAt(0))) {
            return Character.toUpperCase(replacement.charAt(0)) + replacement.substring(1);
        }
        return replacement;
    }
}
