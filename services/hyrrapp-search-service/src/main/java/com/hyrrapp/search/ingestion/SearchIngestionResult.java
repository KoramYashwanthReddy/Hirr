package com.hyrrapp.search.ingestion;

/**
 * Outcome classification for HUSP search event ingestion.
 */
public enum SearchIngestionResult {
    /**
     * Document was successfully indexed or updated in OpenSearch.
     */
    SUCCESS_INDEXED,

    /**
     * Document was successfully removed from OpenSearch (for deletion or unpublish actions).
     */
    SUCCESS_DELETED,

    /**
     * Entity was skipped because it is ineligible for search (e.g. Draft, Archived, Private).
     */
    SUCCESS_SKIPPED_INELIGIBLE,

    /**
     * Event was skipped because it was already processed (idempotency ledger check).
     */
    SUCCESS_SKIPPED_DUPLICATE,

    /**
     * Event was skipped because a newer aggregate version was already indexed (stale event protection).
     */
    SUCCESS_SKIPPED_STALE,

    /**
     * Permanent failure or poison pill safely quarantined to Dead-Letter Topic.
     */
    FAILED_POISON_QUARANTINED,

    /**
     * Transient failure (OpenSearch down, network timeout) requiring retry.
     */
    FAILED_RETRYABLE
}

