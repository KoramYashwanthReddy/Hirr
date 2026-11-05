package com.hyrrapp.notification.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.PolicyDecisionOutcome;
import com.hyrrapp.notification.entity.PolicyReasonCode;
import com.hyrrapp.notification.entity.RecipientCategory;
import com.hyrrapp.notification.service.NotificationConsentPolicyEvaluator.CommunicationPurpose;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Module 17: Deterministic Policy Decision Contract.
 *
 * Returned by NotificationPolicyService for live notification lifecycle enforcement,
 * internal service evaluation, and administrative dry-run previews.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PolicyDecisionResponse {

    private String decisionId;
    private NotificationType notificationType;
    private CommunicationPurpose communicationPurpose;
    private PolicyDecisionOutcome outcome;
    private boolean dispatchPermitted;
    private List<PolicyReasonCode> reasonCodes;
    private String explanation;
    private String matchedPolicyKey;
    private Integer matchedPolicyVersion;
    private List<String> candidatePolicyKeys;
    private NotificationPriority effectivePriority;
    private List<NotificationChannel> permittedChannels;
    private Map<String, String> excludedChannels;
    private RecipientCategory resolvedRecipientCategory;
    private String consentPolicySource;
    private boolean dryRun;
    private LocalDateTime evaluatedAt;
    private String correlationId;
}

