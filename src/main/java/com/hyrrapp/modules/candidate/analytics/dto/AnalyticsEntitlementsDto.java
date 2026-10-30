package com.hyrrapp.modules.candidate.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsEntitlementsDto {
    private String planCode;
    private boolean basicAnalyticsEnabled;
    private boolean advancedAnalyticsEnabled;
    private boolean canExportCsv;
    private boolean canUseCustomDateRanges;
    private boolean canComparePeriods;
    private int maxLookbackDays;
    private String upgradePrompt;
}

