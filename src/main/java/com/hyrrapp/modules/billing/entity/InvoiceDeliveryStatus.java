package com.hyrrapp.modules.billing.entity;

/**
 * Lifecycle status of an invoice document delivery operation.
 */
public enum InvoiceDeliveryStatus {
    QUEUED,
    SENDING,
    SENT,
    DELIVERED,
    FAILED,
    RETRY_PENDING,
    BOUNCED
}
