package com.hyrrapp.modules.integration.oauth.crypto;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Enterprise Cryptographic Helper for OAuth 2.0 PKCE (RFC 7636) and Anti-CSRF Nonces.
 */
@Component
public class OAuthPkceHelper {

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * Generates a cryptographically random PKCE code_verifier (43 URL-safe characters).
     */
    public String generateCodeVerifier() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Computes the S256 code_challenge from a code_verifier per RFC 7636 section 4.2.
     * Code Challenge = BASE64URL-ENCODE(SHA256(ASCII(code_verifier)))
     */
    public String generateCodeChallenge(String codeVerifier) {
        if (codeVerifier == null || codeVerifier.isBlank()) {
            throw new IllegalArgumentException("code_verifier cannot be null or empty");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(codeVerifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * Generates a cryptographically unpredictable single-use state parameter (64 hex characters).
     */
    public String generateState() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /**
     * Generates an OIDC nonce for replay prevention (32 hex characters).
     */
    public String generateNonce() {
        byte[] bytes = new byte[16];
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
