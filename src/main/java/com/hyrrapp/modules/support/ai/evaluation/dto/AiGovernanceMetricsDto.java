package com.hyrrapp.modules.support.ai.evaluation.dto;

import lombok.*;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiGovernanceMetricsDto {
    private long totalEvaluations;
    private long acceptedCount;
    private long reviewRequiredCount;
    private long rejectedCount;
    private long fallbackAppliedCount;
    private long activePoliciesCount;
    private long pendingReviewsCount;
    private double acceptanceRate;
    private double structuralValidationPassRate;
    private double evidenceCoverageRate;
    private double averageEvaluationLatencyMs;
    private Map<String, Long> evaluationsByOperation;
}

