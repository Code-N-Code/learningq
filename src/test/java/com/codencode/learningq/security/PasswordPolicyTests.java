package com.codencode.learningq.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PasswordPolicyTests {

    @Test
    void lengthBoundariesAreEnforced() {
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validate("A!" + "a".repeat(5)));
        assertDoesNotThrow(() -> PasswordPolicy.validate("A!" + "a".repeat(6)));
        assertDoesNotThrow(() -> PasswordPolicy.validate("A!" + "a".repeat(126)));
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validate("A!" + "a".repeat(127)));
    }

    @Test
    void unicodeCodePointsAreCountedInsteadOfUtf16Units() {
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validate("A" + "🚀".repeat(6)));
        assertDoesNotThrow(() -> PasswordPolicy.validate("A" + "🚀".repeat(7)));
        assertDoesNotThrow(() -> PasswordPolicy.validate("A" + "🚀".repeat(127)));
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validate("A" + "🚀".repeat(128)));
    }

    @Test
    void uppercaseAndSpecialCharactersAreRequiredWithoutTrimming() {
        assertDoesNotThrow(() -> PasswordPolicy.validate("Abcdefg!"));
        assertDoesNotThrow(() -> PasswordPolicy.validate("ABCDEF!?"));
        assertDoesNotThrow(() -> PasswordPolicy.validate("Éabcdef!"));
        assertDoesNotThrow(() -> PasswordPolicy.validate(" Abcde! "));
        for (String invalid : new String[] {"abcdefg!", "Abcdefgh", "Abcdefg ",
                "1234567!", " ".repeat(8), "A123456\u0301", "A123456\t"}) {
            assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validate(invalid));
        }
    }

    @Test
    void nullEmptyAndInvalidUnicodeAreRejectedWithoutEchoingTheValue() {
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validate(null));
        assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validate(""));
        String invalid = "private-password-marker" + '\uD800';
        var error = assertThrows(IllegalArgumentException.class, () -> PasswordPolicy.validate(invalid));
        assertFalse(error.getMessage().contains("private-password-marker"));
        assertFalse(PasswordPolicy.canVerify(invalid));
    }
}
