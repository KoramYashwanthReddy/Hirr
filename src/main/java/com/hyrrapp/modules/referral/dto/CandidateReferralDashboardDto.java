package com.hyrrapp.modules.referral.dto;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Aggregated Personalized Candidate Referral Dashboard DTO (Module 73 Section 14).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateReferralDashboardDto {

    // User Profile Context
    private Long candidateUserId;
    private String candidateDisplayName;
    private String candidateEmail;
    private String greeting;

    // Metrics Overview
    private CandidateReferralMetricsDto metrics;

    // Wallet Summary
    private String walletReference;
    private BigDecimal availableCredits;
    private BigDecimal pendingCredits;
    private BigDecimal reservedCredits;
    private BigDecimal lifetimeEarnedCredits;
    private boolean recoveryRestrictionActive;

    // Activity Stream
    private List<CandidateReferralActivityItemDto> recentActivity;

    // Opportunities Preview
    private List<CandidateReferralCampaignOpportunityDto> eligibleCampaignOpportunities;
}

