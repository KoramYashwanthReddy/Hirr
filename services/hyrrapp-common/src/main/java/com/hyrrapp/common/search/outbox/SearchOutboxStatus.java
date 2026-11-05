package com.hyrrapp.common.search.outbox;

/**
 * Persistence and delivery status of a search outbox event.
 * Events are strictly recorded as PENDING by the business transaction.
 * Only the downstream event backbone publisher (Module 14) may transition to PUBLISHED or FAILED.
 */
public enum SearchOutboxStatus {
    PENDING,
    PUBLISHED,
    FAILED
}

