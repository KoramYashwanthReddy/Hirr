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
public class CalendarDetailedReportRowDto {

    private Long interviewId;
    private Long calendarEventId;
    private String title;
    private String candidateName;
    private String candidateEmail;
    private String jobTitle;
    private String companyName;

    private Long interviewerId;
    private String interviewerName;
    private String interviewerEmail;

    private String round;
    private String meetingMode;
    private LocalDateTime scheduledAt;
    private LocalDateTime scheduledEndTime;
    private Integer durationMinutes;

    private double leadTimeHours;
    private String status;
    private String attendanceOutcome;
    private String cancellationReason;
    private Integer rescheduledCount;
    private String meetingLink;
}
