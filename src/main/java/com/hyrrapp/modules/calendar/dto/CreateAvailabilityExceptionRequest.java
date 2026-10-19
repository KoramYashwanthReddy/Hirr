package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAvailabilityExceptionRequest {

    @NotNull(message = "Exception date is required")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate exceptionDate;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime endTime;

    @Builder.Default
    private Boolean isAvailable = false;

    @Builder.Default
    private Boolean isAllDay = true;

    private String reason;
}
