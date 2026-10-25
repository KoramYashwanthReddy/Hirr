package com.hyrrapp.modules.billing.workspace.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkspaceUsageSummaryDto {
    private String scopeType; // PERSONAL or COMPANY
    private Long scopeId;     // userId or companyId
    private String accountName;
    private String planCode;  // FREE, PRO, PREMIUM, ENTERPRISE
    private String planName;
    private boolean activeSubscription;
    private String subscriptionStatus; // ACTIVE, TRIAL, PAST_DUE, CANCELED, EXPIRED, NONE
    private LocalDateTime renewalDate;
    private List<WorkspaceFeatureQuotaDto> quotas;
    private String upgradeUrl;
}
