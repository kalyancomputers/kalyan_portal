package com.kalyancomputers.portal.auth;

import java.nio.charset.StandardCharsets;

/** The rules for every new password. */
final class PasswordRules {

    static final int MIN_LENGTH = 10;
    /** BCrypt ignores everything after this many bytes. Accented and Indian letters take more than one byte. */
    static final int MAX_BYTES = 72;
    static final String MESSAGE = "Use between 10 and 72 characters.";

    private PasswordRules() {
    }

    static boolean allows(String password) {
        return !password.isBlank() && password.length() >= MIN_LENGTH
                && password.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }
}
