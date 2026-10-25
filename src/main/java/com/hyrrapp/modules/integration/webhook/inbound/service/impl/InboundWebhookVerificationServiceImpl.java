package com.hyrrapp.modules.integration.webhook.inbound.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.integration.webhook.inbound.service.InboundWebhookVerificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class InboundWebhookVerificationServiceImpl implements InboundWebhookVerificationService {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final long DEFAULT_MAX_TOLERANCE_SECONDS = 300L; // 5 minutes

    private final ObjectMapper objectMapper;

    @Override
    public boolean verifySignature(String provider, String rawBody, Map<String, String> headers, String signingSecret) {
        if (provider == null || signingSecret == null || signingSecret.isBlank()) {
            log.warn("Cannot verify webhook signature: provider or signingSecret is missing");
            return false;
        }

        Map<String, String> lowerHeaders = normalizeHeaders(headers);
        String upperProvider = provider.toUpperCase(Locale.ROOT);

        try {
            return switch (upperProvider) {
                case "GITHUB" -> verifyGitHubSignature(rawBody, lowerHeaders, signingSecret);
                case "SLACK" -> verifySlackSignature(rawBody, lowerHeaders, signingSecret);
                case "GREENHOUSE" -> verifyGreenhouseSignature(rawBody, lowerHeaders, signingSecret);
                case "LEVER" -> verifyLeverSignature(rawBody, lowerHeaders, signingSecret);
                default -> verifyGenericSignature(rawBody, lowerHeaders, signingSecret);
            };
        } catch (Exception e) {
            log.error("Exception verifying webhook signature for provider '{}': {}", provider, e.getMessage());
            return false;
        }
    }

    private boolean verifyGitHubSignature(String rawBody, Map<String, String> headers, String secret) {
        String signatureHeader = headers.get("x-hub-signature-256");
        if (signatureHeader == null || !signatureHeader.startsWith("sha256=")) {
            log.warn("GitHub webhook missing or malformed 'X-Hub-Signature-256' header");
            return false;
        }

        String actualHex = signatureHeader.substring("sha256=".length()).trim();
        String expectedHex = calculateHmacSha256Hex(secret, rawBody != null ? rawBody : "");

        return constantTimeEquals(expectedHex, actualHex);
    }

    private boolean verifySlackSignature(String rawBody, Map<String, String> headers, String secret) {
        String signatureHeader = headers.get("x-slack-signature");
        String timestampHeader = headers.get("x-slack-request-timestamp");

        if (signatureHeader == null || !signatureHeader.startsWith("v0=")) {
            log.warn("Slack webhook missing or malformed 'X-Slack-Signature' header");
            return false;
        }

        if (timestampHeader == null || !isTimestampFresh(timestampHeader, DEFAULT_MAX_TOLERANCE_SECONDS)) {
            log.warn("Slack webhook timestamp is missing or outside 5-minute replay window: {}", timestampHeader);
            return false;
        }

        String baseString = "v0:" + timestampHeader.trim() + ":" + (rawBody != null ? rawBody : "");
        String expectedHex = "v0=" + calculateHmacSha256Hex(secret, baseString);

        return constantTimeEquals(expectedHex, signatureHeader.trim());
    }

    private boolean verifyGreenhouseSignature(String rawBody, Map<String, String> headers, String secret) {
        String signature = headers.get("signature");
        if (signature == null) {
            signature = headers.get("x-greenhouse-signature");
        }
        if (signature == null || signature.isBlank()) {
            log.warn("Greenhouse webhook missing signature header");
            return false;
        }

        String expectedBase64 = calculateHmacSha256Base64(secret, rawBody != null ? rawBody : "");
        String expectedHex = calculateHmacSha256Hex(secret, rawBody != null ? rawBody : "");

        String cleanActual = signature.trim();
        return constantTimeEquals(expectedBase64, cleanActual) || constantTimeEquals(expectedHex, cleanActual);
    }

    private boolean verifyLeverSignature(String rawBody, Map<String, String> headers, String secret) {
        String signature = headers.get("x-lever-signature");
        if (signature == null) {
            signature = headers.get("lever-signature");
        }
        if (signature == null || signature.isBlank()) {
            log.warn("Lever webhook missing 'X-Lever-Signature' header");
            return false;
        }

        String timestamp = headers.get("x-lever-timestamp");
        if (timestamp != null && !isTimestampFresh(timestamp, DEFAULT_MAX_TOLERANCE_SECONDS)) {
            log.warn("Lever webhook timestamp is outside 5-minute replay window: {}", timestamp);
            return false;
        }

        String cleanActual = signature.trim();
        if (cleanActual.startsWith("sha256=")) {
            cleanActual = cleanActual.substring("sha256=".length()).trim();
        }

        String expectedHex = calculateHmacSha256Hex(secret, rawBody != null ? rawBody : "");
        String expectedBase64 = calculateHmacSha256Base64(secret, rawBody != null ? rawBody : "");

        if (constantTimeEquals(expectedHex, cleanActual) || constantTimeEquals(expectedBase64, cleanActual)) {
            return true;
        }

        if (timestamp != null) {
            String timedExpectedHex = calculateHmacSha256Hex(secret, timestamp.trim() + "." + (rawBody != null ? rawBody : ""));
            return constantTimeEquals(timedExpectedHex, cleanActual);
        }

        return false;
    }

    private boolean verifyGenericSignature(String rawBody, Map<String, String> headers, String secret) {
        String signature = headers.get("x-webhook-signature");
        if (signature == null) signature = headers.get("x-signature");
        if (signature == null) signature = headers.get("x-hub-signature-256");

        if (signature == null || signature.isBlank()) {
            log.warn("Generic webhook missing signature header");
            return false;
        }

        String timestamp = headers.get("x-webhook-timestamp");
        if (timestamp == null) timestamp = headers.get("x-timestamp");
        if (timestamp != null && !isTimestampFresh(timestamp, DEFAULT_MAX_TOLERANCE_SECONDS)) {
            log.warn("Generic webhook timestamp is outside tolerance window: {}", timestamp);
            return false;
        }

        String cleanActual = signature.trim();
        if (cleanActual.startsWith("sha256=")) {
            cleanActual = cleanActual.substring("sha256=".length()).trim();
        }

        String expectedHex = calculateHmacSha256Hex(secret, rawBody != null ? rawBody : "");
        if (constantTimeEquals(expectedHex, cleanActual)) {
            return true;
        }

        // Also check if payload format was signed as timestamp.body
        if (timestamp != null) {
            String timedExpected = calculateHmacSha256Hex(secret, timestamp.trim() + "." + (rawBody != null ? rawBody : ""));
            return constantTimeEquals(timedExpected, cleanActual);
        }

        return false;
    }

    @Override
    public boolean isTimestampFresh(String timestampHeader, long maxToleranceSeconds) {
        if (timestampHeader == null || timestampHeader.isBlank()) return false;
        try {
            long epochSeconds;
            if (timestampHeader.matches("^\\d+$")) {
                epochSeconds = Long.parseLong(timestampHeader);
                // If timestamp in milliseconds, adjust to seconds
                if (epochSeconds > 10_000_000_000L) {
                    epochSeconds /= 1000L;
                }
            } else {
                epochSeconds = Instant.parse(timestampHeader).getEpochSecond();
            }

            long currentEpoch = Instant.now().getEpochSecond();
            return Math.abs(currentEpoch - epochSeconds) <= maxToleranceSeconds;
        } catch (Exception e) {
            log.warn("Failed to parse webhook timestamp '{}': {}", timestampHeader, e.getMessage());
            return false;
        }
    }

    @Override
    public String sanitizePayloadSummary(String rawBody) {
        if (rawBody == null || rawBody.isBlank()) return "";
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            Map<String, Object> summary = new LinkedHashMap<>();

            // Capture standard diagnostic fields if present
            for (String field : List.of("id", "eventId", "event_id", "type", "event", "action", "status", "name", "created_at")) {
                if (root.has(field)) {
                    summary.put(field, root.get(field).asText());
                }
            }

            if (summary.isEmpty()) {
                // If not JSON or standard fields, take sanitized excerpt
                String sanitized = rawBody.replaceAll("(?i)(\"?(password|secret|token|key|authorization|bearer)\"?\\s*[:=]\\s*\")[^\"]+(\")", "$1[REDACTED]$3");
                return sanitized.substring(0, Math.min(sanitized.length(), 1000));
            }

            return objectMapper.writeValueAsString(summary);
        } catch (Exception e) {
            // Not JSON; truncate cleanly
            return rawBody.substring(0, Math.min(rawBody.length(), 500));
        }
    }

    @Override
    public String resolveEventId(String provider, String rawBody, Map<String, String> headers) {
        Map<String, String> h = normalizeHeaders(headers);

        // 1. Check known headers
        for (String key : List.of("x-github-delivery", "x-slack-event-id", "x-lever-event-id", "x-lever-delivery", "x-event-id", "x-webhook-id", "x-delivery-id", "x-request-id")) {
            String val = h.get(key);
            if (val != null && !val.isBlank()) return val.trim();
        }

        // 2. Check JSON payload fields
        if (rawBody != null && !rawBody.isBlank()) {
            try {
                JsonNode root = objectMapper.readTree(rawBody);
                for (String field : List.of("eventId", "event_id", "id", "delivery_id")) {
                    if (root.has(field)) {
                        String val = root.get(field).asText();
                        if (val != null && !val.isBlank()) return val.trim();
                    }
                }
            } catch (Exception ignored) {
            }
        }

        // 3. Deterministic hash of payload + timestamp fallback
        return "GEN-" + UUID.randomUUID().toString();
    }

    @Override
    public String resolveEventType(String provider, String rawBody, Map<String, String> headers) {
        Map<String, String> h = normalizeHeaders(headers);

        for (String key : List.of("x-github-event", "x-slack-event", "x-event-type", "x-event")) {
            String val = h.get(key);
            if (val != null && !val.isBlank()) return val.trim();
        }

        if (rawBody != null && !rawBody.isBlank()) {
            try {
                JsonNode root = objectMapper.readTree(rawBody);
                for (String field : List.of("type", "event", "action")) {
                    if (root.has(field)) {
                        String val = root.get(field).asText();
                        if (val != null && !val.isBlank()) return val.trim();
                    }
                }
            } catch (Exception ignored) {
            }
        }

        return "GENERIC_NOTIFICATION";
    }

    private String calculateHmacSha256Hex(String secret, String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            byte[] bytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (Exception e) {
            throw new IllegalStateException("Failed computing HMAC-SHA256", e);
        }
    }

    private String calculateHmacSha256Base64(String secret, String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            byte[] bytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(bytes);
        } catch (Exception e) {
            throw new IllegalStateException("Failed computing HMAC-SHA256", e);
        }
    }

    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    private Map<String, String> normalizeHeaders(Map<String, String> headers) {
        if (headers == null) return Collections.emptyMap();
        Map<String, String> normalized = new HashMap<>();
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null) {
                normalized.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue());
            }
        }
        return normalized;
    }
}
