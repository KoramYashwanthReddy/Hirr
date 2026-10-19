package com.hyrrapp.modules.billing.reconciliation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationOverviewDto {
    private ReconciliationRunResponseDto latestRun;
    private ReconciliationRunResponseDto lastSuccessfulRun;
    private long totalOpenExceptions;
    private long openExceptionsCount;
    private long criticalExceptions;
    private long criticalExceptionsCount;
    private long highExceptions;
    private long mediumExceptions;
    private long lowExceptions;
    private long slaBreachedCount;
    private long slaBreachesCount;
    private long unresolvedProviderCount;
    private long unresolvedPaymentsCount;
    private long ledgerIntegrityCount;
    private String latestRunStatus;
    private boolean providerAvailable;
    private Map<String, Long> categoryBreakdown;
    private Map<String, Long> severityBreakdown;
    private double resolutionRatePercentage;
    private LocalDateTime generatedAt;
}
