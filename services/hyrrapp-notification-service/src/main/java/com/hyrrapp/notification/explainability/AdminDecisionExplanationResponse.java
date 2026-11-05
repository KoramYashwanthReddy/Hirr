package com.hyrrapp.notification.explainability;

import com.hyrrapp.notification.decision.NotificationDecisionAudit;
import com.hyrrapp.notification.decision.NotificationDecisionOutcome;
import com.hyrrapp.notification.decision.NotificationDecisionReasonCode;
import com.hyrrapp.notification.entity.NotificationPriority;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Module 32: Detailed administrative explanation response for authorized operators and auditors.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminDecisionExplanationResponse {

    private String decisionId;
    private Long notificationId;
    private Long tenantId;
    private Long userId;
    private String eventType;
    private NotificationDecisionOutcome outcome;
    private NotificationPriority effectivePriority;
    private List<String> selectedChannels;
    private String suppressedChannels;
    private String deferredChannels;
    private List<String> reasonCodes;
    private NotificationDecisionReasonCode primaryReasonCode;
    private String explanation;
    private String matchedPolicyKey;
    private Integer matchedPolicyVersion;
    private String correlationId;
    private String idempotencyKey;
    private boolean fallbackApplied;
    private boolean dryRun;
    private LocalDateTime evaluatedAt;

    public static AdminDecisionExplanationResponse fromEntity(NotificationDecisionAudit entity) {
        if (entity == null) return null;

        List<String> channels = entity.getSelectedChannels() != null && !entity.getSelectedChannels().isBlank()
                ? Arrays.stream(entity.getSelectedChannels().split(",")).map(String::trim).toList()
                : Collections.emptyList();

        List<String> reasons = entity.getReasonCodes() != null && !entity.getReasonCodes().isBlank()
                ? Arrays.stream(entity.getReasonCodes().split(",")).map(String::trim).toList()
                : Collections.emptyList();

        return AdminDecisionExplanationResponse.builder()
                .decisionId(entity.getDecisionId())
                .notificationId(entity.getNotificationId())
                .tenantId(entity.getTenantId())
                .userId(entity.getUserId())
                .eventType(entity.getEventType())
                .outcome(entity.getOutcome())
                .effectivePriority(entity.getEffectivePriority())
                .selectedChannels(channels)
                .suppressedChannels(entity.getSuppressedChannels())
                .deferredChannels(entity.getDeferredChannels())
                .reasonCodes(reasons)
                .primaryReasonCode(entity.getPrimaryReasonCode())
                .explanation(entity.getExplanation())
                .matchedPolicyKey(entity.getMatchedPolicyKey())
                .matchedPolicyVersion(entity.getMatchedPolicyVersion())
                .correlationId(entity.getCorrelationId())
                .idempotencyKey(entity.getIdempotencyKey())
                .fallbackApplied(entity.isFallbackApplied())
                .dryRun(entity.isDryRun())
                .evaluatedAt(entity.getEvaluatedAt())
                .build();
    }
}

