package com.hyrrapp.modules.support.job.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackgroundJobDto {
    private String jobId;
    private String jobType;
    private Integer schemaVersion;
    private String status;
    private Integer priority;
    private Map<String, Object> payload;
    private String payloadChecksum;
    private String idempotencyKey;
    private Long tenantId;
    private String correlationId;
    private String sourceEntityType;
    private String sourceEntityId;
    private String workerId;
    private Instant leaseExpiry;
    private Instant scheduledAt;
    private Instant nextAttemptAt;
    private Instant startedAt;
    private Instant completedAt;
    private Instant terminalFailureAt;
    private Instant cancelledAt;
    private Integer attemptCount;
    private Integer maxAttempts;
    private String lastErrorCategory;
    private String safeErrorSummary;
    private Instant createdAt;
    private Instant updatedAt;
    private String createdBy;
    private List<JobExecutionHistoryDto> executionHistory;
}

