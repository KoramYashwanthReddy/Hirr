package com.hyrrapp.modules.billing.entity;

/**
 * Standard classification for document generation and delivery failures.
 */
public enum InvoiceDeliveryFailureClassification {
    NONE,
    TRANSIENT_NETWORK,
    INVALID_RECIPIENT,
    TEMPLATE_ERROR,
    STORAGE_UNAVAILABLE,
    RATE_LIMIT_EXCEEDED,
    PERMANENT_CONFIGURATION,
    SNAPSHOT_INTEGRITY_MISMATCH
}
