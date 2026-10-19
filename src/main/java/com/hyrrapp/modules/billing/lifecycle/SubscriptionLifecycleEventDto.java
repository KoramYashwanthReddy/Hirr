package com.hyrrapp.modules.billing.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionLifecycleEventDto {
    private Long id;
    private Long subscriptionId;
    private Long billingAccountId;
    private String eventType;
    private String fromStatus;
    private String toStatus;
    private LocalDateTime effectiveDate;
    private String reason;
    private String actor;
    private String metadataJson;
    private LocalDateTime createdAt;

    public static SubscriptionLifecycleEventDto fromEntity(SubscriptionLifecycleEventEntity entity) {
        if (entity == null) return null;
        return SubscriptionLifecycleEventDto.builder()
                .id(entity.getId())
                .subscriptionId(entity.getSubscriptionId())
                .billingAccountId(entity.getBillingAccountId())
                .eventType(entity.getEventType() != null ? entity.getEventType().name() : null)
                .fromStatus(entity.getFromStatus() != null ? entity.getFromStatus().name() : null)
                .toStatus(entity.getToStatus() != null ? entity.getToStatus().name() : null)
                .effectiveDate(entity.getEffectiveDate())
                .reason(entity.getReason())
                .actor(entity.getActor())
                .metadataJson(entity.getMetadataJson())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
