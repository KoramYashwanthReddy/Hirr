package com.hyrrapp.modules.recommendation.analytics.dto;

import com.hyrrapp.modules.recommendation.analytics.model.SampleStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Downstream business outcome metrics attributed to recommendation exposures.
 * Note: Correlation does not establish causation; events without clear recommendation attribution are tracked as unattributed.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OutcomeMetricsDto {

    // Job Seeker Outcomes
    private long attributedApplications;
    private long attributedInterviews;
    private long attributedOffers;
    private long attributedHires;

    // Conversion Rates
    private double recommendationToApplicationRate; // attributedApplications / totalImpressions
    private double applicationToInterviewRate;       // attributedInterviews / attributedApplications
    private double interviewToOfferRate;             // attributedOffers / attributedInterviews

    // Recruiter Workflow Outcomes
    private long attributedReviewActionsCompleted;
    private long attributedInterviewPrepsCompleted;
    private double recruiterSlaComplianceRate;

    // Attribution Audit
    private int attributionWindowDays;
    private long unattributedApplicationCount;
    private SampleStatus sampleStatus;
    private String causationCaveat;
}
