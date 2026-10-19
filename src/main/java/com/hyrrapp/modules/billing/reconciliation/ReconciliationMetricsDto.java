package com.hyrrapp.modules.billing.reconciliation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationMetricsDto {
    private long totalRuns;
    private long activeRuns;
    private long openDiscrepancies;
    private long criticalDiscrepancies;
    private long manualReviewRequiredCount;
    private long autoRepairedCount;
    private long resolvedCount;
    private long ignoredCount;
    private long paymentDiscrepancies;
    private long subscriptionDiscrepancies;
    private long renewalDiscrepancies;
    private long invoiceDiscrepancies;
    private long entitlementDiscrepancies;
    private long recoveryDiscrepancies;
}
