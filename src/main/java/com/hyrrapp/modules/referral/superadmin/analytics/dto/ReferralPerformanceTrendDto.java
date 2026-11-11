package com.hyrrapp.modules.referral.superadmin.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Trend analysis series over a specified interval (DAILY, WEEKLY, MONTHLY).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralPerformanceTrendDto {

    private String interval;
    private int totalPeriods;

    @Builder.Default
    private List<TrendPointDto> points = new ArrayList<>();
}

