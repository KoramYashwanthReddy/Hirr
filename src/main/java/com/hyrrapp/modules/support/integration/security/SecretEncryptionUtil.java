package com.hyrrapp.modules.support.integration.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

public final class SecretEncryptionUtil {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private SecretEncryptionUtil() {}

    public static String generateSecret() {
        byte[] bytes = new byte[24];
        SECURE_RANDOM.nextBytes(bytes);
        return "whsec_" + HexFormat.of().formatHex(bytes);
    }

    public static String hashSecret(String secret) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(secret.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to hash integration secret", e);
        }
    }

    public static String maskSecret(String secret) {
        if (secret == null || secret.length() < 10) return "whsec_***";
        String prefix = secret.substring(0, 10);
        return prefix + "************************";
    }
}

