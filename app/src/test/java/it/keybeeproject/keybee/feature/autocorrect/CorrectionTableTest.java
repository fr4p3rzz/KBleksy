package it.keybeeproject.keybee.feature.autocorrect;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class CorrectionTableTest {

    private static final CorrectionTable TABLE = CorrectionTable.parse(Arrays.asList(
            "perche\tperché",
            "lho\tl'ho",
            "i\tI",
            "",
            "malformed line",
            "too\tmany\tfields",
            "\tempty"));

    @Test
    public void replacesLowercaseWord() {
        assertEquals("perché", TABLE.find("perche"));
        assertEquals("l'ho", TABLE.find("lho"));
    }

    @Test
    public void keepsInitialCapital() {
        assertEquals("Perché", TABLE.find("Perche"));
        assertEquals("L'ho", TABLE.find("Lho"));
    }

    @Test
    public void keepsAllCaps() {
        assertEquals("PERCHÉ", TABLE.find("PERCHE"));
        assertEquals("L'HO", TABLE.find("LHO"));
    }

    @Test
    public void appliesReplacementCaseToSingleLetter() {
        assertEquals("I", TABLE.find("i"));
        assertEquals("I", TABLE.find("I"));
    }

    @Test
    public void keepsSurroundingPunctuation() {
        assertEquals("perché,", TABLE.find("perche,"));
        assertEquals("(perché?)", TABLE.find("(perche?)"));
    }

    @Test
    public void ignoresUnknownWords() {
        assertNull(TABLE.find("ciao"));
        assertNull(TABLE.find("perchee"));
        assertNull(TABLE.find(""));
        assertNull(TABLE.find(",;"));
    }

    @Test
    public void ignoresMalformedLines() {
        assertNull(TABLE.find("malformed"));
        assertNull(TABLE.find("too"));
        assertNull(TABLE.find("empty"));
    }

    @Test
    public void emptyTableFindsNothing() {
        assertNull(CorrectionTable.empty().find("perche"));
    }
}
