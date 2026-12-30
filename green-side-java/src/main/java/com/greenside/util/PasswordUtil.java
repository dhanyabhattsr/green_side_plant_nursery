package com.greenside.util;

import org.mindrot.jbcrypt.BCrypt;

/**
 * BCrypt password hashing and verification utility.
 * Normalizes $2b$ and $2y$ prefixes to $2a$ so existing password hashes
 * migrated from Node.js bcryptjs continue to verify cleanly with jBCrypt.
 */
public final class PasswordUtil {

    private static final int WORK_FACTOR = 10;

    private PasswordUtil() {
        // Utility class
    }

    /**
     * Hashes a plaintext password using BCrypt with a random salt.
     */
    public static String hashPassword(String plainPassword) {
        if (ValidationUtil.isBlank(plainPassword)) {
            throw new IllegalArgumentException("Password must not be empty.");
        }
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(WORK_FACTOR));
    }

    /**
     * Verifies a plaintext password against a stored BCrypt hash.
     */
    public static boolean verifyPassword(String plainPassword, String storedHash) {
        if (ValidationUtil.isBlank(plainPassword) || ValidationUtil.isBlank(storedHash)) {
            return false;
        }

        String normalizedHash = storedHash;
        if (normalizedHash.startsWith("$2b$") || normalizedHash.startsWith("$2y$")) {
            normalizedHash = "$2a$" + normalizedHash.substring(4);
        }

        try {
            return BCrypt.checkpw(plainPassword, normalizedHash);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
