package com.hyrrapp.modules.referral.outbox.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralOutboxEventItemDto {
    private String eventId;
    private String eventType;
    private String aggregateType;
    private Long aggregateId;
    private Long userId;
    private String tenantId;
    private String status;
    private Integer attemptCount;
    private LocalDateTime availableAt;
    private LocalDateTime occurredAt;
    private String failureReason;
    private LocalDateTime createdAt;
}

