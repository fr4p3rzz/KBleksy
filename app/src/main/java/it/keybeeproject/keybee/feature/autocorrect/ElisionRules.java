package it.keybeeproject.keybee.feature.autocorrect;

import android.content.res.AssetManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class ElisionRules {

    private static final String ELIDABLE_INITIALS = "aeiouh";

    private final List<String> prefixes;

    private ElisionRules(List<String> prefixes) {
        this.prefixes = prefixes;
    }

    public static ElisionRules empty() {
        return new ElisionRules(Collections.<String>emptyList());
    }

    public static ElisionRules load(AssetManager assets, String path) {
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

    public static ElisionRules parse(List<String> lines) {
        List<String> prefixes = new ArrayList<>();
        for (String line : lines) {
            String prefix = line.trim().toLowerCase(Locale.ROOT);
            if (prefix.length() < 2 || prefix.charAt(prefix.length() - 1) != WordDictionary.APOSTROPHE) {
                continue;
            }
            prefixes.add(prefix.substring(0, prefix.length() - 1));
        }
        return new ElisionRules(prefixes);
    }

    public List<String> expand(String typedWord) {
        List<String> forms = new ArrayList<>();
        if (typedWord.indexOf(WordDictionary.APOSTROPHE) >= 0) {
            return forms;
        }
        for (String prefix : prefixes) {
            if (typedWord.length() > prefix.length() && typedWord.startsWith(prefix)
                    && isElidable(typedWord.charAt(prefix.length()))) {
                forms.add(prefix + WordDictionary.APOSTROPHE + typedWord.substring(prefix.length()));
            }
        }
        return forms;
    }

    public static String getElidedWord(String form) {
        return form.substring(form.indexOf(WordDictionary.APOSTROPHE) + 1);
    }

    private static boolean isElidable(char initial) {
        String base = Normalizer.normalize(String.valueOf(initial), Normalizer.Form.NFD);
        return !base.isEmpty() && ELIDABLE_INITIALS.indexOf(base.charAt(0)) >= 0;
    }
}
