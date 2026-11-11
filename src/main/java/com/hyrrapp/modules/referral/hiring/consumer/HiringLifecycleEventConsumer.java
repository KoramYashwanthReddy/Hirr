package com.hyrrapp.modules.referral.hiring.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.recruitment.consumer.RecruitmentEventConsumer;
import com.hyrrapp.modules.referral.hiring.dto.VerifyHiringRequest;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardMilestone;
import com.hyrrapp.modules.referral.hiring.service.HiringOutcomeVerificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumes hiring and recruitment outcome events (JOB_OFFER_ACCEPTED, FINAL_HIRING_CONFIRMED,
 * HIRING_OUTCOME_VERIFIED, JOINING_CONFIRMED) to guarantee asynchronous verified hiring processing
 * and reward eligibility determination.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class HiringLifecycleEventConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "referral.recruitment.hiring-lifecycle";

    private final HiringOutcomeVerificationService hiringVerificationService;
    private final OutboxConsumerDeduplicationService deduplicationService;

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        return eventType == EventType.JOB_OFFER_ACCEPTED ||
               eventType == EventType.FINAL_HIRING_CONFIRMED ||
               eventType == EventType.HIRING_OUTCOME_VERIFIED ||
               eventType == EventType.JOINING_CONFIRMED;
    }

    @Override
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            log.warn("HiringLifecycleEventConsumer: empty envelope or payload");
            return;
        }

        String eventId = envelope.getEventId();
        String tenantId = envelope.getTenantId() != null ? String.valueOf(envelope.getTenantId()) : null;

        deduplicationService.executeIfNew(eventId, CONSUMER_NAME, tenantId, () -> {
            Map<String, Object> payload = envelope.getPayload();
            Long applicationId = extractLong(payload, "applicationId", "jobApplicationId");

            if (applicationId == null && envelope.getAggregateId() != null) {
                try {
                    applicationId = Long.parseLong(envelope.getAggregateId());
                } catch (NumberFormatException ignored) {}
            }

            if (applicationId == null) {
                log.warn("HiringLifecycleEventConsumer: missing applicationId in event {}", eventId);
                return;
            }

            EventType eventType;
            try {
                eventType = EventType.valueOf(envelope.getEventType());
            } catch (Exception ex) {
                log.warn("Unmapped event type: {}", envelope.getEventType());
                return;
            }

            log.info("Processing {} for application {}", eventType, applicationId);
            String correlationId = envelope.getCorrelationId();

            if (eventType == EventType.JOB_OFFER_ACCEPTED || eventType == EventType.FINAL_HIRING_CONFIRMED) {
                Long offerId = extractLong(payload, "offerId", "id");
                try {
                    // Automatically verify hiring outcome if not already verified
                    hiringVerificationService.verifyHiringOutcome(
                            applicationId,
                            VerifyHiringRequest.builder()
                                    .offerId(offerId)
                                    .evidenceType("OFFER_LETTER_ACCEPTED_EVENT")
                                    .verificationNotes("Auto-verified from event " + eventType)
                                    .idempotencyKey("EVT-VERIF-" + eventId)
                                    .build(),
                            null
                    );
                } catch (Exception ex) {
                    log.info("Automatic hiring outcome verification for application {}: {}", applicationId, ex.getMessage());
                }
            } else if (eventType == EventType.HIRING_OUTCOME_VERIFIED) {
                Long verificationId = extractLong(payload, "verificationId", "id");
                hiringVerificationService.evaluateHiringRewardMilestone(
                        applicationId,
                        HiringRewardMilestone.OFFER_ACCEPTED,
                        verificationId,
                        null,
                        eventId,
                        correlationId,
                        "EVT-REW-OA-" + eventId
                );
            } else if (eventType == EventType.JOINING_CONFIRMED) {
                Long confirmationId = extractLong(payload, "confirmationId", "id");
                hiringVerificationService.evaluateHiringRewardMilestone(
                        applicationId,
                        HiringRewardMilestone.CANDIDATE_HIRED,
                        null,
                        confirmationId,
                        eventId,
                        correlationId,
                        "EVT-REW-CH-" + eventId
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

