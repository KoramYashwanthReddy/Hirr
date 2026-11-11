package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Authoritative workspace-level summary for Module 78:
 * Recruiter Referral Workspace & Campaign Management UI.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruiterReferralWorkspaceSummaryDto {

    private Long companyId;
    private String companyRole;
    private boolean canManageCampaigns;
    private boolean canViewRewardMetrics;

    private long totalCampaigns;
    private long activeCampaigns;
    private long draftCampaigns;
    private long scheduledCampaigns;
    private long pendingApprovalCampaigns;
    private long pausedCampaigns;
    private long suspendedCampaigns;
    private long closedCampaigns;
    private long cancelledCampaigns;
    private long archivedCampaigns;

    private long totalReferralsAttributed;
    private long referralsProgressing;
    private long completedReferrals;

    private Long confirmedQualifyingRewardsCount;
    private BigDecimal totalConfirmedCreditRewards;
    private RewardUnitType rewardUnitType;

    private LocalDateTime generatedAt;
}

