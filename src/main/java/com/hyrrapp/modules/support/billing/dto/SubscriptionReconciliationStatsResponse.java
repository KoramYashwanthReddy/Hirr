package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionReconciliationStatsResponse {
    private long totalPlanChangeRequests;
    private long pendingPlanChanges;
    private long appliedPlanChanges;
    private long totalReconciliations;
    private long completedReconciliations;
    private long totalDiscrepancies;
    private long activeDiscrepancies;
    private long resolvedDiscrepancies;
}
