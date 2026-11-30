package it.keybeeproject.keybee.feature.autocorrect;

import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class PersonalDictionaryTest {

    @Test
    public void acceptsLettersAndApostrophes() {
        assertEquals("peruzzi", PersonalDictionary.normalize("  Peruzzi "));
        assertEquals("c'ho", PersonalDictionary.normalize("C'ho"));
        assertEquals("l'amico", PersonalDictionary.normalize("l’amico"));
        assertEquals("perché", PersonalDictionary.normalize("perché"));
    }

    @Test
    public void rejectsInvalidWords() {
        assertNull(PersonalDictionary.normalize(null));
        assertNull(PersonalDictionary.normalize("   "));
        assertNull(PersonalDictionary.normalize("two words"));
        assertNull(PersonalDictionary.normalize("abc1"));
        assertNull(PersonalDictionary.normalize("e-mail"));
        assertNull(PersonalDictionary.normalize("'''"));
        assertNull(PersonalDictionary.normalize(new String(new char[PersonalDictionary.MAX_WORD_LENGTH + 1]).replace('\0', 'a')));
    }

    @Test
    public void findsWordsIgnoringCase() {
        assertTrue(PersonalDictionary.containsIgnoreCase(Arrays.asList("Peruzzi", "GrapheneOS"), "grapheneos"));
        assertFalse(PersonalDictionary.containsIgnoreCase(Arrays.asList("Peruzzi"), "Peruzi"));
    }

    @Test
    public void recognisesPreferenceKeys() {
        assertTrue(PersonalDictionary.isPreferenceKey("personalWords_it"));
        assertFalse(PersonalDictionary.isPreferenceKey("isAutoCorrectEnabled"));
        assertFalse(PersonalDictionary.isPreferenceKey(null));
    }
}
