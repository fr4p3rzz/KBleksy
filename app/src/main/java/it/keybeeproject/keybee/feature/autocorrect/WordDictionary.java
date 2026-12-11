package it.keybeeproject.keybee.feature.autocorrect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class WordDictionary {

    private static final String FIELD_SEPARATOR = "\t";
    private static final int FIELD_COUNT = 2;
    private static final float ZIPF_SCALE = 100f;

    private final List<Entry> entries;
    private final KeyTrie trie;

    private WordDictionary(List<Entry> entries, KeyTrie trie) {
        this.entries = entries;
        this.trie = trie;
    }

    public static WordDictionary empty() {
        return build(new ArrayList<Entry>());
    }

    public static WordDictionary parse(List<String> lines) {
        List<Entry> entries = new ArrayList<>(lines.size());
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
            entries.add(new Entry(fields[0], zipf));
        }
        return build(entries);
    }

    public static WordDictionary fromWords(Collection<String> words, float zipf) {
        List<Entry> entries = new ArrayList<>(words.size());
        for (String word : words) {
            if (!word.isEmpty()) {
                entries.add(new Entry(word, zipf));
            }
        }
        return build(entries);
    }

    private static WordDictionary build(List<Entry> candidates) {
        Set<String> keys = new HashSet<>();
        List<FoldedEntry> foldedEntries = new ArrayList<>(candidates.size());
        for (Entry candidate : candidates) {
            if (keys.add(candidate.getWord())) {
                foldedEntries.add(new FoldedEntry(candidate));
            }
        }
        Collections.sort(foldedEntries, new Comparator<FoldedEntry>() {
            @Override
            public int compare(FoldedEntry first, FoldedEntry second) {
                return first.fold.compareTo(second.fold);
            }
        });
        Entry[] entries = new Entry[foldedEntries.size()];
        String[] folds = new String[entries.length];
        float[] zipfs = new float[entries.length];
        for (int i = 0; i < entries.length; i++) {
            entries[i] = foldedEntries.get(i).entry;
            folds[i] = foldedEntries.get(i).fold;
            zipfs[i] = entries[i].getZipf();
        }
        return new WordDictionary(Collections.unmodifiableList(Arrays.asList(entries)), KeyTrie.build(folds, zipfs));
    }

    public List<Entry> getAllEntries() {
        return entries;
    }

    public List<Entry> getVariants(String fold) {
        int node = trie.find(fold);
        if (node == KeyTrie.NONE || !trie.isTerminal(node)) {
            return Collections.emptyList();
        }
        return getTerminalEntries(node);
    }

    public Entry find(String key) {
        for (Entry entry : getVariants(WordForm.fold(key))) {
            if (entry.getWord().equals(key)) {
                return entry;
            }
        }
        return null;
    }

    public boolean contains(String word) {
        return find(WordForm.key(word)) != null;
    }

    public float getZipf(String word) {
        Entry entry = find(WordForm.key(word));
        if (entry == null) {
            return 0f;
        }
        return entry.getZipf();
    }

    KeyTrie getTrie() {
        return trie;
    }

    List<Entry> getTerminalEntries(int node) {
        return entries.subList(trie.getTerminalStart(node), trie.getTerminalEnd(node));
    }

    public static final class Entry {

        private final String word;
        private final float zipf;

        private Entry(String word, float zipf) {
            this.word = WordForm.key(word);
            this.zipf = zipf;
        }

        public String getWord() {
            return word;
        }

        public float getZipf() {
            return zipf;
        }
    }

    private static final class FoldedEntry {

        private final Entry entry;
        private final String fold;

        private FoldedEntry(Entry entry) {
            this.entry = entry;
            this.fold = WordForm.fold(entry.getWord());
        }
    }
}
