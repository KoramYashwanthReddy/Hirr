package com.hyrrapp.modules.recruitment.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.recruitment.entity.PreHireWorkflow;
import com.hyrrapp.modules.recruitment.enums.FinalHiringReadinessStatus;
import com.hyrrapp.modules.recruitment.enums.PreHireWorkflowStatus;
import com.hyrrapp.modules.recruitment.repository.PreHireWorkflowRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Consumer that stages onboarding prerequisite workflows when a candidate accepts an offer (Module 30).
 *
 * Consumer Name: hyrrapp-recruitment.onboarding-prerequisite-stager
 *
 * Responsibilities:
 * - Listens to JOB_OFFER_ACCEPTED.
 * - Idempotently checks if PreHireWorkflow already exists for the application.
 * - If absent, initializes pre-hire verification onboarding prerequisite tracking.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecruitmentOnboardingPrerequisiteConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "hyrrapp-recruitment.onboarding-prerequisite-stager";

    private final PreHireWorkflowRepository preHireWorkflowRepository;

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        return eventType == EventType.JOB_OFFER_ACCEPTED;
    }

    @Override
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            log.warn("OnboardingPrerequisiteConsumer: skipped empty envelope");
            return;
        }

        Map<String, Object> payload = envelope.getPayload();
        Long applicationId = parseLong(payload.get("applicationId"));
        if (applicationId == null && "JobApplication".equalsIgnoreCase(envelope.getAggregateType())) {
            applicationId = parseLong(envelope.getAggregateId());
        }

        if (applicationId == null) {
            log.warn("OnboardingPrerequisiteConsumer: missing applicationId for event [{}]", envelope.getEventId());
            return;
        }

        // Idempotency check: does pre-hire workflow already exist for this application?
        if (preHireWorkflowRepository.existsByApplicationId(applicationId)) {
            log.info("OnboardingPrerequisiteConsumer: PreHireWorkflow already exists for application [{}], skipping duplicate staging",
                    applicationId);
            return;
        }

        Long companyId = envelope.getTenantId() != null ? envelope.getTenantId() : parseLong(payload.get("companyId"));
        if (companyId == null) {
            companyId = 1L;
        }
        Long candidateId = parseLong(payload.get("candidateId"));
        if (candidateId == null) {
            candidateId = 1L;
        }
        Long offerId = parseLong(payload.get("offerId"));
        if (offerId == null) {
            offerId = 1L;
        }
        Integer offerVersion = parseInteger(payload.get("offerVersion"));
        if (offerVersion == null) {
            offerVersion = 1;
        }

        PreHireWorkflow workflow = PreHireWorkflow.builder()
                .companyId(companyId)
                .applicationId(applicationId)
                .candidateId(candidateId)
                .offerId(offerId)
                .offerVersion(offerVersion)
                .status(PreHireWorkflowStatus.INITIATED)
                .readinessStatus(FinalHiringReadinessStatus.AWAITING_CANDIDATE_SUBMISSION)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        preHireWorkflowRepository.save(workflow);
        log.info("OnboardingPrerequisiteConsumer: successfully staged PreHireWorkflow for application [{}] on offer [{}] acceptance",
                applicationId, offerId);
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

    private Integer parseInteger(Object val) {
        if (val instanceof Number) return ((Number) val).intValue();
        if (val != null) {
            try {
                return Integer.parseInt(val.toString());
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }
}

