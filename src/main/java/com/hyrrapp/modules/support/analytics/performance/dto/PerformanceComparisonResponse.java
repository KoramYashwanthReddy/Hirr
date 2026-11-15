package com.hyrrapp.modules.support.analytics.performance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PerformanceComparisonResponse {
    private String entityType;
    private String reportingPeriod;
    private String timezone;
    private List<ComparisonRowDto> comparisonItems;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ComparisonRowDto {
        private String entityId;
        private String entityName;
        private long workloadCount;
        private long throughputCount;
        private Double avgDurationMinutes;
        private Double medianDurationMinutes;
        private Double reopenRatePercent;
        private long sampleSize;
        private String dataCompleteness;
    }
}

