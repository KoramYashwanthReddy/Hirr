package com.hyrrapp.modules.referral.security;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

/**
 * Cryptographically secure referral token generator for Module 13.
 * Uses Java's {@link SecureRandom} to generate 192 bits (24 bytes) of entropy
 * encoded into URL-safe Base64 without padding, prefixed with 'ref_'.
 */
@Component
public class SecureReferralTokenGenerator {

    public static final String TOKEN_PREFIX = "ref_";
    public static final String FORMAT_VERSION_V1 = "v1";
    public static final int DEFAULT_ENTROPY_BYTES = 24; // 192 bits of cryptographic entropy
    public static final int MIN_ENTROPY_BYTES = 16;     // 128 bits minimum requirement

    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private final SecureRandom secureRandom;

    public SecureReferralTokenGenerator() {
        this.secureRandom = new SecureRandom();
    }

    public SecureReferralTokenGenerator(SecureRandom secureRandom) {
        this.secureRandom = secureRandom != null ? secureRandom : new SecureRandom();
    }

    /**
     * Generates a cryptographically secure referral token with 192 bits of entropy.
     */
    public SecureTokenGenerationResult generateToken() {
        return generateToken(DEFAULT_ENTROPY_BYTES);
    }

    /**
     * Generates a cryptographically secure referral token with a custom byte entropy count (min 16 bytes).
     */
    public SecureTokenGenerationResult generateToken(int numBytes) {
        if (numBytes < MIN_ENTROPY_BYTES) {
            throw new IllegalArgumentException("Entropy must be at least 16 bytes (128 bits), got: " + numBytes);
        }

        byte[] randomBytes = new byte[numBytes];
        secureRandom.nextBytes(randomBytes);

        String encoded = URL_ENCODER.encodeToString(randomBytes);
        String tokenValue = TOKEN_PREFIX + encoded;

        return SecureTokenGenerationResult.builder()
                .tokenValue(tokenValue)
                .entropyBits(numBytes * 8)
                .formatVersion(FORMAT_VERSION_V1)
                .generatedAt(LocalDateTime.now())
                .build();
    }

    /**
     * Masks a token value for safe logging and display without exposing the full identifier.
     * e.g., 'ref_A1b2C3d4E5f6G7h8I9j0K1l2M3n4O5p6' -> 'ref_A1b2...5p6'
     */
    public static String maskToken(String tokenValue) {
        if (tokenValue == null || tokenValue.length() < 12) {
            return "ref_***";
        }
        return tokenValue.substring(0, 8) + "..." + tokenValue.substring(tokenValue.length() - 3);
    }

    /**
     * Validates whether a token value matches the canonical format.
     */
    public static boolean isValidTokenFormat(String tokenValue) {
        if (tokenValue == null) {
            return false;
        }
        return tokenValue.matches("^ref_[A-Za-z0-9_-]{22,64}$");
    }
}

