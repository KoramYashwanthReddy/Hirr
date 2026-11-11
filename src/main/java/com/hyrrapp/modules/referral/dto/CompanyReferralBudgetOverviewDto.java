package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Company-level referral credit budget overview and reward liability metrics (Module 80).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyReferralBudgetOverviewDto {
    private Long companyId;
    private String currency;
    private BigDecimal totalFundedBalance;
    private BigDecimal allocatedBudget;
    private BigDecimal availableBudget;
    private BigDecimal reservedBudget;
    private BigDecimal consumedBudget;

    // Authoritative Hirr Credits Reward Metrics
    private BigDecimal totalCreditRewardsIssued;
    private BigDecimal pendingCreditRewards;
    private BigDecimal reversedCreditRewards;

    // Campaign & Recruitment Counts
    private int activeCampaignsCount;
    private int totalCampaignsCount;
    private long totalAttributedReferrals;
    private long totalHiredReferrals;

    private LocalDateTime generatedAt;
}

