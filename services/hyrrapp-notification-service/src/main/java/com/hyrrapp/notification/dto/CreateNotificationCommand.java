package com.hyrrapp.notification.dto;

import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.RelatedResourceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateNotificationCommand {

    @NotNull(message = "User ID is required")
    private Long userId;

    private String userEmail;
    private String recipientEmail;

    @NotNull(message = "Notification type is required")
    private NotificationType type;

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Message is required")
    private String message;

    private RelatedResourceType relatedResourceType;
    private Long relatedResourceId;
    private String idempotencyKey;
}
