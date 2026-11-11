package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.credits.enums.RewardUnitType;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Performance, recruitment conversion, and credit budget metrics for a referral campaign (Module 80).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CampaignBudgetPerformanceDto {
    private Long campaignId;
    private Long companyId;
    private String campaignCode;
    private String campaignName;
    private String description;
    private ReferralCampaignStatus status;
    private LocalDateTime startDate;
    private LocalDateTime endDate;

    // Hirr Credits Reward Configuration
    private RewardUnitType rewardUnitType;
    private BigDecimal defaultCreditReward;
    private BigDecimal maxCreditRewardCap;
    private BigDecimal bountyAmount;
    private String currency;

    // Budget Allocation & Reservation Metrics
    private BigDecimal allocatedBudget;
    private BigDecimal reservedAmount;
    private BigDecimal consumedAmount;
    private BigDecimal availableBudget;
    private boolean isExhausted;

    // Recruitment Funnel & Conversion Metrics
    private long attributedReferralsCount;
    private long uniqueCandidatesCount;
    private long applicationsCount;
    private double applicationConversionRate;

    private long screeningCount;
    private long interviewCount;
    private long offerCount;
    private long hiredCount;
    private double hiringConversionRate;
    private long disqualifiedCount;

    // Authoritative Reward Issuance & Reversal Metrics
    private long rewardsEligibleCount;
    private long rewardsIssuedCount;
    private BigDecimal creditsIssued;
    private long pendingRewardsCount;
    private BigDecimal pendingCredits;
    private long reversedRewardsCount;
    private BigDecimal reversedCredits;

    // Efficiency Metrics
    private BigDecimal efficiencyCreditsPerHire;

    // Feature C: Authoritative Reward Term Mutability Status
    private boolean canModifyRewardTerms;
}
