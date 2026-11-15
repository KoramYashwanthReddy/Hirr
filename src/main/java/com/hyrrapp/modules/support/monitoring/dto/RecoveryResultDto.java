package com.hyrrapp.modules.support.monitoring.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecoveryResultDto {
    private boolean success;
    private String sourceModule;
    private String sourceRecordId;
    private String recoveryAction;
    private String outcomeStatus;
    private String message;
    private Instant executedAt;
    private String correlationId;
}

