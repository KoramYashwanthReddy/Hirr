package com.hyrrapp.modules.fraudgovernance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DetectionEffectivenessDto {
    private long totalEvaluations;
    private long totalAlerts;
    private long uniqueAlerts;
    private double alertsPerEvaluation;
    private long totalInvestigationCases;
    private long reviewedCasesCount;
    private long confirmedViolationsCount;
    private long falsePositivesCount;
    private long inconclusiveCount;
    private long openBacklogCount;
    private double confirmedViolationRate;
    private double falsePositiveRate;
    private double reviewCoverageRate;
    private String dataQualityWarning;
    private Map<String, Long> alertVolumeByCategory;
    private Map<String, Long> alertVolumeByRule;
    private Map<String, Long> outcomeDistribution;
}

