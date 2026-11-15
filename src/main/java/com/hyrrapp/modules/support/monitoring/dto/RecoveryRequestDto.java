package com.hyrrapp.modules.support.monitoring.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecoveryRequestDto {

    @NotBlank(message = "sourceModule is required")
    private String sourceModule; // BACKGROUND_JOB, WEBHOOK_DELIVERY, NOTIFICATION_DELIVERY

    @NotBlank(message = "sourceRecordId is required")
    private String sourceRecordId;

    @NotBlank(message = "recoveryAction is required")
    private String recoveryAction; // REQUEUE_DEAD_LETTER, REPLAY_DELIVERY, RETRY_NOTIFICATION

    private String reason;
    private String investigationId;
    private Long tenantId;
}

