package com.hyrrapp.search.migration;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Migration plan capturing the end-to-end state of an index migration (Module 51).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchIndexMigrationPlan {

    /**
     * Unique identifier for the migration execution.
     */
    private String migrationId;

    /**
     * Managed index family being migrated (JOB, CANDIDATE, COMPANY, DOCUMENT).
     */
    private IndexFamily family;

    /**
     * Current source physical index (e.g. "hirrapp_jobs_v1").
     */
    private String sourcePhysicalIndex;

    /**
     * Target replacement physical index (e.g. "hirrapp_jobs_v2").
     */
    private String targetPhysicalIndex;

    /**
     * Schema version of source index.
     */
    private int sourceSchemaVersion;

    /**
     * Schema version of target index.
     */
    private int targetSchemaVersion;

    /**
     * Canonical read alias pointing to the active physical index.
     */
    private String readAlias;

    /**
     * Canonical write alias pointing to the active physical index.
     */
    private String writeAlias;

    /**
     * Current lifecycle state of this migration run.
     */
    @Builder.Default
    private SearchIndexMigrationStatus status = SearchIndexMigrationStatus.PLANNED;

    /**
     * Timestamp when the migration was planned.
     */
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    /**
     * Timestamp when backfill execution started.
     */
    private LocalDateTime startedAt;

    /**
     * Timestamp when migration finished (completed, rolled back, or failed).
     */
    private LocalDateTime completedAt;

    /**
     * Historical backfill statistics.
     */
    private long totalDiscovered;
    private long totalBackfilled;
    private long totalSkipped;
    private long totalFailed;

    /**
     * True if source-to-index consistency verification gate passed.
     */
    private boolean consistencyVerified;

    /**
     * Failure or rollback explanation if applicable.
     */
    private String failureReason;

    /**
     * Operator / actor initiating the migration.
     */
    private String initiator;

    /**
     * W3C / distributed tracing correlation identifier.
     */
    private String correlationId;
}

