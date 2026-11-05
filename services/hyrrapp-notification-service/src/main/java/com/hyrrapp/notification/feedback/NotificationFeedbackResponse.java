package com.hyrrapp.notification.feedback;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationFeedbackResponse {

    private Long id;
    private Long notificationId;
    private Long tenantId;
    private Long userId;
    private FeedbackType feedbackType;
    private String comment;
    private FeedbackStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static NotificationFeedbackResponse fromEntity(NotificationFeedback entity) {
        if (entity == null) return null;
        return NotificationFeedbackResponse.builder()
                .id(entity.getId())
                .notificationId(entity.getNotificationId())
                .tenantId(entity.getTenantId())
                .userId(entity.getUserId())
                .feedbackType(entity.getFeedbackType())
                .comment(entity.getComment())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

