package com.hyrrapp.modules.candidate.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PeriodComparisonDto {
    private String currentPeriodLabel;
    private String previousPeriodLabel;

    private ComparisonMetric applicationsSubmitted;
    private ComparisonMetric interviewsConducted;
    private ComparisonMetric offersReceived;
    private ComparisonMetric responseRatePct;
    private ComparisonMetric interviewRatePct;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ComparisonMetric {
        private double currentValue;
        private double previousValue;
        private double absoluteDelta;
        private Double percentageDelta; // null if previousValue was 0 and currentValue was 0
        private String direction;        // "UP", "DOWN", "FLAT"
    }
}

