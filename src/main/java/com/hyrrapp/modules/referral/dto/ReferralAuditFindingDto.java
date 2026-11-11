package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ReferralFindingSeverity;
import com.hyrrapp.modules.referral.model.ReferralFindingStatus;
import com.hyrrapp.modules.referral.model.ReferralIntegrationCategory;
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
public class ReferralAuditFindingDto {
    private Long id;
    private String findingCode;
    private String title;
    private ReferralIntegrationCategory category;
    private ReferralFindingSeverity severity;
    private ReferralFindingStatus status;
    private String affectedComponent;
    private String description;
    private String supportingEvidence;
    private String remediationPlan;
    private String assignedOwner;
    private String verifiedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime verifiedAt;
    private List<ReferralAuditHistoryDto> history;
}

