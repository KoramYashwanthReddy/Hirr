package com.hyrrapp.modules.referral.dto;

import lombok.*;

import java.math.BigDecimal;

/**
 * Summary metrics card DTO for Candidate Referral Center (Module 73 Section 6).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateReferralMetricsDto {
    private long totalReferralsSubmitted;
    private long referralsInProgress;
    private long referralsQualified;
    private long referralsHired;
    private long rewardsEligible;
    private long rewardsPendingMaturation;

    private BigDecimal hirrCreditsEarned;
    private BigDecimal hirrCreditsAvailable;
    private BigDecimal hirrCreditsPending;
    private BigDecimal hirrCreditsReserved;
}

