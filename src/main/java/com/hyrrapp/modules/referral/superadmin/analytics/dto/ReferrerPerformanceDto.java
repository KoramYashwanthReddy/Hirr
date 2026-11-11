package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Top referrer ranking and performance summary with masked PII for privacy.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferrerPerformanceDto {

    private Long referrerUserId;
    private String maskedReferrerName;
    private String maskedReferrerEmail;

    private long totalReferrals;
    private long applicationsLinked;
    private long qualifiedReferrals;
    private long hiredReferrals;
    private double conversionRate; // (Hired / Total) * 100

    @Builder.Default
    private BigDecimal totalCreditsEarned = BigDecimal.ZERO;

    private LocalDateTime firstReferralDate;
    private LocalDateTime lastReferralDate;
}

