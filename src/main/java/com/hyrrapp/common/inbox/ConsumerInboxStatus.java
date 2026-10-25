package com.hyrrapp.common.inbox;

/**
 * Lifecycle states of an event record in the Consumer Inbox (Module 21).
 */
public enum ConsumerInboxStatus {
    /** Event has been received from Kafka transport but processing not yet begun */
    RECEIVED,

    /** Actively claimed and being processed by a consumer worker within a time-bounded lease */
    PROCESSING,

    /** Successfully processed; business transaction committed; terminal success state */
    PROCESSED,

    /** Transient failure occurred; eligible for retry after backoff */
    RETRY_PENDING,

    /** Permanent poison event or retry budget exhausted; routed to DLQ or quarantined */
    DEAD_LETTER
}
