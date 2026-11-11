package com.hyrrapp.modules.referral.superadmin.policy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GlobalPolicyDetailDto {
    private GlobalPolicySummaryDto summary;
    private GlobalPolicyVersionDto activeVersion;
    private GlobalPolicyVersionDto draftVersion;
    private List<GlobalPolicyVersionDto> versionHistory;
    private List<PolicyAuditLogDto> auditHistory;
}

