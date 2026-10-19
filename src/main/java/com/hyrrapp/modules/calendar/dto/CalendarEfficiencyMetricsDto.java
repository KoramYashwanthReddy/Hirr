package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarEfficiencyMetricsDto {

    private double averageLeadTimeHours;
    private double medianLeadTimeHours;
    private double averageInterviewDurationMinutes;

    // Lead Time Distribution Buckets (< 24h, 1-3d, 3-7d, > 7d)
    @Builder.Default
    private Map<String, Long> leadTimeDistribution = new HashMap<>();

    // Status Rates
    private double cancellationRate;
    private double reschedulingRate;
    private double noShowRate;

    // Rescheduling Breakdown
    private long totalRescheduledAppointments;
    private long multipleRescheduleCount; // Rescheduled >= 2 times

    // Bottlenecks & Operational Delays
    private long totalConflictsDetected;
    private long conflictsResolved;
    private long conflictsPending;
    private long overdueFeedbackCount;
}
