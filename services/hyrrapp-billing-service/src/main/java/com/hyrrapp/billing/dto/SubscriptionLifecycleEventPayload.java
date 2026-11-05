package com.hyrrapp.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionLifecycleEventPayload {
    private Long subscriptionId;
    private Long companyId;
    private String planCode;
    private Integer planVersion;
    private String previousStatus;
    private String newStatus;
    private String transitionReason;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime cancelEffectiveAt;
    private String actorId;
    @Builder.Default
    private Instant occurredAt = Instant.now();
}

