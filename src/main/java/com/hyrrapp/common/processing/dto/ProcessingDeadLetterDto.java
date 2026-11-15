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
public class ProcessingDeadLetterDto {
    private Long id;
    private String dlqId;
    private String entityType;
    private String entityId;
    private String failureCategory;
    private String failureReason;
    private String sanitizedStackSummary;
    private String originalPayloadJson;
    private String replayStatus;
    private String replayedBy;
    private Instant replayedAt;
    private Instant createdAt;
}

