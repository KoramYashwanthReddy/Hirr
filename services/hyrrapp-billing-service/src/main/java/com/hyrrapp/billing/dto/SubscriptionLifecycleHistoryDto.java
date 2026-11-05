package com.hyrrapp.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionLifecycleHistoryDto {
    private Long id;
    private Long subscriptionId;
    private Long companyId;
    private String previousStatus;
    private String newStatus;
    private String transitionReason;
    private String actorId;
    private String correlationId;
    private LocalDateTime createdAt;
}

