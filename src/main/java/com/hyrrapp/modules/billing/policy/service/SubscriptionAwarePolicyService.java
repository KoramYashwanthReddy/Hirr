package com.hyrrapp.modules.billing.policy.service;

import com.hyrrapp.modules.billing.policy.dto.*;
import com.hyrrapp.modules.billing.policy.entity.CompanyPolicyOverrideAuditEntity;
import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;

import java.util.List;

/**
 * Core service contract for subscription-aware policy evaluations,
 * notification and recommendation eligibility, and company overrides (Module 30).
 */
public interface SubscriptionAwarePolicyService {

    /**
     * Primary entry point for evaluating policy decisions across all categories.
     */
    PolicyEvaluationResult evaluatePolicy(PolicyEvaluationRequest request);

    /**
     * Evaluates notification delivery eligibility based on subscription state,
     * feature entitlement, user consent, and company policy.
     */
    PolicyEvaluationResult evaluateNotificationEligibility(Long companyId, String notificationType, Long recipientUserId, String correlationId);

    /**
     * Evaluates recommendation capability access eligibility for a company and actor.
     */
    PolicyEvaluationResult evaluateRecommendationEligibility(Long companyId, String recommendationFeatureKey, Long actorUserId, String correlationId);

    /**
     * Returns the comprehensive feature, notification, and recommendation eligibility summary for a company.
     */
    CompanyEligibilitySummaryDto getCompanyEligibilitySummary(Long companyId, String correlationId);

    /**
     * Creates or updates a company policy override.
     * Note: Company can only disable or configure permitted features; granting features not in plan is rejected.
     */
    CompanyPolicyOverrideDto setCompanyPolicyOverride(Long companyId, CompanyPolicyOverrideRequest request, String actor, String correlationId);

    /**
     * Removes an active company policy override, restoring canonical plan default behavior.
     */
    void removeCompanyPolicyOverride(Long companyId, String featureKey, PolicyCategory policyCategory, String actor, String correlationId);

    /**
     * Returns all active policy overrides for a company.
     */
    List<CompanyPolicyOverrideDto> getCompanyOverrides(Long companyId);

    /**
     * Returns audit history of company policy overrides.
     */
    List<CompanyPolicyOverrideAuditEntity> getCompanyOverrideAudits(Long companyId);

    /**
     * Invalidates tenant-specific policy cache in Redis.
     */
    void invalidatePolicyCache(Long companyId);
}

