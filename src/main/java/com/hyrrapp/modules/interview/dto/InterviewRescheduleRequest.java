package com.hyrrapp.modules.interview.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class InterviewRescheduleRequest {

    @NotNull(message = "New scheduled time is required")
    @Future(message = "New scheduled time must be in the future")
    private LocalDateTime scheduledAt;

    @Min(value = 15, message = "Duration must be at least 15 minutes")
    @Max(value = 480, message = "Duration cannot exceed 480 minutes (8 hours)")
    private Integer durationMinutes;

    @Builder.Default
    private String timezone = "UTC";

    @Size(max = 1000, message = "Reason cannot exceed 1000 characters")
    private String reason;
}
