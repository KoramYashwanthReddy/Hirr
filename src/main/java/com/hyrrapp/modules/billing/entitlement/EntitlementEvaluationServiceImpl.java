package com.hyrrapp.modules.billing.entitlement;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.domain.service.SubscriptionTransitionPolicy;
import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.repository.*;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
public class EntitlementEvaluationServiceImpl implements EntitlementEvaluationService {

    private final SubscriptionEntitlementRepository entitlementRepository;
    private final EntitlementOverrideRepository overrideRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final PlanVersionRepository planVersionRepository;
    private final AddonPurchaseRepository addonPurchaseRepository;
    private final BillingAccountRepository billingAccountRepository;
    private final SubscriptionTransitionPolicy transitionPolicy;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final EntitlementDefinitionRepository definitionRepository;
    private final EntitlementEvaluationAuditRepository auditRepository;
    private final CompanyMemberRepository companyMemberRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.capability.PlanCapabilityRepository planCapabilityRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.catalog.FeatureCatalogEntryRepository featureCatalogEntryRepository;

    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper = new com.fasterxml.jackson.databind.ObjectMapper();

    public void setPlanCapabilityRepository(com.hyrrapp.modules.billing.capability.PlanCapabilityRepository planCapabilityRepository) {
        this.planCapabilityRepository = planCapabilityRepository;
    }

    public void setFeatureCatalogEntryRepository(com.hyrrapp.modules.billing.catalog.FeatureCatalogEntryRepository featureCatalogEntryRepository) {
        this.featureCatalogEntryRepository = featureCatalogEntryRepository;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.cache.SubscriptionCacheService subscriptionCacheService;

    public void setSubscriptionCacheService(com.hyrrapp.modules.billing.cache.SubscriptionCacheService subscriptionCacheService) {
        this.subscriptionCacheService = subscriptionCacheService;
    }

    @org.springframework.beans.factory.annotation.Autowired
    public EntitlementEvaluationServiceImpl(
            SubscriptionEntitlementRepository entitlementRepository,
            EntitlementOverrideRepository overrideRepository,
            SubscriptionRepository subscriptionRepository,
            SubscriptionPlanRepository planRepository,
            PlanVersionRepository planVersionRepository,
            AddonPurchaseRepository addonPurchaseRepository,
            BillingAccountRepository billingAccountRepository,
            SubscriptionTransitionPolicy transitionPolicy,
            BillingOwnershipGuard billingOwnershipGuard,
            EntitlementDefinitionRepository definitionRepository,
            EntitlementEvaluationAuditRepository auditRepository,
            CompanyMemberRepository companyMemberRepository
    ) {
        this.entitlementRepository = entitlementRepository;
        this.overrideRepository = overrideRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.planVersionRepository = planVersionRepository;
        this.addonPurchaseRepository = addonPurchaseRepository;
        this.billingAccountRepository = billingAccountRepository;
        this.transitionPolicy = transitionPolicy != null ? transitionPolicy : new SubscriptionTransitionPolicy();
        this.billingOwnershipGuard = billingOwnershipGuard;
        this.definitionRepository = definitionRepository;
        this.auditRepository = auditRepository;
        this.companyMemberRepository = companyMemberRepository;
    }

    public EntitlementEvaluationServiceImpl(
            SubscriptionEntitlementRepository entitlementRepository,
            EntitlementOverrideRepository overrideRepository,
            SubscriptionRepository subscriptionRepository,
            SubscriptionPlanRepository planRepository,
            AddonPurchaseRepository addonPurchaseRepository,
            SubscriptionTransitionPolicy transitionPolicy
    ) {
        this(entitlementRepository, overrideRepository, subscriptionRepository, planRepository,
                null, addonPurchaseRepository, null, transitionPolicy, null, null, null, null);
    }


    @Override
    @Transactional(readOnly = true)
    public boolean hasCapability(Long billingAccountId, String featureCode) {
        if (billingAccountId == null || featureCode == null || featureCode.isBlank()) {
            return false;
        }

        String rawCode = featureCode.trim();
        String normalizedCode = normalizeCode(rawCode);

        // 0. Mandatory Platform and Security-Critical capabilities are non-disableable
        if ("platform.auth.basic".equalsIgnoreCase(rawCode) || "platform.auth.mfa".equalsIgnoreCase(rawCode)
                || "BASIC_APPLICATIONS".equalsIgnoreCase(rawCode) || "PUBLIC_PROFILE".equalsIgnoreCase(rawCode)) {
            return true;
        }

        if (featureCatalogEntryRepository != null) {
            Optional<com.hyrrapp.modules.billing.catalog.FeatureCatalogEntryEntity> catOpt =
                    featureCatalogEntryRepository.findByFeatureKey(rawCode);
            if (catOpt.isPresent()) {
                var entry = catOpt.get();
                if (Boolean.TRUE.equals(entry.getIsMandatory())
                        || entry.getClassification() == com.hyrrapp.modules.billing.catalog.FeatureClassification.MANDATORY_PLATFORM
                        || entry.getClassification() == com.hyrrapp.modules.billing.catalog.FeatureClassification.SECURITY_CRITICAL) {
                    return true;
                }
                if (entry.getStatus() == com.hyrrapp.modules.billing.catalog.FeatureStatus.DEPRECATED
                        || entry.getStatus() == com.hyrrapp.modules.billing.catalog.FeatureStatus.DISABLED) {
                    return false;
                }
            }
        }

        if (subscriptionCacheService != null) {
            Optional<Boolean> cached = subscriptionCacheService.getEntitlement(billingAccountId, rawCode);
            if (cached.isPresent()) {
                return cached.get();
            }
            cached = subscriptionCacheService.getEntitlement(billingAccountId, normalizedCode);
            if (cached.isPresent()) {
                return cached.get();
            }
        }

        LocalDateTime now = LocalDateTime.now();

        // Check EntitlementDefinition isActive
        Optional<EntitlementDefinitionEntity> defOpt = definitionRepository != null
                ? definitionRepository.findByFeatureCode(normalizedCode)
                : Optional.empty();
        if (defOpt.isPresent() && Boolean.FALSE.equals(defOpt.get().getIsActive())) {
            return recordEntitlementCache(billingAccountId, rawCode, false);
        }

        // 1. Highest Precedence: Active Administrative Override
        List<EntitlementOverrideEntity> overrides = overrideRepository.findCurrentlyEffectiveByFeature(
                billingAccountId, normalizedCode, EntitlementStatus.ACTIVE, now
        );
        if (overrides.isEmpty() && !rawCode.equals(normalizedCode)) {
            overrides = overrideRepository.findCurrentlyEffectiveByFeature(
                    billingAccountId, rawCode, EntitlementStatus.ACTIVE, now
            );
        }
        for (EntitlementOverrideEntity override : overrides) {
            if (override.isCurrentlyEffective()) {
                if (override.getBooleanValue() != null) {
                    return recordEntitlementCache(billingAccountId, rawCode, override.getBooleanValue());
                }
                if (override.getValueType() == EntitlementValueType.UNLIMITED) {
                    return recordEntitlementCache(billingAccountId, rawCode, true);
                }
                if (override.getNumericValue() != null && override.getNumericValue() > 0) {
                    return recordEntitlementCache(billingAccountId, rawCode, true);
                }
            }
        }

        // 2. Active Subscription Entitlements (custom provisioned)
        List<SubscriptionEntitlementEntity> entitlements = entitlementRepository.findCurrentlyEffectiveByFeature(
                billingAccountId, normalizedCode, EntitlementStatus.ACTIVE, now
        );
        if (entitlements.isEmpty() && !rawCode.equals(normalizedCode)) {
            entitlements = entitlementRepository.findCurrentlyEffectiveByFeature(
                    billingAccountId, rawCode, EntitlementStatus.ACTIVE, now
            );
        }
        for (SubscriptionEntitlementEntity ent : entitlements) {
            if (ent.isCurrentlyEffective()) {
                Optional<SubscriptionEntity> subOpt = subscriptionRepository.findById(ent.getSubscriptionId());
                if (subOpt.isPresent() && transitionPolicy.isEntitled(subOpt.get().getStatus())) {
                    if (Boolean.TRUE.equals(ent.getBooleanValue()) || ent.getValueType() == EntitlementValueType.UNLIMITED) {
                        return recordEntitlementCache(billingAccountId, rawCode, true);
                    }
                    if (ent.getNumericValue() != null && ent.getNumericValue() > 0) {
                        return recordEntitlementCache(billingAccountId, rawCode, true);
                    }
                }
            }
        }

        // 3. Dynamic Plan Capability Evaluation (Module 57 Plan Builder)
        Optional<SubscriptionEntity> activeSub = subscriptionRepository.findActiveByBillingAccountId(billingAccountId);
        if (activeSub.isEmpty() && billingAccountRepository != null) {
            Optional<BillingAccountEntity> accOpt = billingAccountRepository.findById(billingAccountId);
            if (accOpt.isPresent()) {
                if (accOpt.get().getUserId() != null) {
                    activeSub = subscriptionRepository.findByUserIdAndStatus(accOpt.get().getUserId(), SubscriptionStatus.ACTIVE);
                } else if (accOpt.get().getCompanyId() != null) {
                    activeSub = subscriptionRepository.findByCompanyIdAndStatus(accOpt.get().getCompanyId(), SubscriptionStatus.ACTIVE);
                }
            }
        }

        if (activeSub.isPresent()) {
            SubscriptionEntity sub = activeSub.get();
            if (transitionPolicy.isEntitled(sub.getStatus())) {
                Long planId = sub.getPlanId();

                // 3a. Direct Row Capability from billing_plan_capabilities
                if (planCapabilityRepository != null && planId != null) {
                    var capOpt = planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(planId, rawCode);
                    if (capOpt.isEmpty() && !rawCode.equals(normalizedCode)) {
                        capOpt = planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(planId, normalizedCode);
                    }
                    if (capOpt.isPresent()) {
                        var cap = capOpt.get();
                        if (Boolean.FALSE.equals(cap.getIsIncluded()) || cap.getStatus() != com.hyrrapp.modules.billing.capability.PlanCapabilityStatus.ACTIVE) {
                            return recordEntitlementCache(billingAccountId, rawCode, false);
                        }
                        if (Boolean.TRUE.equals(cap.getIsUnlimited()) || cap.getValueType() == EntitlementValueType.UNLIMITED) {
                            return recordEntitlementCache(billingAccountId, rawCode, true);
                        }
                        if (cap.getValueType() == EntitlementValueType.BOOLEAN
                                || cap.getValueType() == EntitlementValueType.STRUCTURED_CONFIG
                                || cap.getValueType() == EntitlementValueType.STRUCTURED) {
                            boolean allowed = Boolean.TRUE.equals(cap.getBooleanValue()) || Boolean.TRUE.equals(cap.getIsIncluded());
                            return recordEntitlementCache(billingAccountId, rawCode, allowed);
                        }
                        if (cap.getValueType() == EntitlementValueType.NUMERIC
                                || cap.getValueType() == EntitlementValueType.NUMERIC_LIMIT) {
                            boolean allowed = cap.getNumericLimit() != null && (cap.getNumericLimit() > 0 || cap.getNumericLimit() == -1L);
                            return recordEntitlementCache(billingAccountId, rawCode, allowed);
                        }
                    }
                }

                // 3b. Consolidated feature_limits_json snapshot
                if (planRepository != null && planId != null) {
                    Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(planId);
                    if (planOpt.isPresent()) {
                        SubscriptionPlanEntity plan = planOpt.get();
                        if (plan.getFeatureLimitsJson() != null && !plan.getFeatureLimitsJson().isBlank()) {
                            try {
                                Map<String, Object> map = objectMapper.readValue(plan.getFeatureLimitsJson(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
                                Object val = map.get(rawCode);
                                if (val == null) val = map.get(normalizedCode);
                                if (val != null) {
                                    if (val instanceof Boolean b) {
                                        return recordEntitlementCache(billingAccountId, rawCode, b);
                                    }
                                    if (val instanceof Map<?,?> m) {
                                        Object enabled = m.get("enabled");
                                        if (enabled instanceof Boolean b && !b) {
                                            return recordEntitlementCache(billingAccountId, rawCode, false);
                                        }
                                        Object unl = m.get("isUnlimited");
                                        if (Boolean.TRUE.equals(unl)) {
                                            return recordEntitlementCache(billingAccountId, rawCode, true);
                                        }
                                        Object lim = m.get("limit");
                                        if (lim instanceof Number num && num.longValue() > 0) {
                                            return recordEntitlementCache(billingAccountId, rawCode, true);
                                        }
                                    }
                                    if (val instanceof Number num && num.longValue() > 0) {
                                        return recordEntitlementCache(billingAccountId, rawCode, true);
                                    }
                                }
                            } catch (Exception ignored) {}
                        }

                        // 3c. Fallback check for active subscriptions (tier matching)
                        String code = plan.getCode() != null ? plan.getCode().toLowerCase() : "";
                        // Candidate Pro & Premium Features
                        if ("AI_RESUME_INSIGHTS".equals(normalizedCode) || "UNLIMITED_RECRUITER_MESSAGING".equals(normalizedCode)
                                || "PROFILE_VIEW_INSIGHTS".equals(normalizedCode) || "RESUME_PARSING".equals(normalizedCode)) {
                            return recordEntitlementCache(billingAccountId, rawCode, code.contains("pro") || code.contains("premium"));
                        }
                        if ("CAREER_COACH".equals(normalizedCode) || "DIRECT_HIRING_MANAGER_INTRO".equals(normalizedCode)
                                || "PRIORITY_APPLICATION".equals(normalizedCode) || "PROFILE_ANALYTICS_ADVANCED".equals(normalizedCode)
                                || "PROFILE_OPTIMIZATION_ADVANCED".equals(normalizedCode) || "PROFILE_INSIGHTS_EXTENDED".equals(normalizedCode)
                                || "FEATURED_PROFILE_BADGE".equals(normalizedCode)) {
                            return recordEntitlementCache(billingAccountId, rawCode, code.contains("premium"));
                        }
                        if ("BASIC_APPLICATIONS".equals(normalizedCode) || "PUBLIC_PROFILE".equals(normalizedCode)
                                || "PROFILE_MANAGEMENT".equals(normalizedCode) || "PROFILE_ANALYTICS_BASIC".equals(normalizedCode)
                                || "PROFILE_OPTIMIZATION_BASIC".equals(normalizedCode)
                                || "candidate.applications.submission".equalsIgnoreCase(rawCode)
                                || "candidate.applications.active_concurrency".equalsIgnoreCase(rawCode)) {
                            return recordEntitlementCache(billingAccountId, rawCode, true);
                        }

                        if ("CANDIDATE_SEARCH".equals(normalizedCode)) {
                            return recordEntitlementCache(billingAccountId, rawCode, plan.getPrice() != null && plan.getPrice().compareTo(java.math.BigDecimal.ZERO) > 0);
                        }
                        if ("AI_MATCHING".equals(normalizedCode) || "ADVANCED_ANALYTICS".equals(normalizedCode)
                                || "COMPANY_ANALYTICS_ADVANCED".equals(normalizedCode) || "RECRUITER_DISCOVERY_ADVANCED".equals(normalizedCode)
                                || "WORKSPACE_FEATURES_ADVANCED".equals(normalizedCode) || "BULK_MESSAGING".equals(normalizedCode)
                                || "CUSTOM_BRANDING".equals(normalizedCode) || "AUTOMATION_WORKFLOWS".equals(normalizedCode)
                                || "TALENT_POOLS_ADVANCED".equals(normalizedCode)
                                || "HIRING_CALIBRATION_ADVANCED".equals(normalizedCode)) {
                            return recordEntitlementCache(billingAccountId, rawCode, code.contains("enterprise") || code.contains("pro") || code.contains("business"));
                        }
                        if ("API_ACCESS".equals(normalizedCode) || "DEDICATED_SUPPORT".equals(normalizedCode) || "ATS_INTEGRATION".equals(normalizedCode)) {
                            return recordEntitlementCache(billingAccountId, rawCode, code.contains("enterprise"));
                        }
                        if ("INTERVIEW_EVALUATION".equals(normalizedCode) || "TALENT_POOLS".equals(normalizedCode)
                                || "HIRING_CALIBRATION_WORKSPACE".equals(normalizedCode)
                                || "recruiter.jobs.active_concurrency".equalsIgnoreCase(rawCode)
                                || "recruiter.jobs.posting_total".equalsIgnoreCase(rawCode)) {
                            return recordEntitlementCache(billingAccountId, rawCode, true);
                        }
                    }
                }
            } else {
                // Subscription is restricted (PAST_DUE, CANCELED, EXPIRED, SUSPENDED)
                return recordEntitlementCache(billingAccountId, rawCode, false);
            }
        }

        // 4. Default Free Tier Evaluation from Catalog or Defaults
        if (featureCatalogEntryRepository != null) {
            var catOpt = featureCatalogEntryRepository.findByFeatureKey(rawCode);
            if (catOpt.isPresent()) {
                var entry = catOpt.get();
                if (entry.getDefaultConfigJson() != null && !entry.getDefaultConfigJson().isBlank()) {
                    try {
                        Map<String, Object> defMap = objectMapper.readValue(entry.getDefaultConfigJson(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
                        Object en = defMap.get("enabled");
                        if (en instanceof Boolean b && b) {
                            return recordEntitlementCache(billingAccountId, rawCode, true);
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        if ("BASIC_APPLICATIONS".equalsIgnoreCase(rawCode) || "PUBLIC_PROFILE".equalsIgnoreCase(rawCode)
                || "candidate.applications.submission".equalsIgnoreCase(rawCode)
                || "candidate.applications.active_concurrency".equalsIgnoreCase(rawCode)) {
            return recordEntitlementCache(billingAccountId, rawCode, true);
        }

        return recordEntitlementCache(billingAccountId, rawCode, false);
    }

    private boolean recordEntitlementCache(Long billingAccountId, String normalizedCode, boolean allowed) {
        if (subscriptionCacheService != null) {
            long gen = subscriptionCacheService.getGeneration(com.hyrrapp.modules.billing.cache.CacheCategory.ENTITLEMENTS);
            subscriptionCacheService.putEntitlement(billingAccountId, normalizedCode, allowed, gen);
        }
        return allowed;
    }

    @Override
    @Transactional(readOnly = true)
    public long getNumericLimit(Long billingAccountId, String featureCode) {
        if (billingAccountId == null || featureCode == null || featureCode.isBlank()) {
            return 0L;
        }

        String rawCode = featureCode.trim();
        String normalizedCode = normalizeCode(rawCode);
        LocalDateTime now = LocalDateTime.now();

        // 1. Highest Precedence: Admin Override
        List<EntitlementOverrideEntity> overrides = overrideRepository.findCurrentlyEffectiveByFeature(
                billingAccountId, normalizedCode, EntitlementStatus.ACTIVE, now
        );
        if (overrides.isEmpty() && !rawCode.equals(normalizedCode)) {
            overrides = overrideRepository.findCurrentlyEffectiveByFeature(
                    billingAccountId, rawCode, EntitlementStatus.ACTIVE, now
            );
        }
        for (EntitlementOverrideEntity override : overrides) {
            if (override.isCurrentlyEffective()) {
                if (override.getValueType() == EntitlementValueType.UNLIMITED
                        || (override.getNumericValue() != null && override.getNumericValue() == -1L)) {
                    return -1L;
                }
                if (override.getNumericValue() != null) {
                    return override.getNumericValue();
                }
            }
        }

        // 2. Active Subscription Entitlements
        List<SubscriptionEntitlementEntity> entitlements = entitlementRepository.findCurrentlyEffectiveByFeature(
                billingAccountId, normalizedCode, EntitlementStatus.ACTIVE, now
        );
        if (entitlements.isEmpty() && !rawCode.equals(normalizedCode)) {
            entitlements = entitlementRepository.findCurrentlyEffectiveByFeature(
                    billingAccountId, rawCode, EntitlementStatus.ACTIVE, now
            );
        }
        for (SubscriptionEntitlementEntity ent : entitlements) {
            if (ent.isCurrentlyEffective()) {
                Optional<SubscriptionEntity> subOpt = subscriptionRepository.findById(ent.getSubscriptionId());
                if (subOpt.isPresent() && transitionPolicy.isEntitled(subOpt.get().getStatus())) {
                    if (ent.getValueType() == EntitlementValueType.UNLIMITED
                            || (ent.getNumericValue() != null && ent.getNumericValue() == -1L)) {
                        return -1L;
                    }
                    if (ent.getNumericValue() != null) {
                        return ent.getNumericValue();
                    }
                }
            }
        }

        // 3. Dynamic Plan Capability Evaluation (Module 57 Plan Builder)
        Optional<SubscriptionEntity> activeSub = subscriptionRepository.findActiveByBillingAccountId(billingAccountId);
        if (activeSub.isEmpty() && billingAccountRepository != null) {
            Optional<BillingAccountEntity> accOpt = billingAccountRepository.findById(billingAccountId);
            if (accOpt.isPresent()) {
                if (accOpt.get().getUserId() != null) {
                    activeSub = subscriptionRepository.findByUserIdAndStatus(accOpt.get().getUserId(), SubscriptionStatus.ACTIVE);
                } else if (accOpt.get().getCompanyId() != null) {
                    activeSub = subscriptionRepository.findByCompanyIdAndStatus(accOpt.get().getCompanyId(), SubscriptionStatus.ACTIVE);
                }
            }
        }

        if (activeSub.isPresent() && transitionPolicy.isEntitled(activeSub.get().getStatus())) {
            Long planId = activeSub.get().getPlanId();

            // 3a. Direct Row Capability from billing_plan_capabilities
            if (planCapabilityRepository != null && planId != null) {
                var capOpt = planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(planId, rawCode);
                if (capOpt.isEmpty() && !rawCode.equals(normalizedCode)) {
                    capOpt = planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(planId, normalizedCode);
                }
                if (capOpt.isPresent()) {
                    var cap = capOpt.get();
                    if (Boolean.TRUE.equals(cap.getIsUnlimited()) || cap.getValueType() == EntitlementValueType.UNLIMITED || (cap.getNumericLimit() != null && cap.getNumericLimit() == -1L)) {
                        return -1L;
                    }
                    if (cap.getNumericLimit() != null) {
                        return cap.getNumericLimit();
                    }
                }
            }

            // 3b. Consolidated feature_limits_json snapshot
            if (planRepository != null && planId != null) {
                Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(planId);
                if (planOpt.isPresent()) {
                    SubscriptionPlanEntity plan = planOpt.get();
                    if (plan.getFeatureLimitsJson() != null && !plan.getFeatureLimitsJson().isBlank()) {
                        try {
                            Map<String, Object> map = objectMapper.readValue(plan.getFeatureLimitsJson(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
                            Object val = map.get(rawCode);
                            if (val == null) val = map.get(normalizedCode);
                            if (val != null) {
                                if ("unlimited".equalsIgnoreCase(String.valueOf(val))) {
                                    return -1L;
                                }
                                if (val instanceof Map<?,?> m) {
                                    if (Boolean.TRUE.equals(m.get("isUnlimited"))) {
                                        return -1L;
                                    }
                                    Object lim = m.get("limit");
                                    if (lim instanceof Number num) {
                                        return num.longValue();
                                    }
                                }
                                if (val instanceof Number num) {
                                    return num.longValue();
                                }
                            }
                        } catch (Exception ignored) {}
                    }

                    // Legacy tier defaults
                    String code = plan.getCode() != null ? plan.getCode().toLowerCase() : "";
                    if (code.contains("enterprise")) return -1L;
                    if ("JOB_POSTINGS".equals(normalizedCode) || "recruiter.jobs.active_concurrency".equalsIgnoreCase(rawCode)) {
                        if (code.contains("enterprise")) return -1L;
                        if (code.contains("pro")) return 50L;
                        if (code.contains("free")) return 5L;
                        return 15L;
                    }
                    if ("RECRUITER_SEATS".equals(normalizedCode) || "recruiter.seats.team_capacity".equalsIgnoreCase(rawCode)) {
                        if (code.contains("enterprise")) return -1L;
                        if (code.contains("pro")) return 10L;
                        if (code.contains("free")) return 1L;
                        return 3L;
                    }
                    if ("RESUME_EXPORTS".equals(normalizedCode) || "candidate.resume.variants".equalsIgnoreCase(rawCode)) {
                        if (code.contains("enterprise")) return -1L;
                        if (code.contains("pro")) return 50L;
                        if (code.contains("free")) return 2L;
                        return 15L;
                    }
                    if ("TALENT_POOLS".equals(normalizedCode) || "recruiter.talent_pools.basic".equalsIgnoreCase(rawCode)) {
                        if (code.contains("enterprise")) return -1L;
                        if (code.contains("pro")) return 25L;
                        if (code.contains("free")) return 3L;
                        return 10L;
                    }
                    if ("TALENT_POOLS_ADVANCED".equals(normalizedCode) || "recruiter.talent_pools.rediscovery".equalsIgnoreCase(rawCode)) {
                        if (code.contains("enterprise")) return -1L;
                        if (code.contains("pro")) return 20L;
                        if (code.contains("free")) return 0L;
                        return 5L;
                    }
                }
            }
        }

        // 4. Free Tier Default Limits from Catalog or Baseline Defaults
        if (featureCatalogEntryRepository != null) {
            var catOpt = featureCatalogEntryRepository.findByFeatureKey(rawCode);
            if (catOpt.isPresent() && catOpt.get().getDefaultConfigJson() != null) {
                try {
                    Map<String, Object> defMap = objectMapper.readValue(catOpt.get().getDefaultConfigJson(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
                    if (Boolean.TRUE.equals(defMap.get("isUnlimited"))) return -1L;
                    Object lim = defMap.get("limit");
                    if (lim instanceof Number num) return num.longValue();
                } catch (Exception ignored) {}
            }
        }

        Optional<EntitlementDefinitionEntity> defOpt = definitionRepository != null
                ? definitionRepository.findByFeatureCode(normalizedCode)
                : Optional.empty();
        if (defOpt.isPresent() && defOpt.get().getDefaultNumeric() != null) {
            return defOpt.get().getDefaultNumeric();
        }

        if ("candidate.applications.submission".equalsIgnoreCase(rawCode) || "BASIC_APPLICATIONS".equalsIgnoreCase(rawCode)) return 1L;
        if ("candidate.applications.active_concurrency".equalsIgnoreCase(rawCode)) return 1L;
        if ("candidate.resume.variants".equalsIgnoreCase(rawCode) || "RESUME_EXPORTS".equalsIgnoreCase(rawCode)) return 1L;
        if ("recruiter.jobs.active_concurrency".equalsIgnoreCase(rawCode) || "JOB_POSTINGS".equalsIgnoreCase(rawCode)) return 5L;
        if ("recruiter.jobs.posting_total".equalsIgnoreCase(rawCode)) return 15L;
        if ("recruiter.seats.team_capacity".equalsIgnoreCase(rawCode) || "RECRUITER_SEATS".equalsIgnoreCase(rawCode)) return 1L;
        if ("recruiter.talent_pools.basic".equalsIgnoreCase(rawCode) || "TALENT_POOLS".equalsIgnoreCase(rawCode)) return 3L;

        return 0L;
    }

    @Override
    @Transactional(readOnly = true)
    public void enforceFeatureAccess(Long billingAccountId, String featureCode) {
        if (!hasCapability(billingAccountId, featureCode)) {
            throw new FeatureNotEntitledException(
                    featureCode,
                    billingAccountId,
                    "Access denied: Feature '" + featureCode + "' is not entitled under your current subscription plan. Upgrade to unlock."
            );
        }
    }

    @Override
    @Transactional(readOnly = true)
    public void enforceQuota(Long billingAccountId, String featureCode, long currentUsage) {
        long limit = getNumericLimit(billingAccountId, featureCode);
        if (limit != -1L && currentUsage >= limit) {
            throw new UsageLimitExceededException(
                    featureCode,
                    (int) currentUsage,
                    (int) limit,
                    "You have reached your limit of " + limit + " for " + featureCode + ". Upgrade your plan to expand quota."
            );
        }
    }

    @Override
    @Transactional
    public EntitlementDecisionDto evaluate(Long billingAccountId, String featureCode, Authentication auth) {
        return evaluateForTenant(billingAccountId, null, featureCode, null, auth);
    }

    @Override
    @Transactional
    public EntitlementDecisionDto evaluateWithQuota(Long billingAccountId, String featureCode, long currentUsage, Authentication auth) {
        return evaluateForTenant(billingAccountId, null, featureCode, currentUsage, auth);
    }

    @Override
    @Transactional
    public EntitlementDecisionDto evaluateForTenant(
            Long billingAccountId,
            Long companyId,
            String featureCode,
            Long currentUsage,
            Authentication auth
    ) {
        String normalizedCode = normalizeCode(featureCode);
        String featureDisplayName = resolveFeatureName(normalizedCode);
        LocalDateTime now = LocalDateTime.now();

        // 1. Authenticate & Resolve Principal
        User actor = null;
        if (auth != null && billingOwnershipGuard != null) {
            try {
                actor = billingOwnershipGuard.resolvePrincipal(auth);
            } catch (Exception e) {
                log.debug("Unauthenticated or invalid principal: {}", e.getMessage());
            }
        }

        // 2. Resolve & Authorize Billing Account
        BillingAccountEntity account = resolveAndAuthorizeAccount(billingAccountId, companyId, actor, normalizedCode);
        if (account == null) {
            EntitlementDecisionDto decision = EntitlementDecisionDto.denied(
                    normalizedCode, featureDisplayName, "TENANT_ACCESS_DENIED",
                    "Access denied: No authorized billing account found or insufficient tenant membership permissions.",
                    EntitlementValueType.BOOLEAN, 0L, currentUsage, null, null, SubscriptionStatus.EXPIRED, null, "SECURITY"
            );
            recordAudit(decision, actor != null ? actor.getId() : null);
            return decision;
        }

        Long targetAccountId = account.getId();
        String rawCode = featureCode != null ? featureCode.trim() : "";

        // 3a. Mandatory Platform & Security-Critical Capability Protection
        if ("platform.auth.basic".equalsIgnoreCase(rawCode) || "platform.auth.mfa".equalsIgnoreCase(rawCode)) {
            EntitlementDecisionDto decision = EntitlementDecisionDto.allowed(
                    rawCode, featureDisplayName, "MANDATORY_PLATFORM_PROTECTION",
                    "Platform capability is mandatory and protected from subscription restrictions.",
                    EntitlementValueType.BOOLEAN, true, null, currentUsage, targetAccountId, null, SubscriptionStatus.ACTIVE, null, "MANDATORY"
            );
            recordAudit(decision, actor != null ? actor.getId() : null);
            return decision;
        }

        // 3b. Platform-Level Feature Catalog & Definition Check
        if (featureCatalogEntryRepository != null) {
            var catOpt = featureCatalogEntryRepository.findByFeatureKey(rawCode);
            if (catOpt.isPresent()) {
                var cat = catOpt.get();
                if (Boolean.TRUE.equals(cat.getIsMandatory())
                        || cat.getClassification() == com.hyrrapp.modules.billing.catalog.FeatureClassification.MANDATORY_PLATFORM
                        || cat.getClassification() == com.hyrrapp.modules.billing.catalog.FeatureClassification.SECURITY_CRITICAL) {
                    EntitlementDecisionDto decision = EntitlementDecisionDto.allowed(
                            rawCode, cat.getDisplayName(), "MANDATORY_PLATFORM_PROTECTION",
                            "Platform capability is mandatory and protected from subscription restrictions.",
                            EntitlementValueType.BOOLEAN, true, null, currentUsage, targetAccountId, null, SubscriptionStatus.ACTIVE, null, "MANDATORY"
                    );
                    recordAudit(decision, actor != null ? actor.getId() : null);
                    return decision;
                }
                if (cat.getStatus() == com.hyrrapp.modules.billing.catalog.FeatureStatus.DEPRECATED
                        || cat.getStatus() == com.hyrrapp.modules.billing.catalog.FeatureStatus.DISABLED) {
                    EntitlementDecisionDto decision = EntitlementDecisionDto.denied(
                            rawCode, cat.getDisplayName(), "FEATURE_DISABLED_BY_PLATFORM",
                            "Feature '" + rawCode + "' is currently inactive or retired across the platform.",
                            EntitlementValueType.BOOLEAN, 0L, currentUsage, targetAccountId, null, null, null, "PLATFORM"
                    );
                    recordAudit(decision, actor != null ? actor.getId() : null);
                    return decision;
                }
                // Check Dependencies
                if (cat.getDependenciesJson() != null && !cat.getDependenciesJson().isBlank()) {
                    try {
                        List<String> deps = objectMapper.readValue(cat.getDependenciesJson(), new com.fasterxml.jackson.core.type.TypeReference<List<String>>() {});
                        for (String dep : deps) {
                            if (!hasCapability(targetAccountId, dep)) {
                                EntitlementDecisionDto decision = EntitlementDecisionDto.denied(
                                        rawCode, cat.getDisplayName(), "DEPENDENCY_NOT_SATISFIED",
                                        "Required prerequisite feature '" + dep + "' is not enabled under your subscription.",
                                        EntitlementValueType.BOOLEAN, 0L, currentUsage, targetAccountId, null, null, null, "DEPENDENCY"
                                );
                                recordAudit(decision, actor != null ? actor.getId() : null);
                                return decision;
                            }
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        Optional<EntitlementDefinitionEntity> defOpt = definitionRepository != null
                ? definitionRepository.findByFeatureCode(normalizedCode)
                : Optional.empty();
        EntitlementValueType valueType = defOpt.map(EntitlementDefinitionEntity::getValueType).orElse(EntitlementValueType.BOOLEAN);
        if (defOpt.isPresent() && Boolean.FALSE.equals(defOpt.get().getIsActive())) {
            EntitlementDecisionDto decision = EntitlementDecisionDto.denied(
                    normalizedCode, featureDisplayName, "FEATURE_DISABLED_BY_PLATFORM",
                    "Feature '" + normalizedCode + "' is currently disabled across the platform.",
                    valueType, 0L, currentUsage, targetAccountId, null, null, null, "PLATFORM"
            );
            recordAudit(decision, actor != null ? actor.getId() : null);
            return decision;
        }

        // 4. Check Active Administrative Overrides (Highest Priority)
        List<EntitlementOverrideEntity> overrides = overrideRepository.findCurrentlyEffectiveByFeature(
                targetAccountId, normalizedCode, EntitlementStatus.ACTIVE, now
        );
        if (overrides.isEmpty() && !rawCode.equals(normalizedCode)) {
            overrides = overrideRepository.findCurrentlyEffectiveByFeature(
                    targetAccountId, rawCode, EntitlementStatus.ACTIVE, now
            );
        }
        for (EntitlementOverrideEntity override : overrides) {
            if (override.isCurrentlyEffective()) {
                EntitlementDecisionDto overrideDecision = evaluateOverride(override, normalizedCode, featureDisplayName, currentUsage, targetAccountId);
                if (overrideDecision != null) {
                    recordAudit(overrideDecision, actor != null ? actor.getId() : null);
                    return overrideDecision;
                }
            }
        }

        // 5. Authoritative Subscription Resolution
        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findActiveByBillingAccountId(targetAccountId);
        if (subOpt.isEmpty() && billingAccountRepository != null) {
            Optional<BillingAccountEntity> accOpt = billingAccountRepository.findById(targetAccountId);
            if (accOpt.isPresent()) {
                if (accOpt.get().getUserId() != null) {
                    subOpt = subscriptionRepository.findByUserIdAndStatus(accOpt.get().getUserId(), SubscriptionStatus.ACTIVE);
                } else if (accOpt.get().getCompanyId() != null) {
                    subOpt = subscriptionRepository.findByCompanyIdAndStatus(accOpt.get().getCompanyId(), SubscriptionStatus.ACTIVE);
                }
            }
        }

        if (subOpt.isEmpty()) {
            // Free Tier / Inactive Subscription evaluation
            EntitlementDecisionDto freeDecision = evaluateFreeTier(normalizedCode, featureDisplayName, valueType, currentUsage, targetAccountId, defOpt);
            recordAudit(freeDecision, actor != null ? actor.getId() : null);
            return freeDecision;
        }

        SubscriptionEntity sub = subOpt.get();
        SubscriptionStatus subStatus = sub.getStatus();
        Long subId = sub.getId();
        Long planVersionId = sub.getPlanVersionId();

        // 6. Subscription Lifecycle State Policy Enforcer
        if (!transitionPolicy.isEntitled(subStatus)) {
            String reason = switch (subStatus) {
                case PAST_DUE -> "SUBSCRIPTION_PAST_DUE";
                case CANCELED -> "SUBSCRIPTION_CANCELED";
                case EXPIRED -> "SUBSCRIPTION_EXPIRED";
                case SUSPENDED -> "SUBSCRIPTION_SUSPENDED";
                case INCOMPLETE -> "SUBSCRIPTION_INCOMPLETE";
                default -> "SUBSCRIPTION_INACTIVE";
            };
            EntitlementDecisionDto decision = EntitlementDecisionDto.denied(
                    normalizedCode, featureDisplayName, reason,
                    "Subscription is in state " + subStatus + "; paid features are restricted.",
                    valueType, 0L, currentUsage, targetAccountId, subId, subStatus, planVersionId, "LIFECYCLE"
            );
            recordAudit(decision, actor != null ? actor.getId() : null);
            return decision;
        }

        String stateNote = subStatus == SubscriptionStatus.IN_GRACE_PERIOD
                ? " (Permitted under payment grace period)"
                : (subStatus == SubscriptionStatus.TRIALING ? " (Permitted under active free trial)" : "");

        // 7a. Dynamic Plan Capability Evaluation (Module 57 Plan Builder row capabilities)
        if (planCapabilityRepository != null && sub.getPlanId() != null) {
            var capOpt = planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(sub.getPlanId(), rawCode);
            if (capOpt.isEmpty() && !rawCode.equals(normalizedCode)) {
                capOpt = planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(sub.getPlanId(), normalizedCode);
            }
            if (capOpt.isPresent()) {
                var cap = capOpt.get();
                if (Boolean.FALSE.equals(cap.getIsIncluded()) || cap.getStatus() != com.hyrrapp.modules.billing.capability.PlanCapabilityStatus.ACTIVE) {
                    EntitlementDecisionDto decision = EntitlementDecisionDto.denied(
                            rawCode, featureDisplayName, "SUBSCRIPTION_FEATURE_DISABLED",
                            "Feature is not included in current subscription plan.",
                            cap.getValueType(), 0L, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN"
                    );
                    recordAudit(decision, actor != null ? actor.getId() : null);
                    return decision;
                }
                if (Boolean.TRUE.equals(cap.getIsUnlimited()) || cap.getValueType() == EntitlementValueType.UNLIMITED) {
                    EntitlementDecisionDto decision = EntitlementDecisionDto.allowed(
                            rawCode, featureDisplayName, "ENTITLED_BY_PLAN",
                            "Unlimited quota included in plan" + stateNote + ".",
                            EntitlementValueType.UNLIMITED, true, -1L, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN"
                    );
                    recordAudit(decision, actor != null ? actor.getId() : null);
                    return decision;
                }
                if (cap.getValueType() == EntitlementValueType.BOOLEAN) {
                    boolean allowed = Boolean.TRUE.equals(cap.getBooleanValue()) || Boolean.TRUE.equals(cap.getIsIncluded());
                    EntitlementDecisionDto decision = allowed
                            ? EntitlementDecisionDto.allowed(
                            rawCode, featureDisplayName, "ENTITLED_BY_PLAN",
                            "Feature is included in your current subscription plan" + stateNote + ".",
                            EntitlementValueType.BOOLEAN, true, null, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN"
                    )
                            : EntitlementDecisionDto.denied(
                            rawCode, featureDisplayName, "PLAN_NOT_INCLUDED",
                            "Feature is not included in your current plan. Upgrade to unlock.",
                            EntitlementValueType.BOOLEAN, 0L, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN"
                    );
                    recordAudit(decision, actor != null ? actor.getId() : null);
                    return decision;
                }
                if (cap.getValueType() == EntitlementValueType.NUMERIC) {
                    long limit = cap.getNumericLimit() != null ? cap.getNumericLimit() : 0L;
                    if (limit != -1L && currentUsage != null && currentUsage >= limit) {
                        EntitlementDecisionDto decision = EntitlementDecisionDto.denied(
                                rawCode, featureDisplayName, "QUOTA_EXCEEDED",
                                "You have reached your limit of " + limit + " for " + featureDisplayName + ". Upgrade plan to expand quota.",
                                EntitlementValueType.NUMERIC, limit, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN"
                        );
                        recordAudit(decision, actor != null ? actor.getId() : null);
                        return decision;
                    }
                    EntitlementDecisionDto decision = EntitlementDecisionDto.allowed(
                            rawCode, featureDisplayName, "ENTITLED_BY_PLAN",
                            "Permitted within plan quota of " + limit + stateNote + ".",
                            EntitlementValueType.NUMERIC, true, limit, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN"
                    );
                    recordAudit(decision, actor != null ? actor.getId() : null);
                    return decision;
                }
            }
        }

        // 7b. Consolidated feature_limits_json snapshot (Module 57 Plan Builder)
        if (planRepository != null && sub.getPlanId() != null) {
            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
            if (planOpt.isPresent()) {
                SubscriptionPlanEntity plan = planOpt.get();
                if (plan.getFeatureLimitsJson() != null && !plan.getFeatureLimitsJson().isBlank()) {
                    try {
                        Map<String, Object> map = objectMapper.readValue(plan.getFeatureLimitsJson(), new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
                        Object val = map.get(rawCode);
                        if (val == null) val = map.get(normalizedCode);
                        if (val != null) {
                            if (val instanceof Boolean b) {
                                EntitlementDecisionDto decision = b
                                        ? EntitlementDecisionDto.allowed(rawCode, featureDisplayName, "ENTITLED_BY_PLAN", "Feature is included in plan" + stateNote + ".", EntitlementValueType.BOOLEAN, true, null, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN")
                                        : EntitlementDecisionDto.denied(rawCode, featureDisplayName, "PLAN_NOT_INCLUDED", "Feature is not included in current plan. Upgrade to unlock.", EntitlementValueType.BOOLEAN, 0L, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN");
                                recordAudit(decision, actor != null ? actor.getId() : null);
                                return decision;
                            }
                            if (val instanceof Map<?,?> m) {
                                Object enabled = m.get("enabled");
                                if (enabled instanceof Boolean b && !b) {
                                    EntitlementDecisionDto decision = EntitlementDecisionDto.denied(rawCode, featureDisplayName, "PLAN_NOT_INCLUDED", "Feature is not included in current plan. Upgrade to unlock.", EntitlementValueType.BOOLEAN, 0L, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN");
                                    recordAudit(decision, actor != null ? actor.getId() : null);
                                    return decision;
                                }
                                Object unl = m.get("isUnlimited");
                                if (Boolean.TRUE.equals(unl)) {
                                    EntitlementDecisionDto decision = EntitlementDecisionDto.allowed(rawCode, featureDisplayName, "ENTITLED_BY_PLAN", "Unlimited quota included in plan" + stateNote + ".", EntitlementValueType.UNLIMITED, true, -1L, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN");
                                    recordAudit(decision, actor != null ? actor.getId() : null);
                                    return decision;
                                }
                                Object lim = m.get("limit");
                                if (lim instanceof Number num) {
                                    long limit = num.longValue();
                                    if (limit != -1L && currentUsage != null && currentUsage >= limit) {
                                        EntitlementDecisionDto decision = EntitlementDecisionDto.denied(rawCode, featureDisplayName, "QUOTA_EXCEEDED", "You have reached your limit of " + limit + " for " + featureDisplayName + ". Upgrade plan to expand quota.", EntitlementValueType.NUMERIC, limit, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN");
                                        recordAudit(decision, actor != null ? actor.getId() : null);
                                        return decision;
                                    }
                                    EntitlementDecisionDto decision = EntitlementDecisionDto.allowed(rawCode, featureDisplayName, "ENTITLED_BY_PLAN", "Permitted within plan quota of " + limit + stateNote + ".", EntitlementValueType.NUMERIC, true, limit, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN");
                                    recordAudit(decision, actor != null ? actor.getId() : null);
                                    return decision;
                                }
                            }
                            if (val instanceof Number num) {
                                long limit = num.longValue();
                                if (limit != -1L && currentUsage != null && currentUsage >= limit) {
                                    EntitlementDecisionDto decision = EntitlementDecisionDto.denied(rawCode, featureDisplayName, "QUOTA_EXCEEDED", "You have reached your limit of " + limit + " for " + featureDisplayName + ". Upgrade plan to expand quota.", EntitlementValueType.NUMERIC, limit, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN");
                                    recordAudit(decision, actor != null ? actor.getId() : null);
                                    return decision;
                                }
                                EntitlementDecisionDto decision = EntitlementDecisionDto.allowed(rawCode, featureDisplayName, "ENTITLED_BY_PLAN", "Permitted within plan quota of " + limit + stateNote + ".", limit == -1L ? EntitlementValueType.UNLIMITED : EntitlementValueType.NUMERIC, true, limit, currentUsage, targetAccountId, subId, subStatus, planVersionId, "PLAN");
                                recordAudit(decision, actor != null ? actor.getId() : null);
                                return decision;
                            }
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        // 7c. Check Provisioned Plan Entitlements (custom legacy table)
        List<SubscriptionEntitlementEntity> entitlements = entitlementRepository.findCurrentlyEffectiveByFeature(
                targetAccountId, normalizedCode, EntitlementStatus.ACTIVE, now
        );

        for (SubscriptionEntitlementEntity ent : entitlements) {
            if (ent.isCurrentlyEffective()) {
                EntitlementDecisionDto planDecision = evaluateProvisionedEntitlement(
                        ent, normalizedCode, featureDisplayName, currentUsage, targetAccountId, subId, subStatus, planVersionId, stateNote
                );
                if (planDecision != null) {
                    recordAudit(planDecision, actor != null ? actor.getId() : null);
                    return planDecision;
                }
            }
        }

        // 8. Plan Tier Fallback Evaluation
        EntitlementDecisionDto fallbackDecision = evaluatePlanFallback(
                sub, normalizedCode, featureDisplayName, valueType, currentUsage, targetAccountId, stateNote
        );
        recordAudit(fallbackDecision, actor != null ? actor.getId() : null);
        return fallbackDecision;
    }

    private EntitlementDecisionDto evaluateOverride(
            EntitlementOverrideEntity override,
            String code,
            String name,
            Long currentUsage,
            Long accountId
    ) {
        if (override.getValueType() == EntitlementValueType.BOOLEAN || override.getBooleanValue() != null) {
            boolean isAllowed = Boolean.TRUE.equals(override.getBooleanValue());
            if (isAllowed) {
                return EntitlementDecisionDto.allowed(
                        code, name, "ACTIVE_OVERRIDE_GRANTED",
                        "Capability granted via active administrative override (Reason: " + override.getReason() + ")",
                        EntitlementValueType.BOOLEAN, true, null, currentUsage, accountId, override.getSubscriptionId(),
                        SubscriptionStatus.ACTIVE, null, "OVERRIDE"
                );
            } else {
                return EntitlementDecisionDto.denied(
                        code, name, "ACTIVE_OVERRIDE_DENIED",
                        "Capability explicitly restricted via administrative override (Reason: " + override.getReason() + ")",
                        EntitlementValueType.BOOLEAN, 0L, currentUsage, accountId, override.getSubscriptionId(),
                        SubscriptionStatus.ACTIVE, null, "OVERRIDE"
                );
            }
        }

        if (override.getValueType() == EntitlementValueType.UNLIMITED || (override.getNumericValue() != null && override.getNumericValue() == -1L)) {
            return EntitlementDecisionDto.allowed(
                    code, name, "ACTIVE_OVERRIDE_GRANTED",
                    "Unlimited quota granted via active administrative override (Reason: " + override.getReason() + ")",
                    EntitlementValueType.UNLIMITED, true, -1L, currentUsage, accountId, override.getSubscriptionId(),
                    SubscriptionStatus.ACTIVE, null, "OVERRIDE"
            );
        }

        if (override.getNumericValue() != null) {
            long limit = override.getNumericValue();
            if (currentUsage != null && currentUsage >= limit) {
                return EntitlementDecisionDto.denied(
                        code, name, "QUOTA_EXCEEDED",
                        "Quota limit of " + limit + " reached under administrative override.",
                        EntitlementValueType.NUMERIC, limit, currentUsage, accountId, override.getSubscriptionId(),
                        SubscriptionStatus.ACTIVE, null, "OVERRIDE"
                );
            }
            return EntitlementDecisionDto.allowed(
                    code, name, "ACTIVE_OVERRIDE_GRANTED",
                    "Permitted within override quota limit of " + limit + " (Reason: " + override.getReason() + ")",
                    EntitlementValueType.NUMERIC, true, limit, currentUsage, accountId, override.getSubscriptionId(),
                    SubscriptionStatus.ACTIVE, null, "OVERRIDE"
            );
        }

        return null;
    }

    private EntitlementDecisionDto evaluateFreeTier(
            String code,
            String name,
            EntitlementValueType valueType,
            Long currentUsage,
            Long accountId,
            Optional<EntitlementDefinitionEntity> defOpt
    ) {
        if (valueType == EntitlementValueType.NUMERIC) {
            long limit = defOpt.map(EntitlementDefinitionEntity::getDefaultNumeric).orElseGet(() -> {
                if ("JOB_POSTINGS".equals(code)) return 5L;
                if ("RECRUITER_SEATS".equals(code)) return 1L;
                if ("RESUME_EXPORTS".equals(code)) return 2L;
                return 0L;
            });

            if (currentUsage != null && currentUsage >= limit) {
                return EntitlementDecisionDto.denied(
                        code, name, "QUOTA_EXCEEDED",
                        "Free tier quota of " + limit + " exceeded. Upgrade your plan to increase quota.",
                        EntitlementValueType.NUMERIC, limit, currentUsage, accountId, null, SubscriptionStatus.EXPIRED, null, "FREE_TIER"
                );
            }

            return EntitlementDecisionDto.allowed(
                    code, name, "FREE_TIER_DEFAULT",
                    "Permitted within free tier limit of " + limit + ".",
                    EntitlementValueType.NUMERIC, true, limit, currentUsage, accountId, null, SubscriptionStatus.EXPIRED, null, "FREE_TIER"
            );
        }

        boolean defaultBool = defOpt.map(d -> Boolean.TRUE.equals(d.getDefaultBoolean())).orElse(false);
        if (defaultBool) {
            return EntitlementDecisionDto.allowed(
                    code, name, "FREE_TIER_DEFAULT",
                    "Feature included in default free tier.",
                    EntitlementValueType.BOOLEAN, true, null, currentUsage, accountId, null, SubscriptionStatus.EXPIRED, null, "FREE_TIER"
            );
        }

        return EntitlementDecisionDto.denied(
                code, name, "PLAN_NOT_INCLUDED",
                "Feature '" + name + "' is not included in the free tier. Upgrade to unlock.",
                EntitlementValueType.BOOLEAN, 0L, currentUsage, accountId, null, SubscriptionStatus.EXPIRED, null, "FREE_TIER"
        );
    }

    private EntitlementDecisionDto evaluateProvisionedEntitlement(
            SubscriptionEntitlementEntity ent,
            String code,
            String name,
            Long currentUsage,
            Long accountId,
            Long subId,
            SubscriptionStatus status,
            Long planVersionId,
            String stateNote
    ) {
        if (ent.getValueType() == EntitlementValueType.BOOLEAN) {
            boolean allowed = Boolean.TRUE.equals(ent.getBooleanValue());
            if (allowed) {
                return EntitlementDecisionDto.allowed(
                        code, name, "ENTITLED_BY_PLAN",
                        "Feature is included in your current subscription plan" + stateNote + ".",
                        EntitlementValueType.BOOLEAN, true, null, currentUsage, accountId, subId, status, planVersionId, "PLAN"
                );
            } else {
                return EntitlementDecisionDto.denied(
                        code, name, "PLAN_NOT_INCLUDED",
                        "Feature is not included in your current plan. Upgrade to unlock.",
                        EntitlementValueType.BOOLEAN, 0L, currentUsage, accountId, subId, status, planVersionId, "PLAN"
                );
            }
        }

        if (ent.getValueType() == EntitlementValueType.UNLIMITED || (ent.getNumericValue() != null && ent.getNumericValue() == -1L)) {
            return EntitlementDecisionDto.allowed(
                    code, name, "ENTITLED_BY_PLAN",
                    "Unlimited quota included in your plan" + stateNote + ".",
                    EntitlementValueType.UNLIMITED, true, -1L, currentUsage, accountId, subId, status, planVersionId, "PLAN"
            );
        }

        if (ent.getNumericValue() != null) {
            long limit = ent.getNumericValue();
            if (currentUsage != null && currentUsage >= limit) {
                return EntitlementDecisionDto.denied(
                        code, name, "QUOTA_EXCEEDED",
                        "You have reached your limit of " + limit + " for " + name + ". Upgrade plan to expand quota.",
                        EntitlementValueType.NUMERIC, limit, currentUsage, accountId, subId, status, planVersionId, "PLAN"
                );
            }
            return EntitlementDecisionDto.allowed(
                    code, name, "ENTITLED_BY_PLAN",
                    "Permitted within plan quota of " + limit + stateNote + ".",
                    EntitlementValueType.NUMERIC, true, limit, currentUsage, accountId, subId, status, planVersionId, "PLAN"
            );
        }

        return null;
    }

    private EntitlementDecisionDto evaluatePlanFallback(
            SubscriptionEntity sub,
            String code,
            String name,
            EntitlementValueType valueType,
            Long currentUsage,
            Long accountId,
            String stateNote
    ) {
        Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
        String planCode = planOpt.map(p -> p.getCode() != null ? p.getCode().toLowerCase() : "").orElse("");
        boolean isEnterprise = planCode.contains("enterprise");
        boolean isPro = planCode.contains("pro") || planCode.contains("business");

        if (valueType == EntitlementValueType.NUMERIC) {
            long limit;
            if (isEnterprise) {
                limit = -1L;
            } else if ("JOB_POSTINGS".equals(code)) {
                limit = isPro ? 50L : 15L;
            } else if ("RECRUITER_SEATS".equals(code)) {
                limit = isPro ? 10L : 3L;
            } else if ("RESUME_EXPORTS".equals(code)) {
                limit = isPro ? 50L : 15L;
            } else {
                limit = 5L;
            }

            if (limit != -1L && currentUsage != null && currentUsage >= limit) {
                return EntitlementDecisionDto.denied(
                        code, name, "QUOTA_EXCEEDED",
                        "Quota limit of " + limit + " reached under " + planCode.toUpperCase() + " plan.",
                        EntitlementValueType.NUMERIC, limit, currentUsage, accountId, sub.getId(), sub.getStatus(), sub.getPlanVersionId(), "PLAN"
                );
            }

            return EntitlementDecisionDto.allowed(
                    code, name, "ENTITLED_BY_PLAN",
                    "Permitted within " + planCode.toUpperCase() + " quota limit of " + (limit == -1L ? "Unlimited" : limit) + stateNote + ".",
                    limit == -1L ? EntitlementValueType.UNLIMITED : EntitlementValueType.NUMERIC,
                    true, limit, currentUsage, accountId, sub.getId(), sub.getStatus(), sub.getPlanVersionId(), "PLAN"
            );
        }

        // Boolean capability fallback
        boolean allowed = false;
        if ("AI_RESUME_INSIGHTS".equals(code) || "UNLIMITED_RECRUITER_MESSAGING".equals(code)
                || "PROFILE_VIEW_INSIGHTS".equals(code)) {
            allowed = isPro || planCode.contains("premium");
        } else if ("CAREER_COACH".equals(code) || "DIRECT_HIRING_MANAGER_INTRO".equals(code)
                || "PRIORITY_APPLICATION".equals(code)) {
            allowed = planCode.contains("premium");
        } else if ("BASIC_APPLICATIONS".equals(code) || "PUBLIC_PROFILE".equals(code)) {
            allowed = true;
        } else if ("CANDIDATE_SEARCH".equals(code)) {
            allowed = planOpt.map(p -> p.getPrice() != null && p.getPrice().compareTo(java.math.BigDecimal.ZERO) > 0).orElse(false);
        } else if ("AI_MATCHING".equals(code) || "ADVANCED_ANALYTICS".equals(code)
                || "CUSTOM_BRANDING".equals(code) || "AUTOMATION_WORKFLOWS".equals(code)
                || "RESUME_PARSING".equals(code)) {
            allowed = isEnterprise || isPro;
        } else if ("API_ACCESS".equals(code) || "DEDICATED_SUPPORT".equals(code)) {
            allowed = isEnterprise;
        }

        if (allowed) {
            return EntitlementDecisionDto.allowed(
                    code, name, "ENTITLED_BY_PLAN",
                    "Feature included in " + planCode.toUpperCase() + " plan" + stateNote + ".",
                    EntitlementValueType.BOOLEAN, true, null, currentUsage, accountId, sub.getId(), sub.getStatus(), sub.getPlanVersionId(), "PLAN"
            );
        } else {
            return EntitlementDecisionDto.denied(
                    code, name, "PLAN_NOT_INCLUDED",
                    "Feature '" + name + "' is not included in " + planCode.toUpperCase() + " plan. Upgrade to unlock.",
                    EntitlementValueType.BOOLEAN, 0L, currentUsage, accountId, sub.getId(), sub.getStatus(), sub.getPlanVersionId(), "PLAN"
            );
        }
    }

    private boolean isCandidateFeature(String code) {
        if (code == null) return false;
        String c = code.trim().toUpperCase();
        return c.equals("AI_RESUME_INSIGHTS") || c.equals("UNLIMITED_RECRUITER_MESSAGING")
                || c.equals("PROFILE_VIEW_INSIGHTS") || c.equals("CAREER_COACH")
                || c.equals("DIRECT_HIRING_MANAGER_INTRO") || c.equals("PRIORITY_APPLICATION")
                || c.equals("BASIC_APPLICATIONS");
    }

    private BillingAccountEntity resolveAndAuthorizeAccount(Long billingAccountId, Long companyId, User actor) {
        return resolveAndAuthorizeAccount(billingAccountId, companyId, actor, null);
    }

    private BillingAccountEntity resolveAndAuthorizeAccount(Long billingAccountId, Long companyId, User actor, String featureCode) {
        if (billingAccountId != null) {
            Optional<BillingAccountEntity> accountOpt = billingAccountRepository.findById(billingAccountId);
            if (accountOpt.isEmpty()) return null;
            BillingAccountEntity account = accountOpt.get();

            if (actor != null) {
                // Platform admin has universal visibility
                if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPER_ADMIN) {
                    return account;
                }
                // Individual account: actor must own it
                if (account.getAccountType() == BillingAccountType.INDIVIDUAL) {
                    if (!Objects.equals(actor.getId(), account.getUserId())) {
                        log.warn("IDOR attempt: User {} attempted to evaluate entitlements for account {}", actor.getId(), billingAccountId);
                        return null;
                    }
                }
                // Company account: actor must be active member of company
                if (account.getAccountType() == BillingAccountType.COMPANY && account.getCompanyId() != null) {
                    boolean isMember = companyMemberRepository.findByCompanyIdAndUserId(account.getCompanyId(), actor.getId())
                            .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                            .isPresent();
                    if (!isMember) {
                        log.warn("IDOR attempt: User {} is not an active member of company {}", actor.getId(), account.getCompanyId());
                        return null;
                    }
                }
            }
            return account;
        }

        if (companyId != null) {
            if (actor != null && actor.getRole() != Role.ADMIN && actor.getRole() != Role.SUPER_ADMIN) {
                boolean isMember = companyMemberRepository.findByCompanyIdAndUserId(companyId, actor.getId())
                        .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                        .isPresent();
                if (!isMember) {
                    log.warn("IDOR attempt: User {} is not an active member of requested company {}", actor.getId(), companyId);
                    return null;
                }
            }
            return billingAccountRepository.findByCompanyIdAndAccountType(companyId, BillingAccountType.COMPANY).orElse(null);
        }

        if (actor != null && actor.getId() != null) {
            // If requested feature is specifically a candidate personal feature, route to individual account
            if (isCandidateFeature(featureCode)) {
                return billingAccountRepository.findByUserIdAndAccountType(actor.getId(), BillingAccountType.INDIVIDUAL).orElse(null);
            }
            // Check if user has an active company membership first
            List<CompanyMember> memberships = companyMemberRepository.findByUserId(actor.getId());
            for (CompanyMember cm : memberships) {
                if (cm.getStatus() == CompanyMemberStatus.ACTIVE && cm.getCompany() != null) {
                    Optional<BillingAccountEntity> compAcct = billingAccountRepository.findByCompanyIdAndAccountType(
                            cm.getCompany().getId(), BillingAccountType.COMPANY
                    );
                    if (compAcct.isPresent()) return compAcct.get();
                }
            }
            // Fallback to individual billing account
            return billingAccountRepository.findByUserIdAndAccountType(actor.getId(), BillingAccountType.INDIVIDUAL).orElse(null);
        }

        return null;
    }

    private void recordAudit(EntitlementDecisionDto decision, Long actorId) {
        if (decision.getBillingAccountId() == null || auditRepository == null) return;
        try {
            EntitlementEvaluationAuditEntity audit = EntitlementEvaluationAuditEntity.builder()
                    .billingAccountId(decision.getBillingAccountId())
                    .subscriptionId(decision.getSubscriptionId())
                    .featureCode(decision.getFeatureCode())
                    .actorId(actorId)
                    .decision(decision.getDecision())
                    .reasonCode(decision.getReasonCode())
                    .effectiveValue(decision.getEffectiveLimit() != null ? String.valueOf(decision.getEffectiveLimit()) : String.valueOf(decision.isAllowed()))
                    .currentUsage(decision.getCurrentUsage())
                    .evaluatedLimit(decision.getEffectiveLimit())
                    .build();
            auditRepository.save(audit);
        } catch (Exception e) {
            log.warn("Failed to write entitlement evaluation audit: {}", e.getMessage());
        }
    }

    private String normalizeCode(String code) {
        if (code == null) return "";
        return code.trim().toUpperCase().replace(" ", "_");
    }

    private String resolveFeatureName(String code) {
        if (definitionRepository == null) return code;
        return definitionRepository.findByFeatureCode(code)
                .map(EntitlementDefinitionEntity::getFeatureName)
                .orElse(code);
    }

    @Override
    @Transactional(readOnly = true)
    public AccountEntitlementsSummaryDto getTenantSummary(Long billingAccountId, Long companyId, Authentication auth) {
        User actor = auth != null ? billingOwnershipGuard.resolvePrincipal(auth) : null;
        BillingAccountEntity account = resolveAndAuthorizeAccount(billingAccountId, companyId, actor);
        if (account == null) {
            return AccountEntitlementsSummaryDto.builder()
                    .billingAccountId(null)
                    .planName("Free / Unassigned")
                    .planCode("FREE")
                    .subscriptionStatus(SubscriptionStatus.EXPIRED)
                    .capabilities(Map.of())
                    .numericLimits(Map.of("JOB_POSTINGS", 5L, "RECRUITER_SEATS", 1L, "RESUME_EXPORTS", 2L))
                    .currentUsage(Map.of("JOB_POSTINGS", 0L, "RECRUITER_SEATS", 1L, "RESUME_EXPORTS", 0L))
                    .entitlements(List.of())
                    .activeOverrides(List.of())
                    .build();
        }
        return getAccountSummary(account.getId());
    }

    @Override
    @Transactional(readOnly = true)
    public AccountEntitlementsSummaryDto getAccountSummary(Long billingAccountId) {
        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findActiveByBillingAccountId(billingAccountId);

        SubscriptionStatus status = SubscriptionStatus.EXPIRED;
        Long subId = null;
        String planName = "Free Tier";
        String planCode = "FREE";
        Long planVersionId = null;
        PlanAudience audience = PlanAudience.INDIVIDUAL_USER;

        if (subOpt.isPresent()) {
            SubscriptionEntity sub = subOpt.get();
            status = sub.getStatus();
            subId = sub.getId();
            audience = sub.getSubscriberType();
            planVersionId = sub.getPlanVersionId();

            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
            if (planOpt.isPresent()) {
                planName = planOpt.get().getName();
                planCode = planOpt.get().getCode();
            }
        }

        LocalDateTime now = LocalDateTime.now();
        List<SubscriptionEntitlementEntity> entitlements = entitlementRepository.findCurrentlyEffective(
                billingAccountId, EntitlementStatus.ACTIVE, now
        );

        List<EntitlementOverrideEntity> overrides = overrideRepository.findCurrentlyEffective(
                billingAccountId, EntitlementStatus.ACTIVE, now
        );

        Map<String, Boolean> capabilities = new LinkedHashMap<>();
        Map<String, Long> numericLimits = new LinkedHashMap<>();

        List<String> featureKeys = audience == PlanAudience.INDIVIDUAL_USER
                ? List.of(
                "BASIC_APPLICATIONS", "PUBLIC_PROFILE", "AI_RESUME_INSIGHTS",
                "UNLIMITED_RECRUITER_MESSAGING", "PROFILE_VIEW_INSIGHTS",
                "CAREER_COACH", "DIRECT_HIRING_MANAGER_INTRO", "PRIORITY_APPLICATION", "RESUME_PARSING"
        )
                : List.of(
                "CANDIDATE_SEARCH", "AI_MATCHING", "ADVANCED_ANALYTICS", "CUSTOM_BRANDING",
                "API_ACCESS", "DEDICATED_SUPPORT", "AUTOMATION_WORKFLOWS", "RESUME_PARSING"
        );

        for (String feat : featureKeys) {
            capabilities.put(feat, hasCapability(billingAccountId, feat));
        }

        if (audience != PlanAudience.INDIVIDUAL_USER) {
            List<String> standardLimits = List.of("JOB_POSTINGS", "RECRUITER_SEATS", "RESUME_EXPORTS");
            for (String lim : standardLimits) {
                numericLimits.put(lim, getNumericLimit(billingAccountId, lim));
            }
        }

        // Available Add-on Credits
        int availableCredits = 0;
        try {
            List<AddonPurchaseEntity> purchases = addonPurchaseRepository.findByAccountIdAndAudienceAndRemainingCreditsGreaterThan(
                    billingAccountId, audience, 0
            );
            availableCredits = purchases.stream().mapToInt(AddonPurchaseEntity::getRemainingCredits).sum();
        } catch (Exception ignored) {}

        return AccountEntitlementsSummaryDto.builder()
                .billingAccountId(billingAccountId)
                .audience(audience)
                .subscriptionId(subId)
                .subscriptionStatus(status)
                .planName(planName)
                .planCode(planCode)
                .planVersionId(planVersionId)
                .capabilities(capabilities)
                .numericLimits(numericLimits)
                .currentUsage(Map.of("JOB_POSTINGS", 0L, "RECRUITER_SEATS", 1L, "RESUME_EXPORTS", 0L))
                .entitlements(entitlements.stream().map(this::mapEntitlementDto).toList())
                .activeOverrides(overrides.stream().map(this::mapOverrideDto).toList())
                .availableAddonCredits(availableCredits)
                .build();
    }

    @Override
    @Transactional
    public EntitlementOverrideDto createOverride(CreateEntitlementOverrideRequest request, String grantedBy) {
        String code = normalizeCode(request.getFeatureCode());
        String name = request.getFeatureName() != null ? request.getFeatureName() : resolveFeatureName(code);

        EntitlementOverrideEntity entity = EntitlementOverrideEntity.builder()
                .billingAccountId(request.getBillingAccountId())
                .subscriptionId(request.getSubscriptionId())
                .featureCode(code)
                .featureName(name)
                .valueType(request.getValueType())
                .booleanValue(request.getBooleanValue())
                .numericValue(request.getNumericValue())
                .reason(request.getReason())
                .grantedBy(grantedBy)
                .effectiveFrom(request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDateTime.now())
                .effectiveTo(request.getEffectiveTo())
                .status(EntitlementStatus.ACTIVE)
                .build();

        EntitlementOverrideEntity saved = overrideRepository.save(entity);
        if (subscriptionCacheService != null) {
            subscriptionCacheService.invalidateEntitlements(saved.getBillingAccountId(), "Created override for " + saved.getFeatureCode(), grantedBy);
        }
        log.info("Created entitlement override {} for account {} (feature: {}, grantedBy: {})",
                saved.getId(), saved.getBillingAccountId(), saved.getFeatureCode(), grantedBy);
        return mapOverrideDto(saved);
    }

    @Override
    @Transactional
    public void revokeOverride(Long overrideId, String actorEmail) {
        EntitlementOverrideEntity override = overrideRepository.findById(overrideId)
                .orElseThrow(() -> new IllegalArgumentException("Override not found: " + overrideId));
        override.setStatus(EntitlementStatus.REVOKED);
        override.setEffectiveTo(LocalDateTime.now());
        overrideRepository.save(override);
        if (subscriptionCacheService != null) {
            subscriptionCacheService.invalidateEntitlements(override.getBillingAccountId(), "Revoked override " + overrideId, actorEmail);
        }
        log.info("Revoked entitlement override {} by {}", overrideId, actorEmail);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionEntitlementDto> getSubscriptionEntitlements(Long subscriptionId) {
        return entitlementRepository.findBySubscriptionId(subscriptionId)
                .stream()
                .map(this::mapEntitlementDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EntitlementOverrideDto> getAccountOverrides(Long billingAccountId) {
        return overrideRepository.findByBillingAccountId(billingAccountId)
                .stream()
                .map(this::mapOverrideDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EntitlementDefinitionDto> getCatalog() {
        return definitionRepository.findAll().stream()
                .sorted(Comparator.comparing(EntitlementDefinitionEntity::getCategory)
                        .thenComparing(EntitlementDefinitionEntity::getFeatureName))
                .map(this::mapDefinitionDto)
                .toList();
    }

    @Override
    @Transactional
    public EntitlementDefinitionDto createOrUpdateDefinition(CreateEntitlementDefinitionRequest request, String actor) {
        String code = normalizeCode(request.getFeatureCode());
        Optional<EntitlementDefinitionEntity> existingOpt = definitionRepository.findByFeatureCode(code);

        EntitlementDefinitionEntity def;
        if (existingOpt.isPresent()) {
            def = existingOpt.get();
            def.setFeatureName(request.getFeatureName());
            def.setDescription(request.getDescription());
            def.setCategory(request.getCategory());
            def.setValueType(request.getValueType());
            def.setDefaultBoolean(request.getDefaultBoolean());
            def.setDefaultNumeric(request.getDefaultNumeric());
            if (request.getIsActive() != null) def.setIsActive(request.getIsActive());
        } else {
            def = EntitlementDefinitionEntity.builder()
                    .featureCode(code)
                    .featureName(request.getFeatureName())
                    .description(request.getDescription())
                    .category(request.getCategory())
                    .valueType(request.getValueType())
                    .defaultBoolean(request.getDefaultBoolean())
                    .defaultNumeric(request.getDefaultNumeric())
                    .isActive(request.getIsActive() != null ? request.getIsActive() : true)
                    .build();
        }

        EntitlementDefinitionEntity saved = definitionRepository.save(def);
        log.info("Entitlement definition '{}' upserted by admin {}", code, actor);
        return mapDefinitionDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EntitlementEvaluationAuditEntity> getEvaluationAudits(Long billingAccountId) {
        if (billingAccountId == null) {
            return auditRepository.findAll();
        }
        return auditRepository.findByBillingAccountIdOrderByCreatedAtDesc(billingAccountId);
    }

    private SubscriptionEntitlementDto mapEntitlementDto(SubscriptionEntitlementEntity e) {
        return SubscriptionEntitlementDto.builder()
                .id(e.getId())
                .subscriptionId(e.getSubscriptionId())
                .billingAccountId(e.getBillingAccountId())
                .planId(e.getPlanId())
                .planVersionId(e.getPlanVersionId())
                .featureCode(e.getFeatureCode())
                .featureName(e.getFeatureName())
                .valueType(e.getValueType())
                .booleanValue(e.getBooleanValue())
                .numericValue(e.getNumericValue())
                .source(e.getSource())
                .effectiveFrom(e.getEffectiveFrom())
                .effectiveTo(e.getEffectiveTo())
                .status(e.getStatus())
                .currentlyEffective(e.isCurrentlyEffective())
                .build();
    }

    private EntitlementOverrideDto mapOverrideDto(EntitlementOverrideEntity o) {
        return EntitlementOverrideDto.builder()
                .id(o.getId())
                .billingAccountId(o.getBillingAccountId())
                .subscriptionId(o.getSubscriptionId())
                .featureCode(o.getFeatureCode())
                .featureName(o.getFeatureName())
                .valueType(o.getValueType())
                .booleanValue(o.getBooleanValue())
                .numericValue(o.getNumericValue())
                .reason(o.getReason())
                .grantedBy(o.getGrantedBy())
                .effectiveFrom(o.getEffectiveFrom())
                .effectiveTo(o.getEffectiveTo())
                .status(o.getStatus())
                .currentlyEffective(o.isCurrentlyEffective())
                .build();
    }

    private EntitlementDefinitionDto mapDefinitionDto(EntitlementDefinitionEntity d) {
        return EntitlementDefinitionDto.builder()
                .id(d.getId())
                .featureCode(d.getFeatureCode())
                .featureName(d.getFeatureName())
                .description(d.getDescription())
                .category(d.getCategory())
                .valueType(d.getValueType())
                .defaultBoolean(d.getDefaultBoolean())
                .defaultNumeric(d.getDefaultNumeric())
                .isActive(d.getIsActive())
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .build();
    }
}
