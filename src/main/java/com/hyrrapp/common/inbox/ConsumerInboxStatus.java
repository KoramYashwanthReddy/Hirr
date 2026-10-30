package com.hyrrapp.common.inbox;

/**
 * Lifecycle states of an event record in the Consumer Inbox (Modules 21 & 30).
 */
public enum ConsumerInboxStatus {
    /** Event has been received from transport but processing not yet begun */
    RECEIVED,

    /** Actively claimed and being processed by a consumer worker within a time-bounded lease */
    PROCESSING,

    /** Successfully processed; business transaction committed; terminal success state */
    PROCESSED,

    /** Successfully processed synonym (Module 30 state machine specification) */
    COMPLETED,

    /** Transient failure occurred; eligible for retry after backoff */
    RETRY_PENDING,

    /** Permanent poison event or retry budget exhausted; routed to DLQ or quarantined */
    DEAD_LETTER,

    /** Non-retryable poison event quarantined with error diagnostics */
    QUARANTINED,

    /** Permanent business or validation failure */
    FAILED_PERMANENTLY;

    public boolean isTerminal() {
        return this == PROCESSED || this == COMPLETED || this == DEAD_LETTER || this == QUARANTINED || this == FAILED_PERMANENTLY;
    }

    public boolean isSuccessful() {
        return this == PROCESSED || this == COMPLETED;
    }
}

