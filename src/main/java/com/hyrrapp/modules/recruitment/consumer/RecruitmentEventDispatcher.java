package com.hyrrapp.modules.recruitment.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dispatcher and Ingestion Gateway for Recruitment Events (Module 30).
 *
 * Routes incoming recruitment event envelopes and DomainEvents to matching
 * registered RecruitmentEventConsumer implementations under full Consumer Inbox protection.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecruitmentEventDispatcher {

    private final List<RecruitmentEventConsumer> consumers;
    private final RecruitmentConsumerCoordinator coordinator;

    /**
     * In-process listener receiving Spring DomainEvents.
     */
    @EventListener
    public void onDomainEvent(DomainEvent event) {
        if (event == null || event.getEventType() == null) {
            return;
        }

        // Only process recruitment-related domain events
        String typeName = event.getEventType().name();
        if (!typeName.startsWith("HIRING_DECISION_")
                && !typeName.startsWith("JOB_OFFER_")
                && !typeName.startsWith("PRE_HIRE_")
                && !typeName.startsWith("FINAL_HIRING_")
                && !typeName.startsWith("RECRUITMENT_COMMUNICATION_")
                && event.getEventType() != EventType.APPLICATION_STATUS_CHANGED
                && event.getEventType() != EventType.APPLICATION_SUBMITTED
                && event.getEventType() != EventType.RESUME_COMPLETENESS_EVALUATED
                && event.getEventType() != EventType.REFERRAL_APPLICATION_LINKED
                && event.getEventType() != EventType.REFERRAL_LIFECYCLE_TRANSITIONED
                && event.getEventType() != EventType.INTERVIEW_COMPLETED
                && event.getEventType() != EventType.INTERVIEW_CREATED
                && event.getEventType() != EventType.INTERVIEW_RESCHEDULED
                && event.getEventType() != EventType.INTERVIEW_CANCELLED
                && event.getEventType() != EventType.INTERVIEW_MICRO_REWARD_ELIGIBILITY_DETERMINED
                && event.getEventType() != EventType.HIRING_OUTCOME_VERIFIED
                && event.getEventType() != EventType.JOINING_CONFIRMED
                && event.getEventType() != EventType.JOINING_CONFIRMATION_REVOKED
                && event.getEventType() != EventType.HIRING_MICRO_REWARD_ELIGIBILITY_DETERMINED
                && event.getEventType() != EventType.APPLICATION_REJECTED
                && event.getEventType() != EventType.APPLICATION_WITHDRAWN
                && event.getEventType() != EventType.JOB_OFFER_WITHDRAWN
                && event.getEventType() != EventType.INTERVIEW_NO_SHOW_RECORDED
                && event.getEventType() != EventType.JOB_RECRUITMENT_CANCELLED
                && event.getEventType() != EventType.JOINING_CANCELLED
                && event.getEventType() != EventType.EMPLOYMENT_EARLY_TERMINATION_RECORDED
                && event.getEventType() != EventType.RECRUITMENT_OUTCOME_CORRECTED
                && event.getEventType() != EventType.REFERRAL_OUTCOME_REVIEW_REQUESTED
                && event.getEventType() != EventType.CANDIDATE_CONSENT_RECORDED
                && event.getEventType() != EventType.CANDIDATE_CONSENT_WITHDRAWN
                && event.getEventType() != EventType.REFERRAL_DISCLOSURE_ACKNOWLEDGED
                && event.getEventType() != EventType.VERIFICATION_EVIDENCE_RECORDED
                && event.getEventType() != EventType.VERIFICATION_EVIDENCE_REVIEWED
                && event.getEventType() != EventType.ADDITIONAL_EVIDENCE_REQUESTED) {
            return;
        }

        log.debug("RecruitmentEventDispatcher: received in-process domain event [{}] of type [{}]",
                event.getEventId(), event.getEventType());

        EventEnvelope<Map<String, Object>> envelope = toEnvelope(event);
        dispatch(envelope);
    }

    /**
     * Dispatches an EventEnvelope to all matching registered RecruitmentEventConsumers.
     *
     * @return count of consumers that successfully executed domain mutations
     */
    public int dispatch(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getEventType() == null) {
            log.warn("RecruitmentEventDispatcher: received null or typeless envelope");
            return 0;
        }

        EventType eventType;
        try {
            eventType = EventType.valueOf(envelope.getEventType());
        } catch (IllegalArgumentException ex) {
            log.warn("RecruitmentEventDispatcher: unmapped event type [{}]", envelope.getEventType());
            return 0;
        }

        int executedCount = 0;
        for (RecruitmentEventConsumer consumer : consumers) {
            if (consumer.supports(eventType)) {
                try {
                    boolean executed = coordinator.dispatch(consumer, envelope);
                    if (executed) {
                        executedCount++;
                    }
                } catch (Exception ex) {
                    log.error("RecruitmentEventDispatcher: consumer [{}] failed for event [{}]: {}",
                            consumer.getConsumerName(), envelope.getEventId(), ex.getMessage());
                }
            }
        }
        return executedCount;
    }

    private EventEnvelope<Map<String, Object>> toEnvelope(DomainEvent domainEvent) {
        Long tenantId = null;
        if (domainEvent.getTenantId() != null) {
            try {
                tenantId = Long.parseLong(domainEvent.getTenantId());
            } catch (NumberFormatException ignored) {
            }
        }

        Map<String, String> meta = new HashMap<>();
        if (domainEvent.getAggregateVersion() != null) {
            meta.put("aggregateVersion", String.valueOf(domainEvent.getAggregateVersion()));
        }

        Instant occurredAt = domainEvent.getOccurredAt() != null
                ? domainEvent.getOccurredAt().toInstant(ZoneOffset.UTC)
                : Instant.now();

        return EventEnvelope.<Map<String, Object>>builder()
                .eventId(domainEvent.getEventId())
                .eventType(domainEvent.getEventType().name())
                .eventVersion(domainEvent.getEventVersion() != null ? domainEvent.getEventVersion() : 1)
                .occurredAt(occurredAt)
                .producer("hyrrapp-recruitment-service")
                .correlationId(domainEvent.getCorrelationId())
                .causationId(domainEvent.getCausationId())
                .tenantId(tenantId)
                .aggregateType(domainEvent.getAggregateType())
                .aggregateId(domainEvent.getAggregateId() != null ? String.valueOf(domainEvent.getAggregateId()) : null)
                .metadata(meta)
                .payload(domainEvent.getPayload() != null ? domainEvent.getPayload() : Map.of())
                .build();
    }
}

