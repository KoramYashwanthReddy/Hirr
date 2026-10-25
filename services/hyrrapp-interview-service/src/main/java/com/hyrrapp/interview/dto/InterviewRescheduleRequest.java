package com.hyrrapp.interview.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewRescheduleRequest {

    @NotNull(message = "New scheduled time is required")
    @Future(message = "New interview time must be in the future")
    private LocalDateTime newScheduledAt;

    @Positive(message = "Duration must be greater than zero")
    private Integer durationMinutes;

    private String timezone;

    private String reason;
}
