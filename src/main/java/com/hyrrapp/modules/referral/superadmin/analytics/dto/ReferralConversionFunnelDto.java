package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * End-to-end referral conversion funnel cohort analytics.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralConversionFunnelDto {

    @Builder.Default
    private List<ReferralFunnelStageDto> stages = new ArrayList<>();

    private long totalSubmissions;
    private long totalHired;
    private double overallFunnelConversionRate;
    private long totalRewardsIssued;
}

