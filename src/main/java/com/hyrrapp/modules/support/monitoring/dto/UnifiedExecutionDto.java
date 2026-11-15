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
public class UnifiedExecutionDto {
    private String sourceModule; // WORKFLOW_AUTOMATION, BACKGROUND_JOB, etc.
    private String sourceRecordId;
    private String executionType; // RULE_EVALUATION, JOB_TYPE, CHANNEL_DISPATCH, EVENT_TYPE
    private String normalizedStatus; // PENDING, RUNNING, SUCCEEDED, RETRYING, FAILED, DEAD_LETTERED, CANCELLED, UNKNOWN
    private String canonicalStatus; // Actual status in source table
    private Instant startTime;
    private Instant completionTime;
    private Long durationMs;
    private Integer attemptCount;
    private Integer maxAttempts;
    private String failureCategory;
    private String safeErrorSummary;
    private String correlationId;
    private String targetEntityReference;
    private Long tenantId;
    private boolean recoverySupported;
    private String availableRecoveryAction; // REQUEUE_JOB, REPLAY_WEBHOOK, RETRY_NOTIFICATION, NONE
}

