package com.hyrrapp.modules.referral.budget.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralConcurrencyDiagnosticsDto {
    private long totalPessimisticLocksAcquired;
    private long totalOptimisticConflictsDetected;
    private long totalOptimisticRetriesSucceeded;
    private long totalOptimisticRetriesExhausted;
    private long totalDeadlocksSuppressed;
    private long totalIdempotencyReplays;
    private long totalConcurrentTransitionsBlocked;
    private Map<String, Long> conflictsByType;
    private List<ConcurrencyConflictRecord> recentConflicts;
}

