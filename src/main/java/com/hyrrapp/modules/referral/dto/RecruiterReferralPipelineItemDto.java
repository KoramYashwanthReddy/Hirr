package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterReferralPipelineItemDto {
    private Long submissionId;
    private Long companyId;

    // Candidate info
    private Long candidateUserId;
    private String candidateName;
    private String candidateEmail;
    private String candidatePhone;

    // Job info
    private Long jobId;
    private String jobTitle;
    private String jobDepartment;

    // Campaign info
    private Long campaignId;
    private String campaignCode;
    private String campaignName;

    // Referrer info
    private Long referrerUserId;
    private String referrerName;
    private String referrerEmail;

    // Referral Status & Stage
    private ReferralStatus referralStatus;
    private ReferralLifecycleState lifecycleStatus;
    private String referralStageLabel;
    private ReferralEligibilityStatus eligibilityStatus;

    // Application Linkage & Stage
    private Long jobApplicationId;
    private ApplicationStatus applicationStatus;
    private String applicationStageLabel;

    // Timestamps
    private LocalDateTime submittedAt;
    private LocalDateTime reviewedAt;
    private LocalDateTime updatedAt;
    private LocalDateTime latestUpdateAt;

    // Attention & Lifecycle summary flags
    private boolean isTerminal;
    private boolean isHired;
    private boolean attentionRequired;
    private String attentionReason;
    private String attentionType;
}

