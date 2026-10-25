package com.hyrrapp.notification.service;

import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.RelatedResourceType;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationDomainEventConsumer {

    private final NotificationService notificationService;

    @Data
    @Builder
    public static class IngestedDomainEvent {
        private String eventId;
        private String eventType;
        private String aggregateType;
        private Long aggregateId;
        private Long userId;
        private String userEmail;
        private Map<String, Object> payload;
    }

    @EventListener
    public void handleDomainEvent(IngestedDomainEvent event) {
        if (event == null || event.getUserId() == null || event.getEventType() == null) {
            return;
        }

        NotificationType type = mapEventType(event.getEventType());
        if (type == null) {
            return;
        }

        Map<String, Object> payload = event.getPayload() != null ? event.getPayload() : Map.of();
        String title = resolveTitle(event, type, payload);
        String message = resolveMessage(event, type, payload);
        RelatedResourceType resourceType = resolveResourceType(event.getAggregateType());

        String idempotencyKey = "notif-domain-" + (event.getEventId() != null ? event.getEventId() : System.currentTimeMillis());

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(event.getUserId())
                .userEmail(event.getUserEmail())
                .type(type)
                .title(title)
                .message(message)
                .relatedResourceType(resourceType)
                .relatedResourceId(event.getAggregateId())
                .idempotencyKey(idempotencyKey)
                .build();

        try {
            notificationService.createNotification(command);
            log.info("Domain event [{}] processed into notification for user ID: {}", event.getEventType(), event.getUserId());
        } catch (Exception ex) {
            log.warn("Failed to create notification from domain event {}: {}", event.getEventId(), ex.getMessage());
        }
    }

    public NotificationType mapEventType(String rawType) {
        if (rawType == null) return null;
        String type = rawType.toUpperCase();
        if (type.contains("APPLICATION_CREATED") || type.contains("APPLICATION_SUBMITTED")) {
            return NotificationType.APPLICATION_CREATED;
        } else if (type.contains("APPLICATION_STATUS_CHANGED") || type.contains("STAGE_CHANGED")) {
            return NotificationType.APPLICATION_STATUS_CHANGED;
        } else if (type.contains("INTERVIEW_CREATED")) {
            return NotificationType.INTERVIEW_CREATED;
        } else if (type.contains("INTERVIEW_RESCHEDULED")) {
            return NotificationType.INTERVIEW_RESCHEDULED;
        } else if (type.contains("INTERVIEW_CANCELLED")) {
            return NotificationType.INTERVIEW_CANCELLED;
        } else if (type.contains("INTERVIEW_REMINDER")) {
            return NotificationType.INTERVIEW_REMINDER;
        } else if (type.contains("CALENDAR_EVENT_CREATED")) {
            return NotificationType.CALENDAR_EVENT_CREATED;
        } else if (type.contains("CALENDAR_EVENT_UPDATED") || type.contains("CALENDAR_EVENT_RESCHEDULED")) {
            return NotificationType.CALENDAR_EVENT_UPDATED;
        } else if (type.contains("CALENDAR_EVENT_CANCELLED")) {
            return NotificationType.CALENDAR_EVENT_CANCELLED;
        } else if (type.contains("CALENDAR_REMINDER")) {
            return NotificationType.CALENDAR_EVENT_REMINDER;
        } else if (type.contains("COMPANY_APPROVED") || type.contains("COMPANY_ACTIVATED")) {
            return NotificationType.COMPANY_APPROVED;
        } else if (type.contains("COMPANY_SUSPENDED")) {
            return NotificationType.COMPANY_SUSPENDED;
        } else if (type.contains("NETWORK") || type.contains("FOLLOWER")) {
            return NotificationType.NETWORK_NEW_FOLLOWER;
        }
        return NotificationType.GENERAL;
    }

    private RelatedResourceType resolveResourceType(String aggregateType) {
        if (aggregateType == null) return RelatedResourceType.GENERAL;
        String upper = aggregateType.toUpperCase();
        if (upper.contains("CALENDAR")) return RelatedResourceType.CALENDAR_EVENT;
        if (upper.contains("INTERVIEW")) return RelatedResourceType.INTERVIEW;
        if (upper.contains("APPLICATION")) return RelatedResourceType.APPLICATION;
        if (upper.contains("VERIFICATION")) return RelatedResourceType.VERIFICATION_CASE;
        if (upper.contains("PROFILE") || upper.contains("NETWORK")) return RelatedResourceType.NETWORK_PROFILE;
        return RelatedResourceType.GENERAL;
    }

    private String resolveTitle(IngestedDomainEvent event, NotificationType type, Map<String, Object> payload) {
        if (payload.containsKey("title") && payload.get("title") != null) {
            return String.valueOf(payload.get("title"));
        }
        return switch (type) {
            case APPLICATION_CREATED -> "Application Submitted Successfully";
            case APPLICATION_STATUS_CHANGED -> "Application Status Updated";
            case INTERVIEW_CREATED -> "New Interview Scheduled";
            case INTERVIEW_RESCHEDULED -> "Interview Rescheduled";
            case INTERVIEW_CANCELLED -> "Interview Cancelled";
            case INTERVIEW_REMINDER -> "Upcoming Interview Reminder";
            case CALENDAR_EVENT_CREATED -> "Calendar Event Added";
            case CALENDAR_EVENT_UPDATED -> "Calendar Event Modified";
            case CALENDAR_EVENT_CANCELLED -> "Calendar Event Cancelled";
            case CALENDAR_EVENT_REMINDER -> "Calendar Reminder";
            case COMPANY_APPROVED -> "Company Verification Approved";
            case COMPANY_SUSPENDED -> "Company Account Status Alert";
            default -> "HirrApp Notification";
        };
    }

    private String resolveMessage(IngestedDomainEvent event, NotificationType type, Map<String, Object> payload) {
        if (payload.containsKey("message") && payload.get("message") != null) {
            return String.valueOf(payload.get("message"));
        }
        String company = String.valueOf(payload.getOrDefault("company", "the recruiting team"));
        String position = String.valueOf(payload.getOrDefault("jobTitle", "the role"));
        String status = String.valueOf(payload.getOrDefault("status", "in review"));

        return switch (type) {
            case APPLICATION_CREATED -> String.format("Your application for %s at %s has been received.", position, company);
            case APPLICATION_STATUS_CHANGED -> String.format("Your application for %s at %s has moved to status: %s.", position, company, status);
            case INTERVIEW_CREATED -> String.format("An interview has been scheduled for %s at %s.", position, company);
            case INTERVIEW_RESCHEDULED -> String.format("Your interview for %s at %s has been rescheduled.", position, company);
            case INTERVIEW_CANCELLED -> String.format("Your interview for %s at %s has been cancelled.", position, company);
            case INTERVIEW_REMINDER -> String.format("Reminder: You have an upcoming interview for %s.", position);
            case CALENDAR_EVENT_CREATED, CALENDAR_EVENT_UPDATED -> "Your recruitment calendar schedule has been updated.";
            case CALENDAR_EVENT_CANCELLED -> "A calendar event on your schedule has been cancelled.";
            case CALENDAR_EVENT_REMINDER -> "You have an upcoming event scheduled shortly.";
            case COMPANY_APPROVED -> "Your company account verification has been approved. You now have full access.";
            case COMPANY_SUSPENDED -> "Your company account status has been updated. Please contact support.";
            default -> "You have a new update regarding your recruitment activity.";
        };
    }
}
