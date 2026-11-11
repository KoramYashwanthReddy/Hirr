package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Performance metrics per recruitment referral campaign.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CampaignPerformanceDto {

    private Long campaignId;
    private String campaignName;
    private String campaignCode;
    private Long companyId;
    private String companyName;
    private String status;

    private long totalReferrals;
    private long applicationsLinked;
    private long qualifiedReferrals;
    private long hiredReferrals;
    private double conversionRate; // (Hired / Total) * 100

    @Builder.Default
    private BigDecimal totalCreditsRewarded = BigDecimal.ZERO;

    @Builder.Default
    private BigDecimal defaultCreditReward = BigDecimal.ZERO;

    private BigDecimal maxCreditRewardCap;

    private LocalDateTime startDate;
    private LocalDateTime endDate;
}

