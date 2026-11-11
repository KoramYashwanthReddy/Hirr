package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Detailed referral progress entry with chronological milestone timeline (Module 75 Section 5.1 & 6.2).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateReferralProgressItemDto {

    private Long submissionId;
    private String displayCandidateLabel;

    // Opportunity Context
    private Long campaignId;
    private String campaignName;
    private Long companyId;
    private String companyName;
    private Long jobId;
    private String jobTitle;

    // Progression Telemetry
    private LocalDateTime submittedAt;
    private LocalDateTime latestUpdateAt;

    private String currentStageCode;
    private String currentStageLabel;
    private String nextMilestoneGuidance;
    private boolean isTerminal;
    private boolean isSuccessful;

    // Reward Details (Module 60-63)
    private String rewardStatus; // NOT_YET_QUALIFIED, PENDING_EVALUATION, PENDING_MATURATION, AVAILABLE, REVERSED, NOT_QUALIFIED
    private String rewardDescription;
    private BigDecimal rewardCredits;

    // Chronological User-Visible Milestone Timeline
    private List<ReferralProgressMilestoneDto> timeline;
}

