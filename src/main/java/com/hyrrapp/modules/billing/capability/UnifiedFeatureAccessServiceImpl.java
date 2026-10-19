package com.hyrrapp.modules.billing.capability;

import com.hyrrapp.modules.billing.capability.dto.CompositeFeatureDecisionDto;
import com.hyrrapp.modules.billing.capability.dto.CompositeFeatureEvaluationRequest;
import com.hyrrapp.modules.billing.domain.exception.FeatureAccessDeniedException;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.EntitlementDecisionDto;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationContext;
import com.hyrrapp.modules.featureflag.dto.FeatureEvaluationResult;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class UnifiedFeatureAccessServiceImpl implements UnifiedFeatureAccessService {

    private final FeatureEvaluationEngine featureEvaluationEngine;
    private final EntitlementEvaluationService entitlementEvaluationService;
    private final FeatureDependencyRepository featureDependencyRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;

    @Override
    @Transactional(readOnly = true)
    public CompositeFeatureDecisionDto evaluateAccess(
            String featureKey,
            Long userId,
            Long companyId,
            Long billingAccountId,
            Long currentUsage,
            Authentication auth
    ) {
        String normalizedKey = featureKey != null ? featureKey.trim() : "";
        if (normalizedKey.isBlank()) {
            return CompositeFeatureDecisionDto.deny(
                    "",
                    "Unknown Feature",
                    "OPERATIONAL_FLAG",
                    "INVALID_FEATURE_KEY",
                    "Feature key is required and cannot be empty",
                    false, false, false, false,
                    null, currentUsage, billingAccountId, companyId
            );
        }

        // 1. User Authentication & Authorization Check
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equalsIgnoreCase(auth.getName())) {
            return CompositeFeatureDecisionDto.deny(
                    normalizedKey,
                    normalizedKey,
                    "USER_PERMISSION",
                    "UNAUTHENTICATED",
                    "Authentication is required to access feature: " + normalizedKey,
                    false, false, false, false,
                    null, currentUsage, billingAccountId, companyId
            );
        }

        // Tenant Isolation Check
        if (companyId != null) {
            try {
                billingOwnershipGuard.assertCompanyAccess(auth, companyId);
            } catch (TenantAccessViolationException ex) {
                log.warn("Security check failed: user '{}' unauthorized for companyId={}", auth.getName(), companyId);
                return CompositeFeatureDecisionDto.deny(
                        normalizedKey,
                        normalizedKey,
                        "USER_PERMISSION",
                        "FORBIDDEN_TENANT",
                        "Tenant isolation check failed: access denied for company " + companyId,
                        false, false, false, false,
                        null, currentUsage, billingAccountId, companyId
                );
            }
        }

        // 2. Operational Feature Flag Engine Check
        FeatureEvaluationContext context = FeatureEvaluationContext.builder()
                .featureKey(normalizedKey)
                .userId(userId)
                .companyId(companyId)
                .environmentKey("production")
                .build();

        FeatureEvaluationResult flagResult = null;
        try {
            flagResult = featureEvaluationEngine.evaluate(normalizedKey, context);
        } catch (Exception ex) {
            log.error("Feature flag evaluation encountered error for key '{}': {}", normalizedKey, ex.getMessage());
        }

        if (flagResult == null || !flagResult.isEnabled()) {
            String reasonCode = (flagResult != null && flagResult.getReasonCode() != null)
                    ? flagResult.getReasonCode().name()
                    : "OPERATIONAL_FLAG_DISABLED";
            String reason = (flagResult != null && flagResult.getReason() != null)
                    ? flagResult.getReason()
                    : "Feature is operationally disabled or kill-switch is active.";

            return CompositeFeatureDecisionDto.deny(
                    normalizedKey,
                    normalizedKey,
                    "OPERATIONAL_FLAG",
                    reasonCode,
                    reason,
                    false, false, false, true,
                    null, currentUsage, billingAccountId, companyId
            );
        }

        // 3. Feature Dependencies Check
        List<FeatureDependencyEntity> dependencies = featureDependencyRepository.findByFeatureCodeAndIsActiveTrue(normalizedKey);
        for (FeatureDependencyEntity dep : dependencies) {
            String prerequisiteCode = dep.getDependsOnFeatureCode();

            // A. Check operational flag for prerequisite
            boolean prereqFlag = false;
            try {
                prereqFlag = featureEvaluationEngine.isEnabled(prerequisiteCode, context);
            } catch (Exception e) {
                log.warn("Prerequisite flag evaluation failed for '{}': {}", prerequisiteCode, e.getMessage());
            }

            if (!prereqFlag) {
                return CompositeFeatureDecisionDto.deny(
                        normalizedKey,
                        normalizedKey,
                        "DEPENDENCY_UNMET",
                        "PREREQUISITE_FLAG_DISABLED",
                        "Required prerequisite feature '" + prerequisiteCode + "' is operationally disabled.",
                        true, false, false, true,
                        null, currentUsage, billingAccountId, companyId
                );
            }

            // B. If billing account exists, check prerequisite plan entitlement
            Long resolvedBillingAccountId = resolveBillingAccountId(billingAccountId, companyId, auth);
            if (resolvedBillingAccountId != null) {
                boolean prereqEntitled = entitlementEvaluationService.hasCapability(resolvedBillingAccountId, prerequisiteCode);
                if (!prereqEntitled) {
                    return CompositeFeatureDecisionDto.deny(
                            normalizedKey,
                            normalizedKey,
                            "DEPENDENCY_UNMET",
                            "PREREQUISITE_PLAN_EXCLUDED",
                            "Required prerequisite feature '" + prerequisiteCode + "' is not included in subscription plan.",
                            true, false, false, true,
                            null, currentUsage, resolvedBillingAccountId, companyId
                    );
                }
            }
        }

        // 4. Subscription Entitlement & Plan Capability Evaluation (Module 26 Single Authority)
        Long targetBillingAccountId = resolveBillingAccountId(billingAccountId, companyId, auth);
        if (targetBillingAccountId == null) {
            return CompositeFeatureDecisionDto.deny(
                    normalizedKey,
                    normalizedKey,
                    "PLAN_CAPABILITY",
                    "NO_BILLING_ACCOUNT",
                    "No billing account found for tenant company or user. Plan capability required.",
                    true, false, false, true,
                    null, currentUsage, null, companyId
            );
        }

        long usage = currentUsage != null ? currentUsage : 0L;
        EntitlementDecisionDto entDecision = entitlementEvaluationService.evaluateForTenant(
                targetBillingAccountId,
                companyId,
                normalizedKey,
                usage,
                auth
        );

        if (!entDecision.isAllowed()) {
            String code = entDecision.getReasonCode() != null ? entDecision.getReasonCode() : "DENIED";
            String denialCategory = "SUBSCRIPTION_ENTITLEMENT";

            if ("QUOTA_EXCEEDED".equalsIgnoreCase(code)) {
                denialCategory = "QUOTA_LIMIT";
            } else if (code.contains("NOT_INCLUDED")) {
                denialCategory = "PLAN_CAPABILITY";
            } else if (code.contains("INACTIVE") || code.contains("EXPIRED") || code.contains("SUSPENDED") || code.contains("CANCELED")) {
                denialCategory = "SUBSCRIPTION_ENTITLEMENT";
            }

            return CompositeFeatureDecisionDto.deny(
                    normalizedKey,
                    entDecision.getFeatureName() != null ? entDecision.getFeatureName() : normalizedKey,
                    denialCategory,
                    code,
                    entDecision.getMessage(),
                    true,
                    !"PLAN_CAPABILITY".equals(denialCategory),
                    !"SUBSCRIPTION_ENTITLEMENT".equals(denialCategory),
                    true,
                    entDecision.getEffectiveLimit(),
                    usage,
                    targetBillingAccountId,
                    companyId
            );
        }

        // 5. All 5 dimensions satisfied!
        return CompositeFeatureDecisionDto.allow(
                normalizedKey,
                entDecision.getFeatureName() != null ? entDecision.getFeatureName() : normalizedKey,
                "ACCESS_GRANTED",
                "Feature access authorized across operational flag, plan capability, subscription, and permissions.",
                entDecision.getEffectiveLimit(),
                usage,
                targetBillingAccountId,
                companyId
        );
    }

    @Override
    @Transactional(readOnly = true)
    public CompositeFeatureDecisionDto evaluateAccess(CompositeFeatureEvaluationRequest request, Authentication auth) {
        return evaluateAccess(
                request.getFeatureKey(),
                request.getUserId(),
                request.getCompanyId(),
                request.getBillingAccountId(),
                request.getCurrentUsage(),
                auth
        );
    }

    @Override
    @Transactional(readOnly = true)
    public void enforceAccess(
            String featureKey,
            Long userId,
            Long companyId,
            Long billingAccountId,
            Long currentUsage,
            Authentication auth
    ) {
        CompositeFeatureDecisionDto decision = evaluateAccess(featureKey, userId, companyId, billingAccountId, currentUsage, auth);
        if (!decision.isAllowed()) {
            throw new FeatureAccessDeniedException(
                    decision.getFeatureKey(),
                    decision.getDenialCategory(),
                    decision.getReasonCode(),
                    decision.getMessage()
            );
        }
    }

    private Long resolveBillingAccountId(Long explicitId, Long companyId, Authentication auth) {
        if (explicitId != null) {
            return explicitId;
        }
        if (companyId != null) {
            return billingAccountRepository.findByCompanyId(companyId)
                    .map(BillingAccountEntity::getId)
                    .orElse(null);
        }
        if (auth != null) {
            try {
                var user = billingOwnershipGuard.resolvePrincipal(auth);
                if (user != null && user.getId() != null) {
                    return billingAccountRepository.findByUserId(user.getId())
                            .map(BillingAccountEntity::getId)
                            .orElse(null);
                }
            } catch (Exception ignored) {}
        }
        return null;
    }
}
