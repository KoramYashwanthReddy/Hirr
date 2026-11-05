package com.hyrrapp.notification.explainability;

import com.hyrrapp.notification.decision.NotificationDecisionOutcome;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.feedback.NotificationFeedbackResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Module 32: Sanitized, user-visible explanation for a recipient's notification.
 * Omits internal security rules, raw policy keys, or tenant-internal infrastructure details.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationExplanationResponse {

    private Long notificationId;
    private String title;
    private String eventType;
    private NotificationDecisionOutcome outcome;
    private NotificationPriority effectivePriority;
    private Set<NotificationChannel> selectedChannels;
    private String userVisibleExplanation;
    private boolean quietHoursApplied;
    private boolean fallbackApplied;
    private String deliveryStatus;
    private boolean isRead;
    private LocalDateTime createdAt;
    private NotificationFeedbackResponse userFeedback;
}

