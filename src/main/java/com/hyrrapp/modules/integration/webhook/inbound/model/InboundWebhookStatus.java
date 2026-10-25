package com.hyrrapp.modules.integration.webhook.inbound.model;

/**
 * Status lifecycle of an inbound webhook event received from an external integration provider.
 */
public enum InboundWebhookStatus {
    /**
     * Event payload received and recorded, pending verification or execution.
     */
    RECEIVED,

    /**
     * Cryptographic signature verified and business handler successfully executed.
     */
    PROCESSED,

    /**
     * Event deduplicated; identical provider and eventId was previously processed.
     */
    DUPLICATE,

    /**
     * Cryptographic signature verification failed or timestamp expired.
     */
    REJECTED,

    /**
     * Downstream processing failure occurred during business execution.
     */
    FAILED
}
