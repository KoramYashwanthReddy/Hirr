package com.hyrrapp.modules.referral.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Concise opportunity preview for campaigns the candidate is eligible to refer for (Module 73 Section 11).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateReferralCampaignOpportunityDto {
    private Long campaignId;
    private String campaignCode;
    private String name;
    private String description;
    private Long companyId;
    private String companyName;
    private Long primaryJobId;
    private String primaryJobTitle;

    private String rewardHeadline; // e.g. "Earn 500 Hirr Credits"
    private BigDecimal rewardCredits;

    private LocalDateTime startDate;
    private LocalDateTime endDate;
    private String status;
    private String shareableToken;
    private String shareableUrl;
}

