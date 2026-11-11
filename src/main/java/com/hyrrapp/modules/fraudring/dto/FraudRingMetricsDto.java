package com.hyrrapp.modules.fraudring.dto;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FraudRingMetricsDto {
    private long totalClusters;
    private long highSeverityClusters;
    private long criticalSeverityClusters;
    private long underInvestigationCount;
    private long confirmedViolationsCount;
    private long dismissedCount;
    private long totalAnalysisRuns;
    private Map<String, Long> patternDistribution;
    private Map<String, Long> severityDistribution;
}

