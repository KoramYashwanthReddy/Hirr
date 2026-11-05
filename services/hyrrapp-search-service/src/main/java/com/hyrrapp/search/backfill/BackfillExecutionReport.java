package com.hyrrapp.search.backfill;

import com.hyrrapp.search.index.multitenant.IndexFamily;
import lombok.*;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Comprehensive execution report covering all domains for a given backfill run.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackfillExecutionReport {

    private String runId;
    private BackfillRunStatus status;
    private boolean dryRun;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private long durationMs;

    @Builder.Default
    private Map<IndexFamily, DomainBackfillReport> domainReports = new LinkedHashMap<>();

    private long totalDiscovered;
    private long totalEligible;
    private long totalIndexed;
    private long totalSkipped;
    private long totalFailed;
    private String errorMessage;

    public void addDomainReport(IndexFamily family, DomainBackfillReport report) {
        if (domainReports == null) {
            domainReports = new LinkedHashMap<>();
        }
        domainReports.put(family, report);
        recomputeTotals();
    }

    public void recomputeTotals() {
        if (domainReports == null) return;
        this.totalDiscovered = domainReports.values().stream().mapToLong(DomainBackfillReport::getDiscoveredCount).sum();
        this.totalEligible = domainReports.values().stream().mapToLong(DomainBackfillReport::getEligibleCount).sum();
        this.totalIndexed = domainReports.values().stream().mapToLong(DomainBackfillReport::getIndexedCount).sum();
        this.totalSkipped = domainReports.values().stream().mapToLong(DomainBackfillReport::getSkippedCount).sum();
        this.totalFailed = domainReports.values().stream().mapToLong(DomainBackfillReport::getFailedCount).sum();

        boolean anyFailed = domainReports.values().stream().anyMatch(r -> r.getStatus() == BackfillRunStatus.FAILED);
        boolean anyError = domainReports.values().stream().anyMatch(r -> r.getStatus() == BackfillRunStatus.COMPLETED_WITH_ERRORS || r.getFailedCount() > 0);

        if (anyFailed) {
            this.status = BackfillRunStatus.FAILED;
        } else if (anyError) {
            this.status = BackfillRunStatus.COMPLETED_WITH_ERRORS;
        } else {
            this.status = BackfillRunStatus.COMPLETED;
        }
    }
}

