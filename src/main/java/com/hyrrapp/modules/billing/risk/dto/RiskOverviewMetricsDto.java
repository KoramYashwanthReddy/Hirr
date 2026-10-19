package com.hyrrapp.modules.billing.risk.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RiskOverviewMetricsDto {

    private long totalAssessments;
    private long assessmentsLow;
    private long assessmentsMedium;
    private long assessmentsHigh;
    private long assessmentsCritical;
    private long casesOpen;
    private long casesInReview;
    private long casesEscalated;
    private long casesResolved;
    private long blocksApplied;
    private long manualReviewsRequired;
    private double avgProcessingDurationMs;
}
