package com.hyrrapp.modules.billing.policy.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;
import lombok.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Universal evaluation request for subscription-aware policy decisions (Module 30).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PolicyEvaluationRequest {

    /**
     * Target organization or tenant ID (Company ID).
     */
    private Long companyId;

    /**
     * Canonical feature identifier (e.g. CANDIDATE_RECRUITER_MESSAGING, RECRUITMENT_ANALYTICS).
     */
    private String featureKey;

    /**
     * Functional category of the policy evaluation.
     */
    @Builder.Default
    private PolicyCategory policyCategory = PolicyCategory.FEATURE_AVAILABILITY;

    /**
     * Optional recipient or subject user ID (for notification or consent checks).
     */
    private Long userId;

    /**
     * Optional notification type (e.g. INTERVIEW_REMINDER, OFFER_DELIVERED).
     */
    private String notificationType;

    /**
     * Correlation ID propagating from W3C trace or client request.
     */
    private String correlationId;

    /**
     * Additional contextual parameters.
     */
    @Builder.Default
    private Map<String, Object> context = new HashMap<>();
}

