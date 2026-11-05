package com.hyrrapp.modules.billing.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.capability.PlanCapabilityEntity;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.catalog.FeatureCatalogEntryEntity;
import com.hyrrapp.modules.billing.catalog.FeatureCatalogEntryRepository;
import com.hyrrapp.modules.billing.catalog.FeatureDependencyValidationEngine;
import com.hyrrapp.modules.billing.dto.contract.FeatureEntitlementDetailDto;
import com.hyrrapp.modules.billing.dto.contract.RecruitmentEntitlementEvaluationContractDto;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.RecruitmentEntitlementEvaluationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecruitmentEntitlementEvaluationServiceImpl implements RecruitmentEntitlementEvaluationService {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final PlanCapabilityRepository capabilityRepository;
    private final FeatureCatalogEntryRepository catalogRepository;
    private final FeatureDependencyValidationEngine dependencyEngine;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    private static final String CACHE_PREFIX = "recruitment:entitlements:tenant:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(5);

    private static final List<String> CANONICAL_FEATURES = List.of(
            "APPLICATION_PIPELINE",
            "ADVANCED_SCREENING",
            "INTERVIEW_SCHEDULING",
            "INTERVIEW_EVALUATION_SCORECARDS",
            "HIRING_DECISION_WORKFLOW",
            "OFFER_MANAGEMENT",
            "CANDIDATE_RECRUITER_MESSAGING",
            "RECRUITMENT_ANALYTICS"
    );

    @Override
    @Transactional(readOnly = true)
    public RecruitmentEntitlementEvaluationContractDto evaluateCompanyEntitlements(Long companyId) {
        if (companyId == null) {
            throw new IllegalArgumentException("Company ID must not be null for entitlement evaluation");
        }

        // 1. Check Redis Cache
        String cacheKey = CACHE_PREFIX + companyId;
        if (redisTemplate != null) {
            try {
                String cachedJson = redisTemplate.opsForValue().get(cacheKey);
                if (cachedJson != null) {
                    return objectMapper.readValue(cachedJson, RecruitmentEntitlementEvaluationContractDto.class);
                }
            } catch (Exception e) {
                log.warn("Redis entitlement cache read warning for tenant {}: {}", companyId, e.getMessage());
            }
        }

        // 2. Resolve authoritative subscription from canonical billing
        List<SubscriptionEntity> activeSubs = subscriptionRepository.findActiveSubscriptionsByCompanyId(companyId);
        if (activeSubs == null || activeSubs.isEmpty()) {
            List<SubscriptionEntity> allCandidateSubs = subscriptionRepository.findByCompanyId(companyId);
            if (allCandidateSubs != null && !allCandidateSubs.isEmpty()) {
                activeSubs = allCandidateSubs.stream()
                        .filter(s -> s.getStatus() == SubscriptionStatus.ACTIVE
                                || s.getStatus() == SubscriptionStatus.CANCEL_SCHEDULED
                                || s.getStatus() == SubscriptionStatus.TRIALING
                                || s.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD)
                        .toList();
            }
        }
        SubscriptionEntity activeSub = (activeSubs != null && !activeSubs.isEmpty()) ? activeSubs.get(0) : null;

        String planCode = "FREE";
        int planVersion = 1;
        String status = "NONE";
        boolean isEntitled = false;

        if (activeSub != null) {
            LocalDateTime now = LocalDateTime.now();
            boolean periodValid = false;

            if (activeSub.getStatus() == SubscriptionStatus.ACTIVE || activeSub.getStatus() == SubscriptionStatus.CANCEL_SCHEDULED) {
                LocalDateTime periodEnd = activeSub.getEffectiveCurrentPeriodEnd();
                periodValid = periodEnd == null || periodEnd.isAfter(now);
            } else if (activeSub.getStatus() == SubscriptionStatus.TRIALING) {
                LocalDateTime trialEnd = activeSub.getTrialExpirationDate();
                periodValid = trialEnd == null || trialEnd.isAfter(now);
            } else if (activeSub.getStatus() == SubscriptionStatus.IN_GRACE_PERIOD) {
                LocalDateTime graceEnd = activeSub.getGracePeriodEndDate();
                periodValid = graceEnd == null || graceEnd.isAfter(now);
            }

            if (periodValid) {
                isEntitled = true;
                status = activeSub.getStatus().name();
                if (activeSub.getPlanVersionId() != null) {
                    planVersion = activeSub.getPlanVersionId().intValue();
                }
                SubscriptionPlanEntity subPlan = planRepository.findById(activeSub.getPlanId()).orElse(null);
                if (subPlan != null) {
                    planCode = subPlan.getCode().toUpperCase();
                }
            } else {
                status = "EXPIRED";
                isEntitled = false;
            }
        } else {
            // Check if there is an inactive/cancelled/expired subscription on file for status reporting
            List<SubscriptionEntity> allSubs = subscriptionRepository.findByCompanyId(companyId);
            if (allSubs != null && !allSubs.isEmpty()) {
                List<SubscriptionEntity> mutableSubs = new ArrayList<>(allSubs);
                mutableSubs.sort(Comparator.comparing(SubscriptionEntity::getUpdatedAt, Comparator.nullsLast(Comparator.naturalOrder())).reversed());
                SubscriptionEntity latest = mutableSubs.get(0);
                status = latest.getStatus() != null ? latest.getStatus().name() : "NONE";
            }
        }

        // 3. Evaluate Plan Capabilities
        Map<String, FeatureEntitlementDetailDto> entitlements = new LinkedHashMap<>();

        // If inactive or unentitled, fall back to FREE tier rules
        String effectiveTier = isEntitled ? normalizeTier(planCode) : "FREE";

        // Query capabilities from database for this plan if available
        Map<String, PlanCapabilityEntity> dbCapabilities = new HashMap<>();
        Optional<SubscriptionPlanEntity> planOpt = planRepository.findByCode(planCode.toLowerCase());
        if (planOpt.isEmpty()) {
            planOpt = planRepository.findByCode(planCode);
        }
        if (planOpt.isPresent()) {
            List<PlanCapabilityEntity> caps = capabilityRepository.findByPlanIdAndPlanVersionIdIsNull(planOpt.get().getId());
            for (PlanCapabilityEntity cap : caps) {
                dbCapabilities.put(cap.getFeatureCode(), cap);
            }
        }

        boolean hasDbCaps = !dbCapabilities.isEmpty();
        for (String featKey : CANONICAL_FEATURES) {
            FeatureEntitlementDetailDto detail = buildFeatureDetail(featKey, effectiveTier, isEntitled, dbCapabilities.get(featKey), hasDbCaps);
            entitlements.put(featKey, detail);
        }

        // 4. Enforce dependency rules on evaluated entitlements
        enforceDependencyConstraints(entitlements);

        RecruitmentEntitlementEvaluationContractDto contract = RecruitmentEntitlementEvaluationContractDto.builder()
                .companyId(companyId)
                .planId(effectiveTier)
                .planVersion(planVersion)
                .catalogVersion(1)
                .subscriptionStatus(status)
                .isEntitled(isEntitled)
                .entitlements(entitlements)
                .evaluatedAt(Instant.now())
                .build();

        // 5. Populate Redis Cache
        if (redisTemplate != null) {
            try {
                redisTemplate.opsForValue().set(cacheKey, objectMapper.writeValueAsString(contract), CACHE_TTL);
            } catch (Exception e) {
                log.warn("Redis entitlement cache write warning for tenant {}: {}", companyId, e.getMessage());
            }
        }

        return contract;
    }

    @Override
    public void invalidateTenantCache(Long companyId) {
        if (redisTemplate != null && companyId != null) {
            try {
                redisTemplate.delete(CACHE_PREFIX + companyId);
                log.debug("Invalidated entitlement cache for tenant: {}", companyId);
            } catch (Exception e) {
                log.warn("Failed to invalidate cache for tenant {}: {}", companyId, e.getMessage());
            }
        }
    }

    @Override
    public void invalidateAllCaches() {
        if (redisTemplate != null) {
            try {
                Set<String> keys = redisTemplate.keys(CACHE_PREFIX + "*");
                if (keys != null && !keys.isEmpty()) {
                    redisTemplate.delete(keys);
                    log.info("Invalidated all entitlement cache entries (count={})", keys.size());
                }
            } catch (Exception e) {
                log.warn("Failed to invalidate all entitlement caches: {}", e.getMessage());
            }
        }
    }

    private FeatureEntitlementDetailDto buildFeatureDetail(String featureKey, String tier, boolean isEntitled, PlanCapabilityEntity dbCap, boolean hasDbCapabilities) {
        // If DB capability explicitly overrides
        if (dbCap != null && Boolean.TRUE.equals(dbCap.getIsIncluded())) {
            boolean enabled = isEntitled && Boolean.TRUE.equals(dbCap.getBooleanValue());
            return FeatureEntitlementDetailDto.builder()
                    .enabled(enabled)
                    .type(dbCap.getValueType() != null ? dbCap.getValueType().name() : "BOOLEAN")
                    .numericLimit(dbCap.getNumericLimit())
                    .isUnlimited(dbCap.getIsUnlimited())
                    .configJson(dbCap.getConfigJson())
                    .build();
        }

        // If the plan has explicit capabilities configured in database and this feature is not included
        if (hasDbCapabilities) {
            if ("APPLICATION_PIPELINE".equals(featureKey)) {
                return FeatureEntitlementDetailDto.builder()
                        .enabled(true)
                        .type("BOOLEAN")
                        .build();
            }
            return FeatureEntitlementDetailDto.builder()
                    .enabled(false)
                    .type("BOOLEAN")
                    .build();
        }

        // Tier Defaults
        switch (featureKey) {
            case "APPLICATION_PIPELINE":
                return FeatureEntitlementDetailDto.builder()
                        .enabled(true) // Fundamental baseline across all tiers
                        .type("BOOLEAN")
                        .build();

            case "ADVANCED_SCREENING":
                boolean screening = "PREMIUM".equals(tier) || "PRO".equals(tier) || "ENTERPRISE".equals(tier);
                return FeatureEntitlementDetailDto.builder()
                        .enabled(isEntitled && screening)
                        .type("BOOLEAN")
                        .build();

            case "INTERVIEW_SCHEDULING":
                boolean scheduling = "PREMIUM".equals(tier) || "PRO".equals(tier) || "ENTERPRISE".equals(tier);
                return FeatureEntitlementDetailDto.builder()
                        .enabled(isEntitled && scheduling)
                        .type("BOOLEAN")
                        .build();

            case "INTERVIEW_EVALUATION_SCORECARDS":
                boolean scorecards = "PREMIUM".equals(tier) || "PRO".equals(tier) || "ENTERPRISE".equals(tier);
                return FeatureEntitlementDetailDto.builder()
                        .enabled(isEntitled && scorecards)
                        .type("BOOLEAN")
                        .build();

            case "HIRING_DECISION_WORKFLOW":
                boolean hiring = "PRO".equals(tier) || "ENTERPRISE".equals(tier);
                return FeatureEntitlementDetailDto.builder()
                        .enabled(isEntitled && hiring)
                        .type("BOOLEAN")
                        .build();

            case "OFFER_MANAGEMENT":
                boolean offers = "PRO".equals(tier) || "ENTERPRISE".equals(tier);
                return FeatureEntitlementDetailDto.builder()
                        .enabled(isEntitled && offers)
                        .type("BOOLEAN")
                        .build();

            case "CANDIDATE_RECRUITER_MESSAGING":
                long limit = "FREE".equals(tier) ? 10L : ("PREMIUM".equals(tier) ? 50L : 500L);
                boolean unl = "PRO".equals(tier) || "ENTERPRISE".equals(tier);
                return FeatureEntitlementDetailDto.builder()
                        .enabled(true)
                        .type("NUMERIC_LIMIT")
                        .numericLimit(limit)
                        .isUnlimited(unl)
                        .build();

            case "RECRUITMENT_ANALYTICS":
                boolean analytics = "PREMIUM".equals(tier) || "PRO".equals(tier) || "ENTERPRISE".equals(tier);
                return FeatureEntitlementDetailDto.builder()
                        .enabled(isEntitled && analytics)
                        .type("BOOLEAN")
                        .build();

            default:
                return FeatureEntitlementDetailDto.builder()
                        .enabled(false)
                        .type("BOOLEAN")
                        .build();
        }
    }

    private void enforceDependencyConstraints(Map<String, FeatureEntitlementDetailDto> entitlements) {
        // If APPLICATION_PIPELINE is disabled, all downstream features must be disabled
        if (!isFeatureEnabled(entitlements, "APPLICATION_PIPELINE")) {
            disableFeature(entitlements, "ADVANCED_SCREENING");
            disableFeature(entitlements, "INTERVIEW_SCHEDULING");
            disableFeature(entitlements, "INTERVIEW_EVALUATION_SCORECARDS");
            disableFeature(entitlements, "HIRING_DECISION_WORKFLOW");
            disableFeature(entitlements, "OFFER_MANAGEMENT");
            disableFeature(entitlements, "RECRUITMENT_ANALYTICS");
        }

        // If INTERVIEW_SCHEDULING is disabled, scorecards are disabled
        if (!isFeatureEnabled(entitlements, "INTERVIEW_SCHEDULING")) {
            disableFeature(entitlements, "INTERVIEW_EVALUATION_SCORECARDS");
            disableFeature(entitlements, "HIRING_DECISION_WORKFLOW");
            disableFeature(entitlements, "OFFER_MANAGEMENT");
        }

        // If INTERVIEW_EVALUATION_SCORECARDS is disabled, hiring decisions are disabled
        if (!isFeatureEnabled(entitlements, "INTERVIEW_EVALUATION_SCORECARDS")) {
            disableFeature(entitlements, "HIRING_DECISION_WORKFLOW");
            disableFeature(entitlements, "OFFER_MANAGEMENT");
        }

        // If HIRING_DECISION_WORKFLOW is disabled, offer management is disabled
        if (!isFeatureEnabled(entitlements, "HIRING_DECISION_WORKFLOW")) {
            disableFeature(entitlements, "OFFER_MANAGEMENT");
        }
    }

    private boolean isFeatureEnabled(Map<String, FeatureEntitlementDetailDto> map, String key) {
        FeatureEntitlementDetailDto detail = map.get(key);
        return detail != null && detail.isEnabled();
    }

    private void disableFeature(Map<String, FeatureEntitlementDetailDto> map, String key) {
        FeatureEntitlementDetailDto detail = map.get(key);
        if (detail != null) {
            detail.setEnabled(false);
        }
    }

    private String normalizeTier(String planCode) {
        if (planCode == null) return "FREE";
        String upper = planCode.toUpperCase();
        if (upper.contains("ENTERPRISE")) return "ENTERPRISE";
        if (upper.contains("PRO")) return "PRO";
        if (upper.contains("PREMIUM")) return "PREMIUM";
        return "FREE";
    }
}
