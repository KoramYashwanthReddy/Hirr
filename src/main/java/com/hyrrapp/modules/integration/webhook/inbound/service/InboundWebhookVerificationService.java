package com.hyrrapp.modules.integration.webhook.inbound.service;

import java.util.Map;

/**
 * Cryptographic verification engine for inbound webhooks received from external integration providers.
 */
public interface InboundWebhookVerificationService {

    /**
     * Verifies the cryptographic signature and timestamp of an inbound webhook request.
     *
     * @param provider the integration provider name (e.g. "GITHUB", "SLACK", "GREENHOUSE", "GENERIC")
     * @param rawBody the exact raw HTTP request body bytes as string
     * @param headers incoming HTTP headers map
     * @param signingSecret the pre-shared signing secret
     * @return true if signature is valid and within replay tolerance window, false otherwise
     */
    boolean verifySignature(String provider, String rawBody, Map<String, String> headers, String signingSecret);

    /**
     * Checks whether an inbound timestamp header is within the configured replay tolerance window.
     *
     * @param timestampHeader the timestamp string (Unix epoch seconds or ISO-8601)
     * @param maxToleranceSeconds the maximum allowed drift in seconds (typically 300s / 5 minutes)
     * @return true if fresh, false if expired or unparseable
     */
    boolean isTimestampFresh(String timestampHeader, long maxToleranceSeconds);

    /**
     * Produces a sanitized, secret-redacted summary of the inbound payload suitable for audit storage.
     *
     * @param rawBody raw request body
     * @return sanitized summary excerpt (max 2000 chars)
     */
    String sanitizePayloadSummary(String rawBody);

    /**
     * Extracts or generates the external event identifier from headers or body.
     */
    String resolveEventId(String provider, String rawBody, Map<String, String> headers);

    /**
     * Extracts the event type (e.g. "push", "app_mention", "candidate_stage_change") from headers or body.
     */
    String resolveEventType(String provider, String rawBody, Map<String, String> headers);
}
