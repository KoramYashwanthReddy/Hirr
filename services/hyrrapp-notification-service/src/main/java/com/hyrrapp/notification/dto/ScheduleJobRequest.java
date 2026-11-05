package com.hyrrapp.notification.dto;

import com.hyrrapp.notification.entity.ScheduledJobType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Module 24: Request DTO for scheduling a background job or reminder.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleJobRequest {

    @NotNull(message = "jobType is required")
    private ScheduledJobType jobType;

    @NotNull(message = "recipientId is required")
    private Long recipientId;

    private String recipientEmail;

    private Long tenantId;

    private String businessEntityId;

    private String businessEntityType;

    @NotNull(message = "scheduledTime is required")
    private LocalDateTime scheduledTime;

    @Builder.Default
    private int maxAttempts = 3;

    private String idempotencyKey;

    private String correlationId;

    private String payload;
}

