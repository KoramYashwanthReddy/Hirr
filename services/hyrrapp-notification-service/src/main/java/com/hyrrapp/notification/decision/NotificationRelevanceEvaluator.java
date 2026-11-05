package com.hyrrapp.notification.decision;

import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.entity.Notification;
import com.hyrrapp.notification.entity.NotificationLifecycleStatus;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.repository.NotificationRepository;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Module 31: Evaluates notification relevance using canonical event contracts,
 * recipient context, actionability, deduplication, staleness, and tenant isolation rules.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationRelevanceEvaluator {

    private final NotificationRepository notificationRepository;
    private final NotificationConsentPolicyEvaluator consentPolicyEvaluator;

    @Data
    @Builder
    public static class RelevanceEvaluationResult {
        private final boolean relevant;
        private final boolean rejected;
        private final boolean suppressed;
        private final boolean mandatorySecurity;
        private final CommunicationPurpose purpose;
        private final List<NotificationDecisionReasonCode> reasonCodes;
        private final String explanation;

        public static RelevanceEvaluationResult reject(NotificationDecisionReasonCode code, String explanation) {
            return RelevanceEvaluationResult.builder()
                    .relevant(false)
                    .rejected(true)
                    .suppressed(false)
                    .mandatorySecurity(false)
                    .purpose(CommunicationPurpose.OPTIONAL_GENERAL_AND_SOCIAL)
                    .reasonCodes(List.of(code))
                    .explanation(explanation)
                    .build();
        }

        public static RelevanceEvaluationResult suppress(NotificationDecisionReasonCode code, String explanation) {
            return RelevanceEvaluationResult.builder()
                    .relevant(false)
                    .rejected(false)
                    .suppressed(true)
                    .mandatorySecurity(false)
                    .purpose(CommunicationPurpose.OPTIONAL_GENERAL_AND_SOCIAL)
                    .reasonCodes(List.of(code))
                    .explanation(explanation)
                    .build();
        }
    }

    public RelevanceEvaluationResult evaluateRelevance(NotificationDecisionRequest request) {
        if (request == null) {
            return RelevanceEvaluationResult.reject(
                    NotificationDecisionReasonCode.IRRELEVANT_UNSUPPORTED_TYPE,
                    "Decision request must not be null"
            );
        }

        NotificationType type = request.getType();
        if (type == null) {
            return RelevanceEvaluationResult.reject(
                    NotificationDecisionReasonCode.IRRELEVANT_UNSUPPORTED_TYPE,
                    "Notification type must be specified"
            );
        }

        // 1. Mandatory Tenant Boundary Isolation Check
        Long boundTenantId = InternalTenantContext.getCompanyId();
        if (boundTenantId != null && request.getTenantId() != null && !boundTenantId.equals(request.getTenantId())) {
            log.warn("Relevance check rejected: caller tenant {} does not match target tenant {}",
                    boundTenantId, request.getTenantId());
            return RelevanceEvaluationResult.reject(
                    NotificationDecisionReasonCode.CROSS_TENANT_VIOLATION,
                    "Cross-tenant notification request rejected: caller tenant does not match target tenant"
            );
        }

        // 2. Recipient Identity Coordinates Check
        if ((request.getUserId() == null || request.getUserId() <= 0) &&
                (request.getUserEmail() == null || request.getUserEmail().isBlank())) {
            return RelevanceEvaluationResult.reject(
                    NotificationDecisionReasonCode.CHANNEL_MISSING_PREREQUISITE,
                    "Recipient coordinate missing: valid userId or email is required"
            );
        }

        CommunicationPurpose purpose = consentPolicyEvaluator.classifyPurpose(type);
        boolean isMandatorySecurity = purpose == CommunicationPurpose.ESSENTIAL_SECURITY_AND_COMPLIANCE;

        // 3. Recipient Account Active Check
        if (Boolean.FALSE.equals(request.getRecipientAccountActive()) && !isMandatorySecurity) {
            log.info("Notification irrelevant: recipient account is deactivated and event is not mandatory security");
            return RelevanceEvaluationResult.suppress(
                    NotificationDecisionReasonCode.IRRELEVANT_RECIPIENT_INACTIVE,
                    "Recipient account is inactive; optional/transactional notification suppressed"
            );
        }

        // 4. Staleness / Expiration Check
        if (request.getExpiresAt() != null && LocalDateTime.now().isAfter(request.getExpiresAt())) {
            log.info("Notification irrelevant: event expiration timestamp has elapsed ({})", request.getExpiresAt());
            return RelevanceEvaluationResult.suppress(
                    NotificationDecisionReasonCode.IRRELEVANT_STALE_EVENT,
                    "Notification is stale: expiration timestamp has passed"
            );
        }

        // 5. Idempotency & Duplicate Delivery Check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<Notification> existing = notificationRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existing.isPresent()) {
                Notification n = existing.get();
                if (n.getLifecycleStatus() == NotificationLifecycleStatus.COMPLETED ||
                        n.getLifecycleStatus() == NotificationLifecycleStatus.ACCEPTED) {
                    log.info("Notification duplicate detected for idempotencyKey '{}'; suppressing redelivery",
                            request.getIdempotencyKey());
                    return RelevanceEvaluationResult.suppress(
                            NotificationDecisionReasonCode.IRRELEVANT_ALREADY_DELIVERED,
                            "Notification already processed and delivered for idempotencyKey: " + request.getIdempotencyKey()
                    );
                }
            }
        }

        // 6. Relevant Classification
        List<NotificationDecisionReasonCode> codes = new ArrayList<>();
        if (isMandatorySecurity) {
            codes.add(NotificationDecisionReasonCode.RELEVANT_SECURITY_MANDATORY);
        } else if (purpose == CommunicationPurpose.VERIFICATION_WORKFLOW || purpose == CommunicationPurpose.SCHEDULE_AND_REMINDER) {
            codes.add(NotificationDecisionReasonCode.RELEVANT_OPERATIONAL);
        } else {
            codes.add(NotificationDecisionReasonCode.RELEVANT_TRANSACTIONAL);
        }

        return RelevanceEvaluationResult.builder()
                .relevant(true)
                .rejected(false)
                .suppressed(false)
                .mandatorySecurity(isMandatorySecurity)
                .purpose(purpose)
                .reasonCodes(codes)
                .explanation("Event evaluated as relevant for delivery")
                .build();
    }
}

