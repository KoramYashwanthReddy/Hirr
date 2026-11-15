package com.hyrrapp.modules.support.billing.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialCaseOutcomesDto {

    private long paymentFailures;
    private long confirmedRecoveries;
    private long refundRequestsCount;
    private long approvedRefundsCount;
    private long completedRefundsCount;
    private long rejectedRefundsCount;
    private long disputesCount;
    private long resolvedDisputesCount;
    private long discrepanciesDetectedCount;
    private long discrepanciesRemediatedCount;
}
