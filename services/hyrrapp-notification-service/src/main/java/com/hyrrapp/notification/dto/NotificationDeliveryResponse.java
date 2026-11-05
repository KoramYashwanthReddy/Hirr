package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationDeliveryRecord;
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
public class NotificationDeliveryResponse {

    private Long id;
    private Long notificationId;
    private Long tenantId;
    private Long userId;
    private String recipientEmail;
    private String senderIdentity;
    private NotificationChannel channel;
    private NotificationDeliveryRecord.DeliveryStatus status;
    private String submissionState;
    private String providerId;
    private String errorCode;
    private String templateId;
    private String templateVersion;
    private String correlationId;
    private String subject;
    private String emailType;
    private String providerMessageId;
    private int attemptCount;
    private String failureReason;
    private String idempotencyKey;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime submittedAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime deliveredAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime failedAt;

    public static NotificationDeliveryResponse fromEntity(NotificationDeliveryRecord entity) {
        if (entity == null) return null;
        return NotificationDeliveryResponse.builder()
                .id(entity.getId())
                .notificationId(entity.getNotificationId())
                .tenantId(entity.getTenantId())
                .userId(entity.getUserId())
                .recipientEmail(entity.getRecipientEmail())
                .senderIdentity(entity.getSenderIdentity())
                .channel(entity.getChannel())
                .status(entity.getStatus())
                .submissionState(entity.getSubmissionState())
                .providerId(entity.getProviderId())
                .errorCode(entity.getErrorCode())
                .templateId(entity.getTemplateId())
                .templateVersion(entity.getTemplateVersion())
                .correlationId(entity.getCorrelationId())
                .subject(entity.getSubject())
                .emailType(entity.getEmailType())
                .providerMessageId(entity.getProviderMessageId())
                .attemptCount(entity.getAttemptCount())
                .failureReason(entity.getFailureReason())
                .idempotencyKey(entity.getIdempotencyKey())
                .createdAt(entity.getCreatedAt())
                .submittedAt(entity.getSubmittedAt())
                .deliveredAt(entity.getDeliveredAt())
                .failedAt(entity.getFailedAt())
                .build();
    }
}
