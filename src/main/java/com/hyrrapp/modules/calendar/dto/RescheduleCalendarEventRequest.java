package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RescheduleCalendarEventRequest {

    @NotNull(message = "New start time is required")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime newStartTime;

    @NotNull(message = "New end time is required")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime newEndTime;

    private String timezone;

    @Size(max = 500, message = "Rescheduling reason cannot exceed 500 characters")
    private String reason;

    private Long version;

    @Builder.Default
    private String scope = "THIS_EVENT"; // "THIS_EVENT" or "ALL_EVENTS"
}
