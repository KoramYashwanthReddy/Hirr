package com.hyrrapp.modules.automation.action;

import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationActionHandler implements AutomationActionHandler {

    private final NotificationService notificationService;

    @Override
    public ActionType getActionType() {
        return ActionType.CREATE_NOTIFICATION;
    }

    @Override
    public void execute(OutboxEvent event, AutomationRule rule, AutomationExecution execution, Map<String, Object> payload) {
        if (event.getUserId() == null) {
            log.warn("NotificationActionHandler skipped: event has no userId (EventId: {})", event.getEventId());
            return;
        }

        NotificationType notifType = switch (event.getEventType()) {
            case APPLICATION_CREATED -> NotificationType.APPLICATION_CREATED;
            case APPLICATION_STATUS_CHANGED -> NotificationType.APPLICATION_STATUS_CHANGED;
            case INTERVIEW_CREATED -> NotificationType.INTERVIEW_CREATED;
            case INTERVIEW_RESCHEDULED -> NotificationType.INTERVIEW_RESCHEDULED;
            case INTERVIEW_CANCELLED -> NotificationType.INTERVIEW_CANCELLED;
            case INTERVIEW_COMPLETED -> NotificationType.INTERVIEW_COMPLETED;
            case INTERVIEW_NO_SHOW -> NotificationType.INTERVIEW_NO_SHOW;
            case INTERVIEW_REMINDER_DUE -> NotificationType.INTERVIEW_REMINDER;
            default -> NotificationType.GENERAL;
        };

        RelatedResourceType resourceType = "INTERVIEW".equalsIgnoreCase(event.getAggregateType())
                ? RelatedResourceType.INTERVIEW
                : RelatedResourceType.APPLICATION;

        String company = (String) payload.getOrDefault("company", "Company");
        String jobTitle = (String) payload.getOrDefault("jobTitle", "Position");

        String title = String.format("HYRRAPP Update: %s (%s)", company, notifType.name().replace('_', ' '));
        String message = String.format("Notification for %s (%s) - Status: %s",
                company, jobTitle, payload.getOrDefault("status", "UPDATED"));

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(event.getUserId())
                .type(notifType)
                .title(title)
                .message(message)
                .relatedResourceType(resourceType)
                .relatedResourceId(event.getAggregateId())
                .build();

        notificationService.createNotification(command);
        log.info("NotificationActionHandler dispatched notification for eventId: {}, userId: {}", event.getEventId(), event.getUserId());
    }
}
