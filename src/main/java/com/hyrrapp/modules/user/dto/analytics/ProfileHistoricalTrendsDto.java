package com.hyrrapp.modules.user.dto.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileHistoricalTrendsDto {

    private Long userId;
    private int days;
    private String entitlementTier; // FREE, PRO, PREMIUM
    private List<HistoricalMetricPointDto> metricsHistory;
    private int currentCompletionPercentage;
    private int currentHealthScore;
    private int searchAppearancesEstimate;
    private String cohortPercentileRank; // e.g. "Top 12% in Candidate Completeness"
    private String upgradePrompt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HistoricalMetricPointDto {
        private LocalDate date;
        private int completionPercentage;
        private int healthScore;
        private int viewsCount;
        private int searchAppearances;
    }
}
