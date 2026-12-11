package it.keybeeproject.keybee.feature.autocorrect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class BeamDecoder {

    private static final int NO_HISTORY = -1;
    private static final char SPACE = ' ';
    private static final int INITIAL_TAP_CAPACITY = 32;
    private static final int GROWTH_FACTOR = 2;

    private final List<TokenBuffer> expansions = new ArrayList<>();
    private final WordHistory history = new WordHistory();
    private KeyLayout layout;
    private Lexicon lexicon;
    private float distanceWeight;
    private WordDictionary[] dictionaries;
    private KeyTrie[] tries;
    private float[] keyScores;
    private float spaceScore;
    private float[] tapX = new float[INITIAL_TAP_CAPACITY];
    private float[] tapY = new float[INITIAL_TAP_CAPACITY];
    private int[] historySizes = new int[INITIAL_TAP_CAPACITY + 1];
    private int tapCount;
    private String completedWord;
    private float completedZipf;

    List<Hypothesis> decode(float[] touchX, float[] touchY, KeyLayout layout, Lexicon lexicon, float distanceWeight) {
        if (layout != this.layout || lexicon != this.lexicon || distanceWeight != this.distanceWeight) {
            start(layout, lexicon, distanceWeight);
        }
        int sharedTaps = countSharedTaps(touchX, touchY);
        history.truncate(historySizes[sharedTaps]);
        tapCount = sharedTaps;
        for (int tap = sharedTaps; tap < touchX.length; tap++) {
            advance(touchX[tap], touchY[tap]);
        }
        return collectHypotheses(expansions.get(tapCount));
    }

    private void start(KeyLayout layout, Lexicon lexicon, float distanceWeight) {
        this.layout = layout;
        this.lexicon = lexicon;
        this.distanceWeight = distanceWeight;
        dictionaries = lexicon.getDictionaries();
        tries = new KeyTrie[dictionaries.length];
        for (int trie = 0; trie < tries.length; trie++) {
            tries[trie] = dictionaries[trie].getTrie();
        }
        keyScores = new float[layout.getKeyCount()];
        spaceScore = Float.NEGATIVE_INFINITY;
        history.truncate(0);
        tapCount = 0;
        TokenBuffer roots = getExpansion(0);
        roots.clear();
        for (int trie = 0; trie < tries.length; trie++) {
            addToken(roots, trie, KeyTrie.ROOT, 0, NO_HISTORY, 0f);
        }
        expandWithoutTap(roots);
        historySizes[0] = history.size;
    }

    private int countSharedTaps(float[] touchX, float[] touchY) {
        int limit = Math.min(tapCount, touchX.length);
        int shared = 0;
        while (shared < limit && tapX[shared] == touchX[shared] && tapY[shared] == touchY[shared]) {
            shared++;
        }
        return shared;
    }

    private void advance(float x, float y) {
        ensureTapCapacity();
        tapX[tapCount] = x;
        tapY[tapCount] = y;
        scoreTap(x, y);
        TokenBuffer source = expansions.get(tapCount);
        TokenBuffer target = getExpansion(tapCount + 1);
        target.clear();
        for (int token = 0; token < source.size; token++) {
            consumeTap(source, target, token);
        }
        target.prune(EngineWeights.BEAM_WIDTH);
        expandWithoutTap(target);
        tapCount++;
        historySizes[tapCount] = history.size;
    }

    private void scoreTap(float x, float y) {
        for (int key = 0; key < keyScores.length; key++) {
            keyScores[key] = -squaredDistance(x, y, layout.getCenterX(key), layout.getCenterY(key)) * distanceWeight;
        }
        if (layout.hasSpace()) {
            spaceScore = -squaredDistance(x, y, layout.getSpaceX(), layout.getSpaceY()) * distanceWeight;
        }
    }

    private TokenBuffer getExpansion(int index) {
        while (expansions.size() <= index) {
            expansions.add(new TokenBuffer());
        }
        return expansions.get(index);
    }

    private void ensureTapCapacity() {
        if (tapCount < tapX.length) {
            return;
        }
        int capacity = tapX.length * GROWTH_FACTOR;
        tapX = Arrays.copyOf(tapX, capacity);
        tapY = Arrays.copyOf(tapY, capacity);
        historySizes = Arrays.copyOf(historySizes, capacity + 1);
    }

    private void expandWithoutTap(TokenBuffer buffer) {
        for (int level = 0; level < EngineWeights.MAX_EDITS; level++) {
            int size = buffer.size;
            for (int token = 0; token < size; token++) {
                addDeletions(buffer, token);
            }
            buffer.prune(EngineWeights.BEAM_WIDTH);
        }
        if (!layout.hasSpace()) {
            return;
        }
        int size = buffer.size;
        for (int token = 0; token < size; token++) {
            startNextWord(buffer, buffer, token, -EngineWeights.DELETION_COST);
        }
        buffer.prune(EngineWeights.BEAM_WIDTH);
    }

    private void addDeletions(TokenBuffer buffer, int token) {
        int trie = buffer.tries[token];
        int node = buffer.nodes[token];
        if (node == KeyTrie.ROOT || buffer.edits[token] >= EngineWeights.MAX_EDITS) {
            return;
        }
        float score = buffer.scores[token] - EngineWeights.DELETION_COST;
        for (int child = tries[trie].getFirstChild(node); child != KeyTrie.NONE;
             child = tries[trie].getNextSibling(child)) {
            addToken(buffer, trie, child, buffer.edits[token] + 1, buffer.histories[token], score);
        }
    }

    private void consumeTap(TokenBuffer source, TokenBuffer target, int token) {
        int trie = source.tries[token];
        int node = source.nodes[token];
        int edits = source.edits[token];
        int historyIndex = source.histories[token];
        float score = source.scores[token];
        for (int child = tries[trie].getFirstChild(node); child != KeyTrie.NONE;
             child = tries[trie].getNextSibling(child)) {
            int key = layout.findKey(tries[trie].getLabel(child));
            if (key != KeyLayout.NO_KEY) {
                addToken(target, trie, child, edits, historyIndex, score + keyScores[key]);
            }
        }
        if (edits < EngineWeights.MAX_EDITS) {
            addToken(target, trie, node, edits + 1, historyIndex, score - EngineWeights.INSERTION_COST);
        }
        if (layout.hasSpace()) {
            startNextWord(source, target, token, spaceScore);
        }
    }

    private void startNextWord(TokenBuffer source, TokenBuffer target, int token, float separatorScore) {
        int trie = source.tries[token];
        int node = source.nodes[token];
        if (!tries[trie].isTerminal(node)) {
            return;
        }
        complete(trie, node);
        int separated = history.add(completedWord, source.histories[token]);
        float score = source.scores[token] + completedZipf - EngineWeights.ZIPF_SCALE_OFFSET + separatorScore;
        for (int nextTrie = 0; nextTrie < tries.length; nextTrie++) {
            addToken(target, nextTrie, KeyTrie.ROOT, 0, separated, score);
        }
    }

    private void complete(int trie, int node) {
        completedWord = null;
        completedZipf = Float.NEGATIVE_INFINITY;
        for (WordDictionary.Entry entry : dictionaries[trie].getTerminalEntries(node)) {
            float zipf = entry.getZipf() + lexicon.getLearnedWeight(entry.getWord());
            if (zipf > completedZipf) {
                completedWord = entry.getWord();
                completedZipf = zipf;
            }
        }
    }

    private List<Hypothesis> collectHypotheses(TokenBuffer buffer) {
        Map<String, Float> scoresByText = new HashMap<>();
        for (int token = 0; token < buffer.size; token++) {
            int trie = buffer.tries[token];
            int node = buffer.nodes[token];
            if (!tries[trie].isTerminal(node)) {
                continue;
            }
            complete(trie, node);
            String text = history.join(buffer.histories[token]) + completedWord;
            float score = buffer.scores[token] + completedZipf;
            Float known = scoresByText.get(text);
            if (known == null || score > known) {
                scoresByText.put(text, score);
            }
        }
        List<Hypothesis> hypotheses = new ArrayList<>(scoresByText.size());
        for (Map.Entry<String, Float> entry : scoresByText.entrySet()) {
            hypotheses.add(new Hypothesis(entry.getKey(), entry.getValue()));
        }
        Collections.sort(hypotheses, new Comparator<Hypothesis>() {
            @Override
            public int compare(Hypothesis first, Hypothesis second) {
                return Float.compare(second.score, first.score);
            }
        });
        return hypotheses;
    }

    private void addToken(TokenBuffer buffer, int trie, int node, int edits, int historyIndex, float score) {
        buffer.add(trie, node, edits, historyIndex, score, score + tries[trie].getBestZipf(node));
    }

    private static float squaredDistance(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2;
        float dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    static final class Hypothesis {

        private final String text;
        private final float score;

        Hypothesis(String text, float score) {
            this.text = text;
            this.score = score;
        }

        String getText() {
            return text;
        }

        float getScore() {
            return score;
        }
    }

    private static final class WordHistory {

        private static final int INITIAL_CAPACITY = 64;
        private static final int GROWTH_FACTOR = 2;

        private String[] words = new String[INITIAL_CAPACITY];
        private int[] previous = new int[INITIAL_CAPACITY];
        private int size;

        int add(String word, int previousIndex) {
            if (size == words.length) {
                int capacity = words.length * GROWTH_FACTOR;
                words = Arrays.copyOf(words, capacity);
                previous = Arrays.copyOf(previous, capacity);
            }
            words[size] = word;
            previous[size] = previousIndex;
            size++;
            return size - 1;
        }

        void truncate(int newSize) {
            Arrays.fill(words, newSize, size, null);
            size = newSize;
        }

        String join(int index) {
            StringBuilder text = new StringBuilder();
            for (int entry = index; entry != NO_HISTORY; entry = previous[entry]) {
                text.insert(0, SPACE).insert(0, words[entry]);
            }
            return text.toString();
        }
    }

    private static final class TokenBuffer {

        private static final int INITIAL_CAPACITY = 256;
        private static final int GROWTH_FACTOR = 2;
        private static final int TABLE_LOAD_FACTOR = 2;
        private static final int EMPTY = -1;
        private static final int NODE_SHIFT = 16;
        private static final int TRIE_SHIFT = 8;
        private static final int HASH_SPREAD_SHIFT = 16;
        private static final int LONG_HALF_SHIFT = 32;

        private int size;
        private int[] tries = new int[INITIAL_CAPACITY];
        private int[] nodes = new int[INITIAL_CAPACITY];
        private int[] edits = new int[INITIAL_CAPACITY];
        private int[] histories = new int[INITIAL_CAPACITY];
        private float[] scores = new float[INITIAL_CAPACITY];
        private float[] priorities = new float[INITIAL_CAPACITY];
        private float[] sortedPriorities = new float[INITIAL_CAPACITY];
        private long[] tableKeys = new long[INITIAL_CAPACITY * TABLE_LOAD_FACTOR];
        private int[] tableTokens = createTable(INITIAL_CAPACITY * TABLE_LOAD_FACTOR);

        void clear() {
            size = 0;
            Arrays.fill(tableTokens, EMPTY);
        }

        void add(int trie, int node, int edit, int historyIndex, float score, float priority) {
            long key = toKey(trie, node, edit);
            int slot = locate(key);
            int token = tableTokens[slot];
            if (token != EMPTY) {
                if (score > scores[token]) {
                    histories[token] = historyIndex;
                    scores[token] = score;
                    priorities[token] = priority;
                }
                return;
            }
            if (size == tries.length) {
                grow();
                slot = locate(key);
            }
            tries[size] = trie;
            nodes[size] = node;
            edits[size] = edit;
            histories[size] = historyIndex;
            scores[size] = score;
            priorities[size] = priority;
            tableKeys[slot] = key;
            tableTokens[slot] = size;
            size++;
        }

        void prune(int width) {
            if (size <= width) {
                return;
            }
            System.arraycopy(priorities, 0, sortedPriorities, 0, size);
            Arrays.sort(sortedPriorities, 0, size);
            float threshold = sortedPriorities[size - width];
            int kept = 0;
            for (int token = 0; token < size && kept < width; token++) {
                if (priorities[token] < threshold) {
                    continue;
                }
                tries[kept] = tries[token];
                nodes[kept] = nodes[token];
                edits[kept] = edits[token];
                histories[kept] = histories[token];
                scores[kept] = scores[token];
                priorities[kept] = priorities[token];
                kept++;
            }
            size = kept;
            rebuildTable();
        }

        private void grow() {
            int capacity = tries.length * GROWTH_FACTOR;
            tries = Arrays.copyOf(tries, capacity);
            nodes = Arrays.copyOf(nodes, capacity);
            edits = Arrays.copyOf(edits, capacity);
            histories = Arrays.copyOf(histories, capacity);
            scores = Arrays.copyOf(scores, capacity);
            priorities = Arrays.copyOf(priorities, capacity);
            sortedPriorities = new float[capacity];
            tableKeys = new long[capacity * TABLE_LOAD_FACTOR];
            tableTokens = createTable(capacity * TABLE_LOAD_FACTOR);
            rebuildTable();
        }

        private void rebuildTable() {
            Arrays.fill(tableTokens, EMPTY);
            for (int token = 0; token < size; token++) {
                long key = toKey(tries[token], nodes[token], edits[token]);
                int slot = locate(key);
                tableKeys[slot] = key;
                tableTokens[slot] = token;
            }
        }

        private int locate(long key) {
            int mask = tableTokens.length - 1;
            int hash = (int) (key ^ (key >>> LONG_HALF_SHIFT));
            int slot = (hash ^ (hash >>> HASH_SPREAD_SHIFT)) & mask;
            while (tableTokens[slot] != EMPTY && tableKeys[slot] != key) {
                slot = (slot + 1) & mask;
            }
            return slot;
        }

        private static long toKey(int trie, int node, int edit) {
            return ((long) node << NODE_SHIFT) | ((long) trie << TRIE_SHIFT) | edit;
        }

        private static int[] createTable(int capacity) {
            int[] table = new int[capacity];
            Arrays.fill(table, EMPTY);
            return table;
        }
    }
}
