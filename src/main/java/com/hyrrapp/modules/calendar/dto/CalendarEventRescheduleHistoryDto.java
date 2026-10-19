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
public class CalendarEventRescheduleHistoryDto {
    private Long id;
    private Long eventId;
    private Long interviewId;
    private LocalDateTime previousStartTime;
    private LocalDateTime previousEndTime;
    private LocalDateTime newStartTime;
    private LocalDateTime newEndTime;
    private String previousTimezone;
    private String newTimezone;
    private String reason;
    private Long rescheduledByUserId;
    private String rescheduledByEmail;
    private String rescheduledByName;
    private LocalDateTime createdAt;
}
