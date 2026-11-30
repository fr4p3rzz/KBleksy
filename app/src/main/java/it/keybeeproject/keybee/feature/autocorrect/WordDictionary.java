package it.keybeeproject.keybee.feature.autocorrect;

import android.content.res.AssetManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class WordDictionary {

    public static final char APOSTROPHE = '\'';

    private static final String FIELD_SEPARATOR = "\t";
    private static final int FIELD_COUNT = 2;
    private static final float ZIPF_SCALE = 100f;

    private final Map<Integer, List<Entry>> entriesByTapCount;
    private final Map<String, Entry> entriesByWord;

    private WordDictionary(Map<Integer, List<Entry>> entriesByTapCount, Map<String, Entry> entriesByWord) {
        this.entriesByTapCount = entriesByTapCount;
        this.entriesByWord = entriesByWord;
    }

    public static WordDictionary empty() {
        return new WordDictionary(Collections.<Integer, List<Entry>>emptyMap(), Collections.<String, Entry>emptyMap());
    }

    public static WordDictionary load(AssetManager assets, String path) {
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

    public static WordDictionary parse(List<String> lines) {
        Map<Integer, List<Entry>> entriesByTapCount = new HashMap<>();
        Map<String, Entry> entriesByWord = new HashMap<>();
        for (String line : lines) {
            String[] fields = line.split(FIELD_SEPARATOR);
            if (fields.length != FIELD_COUNT || fields[0].isEmpty()) {
                continue;
            }
            float zipf;
            try {
                zipf = Integer.parseInt(fields[1].trim()) / ZIPF_SCALE;
            } catch (NumberFormatException e) {
                continue;
            }
            addEntry(entriesByTapCount, entriesByWord, fields[0], zipf);
        }
        return new WordDictionary(entriesByTapCount, entriesByWord);
    }

    public static WordDictionary fromWords(Collection<String> words, float zipf) {
        Map<Integer, List<Entry>> entriesByTapCount = new HashMap<>();
        Map<String, Entry> entriesByWord = new HashMap<>();
        for (String word : words) {
            if (!word.isEmpty()) {
                addEntry(entriesByTapCount, entriesByWord, word, zipf);
            }
        }
        return new WordDictionary(entriesByTapCount, entriesByWord);
    }

    private static void addEntry(Map<Integer, List<Entry>> entriesByTapCount, Map<String, Entry> entriesByWord,
                                 String word, float zipf) {
        String key = word.toLowerCase(Locale.ROOT);
        if (entriesByWord.containsKey(key)) {
            return;
        }
        Entry entry = new Entry(word, zipf);
        entriesByWord.put(key, entry);
        int tapCount = countTaps(word);
        List<Entry> entries = entriesByTapCount.get(tapCount);
        if (entries == null) {
            entries = new ArrayList<>();
            entriesByTapCount.put(tapCount, entries);
        }
        entries.add(entry);
    }

    public static int countTaps(String word) {
        int tapCount = 0;
        for (int i = 0; i < word.length(); i++) {
            if (word.charAt(i) != APOSTROPHE) {
                tapCount++;
            }
        }
        return tapCount;
    }

    public List<Entry> getEntries(int tapCount) {
        List<Entry> entries = entriesByTapCount.get(tapCount);
        if (entries == null) {
            return Collections.emptyList();
        }
        return entries;
    }

    public boolean contains(String word) {
        return entriesByWord.containsKey(word.toLowerCase(Locale.ROOT));
    }

    public float getZipf(String word) {
        Entry entry = entriesByWord.get(word.toLowerCase(Locale.ROOT));
        if (entry == null) {
            return 0f;
        }
        return entry.getZipf();
    }

    public String getSpelling(String word) {
        Entry entry = entriesByWord.get(word.toLowerCase(Locale.ROOT));
        if (entry == null) {
            return null;
        }
        return entry.getWord();
    }

    public static final class Entry {

        private final String word;
        private final float zipf;

        private Entry(String word, float zipf) {
            this.word = word;
            this.zipf = zipf;
        }

        public String getWord() {
            return word;
        }

        public float getZipf() {
            return zipf;
        }
    }
}
