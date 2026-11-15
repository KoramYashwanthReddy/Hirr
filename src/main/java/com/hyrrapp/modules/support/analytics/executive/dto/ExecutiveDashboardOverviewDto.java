package com.hyrrapp.modules.support.analytics.executive.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecutiveDashboardOverviewDto {

    private Double healthScore;
    private long totalCasesCreated;
    private long openCases;
    private long resolvedCases;
    private Double resolutionRatePercent;
    private Double slaComplianceRatePercent;
    private long slaBreachCount;
    private long escalationVolume;
    private Double reopenedRatePercent;
    private Double csatAverage;
    private Double csatPositivePercent;
    private Double historicalDailyThroughput;
    private long projectedIntakeVolume;
    private long projectedCapacityGap;
    private String backlogStatus;

    private List<VolumeTrendPointDto> volumeTrends;
    private List<SlaTrendPointDto> slaTrends;

    private String companyScope;
    private String reportingPeriod;
    private String dataCompleteness;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VolumeTrendPointDto {
        private String date;
        private long created;
        private long resolved;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SlaTrendPointDto {
        private String date;
        private Double complianceRate;
    }
}

