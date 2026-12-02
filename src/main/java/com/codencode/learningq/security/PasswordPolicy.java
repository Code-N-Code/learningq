package com.codencode.learningq.security;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 128;
    public static final String REQUIREMENTS_MESSAGE = "Password must contain " + MIN_LENGTH + " to "
            + MAX_LENGTH + " Unicode characters, including at least one uppercase letter and one special character.";

    private PasswordPolicy() {
    }

    public static void validate(String password) {
        if (!canVerify(password) || password.codePointCount(0, password.length()) < MIN_LENGTH
                || password.codePoints().noneMatch(Character::isUpperCase)
                || password.codePoints().noneMatch(PasswordPolicy::isSpecialCharacter)) {
            throw new IllegalArgumentException(REQUIREMENTS_MESSAGE);
        }
    }

    private static boolean isSpecialCharacter(int codePoint) {
        // Unicode punctuation and symbols qualify. Whitespace, control characters
        // and combining marks do not satisfy the special-character requirement.
        return switch (Character.getType(codePoint)) {
            case Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION,
                 Character.START_PUNCTUATION, Character.END_PUNCTUATION,
                 Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION,
                 Character.OTHER_PUNCTUATION, Character.MATH_SYMBOL,
                 Character.CURRENCY_SYMBOL, Character.MODIFIER_SYMBOL,
                 Character.OTHER_SYMBOL -> true;
            default -> false;
        };
    }

    static boolean canVerify(String password) {
        // Bound work before scanning input. A code point takes at most two UTF-16 units.
        // Reject malformed surrogate sequences rather than allowing UTF-8 replacement.
        return password != null && !password.isEmpty() && password.length() <= MAX_LENGTH * 2
                && password.codePointCount(0, password.length()) <= MAX_LENGTH
                && StandardCharsets.UTF_8.newEncoder().canEncode(password);
    }
}
