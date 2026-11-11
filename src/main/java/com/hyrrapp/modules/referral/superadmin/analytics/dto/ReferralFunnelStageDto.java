package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Metric representation of a single stage within the referral conversion funnel.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralFunnelStageDto {

    private int stageOrder;
    private String stageName;
    private String stageDisplayName;
    private long count;

    // Percentage relative to initial cohort (Stage 1: Submitted)
    private double conversionRateFromTotal;

    // Percentage relative to immediate prior stage
    private double conversionRateFromPrevious;

    // Drop-off count from prior stage
    private long dropOffCount;

    // Drop-off percentage from prior stage
    private double dropOffRate;

    // Average duration in days to transition to this stage (nullable)
    private Double averageStageTransitDays;
}

