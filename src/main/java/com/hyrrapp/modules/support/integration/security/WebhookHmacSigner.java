package com.hyrrapp.modules.support.integration.security;

import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

@Component
public class WebhookHmacSigner {

    public static final String HMAC_ALGORITHM = "HmacSHA256";
    public static final long DEFAULT_REPLAY_WINDOW_SECONDS = 300L; // 5 minutes

    public static String computeSignature(String secret, long timestampSeconds, byte[] payloadBytes) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            // Signature computed over: timestamp + "." + payloadBytes
            String prefix = timestampSeconds + ".";
            mac.update(prefix.getBytes(StandardCharsets.UTF_8));
            byte[] hash = mac.doFinal(payloadBytes);
            return "v1=" + HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute webhook HMAC signature", e);
        }
    }

    public static String computeSignature(String secret, long timestampSeconds, String payload) {
        byte[] bytes = payload != null ? payload.getBytes(StandardCharsets.UTF_8) : new byte[0];
        return computeSignature(secret, timestampSeconds, bytes);
    }

    public static boolean isValidTimestamp(long timestampSeconds) {
        long nowSeconds = Instant.now().getEpochSecond();
        return Math.abs(nowSeconds - timestampSeconds) <= DEFAULT_REPLAY_WINDOW_SECONDS;
    }

    public static boolean verifySignature(String secret, long timestampSeconds, String rawBody, String signatureHeader) {
        if (secret == null || signatureHeader == null || rawBody == null) {
            return false;
        }
        if (!isValidTimestamp(timestampSeconds)) {
            return false;
        }

        String expectedSignature = computeSignature(secret, timestampSeconds, rawBody);
        return MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                signatureHeader.trim().getBytes(StandardCharsets.UTF_8)
        );
    }

    public boolean verifySignature(String secret, String signatureHeader, String timestampHeader, byte[] rawBodyBytes) {
        if (secret == null || signatureHeader == null || timestampHeader == null || rawBodyBytes == null) {
            return false;
        }

        long timestampSeconds;
        try {
            timestampSeconds = Long.parseLong(timestampHeader);
        } catch (NumberFormatException e) {
            return false;
        }

        if (!isValidTimestamp(timestampSeconds)) {
            return false;
        }

        String expectedSignature = computeSignature(secret, timestampSeconds, rawBodyBytes);
        return MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                signatureHeader.trim().getBytes(StandardCharsets.UTF_8)
        );
    }
}
