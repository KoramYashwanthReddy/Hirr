package com.hyrrapp.modules.recruitment.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.recruitment.service.RecruitmentCommunicationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumer that triggers communication delivery and audit entries based on recruitment lifecycle events (Module 30).
 *
 * Consumer Name: hyrrapp-recruitment.communication-trigger
 *
 * Responsibilities:
 * - Listens to JOB_OFFER_DELIVERED, JOB_OFFER_ACCEPTED, PRE_HIRE_VERIFICATION_INITIATED, FINAL_HIRING_CONFIRMED.
 * - Idempotently logs or dispatches candidate and hiring-team communication notifications.
 */
@Component
@Slf4j
public class RecruitmentCommunicationTriggerConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "hyrrapp-recruitment.communication-trigger";

    @Autowired(required = false)
    private RecruitmentCommunicationService communicationService;

    public RecruitmentCommunicationTriggerConsumer() {
    }

    public RecruitmentCommunicationTriggerConsumer(RecruitmentCommunicationService communicationService) {
        this.communicationService = communicationService;
    }

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        if (eventType == null) return false;
        return eventType == EventType.JOB_OFFER_DELIVERED
                || eventType == EventType.JOB_OFFER_ACCEPTED
                || eventType == EventType.PRE_HIRE_VERIFICATION_INITIATED
                || eventType == EventType.FINAL_HIRING_CONFIRMED;
    }

    @Override
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            log.warn("CommunicationTriggerConsumer: skipped empty envelope");
            return;
        }

        EventType eventType;
        try {
            eventType = EventType.valueOf(envelope.getEventType());
        } catch (IllegalArgumentException ex) {
            log.warn("CommunicationTriggerConsumer: unmapped eventType [{}]", envelope.getEventType());
            return;
        }

        Long applicationId = parseLong(envelope.getPayload().get("applicationId"));
        if (applicationId == null && "JobApplication".equalsIgnoreCase(envelope.getAggregateType())) {
            applicationId = parseLong(envelope.getAggregateId());
        }

        log.info("CommunicationTriggerConsumer: processing [{}] for applicationId [{}] (eventId: {})",
                eventType, applicationId, envelope.getEventId());

        if (communicationService != null && applicationId != null) {
            try {
                String toStatus = switch (eventType) {
                    case JOB_OFFER_DELIVERED -> "OFFER_DELIVERED";
                    case JOB_OFFER_ACCEPTED -> "OFFER_ACCEPTED";
                    case PRE_HIRE_VERIFICATION_INITIATED -> "PRE_HIRE_INITIATED";
                    case FINAL_HIRING_CONFIRMED -> "HIRED";
                    default -> eventType.name();
                };
                communicationService.handleApplicationStatusEvent(
                        applicationId, null, toStatus, "Automated event-driven communication trigger: " + eventType
                );
            } catch (Exception ex) {
                log.warn("CommunicationTriggerConsumer: non-fatal communication dispatch error for application [{}]: {}",
                        applicationId, ex.getMessage());
            }
        }
    }

    private Long parseLong(Object val) {
        if (val instanceof Number) return ((Number) val).longValue();
        if (val != null) {
            try {
                return Long.parseLong(val.toString());
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }
}

