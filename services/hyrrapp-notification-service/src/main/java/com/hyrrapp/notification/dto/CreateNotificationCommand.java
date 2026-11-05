package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.RelatedResourceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class CreateNotificationCommand {

    private Long tenantId;

    @NotNull(message = "User ID is required")
    private Long userId;

    @Size(max = 255, message = "User email must not exceed 255 characters")
    private String userEmail;

    @Size(max = 255, message = "Recipient email must not exceed 255 characters")
    private String recipientEmail;

    @NotNull(message = "Notification type is required")
    private NotificationType type;

    @Builder.Default
    private NotificationChannel channel = NotificationChannel.IN_APP;

    private NotificationPriority requestedPriority;

    @Size(max = 60, message = "Recipient role must not exceed 60 characters")
    private String recipientRole;

    @Builder.Default
    private Boolean recipientAccountActive = Boolean.TRUE;

    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title must not exceed 200 characters")
    private String title;

    @NotBlank(message = "Message is required")
    @Size(max = 2000, message = "Message must not exceed 2000 characters")
    private String message;

    private RelatedResourceType relatedResourceType;
    private Long relatedResourceId;

    @Size(max = 255, message = "Idempotency key must not exceed 255 characters")
    private String idempotencyKey;

    @Size(max = 120, message = "Source event ID must not exceed 120 characters")
    private String sourceEventId;

    @Size(max = 120, message = "Correlation ID must not exceed 120 characters")
    private String correlationId;

    private LocalDateTime expiresAt;
}
