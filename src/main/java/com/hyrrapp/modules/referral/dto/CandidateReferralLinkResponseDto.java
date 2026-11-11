package com.hyrrapp.modules.referral.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response payload carrying the authorized referral link, attribution token, and share templates (Module 74 Section 6 & 11).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateReferralLinkResponseDto {

    private Long referralLinkId;
    private String token;
    private String shareableUrl;
    private String canonicalUrl;

    // Opportunity Context
    private Long campaignId;
    private String campaignName;
    private Long companyId;
    private String companyName;
    private Long jobId;
    private String jobTitle;

    // Reward Details
    private String rewardHeadline;
    private BigDecimal rewardCredits;
    private String rewardCurrency;

    // Pre-composed Safe Share Content (Module 74 Section 11)
    private String defaultShareText;
    private String emailSubject;
    private String emailBody;

    private boolean reusedExisting;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
}

