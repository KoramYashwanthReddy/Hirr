package com.hyrrapp.modules.support.delivery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OutboxEventDto {
    private String eventId;
    private String eventType;
    private String aggregateType;
    private String aggregateId;
    private String tenantId;
    private String status;
    private int attemptCount;
    private int maxAttempts;
    private String occurredAt;
    private String processedAt;
    private String failureCategory;
    private String failureReason;
}

