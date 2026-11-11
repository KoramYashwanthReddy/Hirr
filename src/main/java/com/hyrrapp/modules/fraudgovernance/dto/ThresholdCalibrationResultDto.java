package com.hyrrapp.modules.fraudgovernance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThresholdCalibrationResultDto {
    private String calibrationReference;
    private Long ruleId;
    private String ruleCode;
    private String candidateThresholdName;
    private Double baselineThresholdValue;
    private Double candidateThresholdValue;
    private Integer evaluationPeriodDays;
    private Integer sampleSizeEvaluated;
    private Integer reviewedCasesCount;
    private Integer baselineAlertsCount;
    private Integer candidateAlertsCount;
    private Double baselineFpRate;
    private Double candidateFpRate;
    private String status;
    private String recommendationSummary;
    private String sampleSizeWarning;
    private LocalDateTime createdAt;
}

