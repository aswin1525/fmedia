package com.problemsharing.platform.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/**
 * Checks passwords stored before the move to BCrypt (unsalted SHA-256).
 * Used only to verify an old hash once at login, never to create new ones.
 */
public final class LegacyPasswordHash {

    private LegacyPasswordHash() {
    }

    public static boolean isLegacy(String storedHash) {
        return storedHash != null && !storedHash.startsWith("$2");
    }

    public static boolean matches(String password, String storedHash) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(password.getBytes(StandardCharsets.UTF_8));
            String hash = Base64.getEncoder().encodeToString(digest);
            return MessageDigest.isEqual(
                    hash.getBytes(StandardCharsets.UTF_8), storedHash.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
