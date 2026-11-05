package com.hyrrapp.modules.billing.policy.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.billing.dto.contract.FeatureEntitlementDetailDto;
import com.hyrrapp.modules.billing.dto.contract.RecruitmentEntitlementEvaluationContractDto;
import com.hyrrapp.modules.billing.policy.dto.*;
import com.hyrrapp.modules.billing.policy.entity.CompanyPolicyOverrideAuditEntity;
import com.hyrrapp.modules.billing.policy.entity.CompanyPolicyOverrideEntity;
import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;
import com.hyrrapp.modules.billing.policy.enums.PolicyDecisionOutcome;
import com.hyrrapp.modules.billing.policy.repository.CompanyPolicyOverrideAuditRepository;
import com.hyrrapp.modules.billing.policy.repository.CompanyPolicyOverrideRepository;
import com.hyrrapp.modules.billing.policy.service.SubscriptionAwarePolicyService;
import com.hyrrapp.modules.billing.service.RecruitmentEntitlementEvaluationService;
import com.hyrrapp.modules.notification.entity.NotificationPreference;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.repository.NotificationPreferenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class SubscriptionAwarePolicyServiceImpl implements SubscriptionAwarePolicyService {

    private final RecruitmentEntitlementEvaluationService entitlementEvaluationService;
    private final CompanyPolicyOverrideRepository overrideRepository;
    private final CompanyPolicyOverrideAuditRepository auditRepository;
    private final NotificationPreferenceRepository notificationPreferenceRepository;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired(required = false)
    private com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository planRepository;

    private static final String POLICY_CACHE_PREFIX = "hirr:billing:policy:v1:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(5);

    // =========================================================================
    // 1. Policy Evaluation Core Engine (5-Tier Deterministic Precedence)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public PolicyEvaluationResult evaluatePolicy(PolicyEvaluationRequest request) {
        if (request == null || request.getCompanyId() == null) {
            return PolicyEvaluationResult.denied(
                    null, null, PolicyCategory.FEATURE_AVAILABILITY,
                    PolicyDecisionOutcome.DENIED_DEPENDENCY_FAILURE,
                    "INVALID_REQUEST", "Company ID is mandatory for policy evaluation (fail-closed)",
                    null, null, null, null
            );
        }

        Long companyId = request.getCompanyId();
        String featureKey = request.getFeatureKey();
        PolicyCategory category = request.getPolicyCategory() != null
                ? request.getPolicyCategory()
                : PolicyCategory.FEATURE_AVAILABILITY;
        String correlationId = request.getCorrelationId() != null
                ? request.getCorrelationId()
                : UUID.randomUUID().toString();

        // ---------------------------------------------------------------------
        // Tier 1: Check Special Notification Bypass (Essential Communications)
        // ---------------------------------------------------------------------
        if (category == PolicyCategory.NOTIFICATION_ELIGIBILITY && request.getNotificationType() != null) {
            if (isEssentialNotification(request.getNotificationType())) {
                log.debug("Notification {} is marked essential/legal. Permitted regardless of subscription state.",
                        request.getNotificationType());
                return PolicyEvaluationResult.permitted(
                        companyId, featureKey, category, "ESSENTIAL_BYPASS", 1, "EXEMPT", correlationId
                );
            }
        }

        // ---------------------------------------------------------------------
        // Tier 2: Canonical Subscription & Entitlement State (Authoritative Source)
        // ---------------------------------------------------------------------
        RecruitmentEntitlementEvaluationContractDto evaluation;
        try {
            evaluation = entitlementEvaluationService.evaluateCompanyEntitlements(companyId);
        } catch (Exception e) {
            log.error("Fail-closed: Entitlement evaluation dependency unavailable for company {}: {}",
                    companyId, e.getMessage());
            return PolicyEvaluationResult.denied(
                    companyId, featureKey, category,
                    PolicyDecisionOutcome.DENIED_DEPENDENCY_FAILURE,
                    "ENTITLEMENT_SERVICE_UNAVAILABLE",
                    "Authoritative entitlement evaluation service is temporarily unavailable",
                    null, null, null, correlationId
            );
        }

        String subStatus = evaluation != null ? evaluation.getSubscriptionStatus() : "UNKNOWN";
        String planCode = evaluation != null ? evaluation.getPlanId() : "FREE";
        Integer planVer = (evaluation != null && evaluation.getPlanVersion() != null) ? evaluation.getPlanVersion() : Integer.valueOf(1);

        // Resolve effective canonical feature key if mapped from notification type
        String canonicalFeature = resolveCanonicalFeature(featureKey, request.getNotificationType(), category);

        // Verify Subscription Liveness
        boolean isSubLively = isSubscriptionLively(subStatus);
        if (!isSubLively) {
            return PolicyEvaluationResult.denied(
                    companyId, canonicalFeature, category,
                    PolicyDecisionOutcome.DENIED_SUBSCRIPTION_INACTIVE,
                    "SUBSCRIPTION_INACTIVE",
                    "Subscription is inactive, expired, or canceled (status: " + subStatus + ")",
                    planCode, planVer, subStatus, correlationId
            );
        }

        // Verify Feature Entitlement in Plan
        boolean featureEntitled = isFeatureEntitled(evaluation, canonicalFeature);
        if (!featureEntitled) {
            return PolicyEvaluationResult.denied(
                    companyId, canonicalFeature, category,
                    PolicyDecisionOutcome.DENIED_FEATURE_NOT_ENTITLED,
                    "FEATURE_NOT_ENTITLED",
                    "Feature '" + canonicalFeature + "' is not included in plan " + planCode,
                    planCode, planVer, subStatus, correlationId
            );
        }

        // ---------------------------------------------------------------------
        // Tier 3: User Consent & Notification Suppression Rules
        // ---------------------------------------------------------------------
        if (category == PolicyCategory.NOTIFICATION_ELIGIBILITY && request.getUserId() != null) {
            Optional<NotificationPreference> prefOpt = notificationPreferenceRepository.findByUserId(request.getUserId());
            if (prefOpt.isPresent()) {
                NotificationPreference pref = prefOpt.get();
                if (!pref.isEnabled()) {
                    return PolicyEvaluationResult.denied(
                            companyId, canonicalFeature, category,
                            PolicyDecisionOutcome.DENIED_USER_CONSENT,
                            "USER_CONSENT_OPT_OUT",
                            "User has opted out of all notifications in preferences",
                            planCode, planVer, subStatus, correlationId
                    );
                }
                if (!isNotificationCategoryAllowedByUser(pref, request.getNotificationType())) {
                    return PolicyEvaluationResult.denied(
                            companyId, canonicalFeature, category,
                            PolicyDecisionOutcome.DENIED_USER_CONSENT,
                            "NOTIFICATION_CATEGORY_DISABLED",
                            "User has disabled " + request.getNotificationType() + " in personal preferences",
                            planCode, planVer, subStatus, correlationId
                    );
                }
            }
        }

        // ---------------------------------------------------------------------
        // Tier 4: Company Policy Overrides (Restricts or Customizes Permitted Features)
        // ---------------------------------------------------------------------
        Optional<CompanyPolicyOverrideEntity> overrideOpt = overrideRepository
                .findByCompanyIdAndFeatureKeyAndPolicyCategory(companyId, canonicalFeature, category);

        if (overrideOpt.isEmpty() && category != PolicyCategory.COMPANY_POLICY) {
            // Check fallback override across COMPANY_POLICY
            overrideOpt = overrideRepository.findByCompanyIdAndFeatureKeyAndPolicyCategory(
                    companyId, canonicalFeature, PolicyCategory.COMPANY_POLICY
            );
        }

        if (overrideOpt.isPresent()) {
            CompanyPolicyOverrideEntity override = overrideOpt.get();
            if (isOverrideActive(override)) {
                if (Boolean.FALSE.equals(override.getEnabled())) {
                    return PolicyEvaluationResult.denied(
                            companyId, canonicalFeature, category,
                            PolicyDecisionOutcome.DENIED_COMPANY_OVERRIDE,
                            "COMPANY_POLICY_DISABLED",
                            "Feature '" + canonicalFeature + "' has been explicitly disabled by company policy",
                            planCode, planVer, subStatus, correlationId
                    );
                }
            }
        }

        // ---------------------------------------------------------------------
        // All Precedence Tiers Passed: PERMITTED
        // ---------------------------------------------------------------------
        return PolicyEvaluationResult.permitted(
                companyId, canonicalFeature, category, planCode, planVer, subStatus, correlationId
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PolicyEvaluationResult evaluateNotificationEligibility(Long companyId, String notificationType, Long recipientUserId, String correlationId) {
        PolicyEvaluationRequest request = PolicyEvaluationRequest.builder()
                .companyId(companyId)
                .policyCategory(PolicyCategory.NOTIFICATION_ELIGIBILITY)
                .notificationType(notificationType)
                .userId(recipientUserId)
                .correlationId(correlationId)
                .build();
        return evaluatePolicy(request);
    }

    @Override
    @Transactional(readOnly = true)
    public PolicyEvaluationResult evaluateRecommendationEligibility(Long companyId, String recommendationFeatureKey, Long actorUserId, String correlationId) {
        PolicyEvaluationRequest request = PolicyEvaluationRequest.builder()
                .companyId(companyId)
                .featureKey(recommendationFeatureKey)
                .policyCategory(PolicyCategory.RECOMMENDATION_ELIGIBILITY)
                .userId(actorUserId)
                .correlationId(correlationId)
                .build();
        return evaluatePolicy(request);
    }

    // =========================================================================
    // 2. Company Eligibility Summary Dashboard
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public CompanyEligibilitySummaryDto getCompanyEligibilitySummary(Long companyId, String correlationId) {
        RecruitmentEntitlementEvaluationContractDto evaluation =
                entitlementEvaluationService.evaluateCompanyEntitlements(companyId);

        String subStatus = evaluation != null ? evaluation.getSubscriptionStatus() : "UNKNOWN";
        String planCode = evaluation != null ? evaluation.getPlanId() : "FREE";
        boolean isLively = isSubscriptionLively(subStatus);

        List<CompanyPolicyOverrideEntity> overrides = overrideRepository.findByCompanyId(companyId);
        Map<String, CompanyPolicyOverrideEntity> overrideMap = new HashMap<>();
        for (CompanyPolicyOverrideEntity o : overrides) {
            if (isOverrideActive(o)) {
                overrideMap.put(o.getFeatureKey(), o);
            }
        }

        List<String> canonicalFeatures = List.of(
                "APPLICATION_PIPELINE",
                "ADVANCED_SCREENING",
                "INTERVIEW_SCHEDULING",
                "INTERVIEW_EVALUATION_SCORECARDS",
                "HIRING_DECISION_WORKFLOW",
                "OFFER_MANAGEMENT",
                "CANDIDATE_RECRUITER_MESSAGING",
                "RECRUITMENT_ANALYTICS"
        );

        Map<String, FeatureEligibilityDetailDto> featureDetails = new LinkedHashMap<>();
        for (String feat : canonicalFeatures) {
            boolean inPlan = isFeatureEntitled(evaluation, feat);
            CompanyPolicyOverrideEntity ov = overrideMap.get(feat);
            boolean enabledByComp = ov == null || Boolean.TRUE.equals(ov.getEnabled());
            boolean effectiveAllowed = inPlan && enabledByComp && isLively;

            String reason;
            if (!isLively) {
                reason = "SUBSCRIPTION_INACTIVE";
            } else if (!inPlan) {
                reason = "NOT_IN_PLAN";
            } else if (!enabledByComp) {
                reason = "DISABLED_BY_COMPANY_POLICY";
            } else {
                reason = "ENTITLED_AND_ACTIVE";
            }

            FeatureEntitlementDetailDto planDetail = evaluation != null && evaluation.getEntitlements() != null
                    ? evaluation.getEntitlements().get(feat)
                    : null;

            featureDetails.put(feat, FeatureEligibilityDetailDto.builder()
                    .featureKey(feat)
                    .featureName(formatFeatureName(feat))
                    .entitledInPlan(inPlan)
                    .enabledByCompany(enabledByComp)
                    .effectiveAllowed(effectiveAllowed)
                    .statusReason(reason)
                    .numericLimit(planDetail != null ? planDetail.getNumericLimit() : null)
                    .isUnlimited(planDetail != null ? planDetail.getIsUnlimited() : null)
                    .build());
        }

        // Notification Eligibility Preview
        Map<String, Boolean> notifEligibility = new LinkedHashMap<>();
        List<String> notifTypes = List.of(
                "EMAIL_VERIFICATION_COMPLETED",
                "APPLICATION_CREATED",
                "INTERVIEW_REMINDER",
                "HIRING_DECISION_APPROVED",
                "OFFER_DELIVERED",
                "CANDIDATE_MESSAGE_RECEIVED"
        );
        for (String nt : notifTypes) {
            PolicyEvaluationResult res = evaluateNotificationEligibility(companyId, nt, null, correlationId);
            notifEligibility.put(nt, res.isAllowed());
        }

        // Recommendation Eligibility Preview
        Map<String, Boolean> recEligibility = new LinkedHashMap<>();
        List<String> recFeatures = List.of("ADVANCED_SCREENING", "RECRUITMENT_ANALYTICS", "HIRING_DECISION_WORKFLOW");
        for (String rf : recFeatures) {
            PolicyEvaluationResult res = evaluateRecommendationEligibility(companyId, rf, null, correlationId);
            recEligibility.put(rf, res.isAllowed());
        }

        List<CompanyPolicyOverrideDto> overrideDtos = overrides.stream()
                .map(this::toOverrideDto)
                .toList();

        return CompanyEligibilitySummaryDto.builder()
                .companyId(companyId)
                .planCode(planCode)
                .planName(formatPlanName(planCode))
                .subscriptionStatus(subStatus)
                .isSubscriptionActive(isLively)
                .features(featureDetails)
                .notificationEligibility(notifEligibility)
                .recommendationEligibility(recEligibility)
                .activeOverrides(overrideDtos)
                .evaluatedAt(Instant.now())
                .build();
    }

    // =========================================================================
    // 3. Company Policy Override Management (With Strict Entitlement Gatekeeping)
    // =========================================================================

    @Override
    @Transactional
    public CompanyPolicyOverrideDto setCompanyPolicyOverride(Long companyId, CompanyPolicyOverrideRequest request, String actor, String correlationId) {
        if (companyId == null || request == null || !StringUtils.hasText(request.getFeatureKey())) {
            throw new IllegalArgumentException("Company ID and feature key are required");
        }

        String featureKey = request.getFeatureKey().trim().toUpperCase(Locale.ROOT);
        PolicyCategory category = request.getPolicyCategory() != null ? request.getPolicyCategory() : PolicyCategory.COMPANY_POLICY;

        // CRITICAL INVARIANT: A company override CANNOT grant a feature that the canonical plan does not entitle!
        RecruitmentEntitlementEvaluationContractDto evaluation =
                entitlementEvaluationService.evaluateCompanyEntitlements(companyId);

        boolean isEntitledInPlan = isFeatureEntitled(evaluation, featureKey);

        if (Boolean.TRUE.equals(request.getEnabled()) && !isEntitledInPlan) {
            log.warn("FAIL-CLOSED: Company {} attempted to grant override for feature '{}' which is NOT entitled by active plan {}",
                    companyId, featureKey, evaluation != null ? evaluation.getPlanId() : "NONE");
            throw new AccessDeniedException(
                    "Cannot enable company policy override for feature '" + featureKey +
                            "': Feature is not entitled by your current subscription plan. Overrides can only restrict or customize permitted features."
            );
        }

        Optional<CompanyPolicyOverrideEntity> existingOpt = overrideRepository
                .findByCompanyIdAndFeatureKeyAndPolicyCategory(companyId, featureKey, category);

        CompanyPolicyOverrideEntity entity;
        String action;
        String prevVal = null;

        if (existingOpt.isPresent()) {
            entity = existingOpt.get();
            prevVal = "enabled=" + entity.getEnabled() + ", config=" + entity.getConfigJson();
            action = "UPDATED";
            entity.setEnabled(request.getEnabled());
            entity.setConfigJson(request.getConfigJson());
            entity.setEffectiveFrom(request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDateTime.now());
            entity.setEffectiveUntil(request.getEffectiveUntil());
            entity.setVersion(entity.getVersion() + 1);
            entity.setUpdatedBy(actor);
        } else {
            action = "CREATED";
            entity = CompanyPolicyOverrideEntity.builder()
                    .companyId(companyId)
                    .featureKey(featureKey)
                    .policyCategory(category)
                    .enabled(request.getEnabled())
                    .configJson(request.getConfigJson())
                    .version(1)
                    .effectiveFrom(request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDateTime.now())
                    .effectiveUntil(request.getEffectiveUntil())
                    .createdBy(actor)
                    .updatedBy(actor)
                    .build();
        }

        CompanyPolicyOverrideEntity saved = overrideRepository.save(entity);

        // Record Audit Lineage
        CompanyPolicyOverrideAuditEntity audit = CompanyPolicyOverrideAuditEntity.builder()
                .companyId(companyId)
                .featureKey(featureKey)
                .policyCategory(category)
                .action(action)
                .previousValue(prevVal)
                .newValue("enabled=" + saved.getEnabled() + ", config=" + saved.getConfigJson())
                .version(saved.getVersion())
                .actor(actor != null ? actor : "SYSTEM")
                .reason(request.getReason())
                .correlationId(correlationId)
                .build();
        auditRepository.save(audit);

        // Invalidate Redis Policy Cache
        invalidatePolicyCache(companyId);

        log.info("Company policy override {} for company {} on feature {} (enabled: {})",
                action, companyId, featureKey, saved.getEnabled());

        return toOverrideDto(saved);
    }

    @Override
    @Transactional
    public void removeCompanyPolicyOverride(Long companyId, String featureKey, PolicyCategory policyCategory, String actor, String correlationId) {
        if (companyId == null || !StringUtils.hasText(featureKey)) {
            throw new IllegalArgumentException("Company ID and feature key are required");
        }

        String feat = featureKey.trim().toUpperCase(Locale.ROOT);
        PolicyCategory cat = policyCategory != null ? policyCategory : PolicyCategory.COMPANY_POLICY;

        Optional<CompanyPolicyOverrideEntity> existingOpt = overrideRepository
                .findByCompanyIdAndFeatureKeyAndPolicyCategory(companyId, feat, cat);

        if (existingOpt.isPresent()) {
            CompanyPolicyOverrideEntity existing = existingOpt.get();
            overrideRepository.delete(existing);

            CompanyPolicyOverrideAuditEntity audit = CompanyPolicyOverrideAuditEntity.builder()
                    .companyId(companyId)
                    .featureKey(feat)
                    .policyCategory(cat)
                    .action("DELETED")
                    .previousValue("enabled=" + existing.getEnabled() + ", config=" + existing.getConfigJson())
                    .newValue("REVERTED_TO_PLAN_DEFAULT")
                    .version(existing.getVersion())
                    .actor(actor != null ? actor : "SYSTEM")
                    .reason("Policy override removed; reverted to default subscription entitlement")
                    .correlationId(correlationId)
                    .build();
            auditRepository.save(audit);

            invalidatePolicyCache(companyId);
            log.info("Company policy override removed for company {} on feature {}. Reverted to default.", companyId, feat);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyPolicyOverrideDto> getCompanyOverrides(Long companyId) {
        return overrideRepository.findByCompanyId(companyId).stream()
                .map(this::toOverrideDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyPolicyOverrideAuditEntity> getCompanyOverrideAudits(Long companyId) {
        return auditRepository.findByCompanyIdOrderByCreatedAtDesc(companyId);
    }

    // =========================================================================
    // 4. Redis Cache & Event-Driven Invalidation Handshake
    // =========================================================================

    @Override
    public void invalidatePolicyCache(Long companyId) {
        if (companyId == null) return;
        try {
            if (redisTemplate != null) {
                String pattern = POLICY_CACHE_PREFIX + companyId + ":*";
                Set<String> keys = redisTemplate.keys(pattern);
                if (keys != null && !keys.isEmpty()) {
                    redisTemplate.delete(keys);
                    log.debug("Purged {} cached policy keys for company {}", keys.size(), companyId);
                }
            }
        } catch (Exception e) {
            log.warn("Redis policy cache invalidation non-fatal warning for company {}: {}", companyId, e.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDomainEventCommitted(DomainEvent event) {
        if (event == null || event.getEventType() == null) return;
        handleSubscriptionEvent(event);
    }

    @EventListener
    public void onStandardEvent(DomainEvent event) {
        if (event == null || event.getEventType() == null) return;
        handleSubscriptionEvent(event);
    }

    private void handleSubscriptionEvent(DomainEvent event) {
        try {
            EventType type = event.getEventType();
            if (type == EventType.SUBSCRIPTION_ACTIVATED ||
                    type == EventType.SUBSCRIPTION_RENEWED ||
                    type == EventType.SUBSCRIPTION_PLAN_CHANGED ||
                    type == EventType.SUBSCRIPTION_CANCELLED ||
                    type == EventType.SUBSCRIPTION_EXPIRED ||
                    type == EventType.ENTITLEMENT_CHANGED) {

                Long companyId = parseCompanyIdFromEvent(event);
                if (companyId != null) {
                    log.info("Subscription event {} received for company {}. Invalidating policy cache.",
                            type, companyId);
                    invalidatePolicyCache(companyId);
                }
            }
        } catch (Exception e) {
            log.warn("Error handling domain event in policy service: {}", e.getMessage());
        }
    }

    // =========================================================================
    // Helper Methods
    // =========================================================================

    private boolean isEssentialNotification(String notifType) {
        if (!StringUtils.hasText(notifType)) return false;
        String type = notifType.trim().toUpperCase(Locale.ROOT);
        return type.contains("EMAIL_VERIFICATION") ||
                type.contains("PASSWORD_RESET") ||
                type.contains("REGISTRATION") ||
                type.contains("COMPANY_APPROVED") ||
                type.contains("COMPANY_VERIFICATION_REJECTED") ||
                type.contains("COMPANY_SUSPENDED") ||
                type.contains("COMPANY_STATUS_CHANGED") ||
                type.contains("ROLE_ACTIVATED") ||
                type.contains("INVITATION_ACCEPTED") ||
                type.contains("INVITATION_REVOKED") ||
                type.contains("INVITATION_EXPIRED") ||
                type.contains("COMPANY_INVITATION") ||
                type.contains("PAYMENT") ||
                type.contains("REFUND") ||
                type.contains("INVOICE") ||
                type.contains("BACKGROUND_JOB_FAILED") ||
                type.equals("GENERAL");
    }

    private String resolveCanonicalFeature(String featureKey, String notifType, PolicyCategory category) {
        if (StringUtils.hasText(featureKey)) {
            return featureKey.trim().toUpperCase(Locale.ROOT);
        }
        if (StringUtils.hasText(notifType)) {
            String nt = notifType.trim().toUpperCase(Locale.ROOT);
            if (nt.contains("APPLICATION")) return "APPLICATION_PIPELINE";
            if (nt.contains("INTERVIEW") || nt.contains("CALENDAR")) return "INTERVIEW_SCHEDULING";
            if (nt.contains("HIRING_DECISION")) return "HIRING_DECISION_WORKFLOW";
            if (nt.contains("OFFER")) return "OFFER_MANAGEMENT";
            if (nt.contains("MESSAGE") || nt.contains("MESSAGING")) return "CANDIDATE_RECRUITER_MESSAGING";
            if (nt.contains("ANALYTICS") || nt.contains("DIGEST")) return "RECRUITMENT_ANALYTICS";
            if (nt.contains("SCREENING")) return "ADVANCED_SCREENING";
        }
        return "APPLICATION_PIPELINE";
    }

    private boolean isSubscriptionLively(String status) {
        if (!StringUtils.hasText(status)) return false;
        String s = status.trim().toUpperCase(Locale.ROOT);
        return "ACTIVE".equals(s) || "TRIALING".equals(s) || "CANCEL_SCHEDULED".equals(s);
    }

    private boolean isFeatureEntitled(RecruitmentEntitlementEvaluationContractDto evaluation, String featureKey) {
        if (evaluation == null || !evaluation.isEntitled() || evaluation.getEntitlements() == null) {
            return false;
        }
        FeatureEntitlementDetailDto detail = evaluation.getEntitlements().get(featureKey);
        return detail != null && detail.isEnabled();
    }

    private boolean isNotificationCategoryAllowedByUser(NotificationPreference pref, String notifType) {
        if (pref == null || notifType == null) return true;
        String nt = notifType.trim().toUpperCase(Locale.ROOT);
        if (nt.contains("APPLICATION") && !pref.isApplicationNotificationsEnabled()) return false;
        if (nt.contains("INTERVIEW") && !pref.isInterviewNotificationsEnabled()) return false;
        if (nt.contains("CALENDAR") && !pref.isCalendarEventNotificationsEnabled()) return false;
        if (nt.contains("VERIFICATION") && !pref.isVerificationNotificationsEnabled()) return false;
        return true;
    }

    private boolean isOverrideActive(CompanyPolicyOverrideEntity override) {
        if (override == null) return false;
        LocalDateTime now = LocalDateTime.now();
        if (override.getEffectiveFrom() != null && override.getEffectiveFrom().isAfter(now)) {
            return false;
        }
        if (override.getEffectiveUntil() != null && override.getEffectiveUntil().isBefore(now)) {
            return false;
        }
        return true;
    }

    private Long parseCompanyIdFromEvent(DomainEvent event) {
        if (event.getTenantId() != null) {
            try {
                return Long.parseLong(event.getTenantId().replace("company_", "").trim());
            } catch (Exception ignored) {}
        }
        return null;
    }

    private CompanyPolicyOverrideDto toOverrideDto(CompanyPolicyOverrideEntity entity) {
        return CompanyPolicyOverrideDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .featureKey(entity.getFeatureKey())
                .policyCategory(entity.getPolicyCategory())
                .enabled(entity.getEnabled())
                .configJson(entity.getConfigJson())
                .version(entity.getVersion())
                .effectiveFrom(entity.getEffectiveFrom())
                .effectiveUntil(entity.getEffectiveUntil())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private String formatFeatureName(String key) {
        if (key == null) return "";
        return Arrays.stream(key.split("_"))
                .map(w -> w.substring(0, 1).toUpperCase(Locale.ROOT) + w.substring(1).toLowerCase(Locale.ROOT))
                .reduce((a, b) -> a + " " + b)
                .orElse(key);
    }

    private String formatPlanName(String planCode) {
        if (planCode == null || planCode.isBlank()) return "Standard Plan";
        if (planRepository != null) {
            var opt = planRepository.findByCode(planCode);
            if (opt.isPresent() && opt.get().getName() != null) {
                return opt.get().getName();
            }
        }
        return Arrays.stream(planCode.replace('-', '_').split("_"))
                .filter(w -> !w.isBlank())
                .map(w -> w.substring(0, 1).toUpperCase(Locale.ROOT) + w.substring(1).toLowerCase(Locale.ROOT))
                .reduce((a, b) -> a + " " + b)
                .orElse(planCode);
    }
}
