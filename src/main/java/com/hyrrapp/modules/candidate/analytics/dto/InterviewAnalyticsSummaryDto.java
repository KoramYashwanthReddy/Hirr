package com.hyrrapp.modules.candidate.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewAnalyticsSummaryDto {
    private Long candidateId;
    private long totalInterviews;
    private long completedInterviews;
    private long scheduledUpcoming;
    private long cancelledInterviews;
    private double completionRate;
    private double avgDurationMinutes;

    private Map<String, Long> roundBreakdown;
    private Map<String, Long> formatBreakdown;
    private Map<String, Long> statusBreakdown;

    // Practice integration (from Module 52)
    private long totalPracticeSessionsLogged;
    private int totalPracticeMinutesLogged;
}

