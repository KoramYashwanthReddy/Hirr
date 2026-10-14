package com.hyrrapp.modules.integration.docs.service.impl;

import com.hyrrapp.modules.integration.docs.dto.WebhookDeveloperDocDto;
import com.hyrrapp.modules.integration.docs.dto.WebhookEventDocDto;
import com.hyrrapp.modules.integration.docs.dto.WebhookSignatureVerifyRequest;
import com.hyrrapp.modules.integration.docs.dto.WebhookSignatureVerifyResponse;
import com.hyrrapp.modules.integration.docs.service.WebhookDeveloperDocService;
import com.hyrrapp.modules.webhook.delivery.WebhookSignature;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

@Slf4j
@Service
public class WebhookDeveloperDocServiceImpl implements WebhookDeveloperDocService {

    @Value("${hyrrapp.webhooks.delivery.max-attempts:5}")
    private int maxAttempts;

    @Value("${hyrrapp.webhooks.delivery.connect-timeout-seconds:5}")
    private int connectTimeoutSeconds;

    @Value("${hyrrapp.webhooks.delivery.request-timeout-seconds:10}")
    private int requestTimeoutSeconds;

    @Override
    public WebhookDeveloperDocDto getWebhookDocumentation() {
        return WebhookDeveloperDocDto.builder()
                .overview("HirrApp delivers real-time HTTP POST notifications for lifecycle, synchronization, workflow, and security events. All deliveries are cryptographically signed using HMAC-SHA256 with exact-byte payload verification.")
                .signatureHeader("X-Hyrr-Signature")
                .signatureAlgorithm("HmacSHA256")
                .exactByteEncoding("UTF-8 raw HTTP request body bytes")
                .standardHeaders(Map.of(
                        "Content-Type", "application/json",
                        "User-Agent", "HirrApp-Webhook/1",
                        "X-Hyrr-Event-Id", "Unique UUID of the triggering event",
                        "X-Hyrr-Delivery-Id", "Unique UUID of the delivery attempt",
                        "X-Hyrr-Event-Type", "Event type key (e.g. INTEGRATION_SYNC_COMPLETED)",
                        "X-Hyrr-Signature", "v1=<hex-encoded HMAC-SHA256 hash>"
                ))
                .retryPolicy("At-least-once delivery with exponential backoff on retryable HTTP statuses (408, 429, 5xx) and network timeouts. Non-retryable statuses (3xx, 4xx except 408/429) fail permanently.")
                .maxAttempts(maxAttempts)
                .connectTimeoutSeconds(connectTimeoutSeconds)
                .requestTimeoutSeconds(requestTimeoutSeconds)
                .maxResponsePayloadBytes(64 * 1024)
                .deadLetterPolicy("When max retry attempts are exhausted, the delivery transitions to DEAD_LETTERED. Dead letters are recorded in the dead-letter queue and can be replayed via POST /api/v1/webhooks/recovery/replay.")
                .supportedEvents(buildSupportedEvents())
                .verificationCodeSamples(buildVerificationCodeSamples())
                .build();
    }

    @Override
    public WebhookSignatureVerifyResponse verifySignature(WebhookSignatureVerifyRequest request) {
        if (request == null || request.getSecret() == null || request.getPayload() == null) {
            return WebhookSignatureVerifyResponse.builder()
                    .valid(false)
                    .algorithm("HmacSHA256")
                    .message("Secret and payload are strictly required")
                    .build();
        }

        byte[] payloadBytes = request.getPayload().getBytes(StandardCharsets.UTF_8);
        String computedSignature;
        try {
            computedSignature = WebhookSignature.headerValue(request.getSecret().trim(), payloadBytes);
        } catch (Exception e) {
            log.error("Failed to compute webhook signature: {}", e.getMessage());
            return WebhookSignatureVerifyResponse.builder()
                    .valid(false)
                    .algorithm("HmacSHA256")
                    .message("Signature computation error: " + e.getMessage())
                    .build();
        }

        String provided = request.getSignatureHeader() != null ? request.getSignatureHeader().trim() : null;
        boolean matches = false;
        String message;

        if (provided == null || provided.isBlank()) {
            message = "Signature calculated successfully (no existing signature provided for comparison)";
        } else {
            // Constant-time comparison to prevent timing attacks
            matches = MessageDigest.isEqual(
                    computedSignature.getBytes(StandardCharsets.UTF_8),
                    provided.getBytes(StandardCharsets.UTF_8)
            );
            message = matches ? "Signature matches perfectly! Cryptographic authenticity verified."
                              : "Signature mismatch! Verify your webhook signing secret and payload encoding.";
        }

        return WebhookSignatureVerifyResponse.builder()
                .valid(matches || (provided == null || provided.isBlank()))
                .computedSignature(computedSignature)
                .providedSignature(provided)
                .algorithm("HmacSHA256")
                .message(message)
                .payloadByteLength(payloadBytes.length)
                .build();
    }

    private List<WebhookEventDocDto> buildSupportedEvents() {
        List<WebhookEventDocDto> events = new ArrayList<>();

        events.add(WebhookEventDocDto.builder()
                .eventType("INTEGRATION_SYNC_COMPLETED")
                .category("Synchronization")
                .description("Triggered when a bi-directional integration synchronization run successfully completes.")
                .payloadSchema(Map.of(
                        "eventId", "string (UUID)",
                        "eventType", "string",
                        "timestamp", "string (ISO-8601)",
                        "data", Map.of(
                                "integrationId", "integer",
                                "provider", "string",
                                "recordsProcessed", "integer",
                                "recordsUpdated", "integer",
                                "status", "string (COMPLETED)"
                        )
                ))
                .samplePayload("{\n  \"eventId\": \"a1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d\",\n  \"eventType\": \"INTEGRATION_SYNC_COMPLETED\",\n  \"timestamp\": \"2026-10-13T12:00:00Z\",\n  \"data\": {\n    \"integrationId\": 101,\n    \"provider\": \"WORKDAY\",\n    \"recordsProcessed\": 450,\n    \"recordsUpdated\": 12,\n    \"status\": \"COMPLETED\"\n  }\n}")
                .build());

        events.add(WebhookEventDocDto.builder()
                .eventType("INTEGRATION_SYNC_FAILED")
                .category("Synchronization")
                .description("Triggered when an integration sync encounters a non-recoverable provider error.")
                .payloadSchema(Map.of(
                        "eventId", "string (UUID)",
                        "eventType", "string",
                        "timestamp", "string (ISO-8601)",
                        "data", Map.of(
                                "integrationId", "integer",
                                "provider", "string",
                                "errorCode", "string",
                                "errorMessage", "string"
                        )
                ))
                .samplePayload("{\n  \"eventId\": \"b2c3d4e5-f6a7-8b9c-0d1e-2f3a4b5c6d7e\",\n  \"eventType\": \"INTEGRATION_SYNC_FAILED\",\n  \"timestamp\": \"2026-10-13T12:05:00Z\",\n  \"data\": {\n    \"integrationId\": 102,\n    \"provider\": \"SALESFORCE\",\n    \"errorCode\": \"PROVIDER_TIMEOUT\",\n    \"errorMessage\": \"Upstream provider gateway timed out after 30000ms\"\n  }\n}")
                .build());

        events.add(WebhookEventDocDto.builder()
                .eventType("WORKFLOW_TRIGGERED")
                .category("Automation")
                .description("Triggered when an automated integration workflow executes an action rule.")
                .payloadSchema(Map.of(
                        "eventId", "string (UUID)",
                        "eventType", "string",
                        "timestamp", "string (ISO-8601)",
                        "data", Map.of(
                                "workflowId", "integer",
                                "ruleName", "string",
                                "targetAction", "string"
                        )
                ))
                .samplePayload("{\n  \"eventId\": \"c3d4e5f6-a7b8-9c0d-1e2f-3a4b5c6d7e8f\",\n  \"eventType\": \"WORKFLOW_TRIGGERED\",\n  \"timestamp\": \"2026-10-13T12:10:00Z\",\n  \"data\": {\n    \"workflowId\": 45,\n    \"ruleName\": \"Candidate Stage Change -> Slack Alert\",\n    \"targetAction\": \"SLACK_MESSAGE_DISPATCH\"\n  }\n}")
                .build());

        events.add(WebhookEventDocDto.builder()
                .eventType("SECURITY_ALERT_FIRED")
                .category("Security & Governance")
                .description("Triggered when security surveillance detects repeated authorization failures or integrity anomalies.")
                .payloadSchema(Map.of(
                        "eventId", "string (UUID)",
                        "eventType", "string",
                        "timestamp", "string (ISO-8601)",
                        "data", Map.of(
                                "incidentId", "integer",
                                "severity", "string (WARNING/ERROR/CRITICAL)",
                                "title", "string",
                                "occurrenceCount", "integer"
                        )
                ))
                .samplePayload("{\n  \"eventId\": \"d4e5f6a7-b8c9-0d1e-2f3a-4b5c6d7e8f9a\",\n  \"eventType\": \"SECURITY_ALERT_FIRED\",\n  \"timestamp\": \"2026-10-13T12:15:00Z\",\n  \"data\": {\n    \"incidentId\": 88,\n    \"severity\": \"WARNING\",\n    \"title\": \"Repeated Authorization Failures Detected\",\n    \"occurrenceCount\": 5\n  }\n}")
                .build());

        events.add(WebhookEventDocDto.builder()
                .eventType("CONFIG_PROMOTED")
                .category("Environment & Change")
                .description("Triggered when an integration configuration is promoted between environments.")
                .payloadSchema(Map.of(
                        "eventId", "string (UUID)",
                        "eventType", "string",
                        "timestamp", "string (ISO-8601)",
                        "data", Map.of(
                                "sourceEnvironment", "string",
                                "targetEnvironment", "string",
                                "versionChecksum", "string"
                        )
                ))
                .samplePayload("{\n  \"eventId\": \"e5f6a7b8-c9d0-1e2f-3a4b-5c6d7e8f9a0b\",\n  \"eventType\": \"CONFIG_PROMOTED\",\n  \"timestamp\": \"2026-10-13T12:20:00Z\",\n  \"data\": {\n    \"sourceEnvironment\": \"STAGING\",\n    \"targetEnvironment\": \"PRODUCTION\",\n    \"versionChecksum\": \"7f83b1657ff1fc53b92dc18148a1d65dfc2d4b1fa3d677284addd200126d9069\"\n  }\n}")
                .build());

        return events;
    }

    private Map<String, String> buildVerificationCodeSamples() {
        Map<String, String> samples = new LinkedHashMap<>();

        samples.put("Java 21",
                """
                import javax.crypto.Mac;
                import javax.crypto.spec.SecretKeySpec;
                import java.nio.charset.StandardCharsets;
                import java.security.MessageDigest;
                import java.util.HexFormat;

                public class WebhookVerifier {
                    public static boolean verify(String secret, byte[] rawBody, String signatureHeader) {
                        try {
                            Mac mac = Mac.getInstance("HmacSHA256");
                            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
                            String computed = "v1=" + HexFormat.of().formatHex(mac.doFinal(rawBody));
                            return MessageDigest.isEqual(
                                computed.getBytes(StandardCharsets.UTF_8),
                                signatureHeader.getBytes(StandardCharsets.UTF_8)
                            );
                        } catch (Exception ex) {
                            return false;
                        }
                    }
                }
                """);

        samples.put("Node.js (JavaScript)",
                """
                const crypto = require('crypto');

                function verifyWebhookSignature(secret, rawBodyBuffer, signatureHeader) {
                    const hmac = crypto.createHmac('sha256', secret);
                    hmac.update(rawBodyBuffer);
                    const computedSignature = 'v1=' + hmac.digest('hex');
                    
                    const computedBuf = Buffer.from(computedSignature, 'utf8');
                    const receivedBuf = Buffer.from(signatureHeader || '', 'utf8');
                    
                    if (computedBuf.length !== receivedBuf.length) {
                        return false;
                    }
                    return crypto.timingSafeEqual(computedBuf, receivedBuf);
                }
                """);

        samples.put("Python 3",
                """
                import hmac
                import hashlib

                def verify_webhook_signature(secret: str, raw_body_bytes: bytes, signature_header: str) -> bool:
                    computed = "v1=" + hmac.new(
                        secret.encode('utf-8'),
                        raw_body_bytes,
                        hashlib.sha256
                    ).hexdigest()
                    return hmac.compare_digest(computed, signature_header)
                """);

        samples.put("cURL (Testing Endpoint)",
                """
                # Inspect your webhook endpoint deliveries
                curl -X GET "https://api.hyrrapp.com/api/v1/webhooks/endpoints/1/deliveries" \\
                  -H "Authorization: Bearer YOUR_ACCESS_TOKEN" \\
                  -H "Accept: application/json"
                """);

        return samples;
    }
}
