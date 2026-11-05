package com.hyrrapp.search.recovery;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Structured disaster recovery plan capturing end-to-end recovery operations and evidence (Module 52).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchRecoveryPlan {

    /**
     * Unique disaster recovery run identifier.
     */
    private String recoveryId;

    /**
     * Triggering failure scenario.
     */
    private SearchRecoveryScenario scenario;

    /**
     * Managed index family being recovered.
     */
    private IndexFamily family;

    /**
     * Physical recovery index name (e.g. "hirrapp_jobs_recovered_v1").
     */
    private String targetPhysicalIndex;

    /**
     * Original or prior physical index before recovery.
     */
    private String priorPhysicalIndex;

    /**
     * Schema version of recovered index.
     */
    private int schemaVersion;

    /**
     * Canonical read alias to attach post-recovery.
     */
    private String readAlias;

    /**
     * Canonical write alias to attach post-recovery.
     */
    private String writeAlias;

    /**
     * Current lifecycle state of recovery workflow.
     */
    @Builder.Default
    private SearchRecoveryStatus status = SearchRecoveryStatus.PLANNED;

    /**
     * Authoritative source data store ("PostgreSQL").
     */
    @Builder.Default
    private String sourceDataStore = "PostgreSQL";

    /**
     * True if preflight infrastructure checks passed.
     */
    private boolean preconditionsSatisfied;

    /**
     * Authoritative record count in PostgreSQL source store.
     */
    private long sourceRecordCount;

    /**
     * Successfully reconstructed and indexed document count.
     */
    private long recoveredDocumentCount;

    /**
     * Total discrepancies observed during consistency verification.
     */
    private long discrepancyCount;

    /**
     * Total anti-resurrection tombstones enforced (deleted records suppressed).
     */
    private long tombstonesEnforced;

    /**
     * True if pre-cutover consistency gate passed.
     */
    private boolean consistencyVerified;

    /**
     * True if dual-tier caches were purged post-recovery.
     */
    private boolean cachesPurged;

    /**
     * True if post-recovery tenant isolation verification passed.
     */
    private boolean tenantIsolationVerified;

    /**
     * True if post-recovery authorization verification passed.
     */
    private boolean authorizationVerified;

    /**
     * Failure reason or error description if applicable.
     */
    private String failureReason;

    /**
     * SRE or Admin initiator.
     */
    private String initiator;

    /**
     * W3C trace correlation identifier.
     */
    private String correlationId;

    /**
     * Timestamps.
     */
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
}

