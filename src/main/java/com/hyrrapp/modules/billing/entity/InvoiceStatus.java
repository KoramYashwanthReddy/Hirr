package com.hyrrapp.modules.billing.entity;

/**
 * Authoritative financial lifecycle state of a billing invoice.
 */
public enum InvoiceStatus {
    DRAFT,
    FINALIZED,
    ISSUED,
    PAYMENT_PENDING,
    PAID,
    PARTIALLY_PAID,
    OVERDUE,
    VOID,
    CANCELLED,
    UNCOLLECTIBLE
}
