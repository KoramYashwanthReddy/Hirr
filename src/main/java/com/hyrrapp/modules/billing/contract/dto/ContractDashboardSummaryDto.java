package com.hyrrapp.modules.billing.contract.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContractDashboardSummaryDto {
    private long totalContracts;
    private long draftContracts;
    private long pendingApprovalContracts;
    private long scheduledContracts;
    private long activeContracts;
    private long expiringSoonContracts;
    private long suspendedContracts;
    private long expiredContracts;
    private long terminatedContracts;
}
