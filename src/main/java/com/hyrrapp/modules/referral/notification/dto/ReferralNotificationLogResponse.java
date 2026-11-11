package com.hyrrapp.modules.referral.notification.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.notification.entity.NotificationType;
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
public class ReferralNotificationLogResponse {

    private Long id;
    private String eventId;
    private NotificationType notificationType;
    private Long recipientUserId;
    private String recipientEmail;
    private String tenantId;
    private Long inAppNotificationId;
    private boolean inAppDelivered;
    private Long emailMessageId;
    private String emailStatus;
    private int attemptCount;
    private String lastError;
    private String idempotencyKey;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;
}

