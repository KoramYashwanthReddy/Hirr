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
public class ProcessingOutboxEventDto {
    private Long id;
    private String eventId;
    private String eventType;
    private String aggregateType;
    private String aggregateId;
    private Integer schemaVersion;
    private String payloadJson;
    private String status;
    private Integer attemptCount;
    private Integer maxAttempts;
    private Instant nextAttemptAt;
    private String lastErrorCategory;
    private String lastErrorMessage;
    private String claimedBy;
    private Instant leaseExpiresAt;
    private Instant createdAt;
    private Instant publishedAt;
}

