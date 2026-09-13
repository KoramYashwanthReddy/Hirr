package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewAnalyticsSummaryResponse {
    private long totalInterviews;
    private long scheduledCount;
    private long completedCount;
    private long cancelledCount;
    private long rescheduledCount;
    private long noShowCount;

    private BigDecimal completionRate;
    private BigDecimal cancellationRate;
    private BigDecimal noShowRate;
    private Double averageDurationMinutes;
}
