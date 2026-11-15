package com.hyrrapp.common.processing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessingBackgroundJobDto {
    private Long id;
    private String jobId;
    private String jobType;
    private String businessOperationId;
    private Long tenantId;
    private Integer priority;
    private String status;
    private Integer attemptCount;
    private Integer maxAttempts;
    private Instant nextAttemptAt;
    private String claimedBy;
    private String claimToken;
    private Instant leaseExpiresAt;
    private String payloadJson;
    private String payloadChecksum;
    private String idempotencyKey;
    private String correlationId;
    private String lastErrorCategory;
    private String safeErrorSummary;
    private Instant createdAt;
    private Instant startedAt;
    private Instant completedAt;
}

