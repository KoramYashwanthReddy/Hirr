package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarAnalyticsSummaryDto {

    private Long companyId;
    private String companyName;
    private String timeRange; // e.g. "TODAY", "LAST_7_DAYS", "LAST_30_DAYS", "LAST_90_DAYS", "CUSTOM"
    private LocalDateTime rangeStart;
    private LocalDateTime rangeEnd;

    // Calendar Event Metrics
    private long totalEvents;
    private long upcomingEvents;
    private long completedEvents;
    private long cancelledEvents;
    private long rescheduledEvents;

    // Interview Metrics
    private long totalInterviews;
    private long upcomingInterviews;
    private long completedInterviews;
    private long cancelledInterviews;
    private long rescheduledInterviews;

    // Invitation & Response Metrics
    private long totalInvitations;
    private long acceptedInvitations;
    private long declinedInvitations;
    private long tentativeInvitations;
    private long pendingInvitations;
    private double invitationAcceptanceRate; // percentage 0.0 - 100.0

    // Meeting Mode Breakdown
    private long videoMeetings;
    private long phoneMeetings;
    private long inPersonMeetings;

    // Notification & Reminder Metrics
    private long totalReminders;
    private long sentReminders;
    private long failedReminders;
    private long pendingReminders;
    private double reminderDeliveryRate; // percentage 0.0 - 100.0

    // Integration Sync Metrics
    private long totalConnections;
    private long activeConnections;
    private long failedSyncCount;

    // Audit & Security Overview
    private long totalAuditEvents;
    private long deniedAuditEvents;
    private long securityViolations;

    // Trend Time Series
    @Builder.Default
    private List<CalendarTrendPointDto> trends = new ArrayList<>();
}
