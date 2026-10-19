package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CalendarTrendPointDto {
    private String date; // YYYY-MM-DD
    private long eventsCreated;
    private long interviewsScheduled;
    private long cancellations;
    private long reschedules;
    private long invitationsAccepted;
    private long completedCount;
    private long noShowCount;
    private long totalDurationMinutes;
}
