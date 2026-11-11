package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO for candidate campaign discovery browsing and selection (Module 74 Section 4).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateCampaignDiscoveryDto {

    private Long campaignId;
    private String campaignCode;
    private String campaignName;
    private String description;

    // Company Public Context
    private Long companyId;
    private String companyName;
    private String companyLogoUrl;

    // Associated Job Details
    private Long jobId;
    private String jobTitle;
    private String jobLocation;
    private String employmentType;

    // Bounty & Reward Rules
    private String rewardHeadline;
    private BigDecimal rewardCredits;
    private String rewardCurrency;

    // Schedule & Status
    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private String status;

    // Candidate Link Pre-resolution
    private boolean hasActiveLink;
    private String existingToken;
    private String shareableUrl;
}

