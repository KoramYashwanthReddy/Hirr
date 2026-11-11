package com.hyrrapp.modules.referral.event.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.recruitment.consumer.RecruitmentEventConsumer;
import com.hyrrapp.modules.referral.exception.ReferralConflictException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.lifecycle.dto.ExecuteTransitionRequest;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralTransitionId;
import com.hyrrapp.modules.referral.lifecycle.service.ReferralLifecycleService;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Consumes APPLICATION_STATUS_CHANGED domain events.
 * Coordinates application stage transitions with referral lifecycle progression
 * (e.g. moving to INTERVIEW advances referral to IN_RECRUITMENT; HIRED advances to COMPLETED).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ApplicationStatusChangedEventConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "referral.recruitment.application-status-changed";

    private static final Set<String> ACTIVE_RECRUITMENT_STAGES = Set.of(
            "INTERVIEW",
            "INTERVIEWING",
            "INTERVIEW_SCHEDULED",
            "SCREENING",
            "SHORTLISTED",
            "ASSESSMENT",
            "EVALUATION",
            "IN_REVIEW",
            "OFFER_PENDING"
    );

    private static final Set<String> HIRED_STAGES = Set.of(
            "HIRED",
            "OFFER_ACCEPTED",
            "ACCEPTED",
            "HIRED_CONFIRMED"
    );

    private final ReferralApplicationLinkageRepository linkageRepository;
    private final ReferralLifecycleService lifecycleService;
    private final OutboxConsumerDeduplicationService deduplicationService;

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        return eventType == EventType.APPLICATION_STATUS_CHANGED;
    }

    @Override
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            log.warn("ApplicationStatusChangedEventConsumer: empty event envelope or payload received");
            return;
        }

        String eventId = envelope.getEventId();
        String tenantId = envelope.getTenantId() != null ? String.valueOf(envelope.getTenantId()) : null;

        deduplicationService.executeIfNew(eventId, CONSUMER_NAME, tenantId, () -> {
            Map<String, Object> payload = envelope.getPayload();
            Long jobApplicationId = extractLong(payload, "jobApplicationId", "applicationId", "id");
            String newStatus = extractString(payload, "newStatus", "status", "newStage", "stage");
            String previousStatus = extractString(payload, "previousStatus", "oldStatus", "previousStage");

            if (jobApplicationId == null || newStatus == null) {
                log.warn("ApplicationStatusChangedEventConsumer: missing jobApplicationId or newStatus in event {}", eventId);
                return;
            }

            String upperStatus = newStatus.toUpperCase();
            log.info("Processing APPLICATION_STATUS_CHANGED for app {}: {} -> {}", jobApplicationId, previousStatus, upperStatus);

            Optional<ReferralApplicationLinkageEntity> linkageOpt =
                    linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(jobApplicationId);

            if (linkageOpt.isEmpty()) {
                log.debug("No authoritative referral linkage found for application {}", jobApplicationId);
                return;
            }

            ReferralApplicationLinkageEntity linkage = linkageOpt.get();
            if (linkage.getReferralSubmissionId() == null) {
                log.warn("Linkage {} has null referralSubmissionId", linkage.getId());
                return;
            }

            Long submissionId = linkage.getReferralSubmissionId();

            if (HIRED_STAGES.contains(upperStatus)) {
                log.info("Application {} HIRED! Advancing referral {} to COMPLETED...", jobApplicationId, submissionId);
                tryAdvance(submissionId, ReferralTransitionId.TR_COMPLETE,
                        "Candidate successfully hired under application " + jobApplicationId,
                        eventId + "-complete", envelope.getCorrelationId());
            } else if (ACTIVE_RECRUITMENT_STAGES.contains(upperStatus)) {
                log.info("Application {} moved to {}. Advancing referral {} to IN_RECRUITMENT...",
                        jobApplicationId, upperStatus, submissionId);
                tryAdvance(submissionId, ReferralTransitionId.TR_START_RECRUITMENT,
                        "Application advanced to recruitment stage: " + upperStatus,
                        eventId + "-in-recruitment", envelope.getCorrelationId());
            }
        });
    }

    private void tryAdvance(Long submissionId, ReferralTransitionId transitionId, String reason, String idempotencyKey, String correlationId) {
        try {
            ExecuteTransitionRequest req = ExecuteTransitionRequest.builder()
                    .transitionId(transitionId)
                    .correlationId(correlationId)
                    .idempotencyKey(idempotencyKey)
                    .reason(reason)
                    .build();
            lifecycleService.executeTransition(submissionId, req, null);
            log.info("Successfully executed transition {} on referral {}", transitionId, submissionId);
        } catch (ReferralValidationException | ReferralConflictException ex) {
            log.info("Transition {} for referral {} safely acknowledged as business conflict: {}",
                    transitionId, submissionId, ex.getMessage());
        }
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
