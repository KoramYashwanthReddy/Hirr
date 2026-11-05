package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationStatus;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.RelatedResourceType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class NotificationResponse {

    private Long id;
    private Long tenantId;
    private Long userId;
    private NotificationType type;
    private NotificationChannel channel;
    private NotificationLifecycleStatus lifecycleStatus;
    private NotificationPriority priority;
    private String policyKey;
    private Integer policyVersion;
    private String title;
    private String message;
    private NotificationStatus status;
    private RelatedResourceType relatedResourceType;
    private Long relatedResourceId;
    private String correlationId;
    private String sourceEventId;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime expiresAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime readAt;

    public static NotificationResponse fromEntity(Notification entity) {
        if (entity == null) return null;
        return NotificationResponse.builder()
                .id(entity.getId())
                .tenantId(entity.getTenantId())
                .userId(entity.getUserId())
                .type(entity.getType())
                .channel(entity.getChannel())
                .lifecycleStatus(entity.getLifecycleStatus())
                .priority(entity.getPriority())
                .policyKey(entity.getPolicyKey())
                .policyVersion(entity.getPolicyVersion())
                .title(entity.getTitle())
                .message(entity.getMessage())
                .status(entity.getStatus())
                .relatedResourceType(entity.getRelatedResourceType())
                .relatedResourceId(entity.getRelatedResourceId())
                .correlationId(entity.getCorrelationId())
                .sourceEventId(entity.getSourceEventId())
                .expiresAt(entity.getExpiresAt())
                .createdAt(entity.getCreatedAt())
                .readAt(entity.getReadAt())
                .build();
    }
}
