package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Metric data point in a time-bucketed trend series.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrendPointDto {

    private String periodLabel;
    private LocalDateTime periodStart;
    private long submissionsCount;
    private long applicationsLinkedCount;
    private long qualifiedCount;
    private long hiredCount;
    private long rewardsIssuedCount;

    @Builder.Default
    private BigDecimal creditsAwarded = BigDecimal.ZERO;
}

