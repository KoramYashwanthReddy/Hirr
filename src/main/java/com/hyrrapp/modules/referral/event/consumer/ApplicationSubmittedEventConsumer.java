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
import com.hyrrapp.modules.referral.linking.dto.ReferralApplicationLinkageDto;
import com.hyrrapp.modules.referral.linking.service.ReferralApplicationLinkingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumes APPLICATION_SUBMITTED domain events.
 * Automatically links matching referral records (Module 30) and advances
 * referral lifecycle to APPLICATION_LINKED (Module 31).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ApplicationSubmittedEventConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "referral.recruitment.application-submitted";

    private final ReferralApplicationLinkingService linkingService;
    private final ReferralLifecycleService lifecycleService;
    private final OutboxConsumerDeduplicationService deduplicationService;

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        return eventType == EventType.APPLICATION_SUBMITTED;
    }

    @Override
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            log.warn("ApplicationSubmittedEventConsumer: empty event envelope or payload received");
            return;
        }

        String eventId = envelope.getEventId();
        String tenantId = envelope.getTenantId() != null ? String.valueOf(envelope.getTenantId()) : null;

        deduplicationService.executeIfNew(eventId, CONSUMER_NAME, tenantId, () -> {
            Map<String, Object> payload = envelope.getPayload();
            Long jobApplicationId = extractLong(payload, "jobApplicationId", "applicationId", "id");
            Long candidateUserId = extractLong(payload, "candidateUserId", "userId", "candidateId");
            Long companyId = extractLong(payload, "companyId", "tenantId");
            Long jobId = extractLong(payload, "jobId", "jobPostingId");
            String referralToken = extractString(payload, "referralToken", "referralCode", "token");

            if (jobApplicationId == null) {
                log.warn("ApplicationSubmittedEventConsumer: missing jobApplicationId in event {}", eventId);
                return;
            }

            log.info("Processing APPLICATION_SUBMITTED: app={}, candidate={}, company={}, job={}, token={}",
                    jobApplicationId, candidateUserId, companyId, jobId, referralToken != null ? "[PROTECTED]" : "none");

            try {
                ReferralApplicationLinkageDto linkage = linkingService.linkOnApplicationSubmission(
                        jobApplicationId, candidateUserId, companyId, jobId, referralToken);

                if (linkage != null && linkage.getReferralSubmissionId() != null) {
                    Long submissionId = linkage.getReferralSubmissionId();
                    log.info("Application {} linked to referral {}. Advancing lifecycle to APPLICATION_LINKED...",
                            jobApplicationId, submissionId);

                    try {
                        ExecuteTransitionRequest req = ExecuteTransitionRequest.builder()
                                .transitionId(ReferralTransitionId.TR_LINK_APPLICATION)
                                .correlationId(envelope.getCorrelationId())
                                .idempotencyKey(eventId + "-lifecycle-link")
                                .reason("Auto-linked from job application submission " + jobApplicationId)
                                .build();
                        lifecycleService.executeTransition(submissionId, req, null);
                        log.info("Referral {} transitioned to APPLICATION_LINKED successfully", submissionId);
                    } catch (ReferralValidationException | ReferralConflictException ex) {
                        log.info("Referral {} lifecycle advance safely skipped: {}", submissionId, ex.getMessage());
                    }
                }
            } catch (Exception ex) {
                log.error("Error executing application linking for event {}: {}", eventId, ex.getMessage(), ex);
                throw ex;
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

