package com.hyrrapp.modules.referral.consent.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.recruitment.consumer.RecruitmentEventConsumer;
import com.hyrrapp.modules.referral.consent.service.CandidateConsentService;
import com.hyrrapp.modules.referral.consent.service.EmploymentVerificationEvidenceService;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

/**
 * Consumer for candidate consent, referral disclosure, and verification evidence events.
 * Listens for application and recruitment events to establish required disclosures
 * and audits compliance state.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CandidateConsentEvidenceEventConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "referral.recruitment.consent-evidence";

    private final CandidateConsentService consentService;
    private final EmploymentVerificationEvidenceService evidenceService;
    private final ReferralApplicationLinkageRepository linkageRepository;
    private final OutboxConsumerDeduplicationService deduplicationService;

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        return eventType == EventType.APPLICATION_SUBMITTED ||
               eventType == EventType.CANDIDATE_CONSENT_RECORDED ||
               eventType == EventType.CANDIDATE_CONSENT_WITHDRAWN ||
               eventType == EventType.REFERRAL_DISCLOSURE_ACKNOWLEDGED ||
               eventType == EventType.VERIFICATION_EVIDENCE_RECORDED ||
               eventType == EventType.VERIFICATION_EVIDENCE_REVIEWED ||
               eventType == EventType.ADDITIONAL_EVIDENCE_REQUESTED;
    }

    @Override
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            log.warn("CandidateConsentEvidenceEventConsumer: empty envelope or payload");
            return;
        }

        String eventId = envelope.getEventId();
        String tenantId = envelope.getTenantId() != null ? String.valueOf(envelope.getTenantId()) : null;

        deduplicationService.executeIfNew(eventId, CONSUMER_NAME, tenantId, () -> {
            Map<String, Object> payload = envelope.getPayload();
            EventType eventType;
            try {
                eventType = EventType.valueOf(envelope.getEventType());
            } catch (Exception e) {
                log.warn("Unknown event type: {}", envelope.getEventType());
                return;
            }

            switch (eventType) {
                case APPLICATION_SUBMITTED -> handleApplicationSubmitted(payload);
                case CANDIDATE_CONSENT_RECORDED -> log.info("Candidate consent recorded: {}", payload.get("consentId"));
                case CANDIDATE_CONSENT_WITHDRAWN -> log.info("Candidate consent withdrawn: {}", payload.get("consentId"));
                case REFERRAL_DISCLOSURE_ACKNOWLEDGED -> log.info("Referral disclosure acknowledged: {}", payload.get("disclosureId"));
                case VERIFICATION_EVIDENCE_RECORDED -> log.info("Verification evidence recorded: {}", payload.get("evidenceId"));
                case VERIFICATION_EVIDENCE_REVIEWED -> log.info("Verification evidence reviewed: {}", payload.get("evidenceId"));
                case ADDITIONAL_EVIDENCE_REQUESTED -> log.info("Additional verification evidence requested for: {}", payload.get("evidenceId"));
                default -> log.debug("Unhandled event type: {}", eventType);
            }
        });
    }

    private void handleApplicationSubmitted(Map<String, Object> payload) {
        Long applicationId = getLong(payload, "applicationId");
        if (applicationId == null) return;

        Optional<ReferralApplicationLinkageEntity> linkageOpt = linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(applicationId);
        if (linkageOpt.isPresent()) {
            ReferralApplicationLinkageEntity linkage = linkageOpt.get();
            try {
                consentService.recordReferralDisclosure(
                        applicationId,
                        linkage.getReferralSubmissionId(),
                        linkage.getCandidateUserId(),
                        null,
                        "A verified referrer",
                        null,
                        "REFERRAL_CAMPAIGN",
                        "This application was submitted via an employee referral."
                );
                log.info("Initialized referral disclosure for application {}", applicationId);
            } catch (Exception e) {
                log.warn("Failed to initialize referral disclosure for application {}: {}", applicationId, e.getMessage());
            }
        }
    }

    private Long getLong(Map<String, Object> payload, String key) {
        Object val = payload.get(key);
        if (val == null) return null;
        if (val instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(val));
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

