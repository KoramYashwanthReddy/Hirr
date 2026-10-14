package com.hyrrapp.modules.integration.apikey.crypto;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Cryptographic generator and verifier for Platform API Keys.
 * Format:
 *   Key:    hyrr_<env>_<publicId>_<secretPart>
 *   Example: hyrr_live_k8f9a2b1_AbC123... (total entropy >= 256 bits)
 *   Hash:   SHA-256 (64 hex characters) computed over the complete key string.
 */
@Slf4j
@Component
public class ApiKeyGenerator {

    private static final String DEFAULT_PREFIX = "hyrr";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final Base64.Encoder URL_SAFE_ENCODER = Base64.getUrlEncoder().withoutPadding();

    public record GeneratedApiKey(
            String rawApiKey,
            String keyPrefix,
            String keyIdentifier,
            String keyHash
    ) {}

    /**
     * Generates a new high-entropy API key.
     *
     * @param environment "live", "test", or "dev"
     * @return GeneratedApiKey containing the raw key (revealed once), safe prefix, public id, and hash
     */
    public GeneratedApiKey generateKey(String environment) {
        String env = (environment != null && !environment.isBlank())
                ? environment.trim().toLowerCase().replaceAll("[^a-z0-9]", "")
                : "live";

        // 8 bytes (16 hex chars) for public non-secret key identifier
        byte[] idBytes = new byte[8];
        SECURE_RANDOM.nextBytes(idBytes);
        String publicId = HexFormat.of().formatHex(idBytes);

        // 32 bytes (256 bits) of cryptographic entropy for secret component
        byte[] secretBytes = new byte[32];
        SECURE_RANDOM.nextBytes(secretBytes);
        String secretComponent = URL_SAFE_ENCODER.encodeToString(secretBytes);

        String prefix = DEFAULT_PREFIX + "_" + env;
        String rawApiKey = prefix + "_" + publicId + "_" + secretComponent;
        String keyHash = hashKey(rawApiKey);

        return new GeneratedApiKey(rawApiKey, prefix, publicId, keyHash);
    }

    /**
     * Hashes an API key using SHA-256.
     *
     * @param rawKey Plaintext API key
     * @return 64-character lowercase hex digest
     */
    public String hashKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new IllegalArgumentException("API key cannot be null or empty");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(rawKey.trim().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * Extracts the public identifier from a formatted raw API key without revealing the secret component.
     * Expected format: hyrr_<env>_<publicId>_<secret> (4 underscore-separated parts)
     *
     * @param rawKey The raw API key string
     * @return Public key identifier, or null if key does not match standard format
     */
    public String extractKeyIdentifier(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return null;
        }
        String[] parts = rawKey.trim().split("_");
        // parts[0] = "hyrr", parts[1] = env, parts[2] = publicId, parts[3] = secret
        if (parts.length >= 4 && "hyrr".equalsIgnoreCase(parts[0])) {
            return parts[2];
        }
        return null;
    }

    /**
     * Performs a constant-time comparison of two hex hashes to prevent timing attacks.
     *
     * @param hashA First hash string
     * @param hashB Second hash string
     * @return True if hashes match exactly
     */
    public boolean constantTimeEquals(String hashA, String hashB) {
        if (hashA == null || hashB == null) {
            return false;
        }
        return MessageDigest.isEqual(
                hashA.getBytes(StandardCharsets.UTF_8),
                hashB.getBytes(StandardCharsets.UTF_8)
        );
    }
}
