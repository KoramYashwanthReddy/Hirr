package com.hyrrapp.modules.recruitment.consumer.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Detailed representation of an event record in the Consumer Inbox (Module 30).
 */
@Data
@Builder
public class ConsumerInboxDto {
    private Long id;
    private String eventId;
    private String consumerName;
    private String tenantId;
    private String eventType;
    private Integer eventVersion;
    private String aggregateId;
    private Long aggregateVersion;
    private String status;
    private Integer attemptCount;
    private LocalDateTime processingStartedAt;
    private LocalDateTime processedAt;
    private LocalDateTime leaseUntil;
    private String lastError;
    private String metadata;
    private LocalDateTime createdAt;
}

