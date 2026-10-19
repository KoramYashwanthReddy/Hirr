package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import com.hyrrapp.modules.interview.entity.InterviewRound;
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
public class CalendarEventDto {
    private Long id;
    private Long calendarId;
    private String calendarName;
    private String title;
    private String description;
    private CalendarEventType eventType;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    @com.fasterxml.jackson.annotation.JsonProperty("isAllDay")
    private boolean isAllDay;
    private String timezone;
    private CalendarEventStatus status;
    private Long createdByUserId;
    private String createdByName;
    private Long interviewId;
    private InterviewRound interviewRound;
    private Long applicationId;
    private String candidateName;
    private String candidateEmail;
    private String jobTitle;
    private String companyName;
    private String location;
    private String meetingLink;
    private com.hyrrapp.modules.calendar.entity.MeetingMode meetingMode;
    private com.hyrrapp.modules.calendar.entity.MeetingProvider meetingProvider;
    private com.hyrrapp.modules.calendar.entity.MeetingStatus meetingStatus;
    private String conferenceId;
    private String dialInNumber;
    private String dialInPin;
    private String meetingInstructions;
    private String providerError;
    private String color;
    private String idempotencyKey;
    private Long version;
    private com.hyrrapp.modules.calendar.entity.RecurrencePattern recurrencePattern;
    private Integer recurrenceInterval;
    private LocalDateTime recurrenceEndDate;
    private Integer recurrenceCount;
    private String recurrenceDaysOfWeek;
    private com.hyrrapp.modules.calendar.entity.MonthlyPatternType monthlyPatternType;
    private Integer monthlyOrdinal;
    private String monthlyDayOfWeek;
    private com.hyrrapp.modules.calendar.entity.HolidayPolicy holidayPolicy;
    @com.fasterxml.jackson.annotation.JsonProperty("isException")
    private boolean isException;
    private LocalDateTime originalStartTime;
    private String seriesId;
    private Long parentEventId;
    @com.fasterxml.jackson.annotation.JsonProperty("isRecurring")
    private boolean isRecurring;
    private String cancellationReason;
    private LocalDateTime cancelledAt;
    private Long cancelledByUserId;
    private String cancelledByName;
    private Integer rescheduledCount;

    @Builder.Default
    private List<CalendarParticipantDto> participants = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

