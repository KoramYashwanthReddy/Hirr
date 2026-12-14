package com.hyrrapp.modules.recruitment.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.recruitment.notification.dto.RecruitmentNotificationRequestDto;
import com.hyrrapp.modules.recruitment.notification.service.RecruitmentNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumer that listens to canonical recruitment domain events and dispatches
 * multi-channel notifications (in-app and email) under full inbox deduplication (Module 34).
 *
 * Consumer Name: hyrrapp-recruitment.notification-dispatcher
 */
@Component
@Slf4j
public class RecruitmentNotificationConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "hyrrapp-recruitment.notification-dispatcher";

    @Autowired(required = false)
    private RecruitmentNotificationService notificationService;

    public RecruitmentNotificationConsumer() {
    }

    public RecruitmentNotificationConsumer(RecruitmentNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        if (eventType == null) return false;
        String name = eventType.name();
        return name.startsWith("HIRING_DECISION_")
                || name.startsWith("JOB_OFFER_")
                || name.startsWith("PRE_HIRE_")
                || name.startsWith("FINAL_HIRING_")
                || name.startsWith("RECRUITMENT_COMMUNICATION_")
                || eventType == EventType.APPLICATION_STATUS_CHANGED
                || eventType == EventType.INTERVIEW_CREATED
                || eventType == EventType.INTERVIEW_RESCHEDULED
                || eventType == EventType.INTERVIEW_CANCELLED
                || eventType == EventType.INTERVIEW_COMPLETED;
    }

    @Override
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            log.warn("RecruitmentNotificationConsumer: skipped empty envelope");
            return;
        }
        if (notificationService == null) {
            log.debug("RecruitmentNotificationConsumer: notificationService not configured, skipping event {}", envelope.getEventId());
            return;
        }

        Map<String, Object> payload = envelope.getPayload();
        String eventType = envelope.getEventType();
        Long tenantId = envelope.getTenantId() != null ? envelope.getTenantId() : 0L;

        Long recipientUserId = parseLong(payload.get("candidateId"));
        if (recipientUserId == null) {
            recipientUserId = parseLong(payload.get("userId"));
        }
        String recipientEmail = (String) payload.get("candidateEmail");
        if (recipientEmail == null) {
            recipientEmail = (String) payload.get("recipientEmail");
        }
        if (recipientUserId == null && (recipientEmail == null || recipientEmail.isBlank())) {
            log.debug("RecruitmentNotificationConsumer: skipped event {} without a recipient", envelope.getEventId());
            return;
        }

        Long resourceId = null;
        try {
            if (envelope.getAggregateId() != null) {
                resourceId = Long.parseLong(envelope.getAggregateId());
            }
        } catch (NumberFormatException ignored) {}

        String title = resolveNotificationTitle(eventType, payload);
        String message = resolveNotificationMessage(eventType, payload);
        boolean isMandatory = isMandatoryRecruitmentEvent(eventType);

        RecruitmentNotificationRequestDto request = RecruitmentNotificationRequestDto.builder()
                .recipientUserId(recipientUserId)
                .recipientEmail(recipientEmail)
                .tenantId(tenantId)
                .notificationType(eventType)
                .title(title)
                .message(message)
                .channel("BOTH")
                .relatedResourceType(envelope.getAggregateType() != null ? envelope.getAggregateType() : "RECRUITMENT")
                .relatedResourceId(resourceId)
                .isMandatory(isMandatory)
                .idempotencyKey("notif-event-" + envelope.getEventId())
                .correlationId(envelope.getCorrelationId() != null ? envelope.getCorrelationId() : envelope.getEventId())
                .metadata(payload)
                .build();

        try {
            notificationService.dispatchNotification(request);
            log.info("RecruitmentNotificationConsumer: dispatched notification for event [{}] to recipient [{}]",
                    envelope.getEventId(), recipientEmail != null ? recipientEmail : recipientUserId);
        } catch (Exception ex) {
            log.warn("RecruitmentNotificationConsumer: failed to dispatch notification for event {}: {}",
                    envelope.getEventId(), ex.getMessage());
        }
    }

    private boolean isMandatoryRecruitmentEvent(String eventType) {
        if (eventType == null) return false;
        return eventType.contains("OFFER_DELIVERED")
                || eventType.contains("FINAL_HIRING_CONFIRMED")
                || eventType.contains("PRE_HIRE_VERIFICATION_INITIATED")
                || eventType.contains("INTERVIEW_CANCELLED");
    }

    private String resolveNotificationTitle(String eventType, Map<String, Object> payload) {
        String custom = (String) payload.get("title");
        if (custom != null && !custom.isBlank()) return custom;

        if (eventType == null) return "Recruitment Notification";
        if (eventType.contains("OFFER_DELIVERED")) return "Official Job Offer Received";
        if (eventType.contains("OFFER_ACCEPTED")) return "Job Offer Accepted";
        if (eventType.contains("INTERVIEW_CREATED")) return "Interview Scheduled";
        if (eventType.contains("INTERVIEW_RESCHEDULED")) return "Interview Rescheduled";
        if (eventType.contains("INTERVIEW_CANCELLED")) return "Interview Cancelled";
        if (eventType.contains("FINAL_HIRING_CONFIRMED")) return "Hiring Confirmation Finalized";
        if (eventType.contains("PRE_HIRE_VERIFICATION_INITIATED")) return "Pre-Hire Verification Required";
        if (eventType.contains("APPLICATION_STATUS_CHANGED")) return "Application Status Updated";
        return "Recruitment Update: " + eventType;
    }

    private String resolveNotificationMessage(String eventType, Map<String, Object> payload) {
        String custom = (String) payload.get("message");
        if (custom != null && !custom.isBlank()) return custom;

        return "An update has occurred regarding your recruitment process. Please review your dashboard for details.";
    }

    private Long parseLong(Object val) {
        if (val == null) return null;
        if (val instanceof Number num) return num.longValue();
        try {
            return Long.parseLong(String.valueOf(val).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

