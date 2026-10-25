package com.hyrrapp.common.communication;

import lombok.extern.slf4j.Slf4j;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Enterprise cryptographic signer providing time-bound HMAC-SHA256 request signatures
 * and constant-time verification for secure inter-service communication.
 */
@Slf4j
public final class InternalHmacSigner {

    public static final String HMAC_SHA256 = "HmacSHA256";
    public static final long MAX_ALLOWED_SKEW_MS = 300_000L; // 5-minute replay window

    public static final String HEADER_TIMESTAMP = "X-Internal-Timestamp";
    public static final String HEADER_SIGNATURE = "X-Internal-Signature";
    public static final String HEADER_NONCE = "X-Internal-Nonce";

    private InternalHmacSigner() {}

    /**
     * Computes the HMAC-SHA256 signature for an inter-service request without nonce.
     */
    public static String sign(String callerService, long timestampMs, String method, String path, String secretKey) {
        return sign(callerService, timestampMs, method, path, null, secretKey);
    }

    /**
     * Computes the HMAC-SHA256 signature for an inter-service request bound to an optional unique nonce.
     *
     * @param callerService caller identifier
     * @param timestampMs   epoch timestamp in milliseconds
     * @param method        HTTP method (GET, POST, etc.)
     * @param path          request path including query string if present
     * @param nonce         cryptographic request nonce or UUID
     * @param secretKey     pre-shared HMAC secret key
     * @return hex-encoded HMAC signature
     */
    public static String sign(String callerService, long timestampMs, String method, String path, String nonce, String secretKey) {
        String dataToSign = buildSignaturePayload(callerService, timestampMs, method, path, nonce);
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            SecretKeySpec keySpec = new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
            mac.init(keySpec);
            byte[] hmacBytes = mac.doFinal(dataToSign.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hmacBytes);
        } catch (Exception e) {
            log.error("Failed to compute internal HMAC signature: {}", e.getMessage());
            throw new RuntimeException("HMAC signature computation failed", e);
        }
    }

    /**
     * Verifies the authenticity and freshness of an incoming internal request signature.
     */
    public static boolean verify(String signature, String timestampStr, String callerService,
                                 String method, String path, String secretKey) {
        return verify(signature, timestampStr, callerService, method, path, null, secretKey);
    }

    /**
     * Verifies the authenticity and freshness of an incoming internal request signature
     * with optional request nonce binding.
     * Uses MessageDigest.isEqual for constant-time comparison against timing attacks.
     *
     * @param signature     hex-encoded signature from header
     * @param timestampStr  timestamp string from header
     * @param callerService caller service identifier
     * @param method        HTTP method
     * @param path          request path
     * @param nonce         request nonce or unique request ID from header
     * @param secretKey     pre-shared HMAC secret key
     * @return true if valid and fresh, false otherwise
     */
    public static boolean verify(String signature, String timestampStr, String callerService,
                                 String method, String path, String nonce, String secretKey) {
        if (signature == null || signature.isBlank() || timestampStr == null || timestampStr.isBlank()) {
            return false;
        }

        long timestampMs;
        try {
            timestampMs = Long.parseLong(timestampStr.trim());
        } catch (NumberFormatException e) {
            log.warn("Invalid timestamp format in internal request signature: {}", timestampStr);
            return false;
        }

        // Verify time freshness window to prevent replay attacks
        long currentMs = System.currentTimeMillis();
        if (Math.abs(currentMs - timestampMs) > MAX_ALLOWED_SKEW_MS) {
            log.warn("Internal request signature expired or clock skew too high: skew={}ms, allowed={}ms",
                    Math.abs(currentMs - timestampMs), MAX_ALLOWED_SKEW_MS);
            return false;
        }

        // Try signature with nonce if provided
        if (nonce != null && !nonce.isBlank()) {
            String expectedSignatureWithNonce = sign(callerService, timestampMs, method, path, nonce, secretKey);
            byte[] expectedBytesWithNonce = expectedSignatureWithNonce.getBytes(StandardCharsets.UTF_8);
            byte[] actualBytes = signature.trim().getBytes(StandardCharsets.UTF_8);
            if (MessageDigest.isEqual(expectedBytesWithNonce, actualBytes)) {
                return true;
            }
        }

        String expectedSignature = sign(callerService, timestampMs, method, path, secretKey);

        // Constant-time comparison to prevent side-channel timing attacks
        byte[] expectedBytes = expectedSignature.getBytes(StandardCharsets.UTF_8);
        byte[] actualBytes = signature.trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expectedBytes, actualBytes);
    }

    public static String buildSignaturePayload(String callerService, long timestampMs, String method, String path) {
        return buildSignaturePayload(callerService, timestampMs, method, path, null);
    }

    public static String buildSignaturePayload(String callerService, long timestampMs, String method, String path, String nonce) {
        String normalizedCaller = (callerService != null) ? callerService.trim() : "";
        String normalizedMethod = (method != null) ? method.trim().toUpperCase() : "GET";
        String normalizedPath = (path != null) ? path.trim() : "/";
        String base = normalizedCaller + ":" + timestampMs + ":" + normalizedMethod + ":" + normalizedPath;
        if (nonce != null && !nonce.isBlank()) {
            return base + ":" + nonce.trim();
        }
        return base;
    }
}
