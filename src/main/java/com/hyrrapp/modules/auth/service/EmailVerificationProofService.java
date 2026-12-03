package com.hyrrapp.modules.auth.service;

import com.hyrrapp.config.JwtProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class EmailVerificationProofService {
    private static final long PROOF_TTL_SECONDS = 600;
    private static final SecureRandom RANDOM = new SecureRandom();
    private final byte[] signingKey;

    public EmailVerificationProofService(JwtProperties properties) {
        byte[] configuredSecret = properties.getSecret() == null
                ? new byte[0] : properties.getSecret().getBytes(StandardCharsets.UTF_8);
        if (configuredSecret.length < 32) {
            throw new IllegalStateException("A minimum 256-bit JWT secret is required for email verification proofs");
        }
        this.signingKey = deriveKey(configuredSecret, "hyrrapp-email-verification-proof-v1");
    }

    public String issue(String email) {
        byte[] nonce = new byte[16];
        RANDOM.nextBytes(nonce);
        String payload = normalize(email) + "\n" + Instant.now().plusSeconds(PROOF_TTL_SECONDS).getEpochSecond()
                + "\n" + HexFormat.of().formatHex(nonce);
        String encodedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return encodedPayload + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(sign(encodedPayload));
    }

    public boolean isValid(String email, String token) {
        if (email == null || token == null || token.length() > 2048) return false;
        String[] parts = token.split("\\.", -1);
        if (parts.length != 2) return false;
        try {
            byte[] suppliedSignature = Base64.getUrlDecoder().decode(parts[1]);
            if (!MessageDigest.isEqual(sign(parts[0]), suppliedSignature)) return false;
            String[] claims = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8).split("\\n", -1);
            return claims.length == 3
                    && normalize(email).equals(claims[0])
                    && Long.parseLong(claims[1]) > Instant.now().getEpochSecond()
                    && claims[2].matches("[0-9a-f]{32}");
        } catch (RuntimeException invalidToken) {
            return false;
        }
    }

    private byte[] sign(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
            return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception failure) {
            throw new IllegalStateException("HmacSHA256 is required by the JVM", failure);
        }
    }

    private byte[] deriveKey(byte[] key, String purpose) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(purpose.getBytes(StandardCharsets.UTF_8));
        } catch (Exception failure) {
            throw new IllegalStateException("HmacSHA256 is required by the JVM", failure);
        }
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
