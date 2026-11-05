package com.hyrrapp.notification.dto;

import com.hyrrapp.notification.entity.NotificationPushSubscription;
import com.hyrrapp.notification.entity.PushSubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PushSubscriptionResponse {
    private Long id;
    private Long userId;
    private Long tenantId;
    private String endpoint;
    private String deviceType;
    private PushSubscriptionStatus status;
    private LocalDateTime createdAt;

    public static PushSubscriptionResponse fromEntity(NotificationPushSubscription entity) {
        if (entity == null) return null;
        return PushSubscriptionResponse.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .tenantId(entity.getTenantId())
                .endpoint(entity.getEndpoint())
                .deviceType(entity.getDeviceType())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

