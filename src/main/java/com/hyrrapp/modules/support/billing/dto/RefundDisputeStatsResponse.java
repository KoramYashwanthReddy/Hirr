package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundDisputeStatsResponse {
    private long totalRefundRequests;
    private long awaitingApprovalRefunds;
    private long approvedRefunds;
    private long succeededRefunds;
    private long rejectedRefunds;
    private long totalDisputes;
    private long openDisputes;
    private long underInvestigationDisputes;
    private long resolvedDisputes;
}
