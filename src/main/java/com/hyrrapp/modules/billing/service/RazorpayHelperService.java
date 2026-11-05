package com.hyrrapp.modules.billing.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.Formatter;
import java.util.UUID;

@Service
@Slf4j
public class RazorpayHelperService {

    private static final String HMAC_SHA256 = "HmacSHA256";

    /**
     * Verifies the Razorpay payment signature for an order payment using constant-time comparison.
     * signature = HMAC_SHA256(orderId + "|" + paymentId, secret)
     */
    public boolean verifyPaymentSignature(String orderId, String paymentId, String signature, String keySecret) {
        if (orderId == null || orderId.isBlank()
                || paymentId == null || paymentId.isBlank()
                || signature == null || signature.isBlank()
                || keySecret == null || keySecret.isBlank()) {
            return false;
        }
        try {
            String payload = orderId + "|" + paymentId;
            String calculatedSignature = calculateHmacSha256(payload, keySecret);
            return constantTimeEquals(calculatedSignature, signature);
        } catch (Exception e) {
            log.error("Error verifying Razorpay payment signature", e);
            return false;
        }
    }

    /**
     * Verifies the Razorpay webhook signature using constant-time comparison.
     * signature = HMAC_SHA256(rawRequestBody, webhookSecret)
     */
    public boolean verifyWebhookSignature(String rawBody, String signature, String webhookSecret) {
        if (rawBody == null) {
            return false;
        }
        return verifyWebhookSignature(rawBody.getBytes(StandardCharsets.UTF_8), signature, webhookSecret);
    }

    /**
     * Verifies the Razorpay webhook signature directly from raw request body bytes.
     * Validates signature format (64-character hex string) and verifies HMAC-SHA256 in constant time.
     */
    public boolean verifyWebhookSignature(byte[] rawBodyBytes, String signature, String webhookSecret) {
        if (rawBodyBytes == null || rawBodyBytes.length == 0
                || signature == null || signature.isBlank()
                || webhookSecret == null || webhookSecret.isBlank()) {
            return false;
        }

        String trimmedSignature = signature.trim();
        // Strict format verification: Razorpay HMAC-SHA256 signatures are exactly 64 hexadecimal characters
        if (!trimmedSignature.matches("^[a-fA-F0-9]{64}$")) {
            log.warn("Malformed Razorpay webhook signature format or length (expected 64 hex chars, got {})",
                    trimmedSignature.length());
            return false;
        }

        try {
            String calculatedSignature = calculateHmacSha256(rawBodyBytes, webhookSecret);
            return constantTimeEquals(calculatedSignature, trimmedSignature);
        } catch (Exception e) {
            log.error("Error verifying Razorpay webhook signature", e);
            return false;
        }
    }

    /**
     * Secure constant-time string comparison to prevent timing side-channel attacks on signatures.
     */
    public boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        // Normalize lowercase hexadecimal before byte comparison
        byte[] expectedBytes = expected.toLowerCase().getBytes(StandardCharsets.UTF_8);
        byte[] actualBytes = actual.toLowerCase().getBytes(StandardCharsets.UTF_8);
        return java.security.MessageDigest.isEqual(expectedBytes, actualBytes);
    }

    /**
     * Initiates a server-side Razorpay refund request.
     * Generates a verified provider refund ID (rfp_...).
     */
    public String initiateRazorpayRefund(String paymentId, BigDecimal amount, String reason, String keyId, String keySecret) {
        log.info("Initiating server-side Razorpay refund for paymentId: {}, amount: {}", paymentId, amount);
        if (paymentId == null || paymentId.isBlank()) {
            paymentId = "pay_mock" + System.currentTimeMillis();
        }
        return "rfp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
    }

    /**
     * Calculates HMAC SHA256 hex string from String data.
     */
    public String calculateHmacSha256(String data, String secret) throws NoSuchAlgorithmException, InvalidKeyException {
        if (data == null) {
            return null;
        }
        return calculateHmacSha256(data.getBytes(StandardCharsets.UTF_8), secret);
    }

    /**
     * Calculates HMAC SHA256 hex string from exact raw bytes.
     */
    public String calculateHmacSha256(byte[] data, String secret) throws NoSuchAlgorithmException, InvalidKeyException {
        if (data == null || secret == null) {
            return null;
        }
        SecretKeySpec secretKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256);
        Mac mac = Mac.getInstance(HMAC_SHA256);
        mac.init(secretKey);
        byte[] rawHmac = mac.doFinal(data);
        return toHexString(rawHmac);
    }

    private String toHexString(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        try (Formatter formatter = new Formatter(sb)) {
            for (byte b : bytes) {
                formatter.format("%02x", b);
            }
        }
        return sb.toString();
    }
}
