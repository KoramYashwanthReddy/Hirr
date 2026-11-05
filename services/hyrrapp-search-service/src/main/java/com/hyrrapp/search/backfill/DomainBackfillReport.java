package com.hyrrapp.search.backfill;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Execution metrics and outcome summary for a specific domain backfill operation.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DomainBackfillReport {

    private IndexFamily domain;
    private BackfillRunStatus status;
    private Long lastProcessedId;
    private long discoveredCount;
    private long eligibleCount;
    private long indexedCount;
    private long skippedCount;
    private long failedCount;
    private boolean dryRun;

    @Builder.Default
    private List<String> errorDetails = new ArrayList<>();

    public void addError(String error) {
        if (error != null && !error.isBlank()) {
            if (this.errorDetails == null) {
                this.errorDetails = new ArrayList<>();
            }
            if (this.errorDetails.size() < 100) {
                this.errorDetails.add(error);
            }
        }
    }
}

