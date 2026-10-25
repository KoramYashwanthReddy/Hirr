package com.hyrrapp.modules.persistence.migration;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

/**
 * Summary outcome of a data migration reconciliation run (Module 13).
 */
@Getter
@Builder
public class ReconciliationSummary {

    private final String datasetName;
    private final long sourceCount;
    private final long targetCount;
    private final long orphanedCount;
    private final long discrepancyCount;
    private final ReconciliationStatus status;
    private final LocalDateTime reconciledAt;
    private final String notes;

    public enum ReconciliationStatus {
        MATCHED,
        DISCREPANCY,
        ORPHANED_DATA,
        FAILED
    }

    public boolean isConsistent() {
        return status == ReconciliationStatus.MATCHED && discrepancyCount == 0 && orphanedCount == 0;
    }
}
