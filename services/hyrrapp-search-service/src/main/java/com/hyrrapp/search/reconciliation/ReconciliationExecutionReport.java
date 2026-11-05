package com.hyrrapp.search.reconciliation;

import lombok.Builder;
import lombok.Getter;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;

/**
 * Top-level audit report consolidating reconciliation outcomes across all executed domains.
 */
@Getter
@Builder
public class ReconciliationExecutionReport implements Serializable {

    private final String runId;
    private final boolean dryRun;
    private final ReconciliationRunState overallStatus;
    private final LocalDateTime startedAt;
    private final LocalDateTime completedAt;
    private final long totalScanned;
    private final long totalDiscrepancies;
    private final long totalRepaired;
    private final long totalSkipped;
    private final long totalFailed;
    private final long durationMs;
    private final Map<String, DomainReconciliationReport> domainReports;

    public Map<String, DomainReconciliationReport> getDomainReports() {
        return domainReports != null ? Collections.unmodifiableMap(domainReports) : Collections.emptyMap();
    }
}

