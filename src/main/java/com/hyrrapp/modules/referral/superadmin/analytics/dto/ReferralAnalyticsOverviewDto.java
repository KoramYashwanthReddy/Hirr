package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * High-level executive overview KPI metrics for referral performance.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralAnalyticsOverviewDto {

    private long totalReferrals;
    private long totalApplicationsLinked;
    private long totalQualified;
    private long totalHired;
    private long totalRewardsIssued;

    @Builder.Default
    private BigDecimal totalCreditsAwarded = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal totalCreditsRedeemed = BigDecimal.ZERO;

    private long activeCampaigns;

    // Conversion and performance rates (percentages between 0.0 and 100.0)
    private double overallConversionRate; // (Hired / Total) * 100
    private double qualificationRate;     // (Qualified / Total) * 100
    private double applicationLinkRate;   // (Applications Linked / Total) * 100
    private double rewardRate;            // (Rewards Issued / Hired or Qualified) * 100

    // Average cycle durations in days (safe null/0.0 when no transitions recorded)
    private Double averageTimeToQualifyDays;
    private Double averageTimeToHireDays;
    private Double averageTimeToRewardDays;
}

