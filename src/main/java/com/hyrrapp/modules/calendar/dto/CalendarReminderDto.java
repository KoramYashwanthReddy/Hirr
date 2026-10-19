package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.calendar.entity.CalendarReminderChannel;
import com.hyrrapp.modules.calendar.entity.CalendarReminderStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CalendarReminderDto {

    private Long id;
    private Long eventId;
    private String eventTitle;
    private Long interviewId;
    private Long userId;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime remindAt;

    private int reminderMinutesBefore;
    private CalendarReminderStatus status;
    private CalendarReminderChannel channel;
    private int retryCount;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime sentAt;

    private String errorMessage;
    private int scheduleVersion;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;
}
