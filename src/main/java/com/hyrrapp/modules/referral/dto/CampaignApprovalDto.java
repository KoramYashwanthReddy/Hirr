package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.CampaignApprovalDecision;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignApprovalDto {

    private Long id;
    private Long companyId;
    private Long campaignId;
    private Long policyVersionId;
    private CampaignApprovalDecision decision;
    private Long submittedByUserId;
    private Long decidedByUserId;
    private String rejectionReasonCode;
    private String decisionNotes;
    private LocalDateTime decidedAt;
    private LocalDateTime createdAt;
}

