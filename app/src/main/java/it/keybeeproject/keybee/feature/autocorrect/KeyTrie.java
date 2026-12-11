package it.keybeeproject.keybee.feature.autocorrect;

import java.util.Arrays;

final class KeyTrie {

    static final int ROOT = 0;
    static final int NONE = -1;

    private static final int INITIAL_CAPACITY = 64;
    private static final int GROWTH_FACTOR = 2;

    private char[] labels;
    private int[] firstChildren;
    private int[] nextSiblings;
    private int[] terminalStarts;
    private int[] terminalEnds;
    private float[] bestZipfs;
    private int nodeCount;

    private KeyTrie() {
        labels = new char[INITIAL_CAPACITY];
        firstChildren = new int[INITIAL_CAPACITY];
        nextSiblings = new int[INITIAL_CAPACITY];
        terminalStarts = new int[INITIAL_CAPACITY];
        terminalEnds = new int[INITIAL_CAPACITY];
        bestZipfs = new float[INITIAL_CAPACITY];
    }

    static KeyTrie build(String[] sortedFolds, float[] zipfs) {
        KeyTrie trie = new KeyTrie();
        trie.addNode('\0');
        int[] lastChildren = new int[INITIAL_CAPACITY];
        int[] parents = new int[INITIAL_CAPACITY];
        Arrays.fill(lastChildren, NONE);
        parents[ROOT] = NONE;
        int[] path = new int[1];
        String previous = "";
        for (int i = 0; i < sortedFolds.length; i++) {
            String fold = sortedFolds[i];
            if (fold.isEmpty()) {
                continue;
            }
            if (path.length <= fold.length()) {
                path = Arrays.copyOf(path, fold.length() + 1);
            }
            for (int depth = commonPrefixLength(previous, fold); depth < fold.length(); depth++) {
                int parent = path[depth];
                int child = trie.addNode(fold.charAt(depth));
                if (lastChildren.length < trie.nodeCount) {
                    int capacity = trie.labels.length;
                    lastChildren = Arrays.copyOf(lastChildren, capacity);
                    parents = Arrays.copyOf(parents, capacity);
                    Arrays.fill(lastChildren, child, capacity, NONE);
                }
                lastChildren[child] = NONE;
                parents[child] = parent;
                if (lastChildren[parent] == NONE) {
                    trie.firstChildren[parent] = child;
                } else {
                    trie.nextSiblings[lastChildren[parent]] = child;
                }
                lastChildren[parent] = child;
                path[depth + 1] = child;
            }
            int terminal = path[fold.length()];
            if (trie.terminalStarts[terminal] == NONE) {
                trie.terminalStarts[terminal] = i;
            }
            trie.terminalEnds[terminal] = i + 1;
            trie.bestZipfs[terminal] = Math.max(trie.bestZipfs[terminal], zipfs[i]);
            previous = fold;
        }
        for (int node = trie.nodeCount - 1; node > ROOT; node--) {
            int parent = parents[node];
            trie.bestZipfs[parent] = Math.max(trie.bestZipfs[parent], trie.bestZipfs[node]);
        }
        trie.trim();
        return trie;
    }

    int find(String fold) {
        int node = ROOT;
        for (int i = 0; i < fold.length() && node != NONE; i++) {
            node = findChild(node, fold.charAt(i));
        }
        return node;
    }

    int findChild(int node, char label) {
        for (int child = firstChildren[node]; child != NONE; child = nextSiblings[child]) {
            if (labels[child] == label) {
                return child;
            }
        }
        return NONE;
    }

    int getFirstChild(int node) {
        return firstChildren[node];
    }

    int getNextSibling(int node) {
        return nextSiblings[node];
    }

    char getLabel(int node) {
        return labels[node];
    }

    boolean isTerminal(int node) {
        return terminalStarts[node] != NONE;
    }

    int getTerminalStart(int node) {
        return terminalStarts[node];
    }

    int getTerminalEnd(int node) {
        return terminalEnds[node];
    }

    float getBestZipf(int node) {
        return bestZipfs[node];
    }

    private int addNode(char label) {
        if (nodeCount == labels.length) {
            int capacity = labels.length * GROWTH_FACTOR;
            labels = Arrays.copyOf(labels, capacity);
            firstChildren = Arrays.copyOf(firstChildren, capacity);
            nextSiblings = Arrays.copyOf(nextSiblings, capacity);
            terminalStarts = Arrays.copyOf(terminalStarts, capacity);
            terminalEnds = Arrays.copyOf(terminalEnds, capacity);
            bestZipfs = Arrays.copyOf(bestZipfs, capacity);
        }
        int node = nodeCount;
        labels[node] = label;
        firstChildren[node] = NONE;
        nextSiblings[node] = NONE;
        terminalStarts[node] = NONE;
        terminalEnds[node] = NONE;
        bestZipfs[node] = Float.NEGATIVE_INFINITY;
        nodeCount++;
        return node;
    }

    private void trim() {
        labels = Arrays.copyOf(labels, nodeCount);
        firstChildren = Arrays.copyOf(firstChildren, nodeCount);
        nextSiblings = Arrays.copyOf(nextSiblings, nodeCount);
        terminalStarts = Arrays.copyOf(terminalStarts, nodeCount);
        terminalEnds = Arrays.copyOf(terminalEnds, nodeCount);
        bestZipfs = Arrays.copyOf(bestZipfs, nodeCount);
    }

    private static int commonPrefixLength(String first, String second) {
        int length = Math.min(first.length(), second.length());
        int common = 0;
        while (common < length && first.charAt(common) == second.charAt(common)) {
            common++;
        }
        return common;
    }
}
