package it.keybeeproject.keybee.feature.autocorrect;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ElisionRulesTest {

    private static final ElisionRules RULES = ElisionRules.parse(Arrays.asList("l'", "dell'", "c'", "", "nope", "'"));

    @Test
    public void expandsBeforeVowelAndH() {
        assertEquals(Arrays.asList("l'amico"), RULES.expand("lamico"));
        assertEquals(Arrays.asList("c'ho"), RULES.expand("cho"));
        assertEquals(Arrays.asList("c'è"), RULES.expand("cè"));
    }

    @Test
    public void expandsEveryMatchingPrefix() {
        List<String> forms = RULES.expand("dellacqua");
        assertEquals(Arrays.asList("dell'acqua"), forms);
    }

    @Test
    public void ignoresConsonantsAndExistingApostrophes() {
        assertTrue(RULES.expand("lpane").isEmpty());
        assertTrue(RULES.expand("l'amico").isEmpty());
        assertTrue(RULES.expand("l").isEmpty());
    }

    @Test
    public void extractsElidedWord() {
        assertEquals("amico", ElisionRules.getElidedWord("l'amico"));
    }

    @Test
    public void emptyRulesExpandNothing() {
        assertTrue(ElisionRules.empty().expand("lamico").isEmpty());
    }
}
