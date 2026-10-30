package com.hyrrapp.modules.recruitment.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentInterviewAnalyticsDto {

    private Long companyId;
    private Long jobId;
    private LocalDate startDate;
    private LocalDate endDate;

    private int interviewsScheduled;
    private int interviewsCompleted;
    private int interviewsCancelled;
    private int interviewsRescheduled;
    private int interviewsNoShow;

    private Double completionRate;
    private Double cancellationRate;
    private Double rescheduleRate;
    private Double noShowRate;

    /**
     * Breakdown by round/type (e.g. ROUND_1, TECHNICAL, SYSTEM_DESIGN, HR).
     */
    private Map<String, Integer> roundBreakdown;

    /**
     * Scorecard evaluation metrics.
     */
    private int evaluationsSubmitted;
    private Double averageEvaluationScore;
    private Double avgScorecardTurnaroundHours;

    private LocalDateTime calculatedAt;
}

