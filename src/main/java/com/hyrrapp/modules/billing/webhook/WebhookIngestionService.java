package com.hyrrapp.modules.billing.webhook;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;

/**
 * Service handling raw webhook ingress, authentication, payload preservation,
 * fail-closed secret validation, deduplication, and durable persistence.
 */
public interface WebhookIngestionService {

    /**
     * Ingests and authenticates an incoming webhook payload from a payment provider.
     * Guarantees durable acceptance before acknowledging 200 OK to the provider.
     *
     * @param provider payment provider (e.g., RAZORPAY)
     * @param rawPayload raw HTTP request body bytes/string as received from socket
     * @param signature provider signature header (e.g. X-Razorpay-Signature)
     * @param headerEventId optional provider event id header (e.g. X-Razorpay-Event-Id)
     * @return WebhookIngestionResult indicating accepted, duplicate, or rejected status
     */
    WebhookIngestionResult ingestWebhook(PaymentProviderType provider, String rawPayload, String signature, String headerEventId);

    WebhookIngestionResult ingestWebhookBytes(PaymentProviderType provider, byte[] rawPayloadBytes, String signature, String headerEventId);
}
