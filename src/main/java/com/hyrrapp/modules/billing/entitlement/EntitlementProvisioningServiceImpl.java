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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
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
    private TransactionTemplate reconciliationTransactionTemplate;
    @Value("${hyrrapp.billing.entitlements.reconciliation-batch-size:200}")
    private int reconciliationBatchSize = 200;

    @Autowired
    public void configureReconciliationTransactions(PlatformTransactionManager transactionManager) {
        this.reconciliationTransactionTemplate = new TransactionTemplate(transactionManager);
        this.reconciliationTransactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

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
        invalidateEntitlementCache(subscription, reason, actor, Collections.emptySet());
    }

    private void invalidateEntitlementCache(SubscriptionEntity subscription, String reason, String actor,
                                             Set<Long> additionalAccountIds) {
        Set<Long> accountIds = new HashSet<>(additionalAccountIds);
        if (subscription != null && subscription.getBillingAccountId() != null) {
            accountIds.add(subscription.getBillingAccountId());
        }
        Long companyId = subscription != null ? subscription.getCompanyId() : null;
        String effectiveActor = actor != null ? actor : "system";
        Runnable invalidation = () -> {
            if (subscriptionCacheService != null) {
                for (Long accountId : accountIds) {
                    try {
                        subscriptionCacheService.invalidateEntitlements(accountId, reason, effectiveActor);
                    } catch (Exception ex) {
                        log.error("Failed to invalidate entitlement cache for billing account {} after committed change.", accountId, ex);
                    }
                }
            }
            if (recruitmentEntitlementEvaluationService != null && companyId != null) {
                try {
                    recruitmentEntitlementEvaluationService.invalidateTenantCache(companyId);
                } catch (Exception ex) {
                    log.error("Failed to invalidate recruitment entitlement cache for company {} after committed change.", companyId, ex);
                }
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    invalidation.run();
                }
            });
        } else {
            invalidation.run();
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
        return provisionForSubscription(subscription, operationRef, null);
    }

    private List<SubscriptionEntitlementEntity> provisionForSubscription(
            SubscriptionEntity subscription, String operationRef, LocalDateTime effectiveToOverride) {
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
        // currentPeriodEnd/nextBillingDate describe the paid-through boundary. renewalDate can
        // represent the last renewal event timestamp, so it is only a legacy fallback.
        LocalDateTime effectiveTo = effectiveToOverride != null ? effectiveToOverride
                : subscription.getCurrentPeriodEnd() != null
                ? subscription.getCurrentPeriodEnd()
                : (subscription.getNextBillingDate() != null ? subscription.getNextBillingDate() : subscription.getRenewalDate());

        List<SubscriptionEntitlementEntity> results = new ArrayList<>();
        Set<Long> previousBillingAccountIds = new HashSet<>();

        // Remove plan grants that are no longer part of the subscription's authoritative plan.
        // Keep non-plan sources (for example, manual overrides) untouched.
        LocalDateTime revokedAt = LocalDateTime.now();
        for (SubscriptionEntitlementEntity existing : entitlementRepository.findBySubscriptionId(subscription.getId())) {
            if (existing.getSource() == EntitlementSource.PLAN
                    && existing.getStatus() == EntitlementStatus.ACTIVE
                    && !specs.containsKey(existing.getFeatureCode())) {
                existing.setStatus(EntitlementStatus.REVOKED);
                existing.setEffectiveTo(revokedAt);
                existing.setProvisionedOperationRef(operationRef);
                entitlementRepository.save(existing);
            }
        }

        // 2. Upsert each specification idempotently
        for (FeatureEntitlementSpec spec : specs.values()) {
            Optional<SubscriptionEntitlementEntity> existingOpt = entitlementRepository
                    .findBySubscriptionIdAndFeatureCodeAndSource(subscription.getId(), spec.featureCode(), EntitlementSource.PLAN);

            SubscriptionEntitlementEntity entity;
            if (existingOpt.isPresent()) {
                entity = existingOpt.get();
                if (entity.getBillingAccountId() != null
                        && !Objects.equals(entity.getBillingAccountId(), subscription.getBillingAccountId())) {
                    previousBillingAccountIds.add(entity.getBillingAccountId());
                }
                entity.setBillingAccountId(subscription.getBillingAccountId());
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

        invalidateEntitlementCache(subscription, "Provisioned entitlements (" + operationRef + ")",
                "provisioning-engine", previousBillingAccountIds);

        return results;
    }

    @Override
    @Transactional
    public void onSubscriptionActivated(SubscriptionEntity subscription, String operationRef) {
        log.info("Handling subscription activated hook for subId: {}", subscription.getId());
        projectPlanEntitlementsAfterCommit(subscription, null, operationRef, "activation");
    }

    @Override
    @Transactional
    public void onSubscriptionRenewed(SubscriptionEntity subscription, LocalDateTime newPeriodEnd, String operationRef) {
        log.info("Reconciling plan entitlements for renewed subscription {} through {}", subscription.getId(), newPeriodEnd);
        projectPlanEntitlementsAfterCommit(subscription, newPeriodEnd, operationRef, "renewal");
    }

    private void projectPlanEntitlementsAfterCommit(SubscriptionEntity subscription,
                                                    LocalDateTime periodEndOverride,
                                                    String operationRef,
                                                    String operation) {
        Long subscriptionId = subscription.getId();
        Runnable projection = () -> {
            try {
                if (reconciliationTransactionTemplate != null) {
                    reconciliationTransactionTemplate.execute(status -> {
                        SubscriptionEntity committedSubscription = subscriptionRepository.findByIdForUpdate(subscriptionId)
                                .orElseThrow(() -> new IllegalStateException(
                                        "Subscription not found after " + operation + " commit: " + subscriptionId));
                        if (!isEntitlementEligible(committedSubscription.getStatus())) {
                            log.info("Skipping {} entitlement projection for subscription {} because its committed status is {}",
                                    operation, subscriptionId, committedSubscription.getStatus());
                            return null;
                        }
                        provisionForSubscription(committedSubscription, operationRef, periodEndOverride);
                        return null;
                    });
                } else {
                    provisionForSubscription(subscription, operationRef, periodEndOverride);
                }
            } catch (Exception ex) {
                // Billing state is already committed. Never turn projection failure into a payment retry.
                log.error("Subscription {} committed but entitlement projection failed for {}. Reconciliation will retry.",
                        subscriptionId, operation, ex);
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    projection.run();
                }
            });
        } else {
            projection.run();
        }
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
    public EntitlementReconciliationReportDto reconcileAllActiveSubscriptions() {
        int scanned = 0;
        int discrepancies = 0;
        int repaired = 0;
        int failed = 0;
        int detailsOmitted = 0;
        List<String> details = new ArrayList<>();
        int batchSize = Math.max(1, Math.min(reconciliationBatchSize, 1000));
        Long cursor = 0L;

        while (true) {
            List<SubscriptionEntity> batch = subscriptionRepository.findByStatusAndIdGreaterThanOrderByIdAsc(
                    SubscriptionStatus.ACTIVE, cursor, PageRequest.of(0, batchSize));
            if (batch.isEmpty()) break;

            for (SubscriptionEntity sub : batch) {
                cursor = sub.getId();
                scanned++;
                try {
                    ReconciliationOutcome outcome = reconciliationTransactionTemplate == null
                            ? reconcileActiveSubscription(sub.getId())
                            : reconciliationTransactionTemplate.execute(status -> reconcileActiveSubscription(sub.getId()));
                    if (outcome != null && outcome.discrepancy()) {
                        discrepancies++;
                        repaired += outcome.repairedCount();
                        if (details.size() < 1000) details.add(outcome.detail());
                        else detailsOmitted++;
                    }
                } catch (Exception ex) {
                    discrepancies++;
                    failed++;
                    log.error("Entitlement reconciliation failed for subscription {}. It will be retried on the next sweep.",
                            sub.getId(), ex);
                    if (details.size() < 1000) {
                        details.add("Subscription " + sub.getId() + " reconciliation failed; automatic retry is pending.");
                    } else {
                        detailsOmitted++;
                    }
                }
            }
        }

        return EntitlementReconciliationReportDto.builder()
                .totalSubscriptionsScanned(scanned)
                .subscriptionsWithDiscrepancies(discrepancies)
                .entitlementsRepaired(repaired)
                .subscriptionsFailed(failed)
                .detailsOmitted(detailsOmitted)
                .details(details)
                .build();
    }

    private ReconciliationOutcome reconcileActiveSubscription(Long subscriptionId) {
        SubscriptionEntity sub = subscriptionRepository.findByIdForUpdate(subscriptionId)
                .orElseThrow(() -> new IllegalStateException("Active subscription disappeared during reconciliation: " + subscriptionId));
        // The paged candidate query is only a snapshot. Recheck under the subscription
        // lock so a concurrent cancellation cannot be overwritten by a stale sweep row.
        if (sub.getStatus() != SubscriptionStatus.ACTIVE) {
            return new ReconciliationOutcome(false, 0, null);
        }
        List<SubscriptionEntitlementEntity> existing = entitlementRepository.findBySubscriptionId(sub.getId());
        if (hasPlanEntitlementDrift(sub, existing)) {
            List<SubscriptionEntitlementEntity> reconciled = provisionForSubscription(sub, "RECONCILIATION_SWEEP");
            return new ReconciliationOutcome(true, reconciled.size(), "Subscription " + sub.getId()
                    + " had plan entitlement drift. Reconciled " + reconciled.size() + " expected plan entitlements.");
        }
        return new ReconciliationOutcome(false, 0, null);
    }

    private boolean hasPlanEntitlementDrift(SubscriptionEntity subscription,
                                            List<SubscriptionEntitlementEntity> existing) {
        SubscriptionPlanEntity plan = planRepository.findById(subscription.getPlanId())
                .orElseThrow(() -> new IllegalStateException("Plan not found for id: " + subscription.getPlanId()));
        PlanVersionEntity version = subscription.getPlanVersionId() == null
                ? null : planVersionRepository.findById(subscription.getPlanVersionId()).orElse(null);
        Map<String, FeatureEntitlementSpec> expected = deriveEntitlementSpecs(plan, version);
        Map<String, SubscriptionEntitlementEntity> activePlanEntitlements = new HashMap<>();
        for (SubscriptionEntitlementEntity entitlement : existing) {
            if (entitlement.getSource() == EntitlementSource.PLAN
                    && entitlement.getStatus() == EntitlementStatus.ACTIVE) {
                activePlanEntitlements.put(entitlement.getFeatureCode(), entitlement);
                if (!expected.containsKey(entitlement.getFeatureCode())) return true;
            }
        }

        LocalDateTime expectedEnd = subscription.getCurrentPeriodEnd() != null
                ? subscription.getCurrentPeriodEnd()
                : (subscription.getNextBillingDate() != null ? subscription.getNextBillingDate() : subscription.getRenewalDate());
        for (FeatureEntitlementSpec spec : expected.values()) {
            SubscriptionEntitlementEntity actual = activePlanEntitlements.get(spec.featureCode());
            if (actual == null
                    || !Objects.equals(actual.getPlanId(), plan.getId())
                    || !Objects.equals(actual.getPlanVersionId(), version != null ? version.getId() : null)
                    || !Objects.equals(actual.getFeatureName(), spec.featureName())
                    || !Objects.equals(actual.getValueType(), spec.valueType())
                    || !Objects.equals(actual.getBooleanValue(), spec.booleanValue())
                    || !Objects.equals(actual.getNumericValue(), spec.numericValue())
                    || !Objects.equals(actual.getBillingAccountId(), subscription.getBillingAccountId())
                    || !Objects.equals(actual.getEffectiveTo(), expectedEnd)
                    || (subscription.getStartDate() != null
                        && !Objects.equals(actual.getEffectiveFrom(), subscription.getStartDate()))) {
                return true;
            }
        }
        return false;
    }

    private boolean isEntitlementEligible(SubscriptionStatus status) {
        return status == SubscriptionStatus.ACTIVE
                || status == SubscriptionStatus.TRIALING
                || status == SubscriptionStatus.CANCEL_SCHEDULED
                || status == SubscriptionStatus.IN_GRACE_PERIOD;
    }

    private record ReconciliationOutcome(boolean discrepancy, int repairedCount, String detail) {}

    @Override
    @Transactional
    public List<SubscriptionEntitlementEntity> reconcileSubscription(Long subscriptionId) {
        SubscriptionEntity sub = subscriptionRepository.findByIdForUpdate(subscriptionId)
                .orElseThrow(() -> new IllegalArgumentException("Subscription not found: " + subscriptionId));
        if (!isEntitlementEligible(sub.getStatus())) {
            throw new IllegalStateException("Cannot provision entitlements for subscription in status " + sub.getStatus());
        }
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
