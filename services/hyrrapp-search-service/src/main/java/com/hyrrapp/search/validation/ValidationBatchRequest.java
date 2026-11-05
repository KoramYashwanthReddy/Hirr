package com.hyrrapp.search.validation;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Execution parameters for a bounded HUSP search data validation run.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidationBatchRequest {

    private String runId;

    /**
     * Target index domain (e.g. JOB, CANDIDATE, COMPANY, DOCUMENT).
     * If null, validates all managed domains sequentially.
     */
    private IndexFamily domain;

    /**
     * Optional tenant scope filter. If non-null, validates only entities belonging to this tenant.
     */
    private Long tenantId;

    /**
     * Keyset pagination batch size (default: 100, max: 1000).
     */
    @Builder.Default
    private int batchSize = 100;

    /**
     * Maximum number of source records to scan. If null, scans entire authoritative table.
     */
    private Long maxRecords;

    /**
     * Dry run safety flag (defaults to true; validation never mutates search data).
     */
    @Builder.Default
    private boolean dryRun = true;

    public int getEffectiveBatchSize() {
        if (batchSize <= 0) {
            return 100;
        }
        return Math.min(batchSize, 1000);
    }
}

