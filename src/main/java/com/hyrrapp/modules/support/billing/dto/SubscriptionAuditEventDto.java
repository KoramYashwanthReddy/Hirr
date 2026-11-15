package com.hyrrapp.modules.support.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionAuditEventDto {
    private Long id;
    private Long subscriptionId;
    private Long planChangeRequestId;
    private Long reconciliationId;
    private Long discrepancyId;
    private String eventType;
    private String fromStatus;
    private String toStatus;
    private String actorId;
    private String actorName;
    private String actionSummary;
    private String metadataJson;
    private LocalDateTime createdAt;
}
