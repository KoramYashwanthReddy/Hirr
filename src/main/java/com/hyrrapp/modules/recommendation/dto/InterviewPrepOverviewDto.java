package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

/**
 * High-level KPIs and operational metrics for interviewers and hiring managers.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterviewPrepOverviewDto {

    private long upcomingInterviews;
    private long todayInterviews;
    private long pendingEvaluations;
    private long overdueEvaluations;
    private long prepNeeded;
    private long hiringDecisionsPending;
    private long completedInterviews;

    private InterviewPrepRecommendationDto nextUpcomingInterview;
}
