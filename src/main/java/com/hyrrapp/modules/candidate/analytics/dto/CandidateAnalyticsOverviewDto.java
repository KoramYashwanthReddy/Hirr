package com.hyrrapp.modules.candidate.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateAnalyticsOverviewDto {
    private Long candidateId;
    private String timeWindow;
    private LocalDateTime windowStart;
    private LocalDateTime windowEnd;

    // Application Metrics
    private long totalApplications;
    private long activeApplications;
    private long screeningApplications;
    private long interviewApplications;
    private long offerApplications;
    private long hiredApplications;
    private long rejectedApplications;
    private long withdrawnApplications;

    // Rates (Percentage 0.0 - 100.0)
    private double responseRate;        // % that received at least 1 progression/status update beyond APPLIED
    private double interviewRate;       // % that reached interview stage
    private double offerRate;           // % that received an offer
    private double offerAcceptanceRate; // % of received offers that were accepted

    // Interview Counts
    private long totalInterviews;
    private long completedInterviews;
    private long upcomingInterviews;
    private long cancelledInterviews;

    // Response Times (in Days, 1 decimal place)
    private Double avgDaysToFirstResponse;
    private Double avgDaysToFirstInterview;
    private Double avgDaysToFinalDecision;
    private int responseTimeSampleSize;

    // Goals & Progress
    private int targetApplicationsMonthly;
    private int actualApplicationsThisMonth;
    private double applicationTargetProgressPct;

    private int targetInterviewsMonthly;
    private int actualInterviewsThisMonth;
    private double interviewTargetProgressPct;

    private LocalDateTime calculatedAt;
    private String methodologyNote; // Explaining deterministic aggregation
}

