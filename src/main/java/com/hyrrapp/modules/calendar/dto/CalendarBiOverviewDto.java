package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarBiOverviewDto {

    // Context & Scope
    private Long companyId;
    private String companyName;
    private String timeRange;
    private LocalDateTime rangeStart;
    private LocalDateTime rangeEnd;
    private String timezone;

    // Interview Volume & Status Breakdown
    private long totalScheduled;
    private long totalScheduledInterviews;
    private long upcomingInterviews;
    private long completedInterviews;
    private long cancelledInterviews;
    private long rescheduledInterviews;
    private long noShowInterviews;

    // Rates & Percentages (Rounded to 1 decimal place)
    private double noShowRate;            // noShow / (completed + noShow) * 100
    private double cancellationRate;      // cancelled / total * 100
    private double reschedulingRate;      // rescheduled / total * 100
    private double completionRate;        // completed / total * 100

    // Scheduling Efficiency & Lead Time
    private double averageLeadTimeHours;   // Avg time between creation and scheduled interview time
    private double medianLeadTimeHours;
    private double averageDurationMinutes;
    private double totalDurationHours;

    // Conflicts & Bottlenecks
    private long totalConflictsDetected;
    private long conflictsResolved;
    private long conflictsPending;
    private long overdueFollowupsCount;

    // Operational Delivery & Integrations
    private long totalRemindersQueued;
    private long remindersSent;
    private long remindersFailed;
    private double reminderDeliverySuccessRate;

    private long totalSyncOperations;
    private long syncSuccessCount;
    private long syncFailureCount;
    private double syncSuccessRate;
    private long activeConnectionsCount;

    private long automationExecutionsCount;
    private long automationSuccessCount;
    private long automationFailureCount;
    private double automationSuccessRate;
}
