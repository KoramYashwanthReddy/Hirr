package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.hyrrapp.modules.calendar.entity.AvailabilitySource;
import com.hyrrapp.modules.calendar.entity.AvailabilityStatus;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AvailabilitySlotDto {

    private Long id;
    private Long userId;
    private String userEmail;
    private String userName;

    private AvailabilitySource source;
    private AvailabilityStatus status;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime startTime;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime endTime;

    private String timezone;
    private boolean isRecurring;
    private String recurrenceRule;
    private String externalEventId;
    private CalendarProvider provider;
    private String notes;
    private Long version;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;
}
