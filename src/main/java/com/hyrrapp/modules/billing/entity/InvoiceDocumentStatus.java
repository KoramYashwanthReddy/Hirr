package com.hyrrapp.modules.billing.entity;

/**
 * Status of document (PDF) generation and storage for an invoice.
 */
public enum InvoiceDocumentStatus {
    PENDING,
    PENDING_GENERATION,
    GENERATING,
    GENERATED,
    STORED,
    GENERATION_FAILED,
    STORAGE_FAILED,
    FAILED,
    RETIRED
}
