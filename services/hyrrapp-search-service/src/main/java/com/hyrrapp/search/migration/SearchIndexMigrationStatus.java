package com.hyrrapp.search.migration;

/**
 * Lifecycle states of an index migration and zero-downtime reindexing workflow (Module 51).
 */
public enum SearchIndexMigrationStatus {
    /**
     * Migration plan has been initialized and registered.
     */
    PLANNED,

    /**
     * Provisioning target replacement index on OpenSearch cluster.
     */
    TARGET_PROVISIONING,

    /**
     * Target replacement index successfully provisioned with strict schema.
     */
    TARGET_PROVISIONED,

    /**
     * Historical data extraction and bounded bulk indexing in progress.
     */
    BACKFILLING,

    /**
     * Historical data backfill successfully completed.
     */
    BACKFILLED,

    /**
     * Reconciling concurrent CDC outbox events and verifying tombstones.
     */
    RECONCILING,

    /**
     * Executing source-to-index consistency validation.
     */
    VERIFYING,

    /**
     * Consistency validation passed; ready for zero-downtime cutover.
     */
    VERIFIED,

    /**
     * Atomic alias swap in progress.
     */
    CUTOVER_IN_PROGRESS,

    /**
     * Cutover completed; traffic routed to replacement index; cache evicted.
     */
    COMPLETED,

    /**
     * Reverted back to source index due to post-cutover anomaly or manual intervention.
     */
    ROLLED_BACK,

    /**
     * Migration failed pre-cutover; active search was not disrupted.
     */
    FAILED,

    /**
     * Migration cancelled by operator before cutover.
     */
    ABORTED;

    public boolean isTerminal() {
        return this == COMPLETED || this == ROLLED_BACK || this == FAILED || this == ABORTED;
    }

    public boolean isReadyForCutover() {
        return this == VERIFIED;
    }
}

