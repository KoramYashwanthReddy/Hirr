package com.hyrrapp.modules.recruitment.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentNotificationDeliveryDto {
    private Long id;
    private String deliveryRef;
    private Long notificationId;
    private Long recipientUserId;
    private String recipientEmail;
    private Long tenantId;
    private String notificationType;
    private String channel;
    private String status;
    private Integer attemptCount;
    private Integer maxAttempts;
    private LocalDateTime nextRetryAt;
    private String providerMessageId;
    private String errorCategory;
    private String failureReason;
    private String idempotencyKey;
    private String correlationId;
    private Boolean isMandatory;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deliveredAt;
}

