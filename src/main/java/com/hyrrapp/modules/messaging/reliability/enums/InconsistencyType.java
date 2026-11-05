package com.hyrrapp.modules.messaging.reliability.enums;

/**
 * Types of event-processing inconsistencies detected during reconciliation (Module 36).
 */
public enum InconsistencyType {
    STUCK_OUTBOX_PENDING,
    ORPHANED_OUTBOX_PROCESSING,
    OUTBOX_DEAD_LETTER,
    STUCK_INBOX_PROCESSING,
    UNCONSUMED_OUTBOX,
    DUPLICATE_INBOX_ATTEMPTS,
    SCHEMA_MISMATCH
}

