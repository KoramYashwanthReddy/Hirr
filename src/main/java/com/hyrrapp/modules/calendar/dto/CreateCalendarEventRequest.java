package com.hyrrapp.modules.calendar.dto;

import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarEventType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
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
public class CreateCalendarEventRequest {

    @NotBlank(message = "Event title is required")
    @Size(max = 255, message = "Event title must not exceed 255 characters")
    private String title;

    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    @NotNull(message = "Event type is required")
    private CalendarEventType eventType;

    @NotNull(message = "Start time is required")
    private LocalDateTime startTime;

    @NotNull(message = "End time is required")
    private LocalDateTime endTime;

    private Boolean isAllDay;

    @Size(max = 50, message = "Timezone must not exceed 50 characters")
    private String timezone;

    private CalendarEventStatus status;

    private Long interviewId;

    private Long applicationId;

    @Size(max = 500, message = "Location must not exceed 500 characters")
    private String location;

    @Size(max = 1000, message = "Meeting link must not exceed 1000 characters")
    private String meetingLink;

    private com.hyrrapp.modules.calendar.entity.MeetingMode meetingMode;

    private com.hyrrapp.modules.calendar.entity.MeetingProvider meetingProvider;

    @Size(max = 255, message = "Conference ID must not exceed 255 characters")
    private String conferenceId;

    @Size(max = 100, message = "Dial-in number must not exceed 100 characters")
    private String dialInNumber;

    @Size(max = 50, message = "Dial-in PIN must not exceed 50 characters")
    private String dialInPin;

    @Size(max = 1000, message = "Meeting instructions must not exceed 1000 characters")
    private String meetingInstructions;

    private Boolean generateMeetingLink;

    @Size(max = 30, message = "Color must not exceed 30 characters")
    private String color;

    private com.hyrrapp.modules.calendar.entity.RecurrencePattern recurrencePattern;

    private Integer recurrenceInterval;

    private LocalDateTime recurrenceEndDate;

    private Integer recurrenceCount;

    @Size(max = 100, message = "Recurrence days of week must not exceed 100 characters")
    private String recurrenceDaysOfWeek;

    private com.hyrrapp.modules.calendar.entity.MonthlyPatternType monthlyPatternType;

    private Integer monthlyOrdinal;

    private String monthlyDayOfWeek;

    private com.hyrrapp.modules.calendar.entity.HolidayPolicy holidayPolicy;

    private String seriesId;

    @Size(max = 255, message = "Idempotency key must not exceed 255 characters")
    private String idempotencyKey;

    @Builder.Default
    private List<CalendarParticipantRequest> participants = new ArrayList<>();
}

