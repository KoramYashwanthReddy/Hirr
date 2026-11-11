package com.hyrrapp.modules.notification.service;

import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumes internal domain events and persists in-app/email notifications
 * effectively-once through idempotent keying.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEventConsumer {

    private final NotificationService notificationService;
    private final com.hyrrapp.modules.referral.notification.service.ReferralNotificationDeliveryService referralNotificationDeliveryService;

    @EventListener
    public void handleDomainEvent(DomainEvent event) {
        if (event == null || event.getEventType() == null) {
            return;
        }

        // Module 94: Delegate referral and credit lifecycle domain events
        if (event.getEventType().name().startsWith("REFERRAL_")) {
            try {
                referralNotificationDeliveryService.dispatchReferralDomainEventNotification(event);
            } catch (Exception ex) {
                log.warn("Failed to dispatch referral notification for event {}: {}", event.getEventId(), ex.getMessage());
            }
            return;
        }

        if (event.getUserId() == null) {
            return;
        }

        NotificationType notificationType = mapEventType(event.getEventType());
        if (notificationType == null) {
            return;
        }

        Map<String, Object> payload = event.getPayload();
        String title = resolveTitle(event, notificationType, payload);
        String message = resolveMessage(event, notificationType, payload);
        RelatedResourceType resourceType = resolveResourceType(event.getAggregateType());

        String idempotencyKey = "notif-domain-" + event.getEventId();

        CreateNotificationCommand command = CreateNotificationCommand.builder()
                .userId(event.getUserId())
                .type(notificationType)
                .title(title)
                .message(message)
                .relatedResourceType(resourceType)
                .relatedResourceId(event.getAggregateId())
                .idempotencyKey(idempotencyKey)
                .build();

        try {
            notificationService.createNotification(command);
            log.debug("Consumed domain event [{}] and created notification for user ID: {}",
                    event.getEventType(), event.getUserId());
        } catch (Exception ex) {
            log.warn("Failed to create notification for event {}: {}", event.getEventId(), ex.getMessage());
        }
    }

    private NotificationType mapEventType(EventType eventType) {
        return switch (eventType) {
            case APPLICATION_CREATED, APPLICATION_SUBMITTED -> NotificationType.APPLICATION_CREATED;
            case APPLICATION_STATUS_CHANGED, STAGE_CHANGED -> NotificationType.APPLICATION_STATUS_CHANGED;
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
            case INTERVIEW_REMINDER_DUE, INTERVIEW_FEEDBACK_OVERDUE, INTERVIEW_FOLLOWUP_REQUIRED ->
                    NotificationType.INTERVIEW_REMINDER;
            case CALENDAR_EVENT_CREATED -> NotificationType.CALENDAR_EVENT_CREATED;
            case CALENDAR_EVENT_UPDATED -> NotificationType.CALENDAR_EVENT_UPDATED;
            case CALENDAR_EVENT_RESCHEDULED -> NotificationType.CALENDAR_EVENT_RESCHEDULED;
            case CALENDAR_EVENT_CANCELLED, CALENDAR_EVENT_DELETED -> NotificationType.CALENDAR_EVENT_CANCELLED;
            case CALENDAR_REMINDER_DUE, CALENDAR_FOLLOWUP_DUE -> NotificationType.CALENDAR_EVENT_REMINDER;
            case CALENDAR_PARTICIPANT_ADDED -> NotificationType.CALENDAR_PARTICIPANT_INVITED;
            case CALENDAR_INVITATION_ACCEPTED -> NotificationType.CALENDAR_INVITATION_ACCEPTED;
            case CALENDAR_INVITATION_DECLINED -> NotificationType.CALENDAR_INVITATION_DECLINED;
            case COMPANY_ACTIVATED -> NotificationType.COMPANY_APPROVED;
            case COMPANY_SUSPENDED -> NotificationType.COMPANY_SUSPENDED;
            case COMPANY_VERIFICATION_STATUS_CHANGED -> NotificationType.COMPANY_STATUS_CHANGED;
            case HIRING_DECISION_RECORDED -> NotificationType.HIRING_DECISION_RECORDED;
            case HIRING_DECISION_APPROVED -> NotificationType.HIRING_DECISION_APPROVED;
            case JOB_OFFER_DELIVERED -> NotificationType.OFFER_DELIVERED;
            case JOB_OFFER_ACCEPTED -> NotificationType.OFFER_ACCEPTED;
            case JOB_OFFER_REJECTED -> NotificationType.OFFER_DECLINED;
            case JOB_OFFER_EXPIRED -> NotificationType.OFFER_EXPIRED;
            case PRE_HIRE_VERIFICATION_INITIATED -> NotificationType.PRE_HIRE_VERIFICATION_INITIATED;
            case PRE_HIRE_VERIFICATION_COMPLETED -> NotificationType.PRE_HIRE_CASE_VERIFIED;
            case FINAL_HIRING_CONFIRMED -> NotificationType.FINAL_HIRING_CONFIRMED;
            default -> null;
        };
    }

    private RelatedResourceType resolveResourceType(String aggregateType) {
        if (aggregateType == null) return RelatedResourceType.APPLICATION;
        String upper = aggregateType.toUpperCase();
        if (upper.contains("ALERT")) return RelatedResourceType.JOB_ALERT;
        if (upper.contains("APPLICATION")) return RelatedResourceType.APPLICATION;
        if (upper.contains("JOB")) return RelatedResourceType.JOB;
        if (upper.contains("CALENDAR")) return RelatedResourceType.CALENDAR_EVENT;
        if (upper.contains("INTERVIEW")) return RelatedResourceType.INTERVIEW;
        if (upper.contains("VERIFICATION")) return RelatedResourceType.VERIFICATION_CASE;
        if (upper.contains("PROFILE")) return RelatedResourceType.NETWORK_PROFILE;
        return RelatedResourceType.GENERAL;
    }

    private String resolveTitle(DomainEvent event, NotificationType type, Map<String, Object> payload) {
        String customTitle = (String) payload.get("title");
        if (customTitle != null && !customTitle.isBlank()) {
            return customTitle;
        }
        return switch (type) {
            case APPLICATION_CREATED -> "Application Submitted Successfully";
            case APPLICATION_STATUS_CHANGED -> "Application Status Updated";
            case APPLICATION_WITHDRAWN -> "Application Withdrawn";
            case RECRUITER_ASSIGNED -> "Candidate Assigned to Recruiter";
            case JOB_PUBLISHED -> "Job Posting Published";
            case JOB_CLOSING_SOON -> "Job Posting Closing Soon";
            case JOB_EXPIRED -> "Job Posting Expired";
            case JOB_ALERT -> "New Matching Jobs Found";
            case INTERVIEW_CREATED -> "New Interview Scheduled";
            case INTERVIEW_RESCHEDULED -> "Interview Rescheduled";
            case INTERVIEW_CANCELLED -> "Interview Cancelled";
            case INTERVIEW_REMINDER -> "Upcoming Interview Reminder";
            case CALENDAR_EVENT_CREATED -> "Calendar Event Added";
            case CALENDAR_EVENT_UPDATED -> "Calendar Event Modified";
            case CALENDAR_EVENT_RESCHEDULED -> "Calendar Event Rescheduled";
            case CALENDAR_EVENT_CANCELLED -> "Calendar Event Cancelled";
            case CALENDAR_EVENT_REMINDER -> "Calendar Reminder";
            case COMPANY_APPROVED -> "Company Verification Approved";
            case COMPANY_SUSPENDED -> "Company Account Status Alert";
            default -> "HirrApp Notification";
        };
    }

    private String resolveMessage(DomainEvent event, NotificationType type, Map<String, Object> payload) {
        String customMsg = (String) payload.get("message");
        if (customMsg != null && !customMsg.isBlank()) {
            return customMsg;
        }
        String company = (String) payload.getOrDefault("company", "the recruiting team");
        String position = (String) payload.getOrDefault("jobTitle", "the role");
        String status = (String) payload.getOrDefault("status", "in review");

        return switch (type) {
            case APPLICATION_CREATED -> String.format("Your application for %s at %s has been received.", position, company);
            case APPLICATION_STATUS_CHANGED -> String.format("Your application for %s at %s has moved to status: %s.", position, company, status);
            case APPLICATION_WITHDRAWN -> String.format("The application for %s at %s has been withdrawn.", position, company);
            case RECRUITER_ASSIGNED -> String.format("You have been assigned as the recruiter for candidate %s (%s).", payload.getOrDefault("candidateName", "Candidate"), position);
            case JOB_PUBLISHED -> String.format("Your job posting for %s is now live and accepting applications.", position);
            case JOB_CLOSING_SOON -> String.format("Your job posting for %s is approaching its closing date.", position);
            case JOB_EXPIRED -> String.format("Your job posting for %s has reached its expiration date and is now closed.", position);
            case JOB_ALERT -> String.format("We found %s new matching job(s) for your job alert '%s'.", payload.getOrDefault("matchCount", "several"), payload.getOrDefault("alertTitle", "Job Alert"));
            case INTERVIEW_CREATED -> String.format("An interview has been scheduled for %s at %s.", position, company);
            case INTERVIEW_RESCHEDULED -> String.format("Your interview for %s at %s has been rescheduled.", position, company);
            case INTERVIEW_CANCELLED -> String.format("Your interview for %s at %s has been cancelled.", position, company);
            case INTERVIEW_REMINDER -> String.format("Reminder: You have an upcoming interview for %s.", position);
            case CALENDAR_EVENT_CREATED, CALENDAR_EVENT_UPDATED, CALENDAR_EVENT_RESCHEDULED -> "Your recruitment calendar schedule has been updated.";
            case CALENDAR_EVENT_CANCELLED -> "A calendar event on your schedule has been cancelled.";
            case CALENDAR_EVENT_REMINDER -> "You have an upcoming event scheduled shortly.";
            case COMPANY_APPROVED -> "Your company account verification has been approved. You now have full access.";
            case COMPANY_SUSPENDED -> "Your company account status has been updated. Please contact support.";
            default -> "You have a new update regarding your recruitment activity.";
        };
    }
}
