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
            case APPLICATION_WITHDRAWN -> NotificationType.APPLICATION_WITHDRAWN;
            case RECRUITER_ASSIGNED -> NotificationType.RECRUITER_ASSIGNED;
            case JOB_POSTING_PUBLISHED -> NotificationType.JOB_PUBLISHED;
            case JOB_POSTING_CLOSED -> NotificationType.JOB_EXPIRED;
            case JOB_POSTING_EXPIRING_SOON -> NotificationType.JOB_CLOSING_SOON;
            case JOB_ALERT_MATCHES_FOUND -> NotificationType.JOB_ALERT;
            case INTERVIEW_CREATED -> NotificationType.INTERVIEW_CREATED;
            case INTERVIEW_RESCHEDULED -> NotificationType.INTERVIEW_RESCHEDULED;
            case INTERVIEW_CANCELLED -> NotificationType.INTERVIEW_CANCELLED;
            case INTERVIEW_COMPLETED -> NotificationType.INTERVIEW_COMPLETED;
            case INTERVIEW_NO_SHOW -> NotificationType.INTERVIEW_NO_SHOW;
            case INTERVIEW_REMINDER_DUE, INTERVIEW_FEEDBACK_OVERDUE, INTERVIEW_FOLLOWUP_REQUIRED -> NotificationType.INTERVIEW_REMINDER;
            case CALENDAR_EVENT_CREATED -> NotificationType.CALENDAR_EVENT_CREATED;
            case CALENDAR_EVENT_UPDATED -> NotificationType.CALENDAR_EVENT_UPDATED;
            case CALENDAR_EVENT_RESCHEDULED -> NotificationType.CALENDAR_EVENT_RESCHEDULED;
            case CALENDAR_EVENT_CANCELLED, CALENDAR_EVENT_DELETED -> NotificationType.CALENDAR_EVENT_CANCELLED;
            case CALENDAR_REMINDER_DUE, CALENDAR_FOLLOWUP_DUE -> NotificationType.CALENDAR_EVENT_REMINDER;
            case CALENDAR_PARTICIPANT_ADDED -> NotificationType.CALENDAR_PARTICIPANT_INVITED;
            case CALENDAR_INVITATION_ACCEPTED -> NotificationType.CALENDAR_INVITATION_ACCEPTED;
            case CALENDAR_INVITATION_DECLINED -> NotificationType.CALENDAR_INVITATION_DECLINED;
            default -> NotificationType.GENERAL;
        };

        RelatedResourceType resourceType = "CALENDAR_EVENT".equalsIgnoreCase(event.getAggregateType())
                ? RelatedResourceType.CALENDAR_EVENT
                : ("INTERVIEW".equalsIgnoreCase(event.getAggregateType())
                    ? RelatedResourceType.INTERVIEW
                    : ("JOB_ALERT".equalsIgnoreCase(event.getAggregateType())
                        ? RelatedResourceType.JOB_ALERT
                        : ("JOB_POSTING".equalsIgnoreCase(event.getAggregateType()) || "JOB".equalsIgnoreCase(event.getAggregateType())
                            ? RelatedResourceType.JOB
                            : RelatedResourceType.APPLICATION)));

        String company = (String) payload.getOrDefault("company", "Company");
        String jobTitle = (String) payload.getOrDefault("jobTitle", "Position");
        String eventTitle = (String) payload.getOrDefault("title", jobTitle);

        String title = "CALENDAR_EVENT".equalsIgnoreCase(event.getAggregateType())
                ? String.format("Calendar Update: %s", eventTitle)
                : String.format("HYRRAPP Update: %s (%s)", company, notifType.name().replace('_', ' '));
        String message = "CALENDAR_EVENT".equalsIgnoreCase(event.getAggregateType())
                ? String.format("Calendar event '%s' notification (%s).", eventTitle, notifType.name().replace('_', ' '))
                : String.format("Notification for %s (%s) - Status: %s", company, jobTitle, payload.getOrDefault("status", "UPDATED"));

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(event.getUserId())
                .type(notifType)
                .title(title)
                .message(message)
                .relatedResourceType(resourceType)
                .relatedResourceId(event.getAggregateId())
                .idempotencyKey("notif-action-" + event.getEventId())
                .build();

        notificationService.createNotification(command);
        log.info("NotificationActionHandler dispatched notification for eventId: {}, userId: {}", event.getEventId(), event.getUserId());
    }
}
