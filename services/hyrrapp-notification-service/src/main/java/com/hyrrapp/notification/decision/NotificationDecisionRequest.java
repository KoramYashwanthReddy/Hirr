package com.hyrrapp.notification.decision;

import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.RelatedResourceType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Module 31: Input contract for notification decision evaluation.
 * Encapsulates all event metadata, recipient coordinates, priority hints,
 * and delivery constraints required for deterministic decision-making.
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
public class NotificationDecisionRequest {

    private Long notificationId;
    private Long tenantId;

    @NotNull(message = "Recipient userId or valid recipient coordinate is required")
    private Long userId;

    private String userEmail;
    private String recipientPhone;
    private String recipientRole;

    @NotNull(message = "Notification type is required")
    private NotificationType type;

    private NotificationChannel requestedChannel;
    private NotificationPriority requestedPriority;

    private String title;
    private String message;

    private RelatedResourceType relatedResourceType;
    private Long relatedResourceId;

    private String sourceEventId;
    private String correlationId;
    private String idempotencyKey;

    @Builder.Default
    private Instant occurredAt = Instant.now();

    private LocalDateTime expiresAt;
    private String webhookUrl;

    @Builder.Default
    private Boolean recipientAccountActive = Boolean.TRUE;

    private Map<String, Object> metadata;
}

