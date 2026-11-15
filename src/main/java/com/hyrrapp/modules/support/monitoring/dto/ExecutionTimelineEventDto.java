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
public class ExecutionTimelineEventDto {
    private Instant timestamp;
    private String eventCategory; // WORKFLOW_EVALUATION, JOB_LIFECYCLE, NOTIFICATION_DELIVERY, WEBHOOK_DISPATCH, RECOVERY_ACTION
    private String sourceModule;
    private String sourceRecordReference;
    private String outcome; // SUCCEEDED, FAILED, RETRYING, etc.
    private String safeSummary;
    private String correlationId;
}

