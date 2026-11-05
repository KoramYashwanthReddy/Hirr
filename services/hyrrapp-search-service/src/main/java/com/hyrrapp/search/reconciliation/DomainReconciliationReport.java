package com.hyrrapp.search.reconciliation;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.Builder;
import lombok.Getter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Audit report capturing reconciliation metrics and sampled discrepancies for a single domain.
 */
@Getter
@Builder
public class DomainReconciliationReport implements Serializable {

    private final IndexFamily domain;
    private final ReconciliationRunState status;
    private final boolean dryRun;
    private final long scannedCount;
    private final long missingCount;
    private final long staleCount;
    private final long orphanedCount;
    private final long ineligibleCount;
    private final long repairedCount;
    private final long skippedCount;
    private final long failedCount;
    private final LocalDateTime startedAt;
    private final LocalDateTime completedAt;
    private final String errorMessage;

    @Builder.Default
    private final List<DiscrepancyItem> discrepancyItems = new ArrayList<>();

    public List<DiscrepancyItem> getDiscrepancyItems() {
        return discrepancyItems != null ? Collections.unmodifiableList(discrepancyItems) : Collections.emptyList();
    }
}

