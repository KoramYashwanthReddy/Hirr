package com.hyrrapp.search.recovery;

/**
 * Recognized failure scenarios for HUSP search disaster recovery (Module 52 Scope F).
 */
public enum SearchRecoveryScenario {
    /**
     * Accidental physical index deletion or unmapping on OpenSearch cluster.
     */
    INDEX_ACCIDENTAL_DELETION,

    /**
     * Index mapping corruption, Lucene segment corruption, or unparseable document fields.
     */
    INDEX_CORRUPTION,

    /**
     * Complete OpenSearch cluster outage or network partition.
     */
    OPENSEARCH_INFRASTRUCTURE_OUTAGE,

    /**
     * Asynchronous CDC outbox synchronization backlog or consumer partition loss.
     */
    SYNC_BACKLOG_DESYNCHRONIZATION,

    /**
     * Redis cache corruption, eviction failure, or redis cluster partition.
     */
    REDIS_CACHE_CORRUPTION,

    /**
     * Authoritative PostgreSQL database restore requiring search index resynchronization.
     */
    POSTGRESQL_SOURCE_RESTORATION,

    /**
     * Aborted, interrupted, or inconsistent index migration (Module 51).
     */
    INTERRUPTED_MIGRATION,

    /**
     * Restoring a stale or corrupted OpenSearch snapshot.
     */
    FAILED_SNAPSHOT_RESTORATION
}

