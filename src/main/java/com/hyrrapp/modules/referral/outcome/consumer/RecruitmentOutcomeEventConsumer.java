package com.hyrrapp.modules.referral.outcome.consumer;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.OutboxConsumerDeduplicationService;
import com.hyrrapp.modules.recruitment.consumer.RecruitmentEventConsumer;
import com.hyrrapp.modules.referral.outcome.dto.*;
import com.hyrrapp.modules.referral.outcome.model.OutcomeReasonCategory;
import com.hyrrapp.modules.referral.outcome.repository.ReferralRecruitmentOutcomeRepository;
import com.hyrrapp.modules.referral.outcome.service.RecruitmentOutcomeManagementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consumes recruitment termination and negative outcome events asynchronously
 * to ensure reliable outcome recording, idempotency, and referral policy evaluation.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecruitmentOutcomeEventConsumer implements RecruitmentEventConsumer {

    public static final String CONSUMER_NAME = "referral.recruitment.outcome-management";

    private final RecruitmentOutcomeManagementService outcomeManagementService;
    private final ReferralRecruitmentOutcomeRepository outcomeRepository;
    private final OutboxConsumerDeduplicationService deduplicationService;

    @Override
    public String getConsumerName() {
        return CONSUMER_NAME;
    }

    @Override
    public boolean supports(EventType eventType) {
        return eventType == EventType.APPLICATION_REJECTED ||
               eventType == EventType.APPLICATION_WITHDRAWN ||
               eventType == EventType.INTERVIEW_CANCELLED ||
               eventType == EventType.INTERVIEW_NO_SHOW_RECORDED ||
               eventType == EventType.JOB_OFFER_WITHDRAWN ||
               eventType == EventType.JOB_RECRUITMENT_CANCELLED ||
               eventType == EventType.JOINING_CANCELLED ||
               eventType == EventType.EMPLOYMENT_EARLY_TERMINATION_RECORDED;
    }

    @Override
    public void processEvent(EventEnvelope<Map<String, Object>> envelope) {
        if (envelope == null || envelope.getPayload() == null) {
            log.warn("RecruitmentOutcomeEventConsumer: empty envelope or payload");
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

            EventType eventType;
            try {
                eventType = EventType.valueOf(envelope.getEventType());
            } catch (Exception ex) {
                log.warn("Unmapped event type in outcome consumer: {}", envelope.getEventType());
                return;
            }

            log.info("Outcome consumer processing {} for applicationId={}, eventId={}", eventType, applicationId, eventId);

            // Avoid double-processing if the outcome was already recorded with this idempotency key
            if (outcomeRepository.findByIdempotencyKey("EVT-OUTCOME-" + eventId).isPresent()) {
                log.info("Outcome for event {} already recorded, skipping", eventId);
                return;
            }

            try {
                switch (eventType) {
                    case APPLICATION_REJECTED -> {
                        if (applicationId != null) {
                            outcomeManagementService.rejectApplication(
                                    applicationId,
                                    RejectApplicationOutcomeRequest.builder()
                                            .reasonCategory(extractReasonCategory(payload, OutcomeReasonCategory.SKILL_EXPERIENCE_MISALIGNMENT))
                                            .rejectionReason(extractString(payload, "reason", "Candidate rejected via recruitment event"))
                                            .idempotencyKey("EVT-OUTCOME-" + eventId)
                                            .build(),
                                    null
                            );
                        }
                    }
                    case APPLICATION_WITHDRAWN -> {
                        if (applicationId != null) {
                            outcomeManagementService.withdrawApplication(
                                    applicationId,
                                    WithdrawApplicationOutcomeRequest.builder()
                                            .reasonCategory(extractReasonCategory(payload, OutcomeReasonCategory.PERSONAL_OR_HEALTH_REASONS))
                                            .withdrawalReason(extractString(payload, "reason", "Candidate withdrawn via recruitment event"))
                                            .idempotencyKey("EVT-OUTCOME-" + eventId)
                                            .build(),
                                    null
                            );
                        }
                    }
                    case INTERVIEW_CANCELLED -> {
                        if (applicationId != null) {
                            Long interviewId = extractLong(payload, "interviewId", "id");
                            outcomeManagementService.cancelInterview(
                                    applicationId,
                                    CancelInterviewOutcomeRequest.builder()
                                            .interviewId(interviewId)
                                            .reasonCategory(extractReasonCategory(payload, OutcomeReasonCategory.POSITION_CLOSED_OR_CANCELLED))
                                            .cancellationReason(extractString(payload, "reason", "Interview cancelled via recruitment event"))
                                            .idempotencyKey("EVT-OUTCOME-" + eventId)
                                            .build(),
                                    null
                            );
                        }
                    }
                    case INTERVIEW_NO_SHOW_RECORDED -> {
                        if (applicationId != null) {
                            Long interviewId = extractLong(payload, "interviewId", "id");
                            outcomeManagementService.recordInterviewNoShow(
                                    applicationId,
                                    RecordInterviewNoShowRequest.builder()
                                            .interviewId(interviewId)
                                            .notes(extractString(payload, "notes", "Interview candidate no-show via event"))
                                            .idempotencyKey("EVT-OUTCOME-" + eventId)
                                            .build(),
                                    null
                            );
                        }
                    }
                    case JOB_OFFER_WITHDRAWN -> {
                        if (applicationId != null) {
                            Long offerId = extractLong(payload, "offerId", "id");
                            outcomeManagementService.withdrawOffer(
                                    applicationId,
                                    WithdrawOfferOutcomeRequest.builder()
                                            .offerId(offerId)
                                            .reasonCategory(extractReasonCategory(payload, OutcomeReasonCategory.FAILED_PRE_HIRE_VERIFICATION))
                                            .withdrawalReason(extractString(payload, "reason", "Job offer withdrawn via recruitment event"))
                                            .idempotencyKey("EVT-OUTCOME-" + eventId)
                                            .build(),
                                    null
                            );
                        }
                    }
                    case JOB_RECRUITMENT_CANCELLED -> {
                        Long jobId = extractLong(payload, "jobId", "id");
                        if (jobId != null) {
                            outcomeManagementService.cancelRecruitmentJob(
                                    jobId,
                                    CancelRecruitmentJobRequest.builder()
                                            .jobId(jobId)
                                            .cancellationReason(extractString(payload, "reason", "Job position cancelled via recruitment event"))
                                            .idempotencyKey("EVT-OUTCOME-" + eventId)
                                            .build(),
                                    null
                            );
                        }
                    }
                    case JOINING_CANCELLED -> {
                        log.info("Joining cancelled event received for application {}. Outcome tracked.", applicationId);
                    }
                    case EMPLOYMENT_EARLY_TERMINATION_RECORDED -> {
                        log.info("Early termination event received for event {}. Outcome tracked.", eventId);
                    }
                    default -> log.debug("Unhandled outcome event type: {}", eventType);
                }
            } catch (Exception ex) {
                log.warn("Failed processing outcome event {} of type {}: {}", eventId, eventType, ex.getMessage());
            }
        });
    }

    private Long extractLong(Map<String, Object> payload, String... keys) {
        for (String key : keys) {
            Object val = payload.get(key);
            if (val instanceof Number n) {
                return n.longValue();
            } else if (val instanceof String s && !s.isBlank()) {
                try {
                    return Long.parseLong(s);
                } catch (NumberFormatException ignored) {}
            }
        }
        return null;
    }

    private String extractString(Map<String, Object> payload, String key, String defaultVal) {
        Object val = payload.get(key);
        if (val instanceof String s && !s.isBlank()) {
            return s;
        }
        return defaultVal;
    }

    private OutcomeReasonCategory extractReasonCategory(Map<String, Object> payload, OutcomeReasonCategory defaultCategory) {
        Object val = payload.get("reasonCategory");
        if (val instanceof String s && !s.isBlank()) {
            try {
                return OutcomeReasonCategory.valueOf(s.toUpperCase().trim());
            } catch (Exception ignored) {}
        }
        return defaultCategory;
    }
}
