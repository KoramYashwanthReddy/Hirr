package com.hyrrapp.modules.billing.entitlement;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.billing.capability.PlanCapabilityEntity;
import com.hyrrapp.modules.billing.capability.PlanCapabilityRepository;
import com.hyrrapp.modules.billing.capability.PlanCapabilityStatus;
import com.hyrrapp.modules.billing.dto.EntitlementReconciliationReportDto;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.repository.PlanVersionRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
public class EntitlementProvisioningServiceImpl implements EntitlementProvisioningService {

    private final SubscriptionEntitlementRepository entitlementRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final PlanVersionRepository planVersionRepository;
    private final PlanCapabilityRepository planCapabilityRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.cache.SubscriptionCacheService subscriptionCacheService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.service.RecruitmentEntitlementEvaluationService recruitmentEntitlementEvaluationService;

    public void setSubscriptionCacheService(com.hyrrapp.modules.billing.cache.SubscriptionCacheService subscriptionCacheService) {
        this.subscriptionCacheService = subscriptionCacheService;
    }

    public void setRecruitmentEntitlementEvaluationService(com.hyrrapp.modules.billing.service.RecruitmentEntitlementEvaluationService service) {
        this.recruitmentEntitlementEvaluationService = service;
    }

    private void invalidateEntitlementCache(SubscriptionEntity subscription, String reason, String actor) {
        if (subscriptionCacheService != null && subscription != null && subscription.getBillingAccountId() != null) {
            subscriptionCacheService.invalidateEntitlements(subscription.getBillingAccountId(), reason, actor != null ? actor : "system");
        }
        if (recruitmentEntitlementEvaluationService != null && subscription != null && subscription.getCompanyId() != null) {
            recruitmentEntitlementEvaluationService.invalidateTenantCache(subscription.getCompanyId());
        }
    }

    @org.springframework.beans.factory.annotation.Autowired
    public EntitlementProvisioningServiceImpl(
            SubscriptionEntitlementRepository entitlementRepository,
            SubscriptionRepository subscriptionRepository,
            SubscriptionPlanRepository planRepository,
            PlanVersionRepository planVersionRepository,
            @org.springframework.beans.factory.annotation.Autowired(required = false) PlanCapabilityRepository planCapabilityRepository
    ) {
        this.entitlementRepository = entitlementRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.planVersionRepository = planVersionRepository;
        this.planCapabilityRepository = planCapabilityRepository;
    }

    public EntitlementProvisioningServiceImpl(
            SubscriptionEntitlementRepository entitlementRepository,
            SubscriptionRepository subscriptionRepository,
            SubscriptionPlanRepository planRepository,
            PlanVersionRepository planVersionRepository
    ) {
        this(entitlementRepository, subscriptionRepository, planRepository, planVersionRepository, null);
    }

    @Override
    @Transactional
    public List<SubscriptionEntitlementEntity> provisionForSubscription(SubscriptionEntity subscription, String operationRef) {
        if (subscription == null) {
            throw new IllegalArgumentException("Subscription cannot be null for entitlement provisioning");
        }

        Long planId = subscription.getPlanId();
        SubscriptionPlanEntity plan = planRepository.findById(planId)
                .orElseThrow(() -> new IllegalStateException("Plan not found for id: " + planId));

        PlanVersionEntity version = null;
        if (subscription.getPlanVersionId() != null) {
            version = planVersionRepository.findById(subscription.getPlanVersionId()).orElse(null);
        }

        // 1. Derive Capabilities & Limits
        Map<String, FeatureEntitlementSpec> specs = deriveEntitlementSpecs(plan, version);

        LocalDateTime effectiveFrom = subscription.getStartDate() != null ? subscription.getStartDate() : LocalDateTime.now();
        LocalDateTime effectiveTo = subscription.getRenewalDate() != null
                ? subscription.getRenewalDate()
                : (subscription.getNextBillingDate() != null ? subscription.getNextBillingDate() : null);

        List<SubscriptionEntitlementEntity> results = new ArrayList<>();

        // 2. Upsert each specification idempotently
        for (FeatureEntitlementSpec spec : specs.values()) {
            Optional<SubscriptionEntitlementEntity> existingOpt = entitlementRepository
                    .findBySubscriptionIdAndFeatureCodeAndSource(subscription.getId(), spec.featureCode(), EntitlementSource.PLAN);

            SubscriptionEntitlementEntity entity;
            if (existingOpt.isPresent()) {
                entity = existingOpt.get();
                entity.setPlanId(plan.getId());
                entity.setPlanVersionId(version != null ? version.getId() : null);
                entity.setFeatureName(spec.featureName());
                entity.setValueType(spec.valueType());
                entity.setBooleanValue(spec.booleanValue());
                entity.setNumericValue(spec.numericValue());
                entity.setEffectiveFrom(effectiveFrom);
                entity.setEffectiveTo(effectiveTo);
                entity.setStatus(EntitlementStatus.ACTIVE);
                entity.setProvisionedOperationRef(operationRef);
            } else {
                entity = SubscriptionEntitlementEntity.builder()
                        .subscriptionId(subscription.getId())
                        .billingAccountId(subscription.getBillingAccountId())
                        .planId(plan.getId())
                        .planVersionId(version != null ? version.getId() : null)
                        .featureCode(spec.featureCode())
                        .featureName(spec.featureName())
                        .valueType(spec.valueType())
                        .booleanValue(spec.booleanValue())
                        .numericValue(spec.numericValue())
                        .source(EntitlementSource.PLAN)
                        .effectiveFrom(effectiveFrom)
                        .effectiveTo(effectiveTo)
                        .status(EntitlementStatus.ACTIVE)
                        .provisionedOperationRef(operationRef)
                        .build();
            }

            results.add(entitlementRepository.save(entity));
        }

        log.info("Provisioned {} entitlements for subscription {} (plan: {}, version: {})",
                results.size(), subscription.getId(), plan.getCode(), version != null ? version.getVersionNumber() : "N/A");

        invalidateEntitlementCache(subscription, "Provisioned entitlements (" + operationRef + ")", "provisioning-engine");

        return results;
    }

    @Override
    @Transactional
    public void onSubscriptionActivated(SubscriptionEntity subscription, String operationRef) {
        log.info("Handling subscription activated hook for subId: {}", subscription.getId());
        provisionForSubscription(subscription, operationRef);
        invalidateEntitlementCache(subscription, "Subscription activated", "lifecycle-hook");
    }

    @Override
    @Transactional
    public void onSubscriptionRenewed(SubscriptionEntity subscription, LocalDateTime newPeriodEnd, String operationRef) {
        log.info("Handling subscription renewal hook for subId: {}, extending period to: {}", subscription.getId(), newPeriodEnd);
        List<SubscriptionEntitlementEntity> active = entitlementRepository.findBySubscriptionIdAndStatus(
                subscription.getId(), EntitlementStatus.ACTIVE
        );

        for (SubscriptionEntitlementEntity ent : active) {
            ent.setEffectiveTo(newPeriodEnd);
            ent.setProvisionedOperationRef(operationRef);
            entitlementRepository.save(ent);
        }
        invalidateEntitlementCache(subscription, "Subscription renewed until " + newPeriodEnd, "lifecycle-hook");
    }

    @Override
    @Transactional
    public void onSubscriptionUpgradedOrDowngraded(SubscriptionEntity subscription, Long newPlanId, Long newPlanVersionId, String operationRef) {
        log.info("Handling plan change hook for subId: {}, newPlanId: {}, newPlanVersionId: {}",
                subscription.getId(), newPlanId, newPlanVersionId);
        subscription.setPlanId(newPlanId);
        subscription.setPlanVersionId(newPlanVersionId);
        provisionForSubscription(subscription, operationRef);
        invalidateEntitlementCache(subscription, "Subscription upgraded/downgraded to plan " + newPlanId, "lifecycle-hook");
    }

    @Override
    @Transactional
    public void onSubscriptionCancelled(SubscriptionEntity subscription, boolean immediate) {
        log.info("Handling subscription cancellation hook for subId: {}, immediate: {}", subscription.getId(), immediate);
        List<SubscriptionEntitlementEntity> list = entitlementRepository.findBySubscriptionIdAndStatus(
                subscription.getId(), EntitlementStatus.ACTIVE
        );

        if (immediate) {
            // Immediate: revoke access right away
            for (SubscriptionEntitlementEntity ent : list) {
                ent.setStatus(EntitlementStatus.REVOKED);
                ent.setEffectiveTo(LocalDateTime.now());
                entitlementRepository.save(ent);
            }
        } else {
            // Scheduled: preserve until effectiveTo (end of paid period)
            log.info("Subscription {} cancelled at period end. Entitlements remain active until {}",
                    subscription.getId(), subscription.getRenewalDate());
        }
        invalidateEntitlementCache(subscription, "Subscription cancelled (immediate=" + immediate + ")", "lifecycle-hook");
    }

    @Override
    @Transactional
    public void onSubscriptionExpired(SubscriptionEntity subscription) {
        log.info("Handling subscription expiration hook for subId: {}", subscription.getId());
        List<SubscriptionEntitlementEntity> list = entitlementRepository.findBySubscriptionIdAndStatus(
                subscription.getId(), EntitlementStatus.ACTIVE
        );

        for (SubscriptionEntitlementEntity ent : list) {
            ent.setStatus(EntitlementStatus.EXPIRED);
            ent.setEffectiveTo(LocalDateTime.now());
            entitlementRepository.save(ent);
        }
        invalidateEntitlementCache(subscription, "Subscription expired", "lifecycle-hook");
    }

    @Override
    @Transactional
    public EntitlementReconciliationReportDto reconcileAllActiveSubscriptions() {
        List<SubscriptionEntity> activeSubs = subscriptionRepository.findByStatus(SubscriptionStatus.ACTIVE);
        int scanned = activeSubs.size();
        int discrepancies = 0;
        int repaired = 0;
        List<String> details = new ArrayList<>();

        for (SubscriptionEntity sub : activeSubs) {
            List<SubscriptionEntitlementEntity> current = entitlementRepository.findBySubscriptionIdAndStatus(
                    sub.getId(), EntitlementStatus.ACTIVE
            );

            if (current.isEmpty()) {
                discrepancies++;
                List<SubscriptionEntitlementEntity> provisioned = provisionForSubscription(sub, "RECONCILIATION_SWEEP");
                repaired += provisioned.size();
                details.add("Subscription " + sub.getId() + " had 0 active entitlements. Re-provisioned " + provisioned.size() + " items.");
            }
        }

        return EntitlementReconciliationReportDto.builder()
                .totalSubscriptionsScanned(scanned)
                .subscriptionsWithDiscrepancies(discrepancies)
                .entitlementsRepaired(repaired)
                .details(details)
                .build();
    }

    @Override
    @Transactional
    public List<SubscriptionEntitlementEntity> reconcileSubscription(Long subscriptionId) {
        SubscriptionEntity sub = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));
        return provisionForSubscription(sub, "MANUAL_RECONCILIATION");
    }

    // =========================================================================
    // Internal Helper Methods
    // =========================================================================

    private record FeatureEntitlementSpec(
            String featureCode,
            String featureName,
            EntitlementValueType valueType,
            Boolean booleanValue,
            Long numericValue
    ) {}

    private Map<String, FeatureEntitlementSpec> deriveEntitlementSpecs(SubscriptionPlanEntity plan, PlanVersionEntity version) {
        Map<String, FeatureEntitlementSpec> specs = new LinkedHashMap<>();

        // 1. Parse JSON Limits
        String limitsJson = version != null && version.getFeatureLimitsJson() != null && !version.getFeatureLimitsJson().isBlank()
                ? version.getFeatureLimitsJson()
                : plan.getFeatureLimitsJson();

        Map<String, Object> limitsMap = parseJsonMap(limitsJson);

        // 2. Parse JSON Features
        String featuresJson = version != null && version.getFeaturesJson() != null && !version.getFeaturesJson().isBlank()
                ? version.getFeaturesJson()
                : plan.getFeaturesJson();

        List<String> featuresList = parseJsonList(featuresJson);

        String planCode = plan.getCode() != null ? plan.getCode().toLowerCase() : "";
        String planName = plan.getName() != null ? plan.getName().toLowerCase() : "";
        boolean isEnterprise = planCode.contains("enterprise") || planName.contains("enterprise");
        boolean isProOrBusiness = planCode.contains("pro") || planName.contains("pro")
                || planCode.contains("business") || planName.contains("business");
        boolean isPaid = plan.getPrice() != null && plan.getPrice().compareTo(BigDecimal.ZERO) > 0;

        if (plan.getAudience() == PlanAudience.INDIVIDUAL_USER) {
            boolean isCandidatePro = isPaid && (planCode.contains("pro") || planName.contains("pro") || planCode.contains("premium") || planName.contains("premium"));
            boolean isCandidatePremium = isPaid && (planCode.contains("premium") || planName.contains("premium"));

            specs.put("BASIC_APPLICATIONS", new FeatureEntitlementSpec(
                    "BASIC_APPLICATIONS", "Standard Job Applications", EntitlementValueType.BOOLEAN, true, null
            ));
            specs.put("PUBLIC_PROFILE", new FeatureEntitlementSpec(
                    "PUBLIC_PROFILE", "Public Searchable Profile", EntitlementValueType.BOOLEAN, true, null
            ));
            specs.put("AI_RESUME_INSIGHTS", new FeatureEntitlementSpec(
                    "AI_RESUME_INSIGHTS", "AI Resume Optimization & Keyword Insights", EntitlementValueType.BOOLEAN, isCandidatePro, null
            ));
            specs.put("UNLIMITED_RECRUITER_MESSAGING", new FeatureEntitlementSpec(
                    "UNLIMITED_RECRUITER_MESSAGING", "Direct InMail & Recruiter Messaging", EntitlementValueType.BOOLEAN, isCandidatePro, null
            ));
            specs.put("PROFILE_VIEW_INSIGHTS", new FeatureEntitlementSpec(
                    "PROFILE_VIEW_INSIGHTS", "Who Viewed My Profile Analytics", EntitlementValueType.BOOLEAN, isCandidatePro, null
            ));
            specs.put("RESUME_PARSING", new FeatureEntitlementSpec(
                    "RESUME_PARSING", "Automated Resume Parsing & Auto-fill", EntitlementValueType.BOOLEAN, isCandidatePro, null
            ));
            specs.put("PROFILE_ANALYTICS_BASIC", new FeatureEntitlementSpec(
                    "PROFILE_ANALYTICS_BASIC", "Basic Profile Health & Completeness Analytics", EntitlementValueType.BOOLEAN, true, null
            ));
            specs.put("PROFILE_OPTIMIZATION_BASIC", new FeatureEntitlementSpec(
                    "PROFILE_OPTIMIZATION_BASIC", "Basic Profile Optimization Recommendations", EntitlementValueType.BOOLEAN, true, null
            ));
            specs.put("PROFILE_MANAGEMENT", new FeatureEntitlementSpec(
                    "PROFILE_MANAGEMENT", "Profile Creation & Editing", EntitlementValueType.BOOLEAN, true, null
            ));
            specs.put("PROFILE_ANALYTICS_ADVANCED", new FeatureEntitlementSpec(
                    "PROFILE_ANALYTICS_ADVANCED", "Advanced Recruiter Interaction & Cohort Percentile Analytics", EntitlementValueType.BOOLEAN, isCandidatePremium, null
            ));
            specs.put("PROFILE_OPTIMIZATION_ADVANCED", new FeatureEntitlementSpec(
                    "PROFILE_OPTIMIZATION_ADVANCED", "AI Section Rewriter & Competitive Benchmark", EntitlementValueType.BOOLEAN, isCandidatePremium, null
            ));
            specs.put("PROFILE_INSIGHTS_EXTENDED", new FeatureEntitlementSpec(
                    "PROFILE_INSIGHTS_EXTENDED", "Extended Recruiter Search Query Match Distribution", EntitlementValueType.BOOLEAN, isCandidatePremium, null
            ));
            specs.put("FEATURED_PROFILE_BADGE", new FeatureEntitlementSpec(
                    "FEATURED_PROFILE_BADGE", "Featured Talent Profile Badge", EntitlementValueType.BOOLEAN, isCandidatePremium, null
            ));
            specs.put("CAREER_COACH", new FeatureEntitlementSpec(
                    "CAREER_COACH", "1-on-1 Dedicated Career Coaching Consultation", EntitlementValueType.BOOLEAN, isCandidatePremium, null
            ));
            specs.put("DIRECT_HIRING_MANAGER_INTRO", new FeatureEntitlementSpec(
                    "DIRECT_HIRING_MANAGER_INTRO", "Direct Hiring Manager Warm Introductions", EntitlementValueType.BOOLEAN, isCandidatePremium, null
            ));
            specs.put("PRIORITY_APPLICATION", new FeatureEntitlementSpec(
                    "PRIORITY_APPLICATION", "Top of Recruiter Applicant Inbox Placement", EntitlementValueType.BOOLEAN, isCandidatePremium, null
            ));
        } else {
            // A. Numeric Limits
            // Job Postings
            Object jobVal = limitsMap.getOrDefault("jobPostings", limitsMap.get("jobs"));
            specs.put("JOB_POSTINGS", resolveNumericOrUnlimitedSpec("JOB_POSTINGS", "Active Job Postings", jobVal, isEnterprise, isProOrBusiness ? 50L : (isPaid ? 15L : 5L)));

            // Recruiter Seats
            Object seatVal = limitsMap.getOrDefault("recruiterSeats", limitsMap.get("seats"));
            specs.put("RECRUITER_SEATS", resolveNumericOrUnlimitedSpec("RECRUITER_SEATS", "Recruiter Seats", seatVal, isEnterprise, isProOrBusiness ? 10L : (isPaid ? 3L : 1L)));

            // Resume Exports
            Object exportVal = limitsMap.getOrDefault("resumeExports", limitsMap.get("exports"));
            specs.put("RESUME_EXPORTS", resolveNumericOrUnlimitedSpec("RESUME_EXPORTS", "Resume Downloads/Exports", exportVal, isEnterprise, isProOrBusiness ? 50L : (isPaid ? 15L : 2L)));

            // B. Boolean Capabilities
            specs.put("CANDIDATE_SEARCH", new FeatureEntitlementSpec(
                    "CANDIDATE_SEARCH", "Full Candidate Database Search", EntitlementValueType.BOOLEAN, isPaid, null
            ));

            specs.put("AI_MATCHING", new FeatureEntitlementSpec(
                    "AI_MATCHING", "AI-Powered Candidate Match Scoring", EntitlementValueType.BOOLEAN, isEnterprise || isProOrBusiness, null
            ));

            specs.put("ADVANCED_ANALYTICS", new FeatureEntitlementSpec(
                    "ADVANCED_ANALYTICS", "Advanced Recruitment & Hiring Analytics", EntitlementValueType.BOOLEAN, isEnterprise || isProOrBusiness, null
            ));

            specs.put("COMPANY_ANALYTICS_ADVANCED", new FeatureEntitlementSpec(
                    "COMPANY_ANALYTICS_ADVANCED", "Organization-Wide Talent Pipeline Analytics", EntitlementValueType.BOOLEAN, isEnterprise || isProOrBusiness, null
            ));

            specs.put("RECRUITER_DISCOVERY_ADVANCED", new FeatureEntitlementSpec(
                    "RECRUITER_DISCOVERY_ADVANCED", "Predictive Talent Availability & Market Insights", EntitlementValueType.BOOLEAN, isEnterprise || isProOrBusiness, null
            ));

            specs.put("WORKSPACE_FEATURES_ADVANCED", new FeatureEntitlementSpec(
                    "WORKSPACE_FEATURES_ADVANCED", "Collaborative Requisition Workflows", EntitlementValueType.BOOLEAN, isEnterprise || isProOrBusiness, null
            ));

            specs.put("BULK_MESSAGING", new FeatureEntitlementSpec(
                    "BULK_MESSAGING", "Bulk Candidate Outreach", EntitlementValueType.BOOLEAN, isEnterprise || isProOrBusiness, null
            ));

            specs.put("CUSTOM_BRANDING", new FeatureEntitlementSpec(
                    "CUSTOM_BRANDING", "Custom Career Page & Email Branding", EntitlementValueType.BOOLEAN, isEnterprise || isProOrBusiness, null
            ));

            specs.put("API_ACCESS", new FeatureEntitlementSpec(
                    "API_ACCESS", "Public REST API & Webhook Integrations", EntitlementValueType.BOOLEAN, isEnterprise, null
            ));

            specs.put("DEDICATED_SUPPORT", new FeatureEntitlementSpec(
                    "DEDICATED_SUPPORT", "24/7 Priority SLA & Dedicated Account Manager", EntitlementValueType.BOOLEAN, isEnterprise, null
            ));

            specs.put("AUTOMATION_WORKFLOWS", new FeatureEntitlementSpec(
                    "AUTOMATION_WORKFLOWS", "Workflow Automation Rules", EntitlementValueType.BOOLEAN, isEnterprise || isProOrBusiness, null
            ));

            specs.put("RESUME_PARSING", new FeatureEntitlementSpec(
                    "RESUME_PARSING", "Automated Resume Parsing", EntitlementValueType.BOOLEAN, isEnterprise || isProOrBusiness, null
            ));

            specs.put("INTERVIEW_EVALUATION", new FeatureEntitlementSpec(
                    "INTERVIEW_EVALUATION", "Interview Scorecards & Feedback Submission", EntitlementValueType.BOOLEAN, true, null
            ));
        }

        // C. Include any explicit custom or enabled features in featuresJson
        for (String f : featuresList) {
            String code = f.trim().toUpperCase().replace(" ", "_");
            FeatureEntitlementSpec existing = specs.get(code);
            if (existing != null) {
                specs.put(code, new FeatureEntitlementSpec(
                        existing.featureCode(),
                        existing.featureName(),
                        existing.valueType(),
                        true,
                        existing.numericValue()
                ));
            } else {
                specs.put(code, new FeatureEntitlementSpec(code, f, EntitlementValueType.BOOLEAN, true, null));
            }
        }

        // D. Overlay explicit PlanCapabilityEntity mappings from Module 27
        if (version != null && planCapabilityRepository != null) {
            List<PlanCapabilityEntity> capabilities = planCapabilityRepository.findByPlanVersionId(version.getId());
            for (PlanCapabilityEntity cap : capabilities) {
                if (Boolean.FALSE.equals(cap.getIsIncluded())
                        || cap.getStatus() == PlanCapabilityStatus.RETIRED
                        || cap.getStatus() == PlanCapabilityStatus.DISABLED) {
                    specs.remove(cap.getFeatureCode());
                } else {
                    specs.put(cap.getFeatureCode(), new FeatureEntitlementSpec(
                            cap.getFeatureCode(),
                            cap.getFeatureName() != null ? cap.getFeatureName() : cap.getFeatureCode(),
                            cap.getValueType(),
                            cap.getIsIncluded() != null ? cap.getIsIncluded() : true,
                            cap.getNumericLimit()
                    ));
                }
            }
        }

        return specs;
    }

    private FeatureEntitlementSpec resolveNumericOrUnlimitedSpec(
            String code, String name, Object configuredVal, boolean isEnterpriseDefault, long defaultLimit
    ) {
        if (configuredVal != null) {
            String str = String.valueOf(configuredVal).trim();
            if ("unlimited".equalsIgnoreCase(str) || "-1".equals(str)) {
                return new FeatureEntitlementSpec(code, name, EntitlementValueType.UNLIMITED, true, -1L);
            }
            try {
                long num = Long.parseLong(str);
                return new FeatureEntitlementSpec(code, name, EntitlementValueType.NUMERIC, true, num);
            } catch (NumberFormatException ignored) {}
        }

        if (isEnterpriseDefault) {
            return new FeatureEntitlementSpec(code, name, EntitlementValueType.UNLIMITED, true, -1L);
        }

        return new FeatureEntitlementSpec(code, name, EntitlementValueType.NUMERIC, true, defaultLimit);
    }

    private Map<String, Object> parseJsonMap(String json) {
        if (json == null || json.isBlank()) return Collections.emptyMap();
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("Failed to parse limits JSON: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    private List<String> parseJsonList(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
