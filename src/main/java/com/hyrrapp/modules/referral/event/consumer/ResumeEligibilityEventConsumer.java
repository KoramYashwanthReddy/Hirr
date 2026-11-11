package com.hyrrapp.modules.referral.event.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.recruitment.consumer.RecruitmentEventConsumer;
import com.hyrrapp.modules.referral.exception.ReferralConflictException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.lifecycle.dto.ExecuteTransitionRequest;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import com.hyrrapp.modules.referral.lifecycle.service.ReferralLifecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumes RESUME_COMPLETENESS_EVALUATED domain events (Module 29).
 * Advances the referral lifecycle to ELIGIBLE when candidate resume completeness
 * validation passes successfully.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ResumeEligibilityEventConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "referral.recruitment.resume-eligibility";

    private final ReferralLifecycleService lifecycleService;
    private final OutboxConsumerDeduplicationService deduplicationService;

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        return eventType == EventType.RESUME_COMPLETENESS_EVALUATED;
    }

    @Override
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            log.warn("ResumeEligibilityEventConsumer: empty event envelope or payload received");
            return;
        }

        String eventId = envelope.getEventId();
        String tenantId = envelope.getTenantId() != null ? String.valueOf(envelope.getTenantId()) : null;

        deduplicationService.executeIfNew(eventId, CONSUMER_NAME, tenantId, () -> {
            Map<String, Object> payload = envelope.getPayload();
            Long referralSubmissionId = extractLong(payload, "referralSubmissionId", "submissionId", "referralId");
            String evaluationResult = extractString(payload, "evaluationResult", "status", "completenessStatus");

            if (referralSubmissionId == null || evaluationResult == null) {
                log.warn("ResumeEligibilityEventConsumer: missing referralSubmissionId or evaluationResult in event {}", eventId);
                return;
            }

            log.info("Processing RESUME_COMPLETENESS_EVALUATED for referral {}: result={}", referralSubmissionId, evaluationResult);

            if ("ELIGIBLE".equalsIgnoreCase(evaluationResult) || "PASSED".equalsIgnoreCase(evaluationResult)) {
                try {
                    ExecuteTransitionRequest req = ExecuteTransitionRequest.builder()
                            .transitionId(ReferralTransitionId.TR_MARK_ELIGIBLE)
                            .correlationId(envelope.getCorrelationId())
                            .idempotencyKey(eventId + "-eligible")
                            .reason("Resume completeness evaluated as " + evaluationResult)
                            .build();
                    lifecycleService.executeTransition(referralSubmissionId, req, null);
                    log.info("Referral {} successfully transitioned to ELIGIBLE", referralSubmissionId);
                } catch (ReferralValidationException | ReferralConflictException ex) {
                    log.info("Referral {} transition to ELIGIBLE safely acknowledged as business conflict: {}",
                            referralSubmissionId, ex.getMessage());
                }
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

    private String extractString(Map<String, Object> map, String... keys) {
        for (String k : keys) {
            Object v = map.get(k);
            if (v != null) {
                String str = v.toString().trim();
                if (!str.isEmpty()) return str;
            }
        }
        return null;
    }
}

