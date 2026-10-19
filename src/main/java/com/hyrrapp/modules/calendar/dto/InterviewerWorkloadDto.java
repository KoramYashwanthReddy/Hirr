package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewerWorkloadDto {

    // Identity fields (Module 19 & Module 23 compatibility)
    private Long userId;
    private Long interviewerId;
    private String name;
    private String interviewerName;
    private String email;
    private String interviewerEmail;
    private String role;
    private Long companyId;

    // Module 23 Analytics workload breakdown
    private long assignedInterviewsCount;
    private int totalInterviewsCount;
    private long completedCount;
    private long upcomingCount;
    private long cancelledCount;
    private long noShowCount;

    private int totalMinutesScheduled;
    private long totalDurationMinutes;
    private double totalDurationHours;

    private double workloadSharePercentage; // Proportion of company total interview hours
    private double utilizationPercentage;    // Occupied vs standard capacity baseline

    // Module 19 Team View fields
    private LocalTime workingHoursStart;
    private LocalTime workingHoursEnd;
    private boolean hasConflicts;
    private List<Long> conflictEventIds;
    private List<CalendarEventDto> events;
}
