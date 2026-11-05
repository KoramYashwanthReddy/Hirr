package com.hyrrapp.notification.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Module 24: Request DTO for rescheduling a background job.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RescheduleJobRequest {

    @NotNull(message = "newScheduledTime is required")
    private LocalDateTime newScheduledTime;

    private String reason;
}

