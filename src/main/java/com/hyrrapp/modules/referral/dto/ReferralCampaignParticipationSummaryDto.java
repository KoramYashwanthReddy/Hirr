package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Campaign-level participation & reward eligibility overview for Module 78:
 * Recruiter Referral Workspace & Campaign Management UI.
 * Exposes safe participation counts and authorized Hirr Credits reward metrics
 * without leaking confidential interview feedback or internal fraud investigation flags.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralCampaignParticipationSummaryDto {

    private Long campaignId;
    private Long companyId;
    private String campaignCode;
    private String campaignName;
    private ReferralCampaignStatus status;

    private long associatedJobsCount;
    private long activeJobsCount;
    private long activeReferralTokensCount;

    private long totalReferralsAttributed;
    private long referralsAwaitingProgress;
    private long referralsInEvaluation;
    private long completedReferrals;
    private long closedOrDisqualifiedReferrals;

    private boolean rewardMetricsAuthorized;
    private Long confirmedQualifyingRewardsCount;
    private Long pendingMaturationRewardsCount;
    private Long maturedAvailableRewardsCount;
    private BigDecimal configuredDefaultCreditReward;
    private BigDecimal configuredMaxCreditRewardCap;
    private BigDecimal totalIssuedCredits;
    private RewardUnitType rewardUnitType;

    private List<CampaignActivityItemDto> recentActivity;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CampaignActivityItemDto {
        private Long submissionId;
        private Long jobId;
        private String candidateInitials;
        private String stageCode;
        private String stageLabel;
        private String eligibilityStatus;
        private LocalDateTime submittedAt;
        private LocalDateTime updatedAt;
    }
}

