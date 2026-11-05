package com.hyrrapp.notification.decision;

import com.hyrrapp.notification.catalog.NotificationFeatureCatalog;
import com.hyrrapp.notification.catalog.NotificationFeatureId;
import com.hyrrapp.notification.dto.PolicyDecisionResponse;
import com.hyrrapp.notification.dto.PolicyEvaluationRequest;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import com.hyrrapp.notification.service.NotificationPolicyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Module 31: Centralized Notification Decision Engine.
 * Orchestrates relevance evaluation, deterministic priority assignment,
 * multi-channel selection, and fallback resolution.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationDecisionEngine {

    private final NotificationRelevanceEvaluator relevanceEvaluator;
    private final NotificationPriorityAssigner priorityAssigner;
    private final NotificationChannelSelector channelSelector;
    private final NotificationFeatureCatalog featureCatalog;
    private final ObjectProvider<NotificationPolicyService> policyServiceProvider;

    public NotificationDecisionResult evaluate(NotificationDecisionRequest request) {
        return evaluateInternal(request, false);
    }

    public NotificationDecisionResult preview(NotificationDecisionRequest request) {
        return evaluateInternal(request, true);
    }

    private NotificationDecisionResult evaluateInternal(NotificationDecisionRequest request, boolean dryRun) {
        String decisionId = "dec-" + UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();

        if (request == null) {
            return NotificationDecisionResult.builder()
                    .decisionId(decisionId)
                    .outcome(NotificationDecisionOutcome.REJECTED)
                    .effectivePriority(NotificationPriority.LOW)
                    .reasonCodes(List.of(NotificationDecisionReasonCode.IRRELEVANT_UNSUPPORTED_TYPE))
                    .explanation("Decision request must not be null")
                    .decisionTimestamp(now)
                    .dryRun(dryRun)
                    .build();
        }

        // 1. Relevance Evaluation
        NotificationRelevanceEvaluator.RelevanceEvaluationResult relevance =
                relevanceEvaluator.evaluateRelevance(request);

        if (relevance.isRejected()) {
            return NotificationDecisionResult.builder()
                    .decisionId(decisionId)
                    .outcome(NotificationDecisionOutcome.REJECTED)
                    .effectivePriority(NotificationPriority.LOW)
                    .reasonCodes(relevance.getReasonCodes())
                    .explanation(relevance.getExplanation())
                    .correlationId(request.getCorrelationId())
                    .idempotencyKey(request.getIdempotencyKey())
                    .decisionTimestamp(now)
                    .dryRun(dryRun)
                    .build();
        }

        if (relevance.isSuppressed()) {
            return NotificationDecisionResult.builder()
                    .decisionId(decisionId)
                    .outcome(NotificationDecisionOutcome.SUPPRESSED)
                    .effectivePriority(NotificationPriority.LOW)
                    .reasonCodes(relevance.getReasonCodes())
                    .explanation(relevance.getExplanation())
                    .correlationId(request.getCorrelationId())
                    .idempotencyKey(request.getIdempotencyKey())
                    .decisionTimestamp(now)
                    .dryRun(dryRun)
                    .build();
        }

        CommunicationPurpose purpose = relevance.getPurpose();
        boolean isMandatorySecurity = relevance.isMandatorySecurity();
        NotificationFeatureId featureId = resolveFeatureId(request.getType(), request.getRequestedChannel());

        // 2. Policy Evaluation (Module 17 integration if available)
        String matchedPolicyKey = "GLOBAL_DEFAULT_POLICY";
        Integer matchedPolicyVersion = 1;
        NotificationPriority policyPriority = null;
        NotificationPriority minPriority = NotificationPriority.LOW;
        NotificationPriority maxPriority = NotificationPriority.CRITICAL;

        if (policyServiceProvider != null) {
            NotificationPolicyService policyService = policyServiceProvider.getIfAvailable();
            if (policyService != null) {
                try {
                    PolicyDecisionResponse policyDecision = policyService.evaluate(
                            PolicyEvaluationRequest.builder()
                                    .userId(request.getUserId())
                                    .tenantId(request.getTenantId())
                                    .notificationType(request.getType())
                                    .recipientRole(request.getRecipientRole())
                                    .requestedPriority(request.getRequestedPriority())
                                    .correlationId(request.getCorrelationId())
                                    .build()
                    );
                    if (policyDecision != null) {
                        matchedPolicyKey = policyDecision.getMatchedPolicyKey();
                        matchedPolicyVersion = policyDecision.getMatchedPolicyVersion();
                        policyPriority = policyDecision.getEffectivePriority();
                    }
                } catch (Exception ex) {
                    log.warn("Policy engine evaluation failed: {}. Falling back to deterministic rules.", ex.getMessage());
                }
            }
        }

        // 3. Priority Assignment
        NotificationPriority effectivePriority = priorityAssigner.assignPriority(
                request, purpose, policyPriority, minPriority, maxPriority);

        // 4. Channel Selection & Fallback
        NotificationChannelSelector.ChannelSelectionResult channelResult = channelSelector.selectChannels(
                request, featureId, isMandatorySecurity, purpose);

        Set<NotificationChannel> selectedChannels = channelResult.getSelectedChannels();
        Map<NotificationChannel, String> suppressedChannels = channelResult.getSuppressedChannels();
        Map<NotificationChannel, String> deferredChannels = channelResult.getDeferredChannels();

        List<NotificationDecisionReasonCode> combinedReasons = new ArrayList<>(relevance.getReasonCodes());
        combinedReasons.addAll(channelResult.getReasonCodes());

        // 5. Overall Outcome Determination
        NotificationDecisionOutcome outcome;
        String explanation;

        if (!selectedChannels.isEmpty() && suppressedChannels.isEmpty() && deferredChannels.isEmpty()) {
            outcome = NotificationDecisionOutcome.ELIGIBLE_IMMEDIATE;
            explanation = "Notification evaluated as eligible for immediate delivery on all requested channels: " + selectedChannels;
        } else if (!selectedChannels.isEmpty()) {
            outcome = NotificationDecisionOutcome.PARTIALLY_ELIGIBLE;
            explanation = "Notification partially eligible: immediate delivery on " + selectedChannels +
                    ", with exclusions/deferrals: " + suppressedChannels.keySet() + " / " + deferredChannels.keySet();
        } else if (!deferredChannels.isEmpty()) {
            outcome = NotificationDecisionOutcome.ELIGIBLE_DEFERRED;
            explanation = "Notification delivery deferred on channels: " + deferredChannels.keySet();
        } else {
            outcome = NotificationDecisionOutcome.INELIGIBLE;
            explanation = "Notification ineligible for delivery: no channels qualified (exclusions: " + suppressedChannels + ")";
        }

        return NotificationDecisionResult.builder()
                .decisionId(decisionId)
                .outcome(outcome)
                .effectivePriority(effectivePriority)
                .selectedChannels(selectedChannels)
                .suppressedChannels(suppressedChannels)
                .deferredChannels(deferredChannels)
                .reasonCodes(combinedReasons)
                .explanation(explanation)
                .matchedPolicyKey(matchedPolicyKey)
                .matchedPolicyVersion(matchedPolicyVersion)
                .featureId(featureId)
                .decisionTimestamp(now)
                .correlationId(request.getCorrelationId())
                .idempotencyKey(request.getIdempotencyKey())
                .fallbackApplied(channelResult.isFallbackApplied())
                .dryRun(dryRun)
                .build();
    }

    private NotificationFeatureId resolveFeatureId(NotificationType type, NotificationChannel requestedChannel) {
        if (requestedChannel == NotificationChannel.WEBHOOK) {
            return NotificationFeatureId.ENTERPRISE_WEBHOOK;
        }
        if (type == null) return NotificationFeatureId.GENERAL_ANNOUNCEMENT;
        return switch (type) {
            case APPLICATION_CREATED, APPLICATION_STATUS_CHANGED ->
                    NotificationFeatureId.RECRUITMENT_APPLICATION_UPDATE;
            case INTERVIEW_CREATED, INTERVIEW_RESCHEDULED, INTERVIEW_CANCELLED, INTERVIEW_COMPLETED ->
                    NotificationFeatureId.INTERVIEW_SCHEDULING;
            case INTERVIEW_REMINDER ->
                    NotificationFeatureId.INTERVIEW_REMINDER;
            case VERIFICATION_CASE_CREATED, VERIFICATION_STARTED, VERIFICATION_STAGE_AVAILABLE,
                 VERIFICATION_STAGE_SUBMITTED, VERIFICATION_STAGE_APPROVED, VERIFICATION_STAGE_REJECTED,
                 VERIFICATION_ACTION_REQUIRED, VERIFICATION_STATUS_CHANGED, VERIFICATION_COMPLETED,
                 CORRECTION_REQUEST_CREATED, CORRECTION_REQUEST_UPDATED,
                 VERIFICATION_SLA_WARNING, VERIFICATION_SLA_BREACHED, VERIFICATION_ESCALATED ->
                    NotificationFeatureId.VERIFICATION_GOVERNANCE;
            case AUTH_PASSWORD_RESET_REQUESTED, AUTH_PASSWORD_RESET_COMPLETED ->
                    NotificationFeatureId.AUTH_PASSWORD_RESET;
            case AUTH_REGISTRATION_CONFIRMED, AUTH_EMAIL_VERIFICATION_REQUESTED,
                 AUTH_SECURITY_ACCOUNT_CHANGED, ADMIN_ACCOUNT_SUSPENDED, ADMIN_ACCOUNT_REACTIVATED ->
                    NotificationFeatureId.AUTH_ACCOUNT_SECURITY;
            case SUBSCRIPTION_ACTIVATED, SUBSCRIPTION_UPDATED, SUBSCRIPTION_CANCELLED, SUBSCRIPTION_EXPIRED ->
                    NotificationFeatureId.SUBSCRIPTION_LIFECYCLE;
            case CALENDAR_EVENT_CREATED, CALENDAR_EVENT_UPDATED, CALENDAR_EVENT_RESCHEDULED,
                 CALENDAR_EVENT_CANCELLED, CALENDAR_EVENT_REMINDER ->
                    NotificationFeatureId.CALENDAR_EVENT;
            default -> NotificationFeatureId.GENERAL_ANNOUNCEMENT;
        };
    }
}
