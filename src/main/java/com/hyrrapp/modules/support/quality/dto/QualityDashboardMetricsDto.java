package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityDashboardMetricsDto {
    private Long reviewsAwaitingAssignment;
    private Long reviewsInProgress;
    private Long reviewsAwaitingApproval;
    private Long disputedReviews;
    private Long approvedReviews;
    private Double averageQualityScore;
    private Long criticalFailuresCount;
    private Long activeCalibrationSessions;
    private Long totalFormsCount;
    private Map<String, Integer> accuracyDistribution;
}

