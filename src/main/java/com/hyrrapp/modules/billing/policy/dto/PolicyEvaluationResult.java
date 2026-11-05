package com.hyrrapp.modules.billing.policy.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;
import com.hyrrapp.modules.billing.policy.enums.PolicyDecisionOutcome;
import lombok.*;

import java.time.Instant;

/**
 * Standardized policy decision outcome envelope (Module 30).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PolicyEvaluationResult {

    /**
     * Whether the requested feature, notification, or recommendation is permitted.
     */
    private boolean allowed;

    /**
     * Tenant tenancy identifier (Company ID).
     */
    private Long companyId;

    /**
     * Canonical feature key evaluated.
     */
    private String featureKey;

    /**
     * Policy category.
     */
    private PolicyCategory policyCategory;

    /**
     * Standardized decision outcome enum.
     */
    private PolicyDecisionOutcome decisionOutcome;

    /**
     * Machine-readable reason code (e.g. PERMITTED, SUBSCRIPTION_INACTIVE, FEATURE_NOT_ENTITLED, COMPANY_OVERRIDE_DISABLED, USER_OPTED_OUT).
     */
    private String reasonCode;

    /**
     * Human-readable diagnostic description of the decision.
     */
    private String reasonMessage;

    /**
     * Current subscription status (e.g. ACTIVE, TRIALING, EXPIRED, CANCEL_SCHEDULED).
     */
    private String subscriptionStatus;

    /**
     * Current subscription plan code (e.g. COMPANY_PRO, COMPANY_BASIC, FREE).
     */
    private String planCode;

    /**
     * Active plan version number.
     */
    private Integer planVersion;

    /**
     * Policy specification version evaluated.
     */
    @Builder.Default
    private Integer policyVersion = 1;

    /**
     * Exact UTC timestamp when the policy was evaluated.
     */
    @Builder.Default
    private Instant evaluatedAt = Instant.now();

    /**
     * Trace correlation identifier.
     */
    private String correlationId;

    public static PolicyEvaluationResult permitted(Long companyId, String featureKey, PolicyCategory category,
                                                    String planCode, Integer planVersion, String subStatus, String correlationId) {
        return PolicyEvaluationResult.builder()
                .allowed(true)
                .companyId(companyId)
                .featureKey(featureKey)
                .policyCategory(category)
                .decisionOutcome(PolicyDecisionOutcome.PERMITTED)
                .reasonCode("PERMITTED")
                .reasonMessage("Operation permitted by active subscription plan and policies")
                .planCode(planCode)
                .planVersion(planVersion)
                .subscriptionStatus(subStatus)
                .correlationId(correlationId)
                .build();
    }

    public static PolicyEvaluationResult denied(Long companyId, String featureKey, PolicyCategory category,
                                                 PolicyDecisionOutcome outcome, String reasonCode, String message,
                                                 String planCode, Integer planVersion, String subStatus, String correlationId) {
        return PolicyEvaluationResult.builder()
                .allowed(false)
                .companyId(companyId)
                .featureKey(featureKey)
                .policyCategory(category)
                .decisionOutcome(outcome)
                .reasonCode(reasonCode)
                .reasonMessage(message)
                .planCode(planCode)
                .planVersion(planVersion)
                .subscriptionStatus(subStatus)
                .correlationId(correlationId)
                .build();
    }
}

