package it.keybeeproject.keybee.feature.autocorrect;

import android.text.InputType;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SuggestionPolicyTest {

    private static final int TEXT = InputType.TYPE_CLASS_TEXT;

    @Test
    public void allowsPlainText() {
        assertTrue(SuggestionPolicy.isAllowedFor(TEXT));
    }

    @Test
    public void allowsMultiLineMessage() {
        assertTrue(SuggestionPolicy.isAllowedFor(TEXT | InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES));
    }

    @Test
    public void rejectsPasswords() {
        assertFalse(SuggestionPolicy.isAllowedFor(TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
        assertFalse(SuggestionPolicy.isAllowedFor(TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD));
        assertFalse(SuggestionPolicy.isAllowedFor(TEXT | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD));
    }

    @Test
    public void rejectsUriAndEmail() {
        assertFalse(SuggestionPolicy.isAllowedFor(TEXT | InputType.TYPE_TEXT_VARIATION_URI));
        assertFalse(SuggestionPolicy.isAllowedFor(TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS));
        assertFalse(SuggestionPolicy.isAllowedFor(TEXT | InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS));
    }

    @Test
    public void rejectsNoSuggestionsFlag() {
        assertFalse(SuggestionPolicy.isAllowedFor(TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
    }

    @Test
    public void rejectsNonTextClasses() {
        assertFalse(SuggestionPolicy.isAllowedFor(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD));
        assertFalse(SuggestionPolicy.isAllowedFor(InputType.TYPE_CLASS_PHONE));
        assertFalse(SuggestionPolicy.isAllowedFor(InputType.TYPE_NULL));
    }
}
