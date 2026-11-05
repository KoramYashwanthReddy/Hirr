package com.hyrrapp.search.reconciliation;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.*;

/**
 * Execution request parameters for a bounded reconciliation run.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationBatchRequest {

    /**
     * Unique run identifier. Auto-generated if not supplied.
     */
    private String runId;

    /**
     * Specific index family to reconcile, or null to reconcile all managed families.
     */
    private IndexFamily domain;

    /**
     * Optional tenant scope restriction. If non-null, only entities for this tenant are processed.
     */
    private Long tenantId;

    /**
     * Dry-run mode flag. When true (default), identifies discrepancies without modifying OpenSearch.
     */
    @Builder.Default
    private boolean dryRun = true;

    /**
     * Number of source records to process per bounded pagination batch. Default: 50.
     */
    @Builder.Default
    private int batchSize = 50;

    /**
     * Maximum records to examine in this run. Null indicates unbounded (process entire table).
     */
    private Long maxRecords;

    /**
     * Whether to automatically apply repairs when dryRun is false.
     */
    @Builder.Default
    private boolean autoRepair = false;

    public int getEffectiveBatchSize() {
        if (batchSize <= 0) {
            return 50;
        }
        return Math.min(batchSize, 500); // capped to prevent memory pressure
    }
}

