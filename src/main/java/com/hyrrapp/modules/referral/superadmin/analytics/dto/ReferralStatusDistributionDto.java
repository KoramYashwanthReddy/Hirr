package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Full status and lifecycle distribution analytics.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralStatusDistributionDto {

    private long totalReferrals;

    @Builder.Default
    private List<StatusDistributionItemDto> statusBreakdown = new ArrayList<>();

    @Builder.Default
    private List<StatusDistributionItemDto> lifecycleBreakdown = new ArrayList<>();
}

