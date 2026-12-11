package it.keybeeproject.keybee.feature.autocorrect;

final class HexKeyboard {

    static final String ITALIAN_KEYS = "b0q d0h f0w a0k b1d c0u d1i e0c f1f g0j a1v b2r c1e e1l f2g g1y a2b b3p c2a d3t e2o "
            + "f3m g2z a3x c3s e3n";
    static final String ENGLISH_KEYS = "b0q d0w f0c a0j b1f c0u d1h e0i f1n g0k a1z b2r c1o e1t f2y g1g a2b b3p c2e d3a e2s "
            + "f3m g2v a3x c3l e3d";
    static final String SPACE_KEY = "d2";
    static final float KEY_WIDTH = 50f;

    private static final float COLUMN_STEP = 39f;
    private static final float ROW_HEIGHT = 43f;
    private static final float HALF = 0.5f;
    private static final char FIRST_COLUMN = 'a';
    private static final char FIRST_ROW = '0';
    private static final int COLUMN_PARITY = 2;

    private HexKeyboard() {
    }

    static KeyLayout layout(String keys) {
        String[] specs = keys.split(" ");
        char[] letters = new char[specs.length];
        float[] centerX = new float[specs.length];
        float[] centerY = new float[specs.length];
        for (int key = 0; key < specs.length; key++) {
            letters[key] = specs[key].charAt(2);
            centerX[key] = centerX(specs[key]);
            centerY[key] = centerY(specs[key]);
        }
        return new KeyLayout(letters, centerX, centerY, KEY_WIDTH, centerX(SPACE_KEY), centerY(SPACE_KEY));
    }

    static float[][] touchesOn(KeyLayout layout, String letters) {
        float[][] touches = new float[2][WordForm.countTaps(letters)];
        int tap = 0;
        for (int i = 0; i < letters.length(); i++) {
            if (letters.charAt(i) == WordForm.APOSTROPHE) {
                continue;
            }
            int key = layout.findKey(letters.charAt(i));
            touches[0][tap] = layout.getCenterX(key);
            touches[1][tap] = layout.getCenterY(key);
            tap++;
        }
        return touches;
    }

    static String neighboursOfSpace(String keys) {
        KeyLayout layout = layout(keys);
        StringBuilder neighbours = new StringBuilder();
        for (String spec : keys.split(" ")) {
            float dx = centerX(spec) - layout.getSpaceX();
            float dy = centerY(spec) - layout.getSpaceY();
            if (dx * dx + dy * dy < KEY_WIDTH * KEY_WIDTH) {
                neighbours.append(spec.charAt(2));
            }
        }
        return neighbours.toString();
    }

    private static float centerX(String spec) {
        return (spec.charAt(0) - FIRST_COLUMN) * COLUMN_STEP + KEY_WIDTH * HALF;
    }

    private static float centerY(String spec) {
        int column = spec.charAt(0) - FIRST_COLUMN;
        int row = spec.charAt(1) - FIRST_ROW;
        if (column % COLUMN_PARITY == 0) {
            return (row + 1) * ROW_HEIGHT;
        }
        return row * ROW_HEIGHT + ROW_HEIGHT * HALF;
    }
}
