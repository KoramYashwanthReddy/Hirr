package com.hyrrapp.notification.automation;

import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.ScheduledJobType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Module 33: Structured definition of an approved automation action.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationAction {

    private ActionType actionType;
    private NotificationType notificationType;
    private String templateKey;
    private String title;
    private String message;
    private NotificationPriority priority;
    private NotificationChannel targetChannel;
    private String recipientUserIdField;
    private String recipientEmailField;
    private Integer delayMinutes;
    private ScheduledJobType reminderJobType;
    private Map<String, Object> parameters;
}

