package com.hyrrapp.modules.referral.interviewreward.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.recruitment.consumer.RecruitmentEventConsumer;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardMilestone;
import com.hyrrapp.modules.referral.interviewreward.service.InterviewMicroRewardEligibilityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumes interview lifecycle events (INTERVIEW_CREATED, INTERVIEW_RESCHEDULED,
 * INTERVIEW_COMPLETED, INTERVIEW_CANCELLED) and evaluates conditional micro-reward eligibility.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class InterviewLifecycleEventConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "referral.recruitment.interview-reward-eligibility";

    private final InterviewMicroRewardEligibilityService eligibilityService;
    private final OutboxConsumerDeduplicationService deduplicationService;

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        return eventType == EventType.INTERVIEW_CREATED ||
               eventType == EventType.INTERVIEW_RESCHEDULED ||
               eventType == EventType.INTERVIEW_COMPLETED ||
               eventType == EventType.INTERVIEW_CANCELLED;
    }

    @Override
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            log.warn("InterviewLifecycleEventConsumer: empty envelope or payload");
            return;
        }

        String eventId = envelope.getEventId();
        String tenantId = envelope.getTenantId() != null ? String.valueOf(envelope.getTenantId()) : null;

        deduplicationService.executeIfNew(eventId, CONSUMER_NAME, tenantId, () -> {
            Map<String, Object> payload = envelope.getPayload();
            Long interviewId = extractLong(payload, "interviewId", "id");

            if (interviewId == null && envelope.getAggregateId() != null) {
                try {
                    interviewId = Long.parseLong(envelope.getAggregateId());
                } catch (NumberFormatException ignored) {}
            }

            if (interviewId == null) {
                log.warn("InterviewLifecycleEventConsumer: missing interviewId in event {}", eventId);
                return;
            }

            EventType eventType;
            try {
                eventType = EventType.valueOf(envelope.getEventType());
            } catch (Exception ex) {
                log.warn("Unmapped event type: {}", envelope.getEventType());
                return;
            }

            log.info("Processing {} for interview {}", eventType, interviewId);

            String correlationId = envelope.getCorrelationId();

            if (eventType == EventType.INTERVIEW_CREATED || eventType == EventType.INTERVIEW_RESCHEDULED) {
                // Evaluate scheduled milestone
                eligibilityService.evaluateInterviewMilestone(
                        interviewId,
                        InterviewRewardMilestone.INTERVIEW_SCHEDULED,
                        eventId,
                        correlationId,
                        eventId + "-scheduled"
                );
            } else if (eventType == EventType.INTERVIEW_COMPLETED) {
                // Evaluate both FIRST_INTERVIEW_COMPLETED and INTERVIEW_COMPLETED
                eligibilityService.evaluateInterviewMilestone(
                        interviewId,
                        InterviewRewardMilestone.FIRST_INTERVIEW_COMPLETED,
                        eventId,
                        correlationId,
                        eventId + "-first-completed"
                );
                eligibilityService.evaluateInterviewMilestone(
                        interviewId,
                        InterviewRewardMilestone.INTERVIEW_COMPLETED,
                        eventId,
                        correlationId,
                        eventId + "-completed"
                );
            } else if (eventType == EventType.INTERVIEW_CANCELLED) {
                // Re-evaluate to revoke eligibility if applicable
                eligibilityService.evaluateInterviewMilestone(
                        interviewId,
                        InterviewRewardMilestone.INTERVIEW_SCHEDULED,
                        eventId,
                        correlationId,
                        eventId + "-cancelled"
                );
            }
        });
    }

    private Long extractLong(Map<String, Object> map, String... keys) {
        for (String k : keys) {
            Object v = map.get(k);
            if (v instanceof Number num) {
                return num.longValue();
            } else if (v instanceof String str && !str.trim().isEmpty()) {
                try {
                    return Long.parseLong(str.trim());
                } catch (NumberFormatException ignored) {}
            }
        }
        return null;
    }
}

