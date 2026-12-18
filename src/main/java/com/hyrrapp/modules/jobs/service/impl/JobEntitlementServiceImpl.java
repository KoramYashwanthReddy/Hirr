package com.hyrrapp.modules.jobs.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.entity.*;
import com.hyrrapp.modules.billing.exception.UsageLimitExceededException;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.EntitlementService;
import com.hyrrapp.modules.company.dto.CompanyAccessPolicyDto;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.dto.JobPostingEntitlementDto;
import com.hyrrapp.modules.jobs.dto.JobPostingPreflightDto;
import com.hyrrapp.modules.jobs.entity.JobPostingQuota;
import com.hyrrapp.modules.jobs.entity.JobQuotaUsageLedger;
import com.hyrrapp.modules.jobs.repository.JobPostingQuotaRepository;
import com.hyrrapp.modules.jobs.repository.JobQuotaUsageLedgerRepository;
import com.hyrrapp.modules.jobs.service.JobEntitlementService;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Authoritative Centralized Implementation of Job Entitlement & Quota Service (Module 17).
 */
@Slf4j
@Service
public class JobEntitlementServiceImpl implements JobEntitlementService {

    private final JobPostingQuotaRepository quotaRepository;
    private final JobQuotaUsageLedgerRepository ledgerRepository;
    private final JobPostingRepository jobPostingRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final CompanyRepository companyRepository;

    private final ObjectProvider<CompanyAccessPolicyService> companyAccessPolicyServiceProvider;
    private final ObjectProvider<UserRepository> userRepositoryProvider;
    private final ObjectProvider<EntitlementService> entitlementServiceProvider;
    private final ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider;

    private final ConcurrentHashMap<Long, Object> userLocks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Object> companyLocks = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    // Canonical Individual Plan Policy Constants
    public static final String PLAN_FREE = "FREE";
    public static final String PLAN_PREMIUM = "PREMIUM";
    public static final String PLAN_PRO = "PRO";

    public static final int FREE_POSTS_ALLOCATED = 1;      // 1 lifetime post
    public static final int FREE_MAX_ACTIVE_JOBS = 1;      // max 1 active job

    public static final int PREMIUM_POSTS_ALLOCATED = 5;   // 5 per billing month
    public static final int PREMIUM_MAX_ACTIVE_JOBS = 3;   // max 3 active jobs

    public static final int PRO_POSTS_ALLOCATED = 10;      // 10 per billing month
    public static final int PRO_MAX_ACTIVE_JOBS = 7;       // max 7 active jobs

    public static final LocalDateTime LIFETIME_START = LocalDateTime.of(2026, 1, 1, 0, 0);
    public static final LocalDateTime LIFETIME_END = LocalDateTime.of(2099, 12, 31, 23, 59);

    @Autowired
    public JobEntitlementServiceImpl(
            JobPostingQuotaRepository quotaRepository,
            JobQuotaUsageLedgerRepository ledgerRepository,
            JobPostingRepository jobPostingRepository,
            SubscriptionRepository subscriptionRepository,
            SubscriptionPlanRepository planRepository,
            CompanyRepository companyRepository,
            ObjectProvider<CompanyAccessPolicyService> companyAccessPolicyServiceProvider,
            ObjectProvider<UserRepository> userRepositoryProvider,
            ObjectProvider<EntitlementService> entitlementServiceProvider,
            ObjectProvider<CacheInvalidationService> cacheInvalidationServiceProvider
    ) {
        this.quotaRepository = quotaRepository;
        this.ledgerRepository = ledgerRepository;
        this.jobPostingRepository = jobPostingRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.companyRepository = companyRepository;
        this.companyAccessPolicyServiceProvider = companyAccessPolicyServiceProvider;
        this.userRepositoryProvider = userRepositoryProvider;
        this.entitlementServiceProvider = entitlementServiceProvider;
        this.cacheInvalidationServiceProvider = cacheInvalidationServiceProvider;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.billing.capability.PlanCapabilityRepository planCapabilityRepository;

    public void setPlanCapabilityRepository(com.hyrrapp.modules.billing.capability.PlanCapabilityRepository planCapabilityRepository) {
        this.planCapabilityRepository = planCapabilityRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public JobPostingEntitlementDto resolvePostingEntitlements(Long userId, Long companyId, String actorUsername) {
        if (companyId != null) {
            return resolveCompanyEntitlements(companyId, actorUsername);
        } else if (userId != null) {
            return resolveIndividualEntitlements(userId);
        }
        throw new IllegalArgumentException("Either userId or companyId must be provided to resolve entitlements");
    }

    @Override
    @Transactional(readOnly = true)
    public JobPostingPreflightDto preflightCheck(Long userId, Long companyId, String actorUsername, String operation, Long jobId) {
        JobPostingEntitlementDto ent = resolvePostingEntitlements(userId, companyId, actorUsername);
        String normOp = operation != null ? operation.trim().toUpperCase() : "CREATE_JOB";

        boolean permitted = true;
        String reasonCode = "OK";
        String message = "Operation permitted by subscription entitlements";

        switch (normOp) {
            case "CREATE_JOB" -> {
                if (!ent.isCanCreateJob()) {
                    permitted = false;
                    reasonCode = ent.getBlockedReasonCode() != null ? ent.getBlockedReasonCode() : "POSTING_CREDIT_EXHAUSTED";
                    message = ent.getBlockedReasonMessage() != null ? ent.getBlockedReasonMessage() : "New job posting credits are exhausted.";
                }
            }
            case "PUBLISH_JOB" -> {
                if (!ent.isCanPublishJob()) {
                    permitted = false;
                    reasonCode = ent.getBlockedReasonCode() != null ? ent.getBlockedReasonCode() : "ACTIVE_JOB_CAPACITY_EXHAUSTED";
                    message = ent.getBlockedReasonMessage() != null ? ent.getBlockedReasonMessage() : "Active job capacity limit reached.";
                }
            }
            case "REACTIVATE_JOB" -> {
                if (!ent.isCanReactivateJob()) {
                    permitted = false;
                    reasonCode = "ACTIVE_JOB_CAPACITY_EXHAUSTED";
                    message = "Cannot reactivate job: maximum concurrent active job limit (" + ent.getMaxActiveJobs() + ") reached.";
                }
            }
        }

        return JobPostingPreflightDto.builder()
                .operation(normOp)
                .permitted(permitted)
                .reasonCode(reasonCode)
                .message(message)
                .entitlements(ent)
                .build();
    }

    @Override
    @Transactional
    public void enforceAndConsumePostingCredit(Long userId, Long companyId, String actorUsername, Long jobId, String idempotencyKey, String workflow) {
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            if (ledgerRepository.existsByIdempotencyKey(idempotencyKey)) {
                log.info("Idempotent credit consumption skipped for existing idempotencyKey={}", idempotencyKey);
                return;
            }
        }

        if (companyId != null) {
            enforceAndConsumeCompanyPostingCredit(companyId, actorUsername, jobId, idempotencyKey, workflow);
        } else if (userId != null) {
            enforceAndConsumeIndividualPostingCredit(userId, actorUsername, jobId, idempotencyKey, workflow);
        }
    }

    @Override
    @Transactional
    public void enforceAndReserveActiveSlot(Long userId, Long companyId, String actorUsername, Long jobId, String idempotencyKey, String workflow) {
        if (companyId != null) {
            enforceAndReserveCompanyActiveSlot(companyId, actorUsername, jobId, idempotencyKey, workflow);
        } else if (userId != null) {
            enforceAndReserveIndividualActiveSlot(userId, actorUsername, jobId, idempotencyKey, workflow);
        }
    }

    @Override
    @Transactional
    public void releaseActiveSlot(Long userId, Long companyId, Long jobId, String actorUsername, String reason) {
        if (companyId != null) {
            releaseCompanyActiveSlot(companyId, jobId, actorUsername, reason);
        } else if (userId != null) {
            releaseIndividualActiveSlot(userId, jobId, actorUsername, reason);
        }
    }

    @Override
    @Transactional
    public void reconcileQuotaCounters(Long userId, Long companyId) {
        LocalDateTime now = LocalDateTime.now();
        if (companyId != null) {
            long actualActive = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE");
            long actualTotal = jobPostingRepository.countByCompanyId(companyId);
            quotaRepository.findActiveQuotaByCompanyIdForUpdate(companyId, now).ifPresent(q -> {
                q.setActiveJobsCount((int) actualActive);
                q.setPostsConsumed((int) actualTotal);
                quotaRepository.save(q);
                log.info("Reconciled companyId={} quota: active={}, consumed={}", companyId, actualActive, actualTotal);
            });
        } else if (userId != null) {
            long actualActive = jobPostingRepository.countByUserIdAndStatusIgnoreCase(userId, "ACTIVE");
            quotaRepository.findActiveQuotaByUserIdForUpdate(userId, now).ifPresent(q -> {
                q.setActiveJobsCount((int) actualActive);
                quotaRepository.save(q);
                log.info("Reconciled userId={} quota: active={}", userId, actualActive);
            });
        }
    }

    // =========================================================================
    // Individual Poster Entitlement Resolution & Enforcement
    // =========================================================================

    private JobPostingEntitlementDto resolveIndividualEntitlements(Long userId) {
        LocalDateTime now = LocalDateTime.now();
        IndividualSubscriptionContext subCtx = resolveIndividualSubscription(userId);

        JobPostingQuota quota = getOrCreateIndividualQuota(userId, subCtx, now, false);

        int totalPosts = quota.getTotalPostsAllocated();
        int postsConsumed = quota.getPostsConsumed();
        int remainingPosts = Math.max(0, totalPosts - postsConsumed);

        int maxActive = quota.getMaxActiveJobs();
        int activeCount = quota.getActiveJobsCount();
        int remainingActive = Math.max(0, maxActive - activeCount);

        boolean hasCredit = remainingPosts > 0;
        boolean hasActiveSlot = remainingActive > 0;

        boolean canCreate = hasCredit;
        boolean canPublish = hasCredit && hasActiveSlot;
        boolean canReactivate = hasActiveSlot;

        String blockedCode = null;
        String blockedMsg = null;

        if (!hasCredit && !hasActiveSlot) {
            blockedCode = "ALL_LIMITS_EXHAUSTED";
            blockedMsg = "Both job posting credits (" + postsConsumed + "/" + totalPosts + ") and concurrent active job limit (" + activeCount + "/" + maxActive + ") are exhausted.";
        } else if (!hasCredit) {
            blockedCode = "POSTING_CREDIT_EXHAUSTED";
            blockedMsg = subCtx.isLifetime()
                    ? "Free plan lifetime posting allowance (1 job) has been exhausted. Upgrade your subscription to post more jobs."
                    : "Monthly job-posting credits (" + totalPosts + ") for plan " + subCtx.getPlanTier() + " are exhausted. Wait for renewal on " + (subCtx.getPeriodEnd() != null ? subCtx.getPeriodEnd().toLocalDate() : "next period") + " or upgrade.";
        } else if (!hasActiveSlot) {
            blockedCode = "ACTIVE_JOB_CAPACITY_EXHAUSTED";
            blockedMsg = "Maximum concurrent active job limit (" + maxActive + ") reached for plan " + subCtx.getPlanTier() + ". Close or archive an active job to open capacity.";
        }

        return JobPostingEntitlementDto.builder()
                .ownerType("INDIVIDUAL")
                .userId(userId)
                .planId(subCtx.getPlanId())
                .planTier(subCtx.getPlanTier())
                .planName(subCtx.getPlanName())
                .subscriptionStatus(subCtx.getStatus())
                .totalPostsAllocated(totalPosts)
                .postsConsumed(postsConsumed)
                .remainingPosts(remainingPosts)
                .lifetimeCredit(subCtx.isLifetime())
                .maxActiveJobs(maxActive)
                .activeJobsCount(activeCount)
                .remainingActiveCapacity(remainingActive)
                .billingPeriodStart(quota.getBillingPeriodStart())
                .billingPeriodEnd(quota.getBillingPeriodEnd())
                .canCreateJob(canCreate)
                .canPublishJob(canPublish)
                .canReactivateJob(canReactivate)
                .blockedReasonCode(blockedCode)
                .blockedReasonMessage(blockedMsg)
                .build();
    }

    private void enforceAndConsumeIndividualPostingCredit(Long userId, String actorUsername, Long jobId, String idempotencyKey, String workflow) {
        Object lock = userLocks.computeIfAbsent(userId, k -> new Object());
        synchronized (lock) {
            LocalDateTime now = LocalDateTime.now();
            IndividualSubscriptionContext subCtx = resolveIndividualSubscription(userId);
            JobPostingQuota quota = getOrCreateIndividualQuota(userId, subCtx, now, true);

            if (!quota.hasAvailablePostingCredit()) {
                String msg = subCtx.isLifetime()
                        ? "Free plan lifetime posting allowance (1 job) has been exhausted. Upgrade your subscription to post more jobs."
                        : "Monthly job-posting credits (" + quota.getTotalPostsAllocated() + ") exhausted for plan " + quota.getPlanTier() + ". Upgrade or wait for billing cycle renewal.";
                throw new UsageLimitExceededException("NEW_JOB_POSTING_CREDITS", quota.getPostsConsumed(), quota.getTotalPostsAllocated(), msg);
            }

            quota.consumePostingCreditOnly();
            JobPostingQuota saved = quotaRepository.save(quota);

            recordLedgerEntry(userId, null, jobId, "INDIVIDUAL", saved.getPlanTier(),
                    "POST_CREDIT_CONSUMED", 1, saved.getPostsConsumed(), saved.getActiveJobsCount(),
                    saved.getBillingPeriodStart(), saved.getBillingPeriodEnd(), idempotencyKey, actorUsername, workflow);

            invalidateCache(null, userId);
            log.info("Consumed posting credit for userId={}, planTier={}, remaining={}",
                    userId, saved.getPlanTier(), saved.getRemainingPostingCredits());
        }
    }

    private void enforceAndReserveIndividualActiveSlot(Long userId, String actorUsername, Long jobId, String idempotencyKey, String workflow) {
        Object lock = userLocks.computeIfAbsent(userId, k -> new Object());
        synchronized (lock) {
            LocalDateTime now = LocalDateTime.now();
            IndividualSubscriptionContext subCtx = resolveIndividualSubscription(userId);
            JobPostingQuota quota = getOrCreateIndividualQuota(userId, subCtx, now, true);

            if (!quota.hasAvailableActiveJobCapacity()) {
                String msg = "Maximum concurrent active job limit (" + quota.getMaxActiveJobs() + ") reached for plan tier " + quota.getPlanTier() + ". Close or archive an active job to open capacity.";
                throw new UsageLimitExceededException("ACTIVE_JOB_POSTINGS", quota.getActiveJobsCount(), quota.getMaxActiveJobs(), msg);
            }

            quota.reserveActiveSlotOnly();
            JobPostingQuota saved = quotaRepository.save(quota);

            recordLedgerEntry(userId, null, jobId, "INDIVIDUAL", saved.getPlanTier(),
                    "ACTIVE_SLOT_RESERVED", 0, saved.getPostsConsumed(), saved.getActiveJobsCount(),
                    saved.getBillingPeriodStart(), saved.getBillingPeriodEnd(), idempotencyKey, actorUsername, workflow);

            invalidateCache(null, userId);
            log.info("Reserved active slot for userId={}, planTier={}, activeCount={}/{}",
                    userId, saved.getPlanTier(), saved.getActiveJobsCount(), saved.getMaxActiveJobs());
        }
    }

    private void releaseIndividualActiveSlot(Long userId, Long jobId, String actorUsername, String reason) {
        Object lock = userLocks.computeIfAbsent(userId, k -> new Object());
        synchronized (lock) {
            LocalDateTime now = LocalDateTime.now();
            IndividualSubscriptionContext subCtx = resolveIndividualSubscription(userId);
            JobPostingQuota quota = getOrCreateIndividualQuota(userId, subCtx, now, true);

            if (quota.getActiveJobsCount() > 0) {
                quota.releaseActiveSlot();
                JobPostingQuota saved = quotaRepository.save(quota);

                recordLedgerEntry(userId, null, jobId, "INDIVIDUAL", saved.getPlanTier(),
                        "ACTIVE_SLOT_RELEASED", 0, saved.getPostsConsumed(), saved.getActiveJobsCount(),
                        saved.getBillingPeriodStart(), saved.getBillingPeriodEnd(), null, actorUsername, reason);

                invalidateCache(null, userId);
                log.info("Released active slot for userId={}, remaining active={}/{}",
                        userId, saved.getActiveJobsCount(), saved.getMaxActiveJobs());
            }
        }
    }

    private IndividualSubscriptionContext resolveIndividualSubscription(Long userId) {
        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByUserIdAndStatus(userId, SubscriptionStatus.ACTIVE);
        if (subOpt.isPresent()) {
            SubscriptionEntity sub = subOpt.get();
            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
            String planCode = planOpt.map(SubscriptionPlanEntity::getCode).orElse("").toLowerCase();
            String planName = planOpt.map(SubscriptionPlanEntity::getName).orElse("").toLowerCase();

            LocalDateTime start = sub.getCurrentPeriodStart() != null ? sub.getCurrentPeriodStart() : (sub.getStartDate() != null ? sub.getStartDate() : LocalDateTime.now().withDayOfMonth(1).truncatedTo(ChronoUnit.DAYS));
            LocalDateTime end = sub.getCurrentPeriodEnd() != null ? sub.getCurrentPeriodEnd() : (sub.getRenewalDate() != null ? sub.getRenewalDate() : start.plusMonths(1));

            if (planCode.contains("pro") || planName.contains("pro")) {
                return new IndividualSubscriptionContext(sub.getPlanId(), PLAN_PRO, planOpt.map(SubscriptionPlanEntity::getName).orElse("Pro Plan"),
                        "ACTIVE", PRO_POSTS_ALLOCATED, PRO_MAX_ACTIVE_JOBS, false, start, end);
            }
            if (planCode.contains("premium") || planName.contains("premium")) {
                return new IndividualSubscriptionContext(sub.getPlanId(), PLAN_PREMIUM, planOpt.map(SubscriptionPlanEntity::getName).orElse("Premium Plan"),
                        "ACTIVE", PREMIUM_POSTS_ALLOCATED, PREMIUM_MAX_ACTIVE_JOBS, false, start, end);
            }
        }

        // Default Free Plan Tier
        return new IndividualSubscriptionContext(null, PLAN_FREE, "Free Plan", "NONE",
                FREE_POSTS_ALLOCATED, FREE_MAX_ACTIVE_JOBS, true, LIFETIME_START, LIFETIME_END);
    }

    private JobPostingQuota getOrCreateIndividualQuota(Long userId, IndividualSubscriptionContext subCtx, LocalDateTime now, boolean forUpdate) {
        Optional<JobPostingQuota> existingOpt = forUpdate
                ? quotaRepository.findActiveQuotaByUserIdForUpdate(userId, now)
                : quotaRepository.findActiveQuotaByUserId(userId, now);

        if (existingOpt.isPresent()) {
            JobPostingQuota existing = existingOpt.get();

            // Check if subscription tier changed (e.g. Free -> Premium / Pro) or billing period rolled over
            if (!subCtx.isLifetime()) {
                // If the user's active paid subscription has a different period start than the existing record
                if (subCtx.getPeriodStart() != null && !subCtx.getPeriodStart().equals(existing.getBillingPeriodStart())) {
                    // Check if new period record already exists
                    Optional<JobPostingQuota> periodRecord = quotaRepository.findByUserIdAndBillingPeriodStart(userId, subCtx.getPeriodStart());
                    if (periodRecord.isPresent()) {
                        return periodRecord.get();
                    }

                    // Create new quota ledger for the new billing cycle
                    int ongoingActive = (int) jobPostingRepository.countByUserIdAndStatusIgnoreCase(userId, "ACTIVE");
                    JobPostingQuota newPeriodQuota = JobPostingQuota.builder()
                            .userId(userId)
                            .accountType("INDIVIDUAL")
                            .planTier(subCtx.getPlanTier())
                            .billingPeriodStart(subCtx.getPeriodStart())
                            .billingPeriodEnd(subCtx.getPeriodEnd())
                            .totalPostsAllocated(subCtx.getAllocatedPosts())
                            .postsConsumed(0)
                            .maxActiveJobs(subCtx.getMaxActiveJobs())
                            .activeJobsCount(ongoingActive)
                            .listingDurationDays(30)
                            .build();

                    return quotaRepository.save(newPeriodQuota);
                } else if (!subCtx.getPlanTier().equalsIgnoreCase(existing.getPlanTier())) {
                    // Plan upgrade/downgrade within same active period
                    existing.setPlanTier(subCtx.getPlanTier());
                    existing.setTotalPostsAllocated(subCtx.getAllocatedPosts());
                    existing.setMaxActiveJobs(subCtx.getMaxActiveJobs());
                    return quotaRepository.save(existing);
                }
            }
            return existing;
        }

        // Initialize Quota Record
        int initialConsumed = 0;
        int initialActive = 0;

        if (subCtx.isLifetime()) {
            // Free plan: 1 lifetime post
            long lifetimeJobs = jobPostingRepository.countByUserId(userId);
            long activeJobs = jobPostingRepository.countByUserIdAndStatusIgnoreCase(userId, "ACTIVE");
            initialConsumed = (int) Math.min(lifetimeJobs, 1L);
            initialActive = (int) activeJobs;
        } else {
            long activeJobs = jobPostingRepository.countByUserIdAndStatusIgnoreCase(userId, "ACTIVE");
            initialActive = (int) activeJobs;
        }

        JobPostingQuota newQuota = JobPostingQuota.builder()
                .userId(userId)
                .accountType("INDIVIDUAL")
                .planTier(subCtx.getPlanTier())
                .billingPeriodStart(subCtx.getPeriodStart())
                .billingPeriodEnd(subCtx.getPeriodEnd())
                .totalPostsAllocated(subCtx.getAllocatedPosts())
                .postsConsumed(initialConsumed)
                .maxActiveJobs(subCtx.getMaxActiveJobs())
                .activeJobsCount(initialActive)
                .listingDurationDays(30)
                .build();

        return quotaRepository.save(newQuota);
    }

    // =========================================================================
    // Company Poster Entitlement Resolution & Enforcement
    // =========================================================================

    private JobPostingEntitlementDto resolveCompanyEntitlements(Long companyId, String actorUsername) {
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Target company not found with id: " + companyId));

        CompanySubscriptionContext subCtx = resolveCompanySubscription(companyId);

        long activeCount = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE");
        long totalJobs = jobPostingRepository.countByCompanyId(companyId);

        int maxActive = subCtx.getMaxActiveJobs();
        int totalAllowance = subCtx.getTotalAllowance();

        int remainingPosts = (totalAllowance == Integer.MAX_VALUE) ? Integer.MAX_VALUE : Math.max(0, totalAllowance - (int) totalJobs);
        int remainingActive = (maxActive == Integer.MAX_VALUE) ? Integer.MAX_VALUE : Math.max(0, maxActive - (int) activeCount);

        boolean hasPostingAllowance = (totalAllowance == Integer.MAX_VALUE) || (totalJobs < totalAllowance);
        boolean hasActiveCapacity = (maxActive == Integer.MAX_VALUE) || (activeCount < maxActive);

        boolean canCreate = hasPostingAllowance;
        boolean canPublish = hasPostingAllowance && hasActiveCapacity;
        boolean canReactivate = hasActiveCapacity;

        String blockedCode = null;
        String blockedMsg = null;

        if (!hasPostingAllowance && !hasActiveCapacity) {
            blockedCode = "ALL_LIMITS_EXHAUSTED";
            blockedMsg = "Both company job posting allowance (" + totalJobs + "/" + totalAllowance + ") and active job limit (" + activeCount + "/" + maxActive + ") are reached.";
        } else if (!hasPostingAllowance) {
            blockedCode = "POSTING_CREDIT_EXHAUSTED";
            blockedMsg = "You have reached your total job posting allowance (" + totalAllowance + ") for company " + company.getName() + ". Upgrade your plan to post more jobs.";
        } else if (!hasActiveCapacity) {
            blockedCode = "ACTIVE_JOB_CAPACITY_EXHAUSTED";
            blockedMsg = "You have reached the active job-posting limit (" + maxActive + ") for company " + company.getName() + ". Upgrade your subscription to post more jobs.";
        }

        return JobPostingEntitlementDto.builder()
                .ownerType("COMPANY")
                .companyId(companyId)
                .planId(subCtx.getPlanId())
                .planTier(subCtx.getPlanTier())
                .planName(subCtx.getPlanName())
                .subscriptionStatus(subCtx.getStatus())
                .totalPostsAllocated(totalAllowance)
                .postsConsumed((int) totalJobs)
                .remainingPosts(remainingPosts)
                .lifetimeCredit(false)
                .maxActiveJobs(maxActive)
                .activeJobsCount((int) activeCount)
                .remainingActiveCapacity(remainingActive)
                .billingPeriodStart(subCtx.getPeriodStart())
                .billingPeriodEnd(subCtx.getPeriodEnd())
                .canCreateJob(canCreate)
                .canPublishJob(canPublish)
                .canReactivateJob(canReactivate)
                .blockedReasonCode(blockedCode)
                .blockedReasonMessage(blockedMsg)
                .build();
    }

    private void enforceAndConsumeCompanyPostingCredit(Long companyId, String actorUsername, Long jobId, String idempotencyKey, String workflow) {
        Object lock = companyLocks.computeIfAbsent(companyId, k -> new Object());
        synchronized (lock) {
            companyRepository.findByIdForUpdate(companyId)
                    .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
            CompanySubscriptionContext subCtx = resolveCompanySubscription(companyId);
            int totalJobs = (int) jobPostingRepository.countByCompanyId(companyId);

            if (subCtx.getTotalAllowance() != Integer.MAX_VALUE && totalJobs >= subCtx.getTotalAllowance()) {
                throw new UsageLimitExceededException(
                        "TOTAL_JOB_POSTING_ALLOWANCE",
                        totalJobs,
                        subCtx.getTotalAllowance(),
                        "You have reached your total job posting allowance (" + subCtx.getTotalAllowance() + ") for your subscription plan. Upgrade to post more jobs."
                );
            }

            recordLedgerEntry(null, companyId, jobId, "COMPANY", subCtx.getPlanTier(),
                    "POST_CREDIT_CONSUMED", 1, totalJobs + 1, (int) jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE"),
                    subCtx.getPeriodStart(), subCtx.getPeriodEnd(), idempotencyKey, actorUsername, workflow);

            invalidateCache(companyId, null);
            log.info("Enforced company cumulative posting allowance for companyId={}, used={}/{}",
                    companyId, totalJobs + 1, subCtx.getTotalAllowance());
        }
    }

    private void enforceAndReserveCompanyActiveSlot(Long companyId, String actorUsername, Long jobId, String idempotencyKey, String workflow) {
        Object lock = companyLocks.computeIfAbsent(companyId, k -> new Object());
        synchronized (lock) {
            companyRepository.findByIdForUpdate(companyId)
                    .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
            CompanySubscriptionContext subCtx = resolveCompanySubscription(companyId);
            long activeCount = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE");

            if (subCtx.getMaxActiveJobs() != Integer.MAX_VALUE && activeCount >= subCtx.getMaxActiveJobs()) {
                throw new UsageLimitExceededException(
                        "ACTIVE_JOB_POSTINGS",
                        (int) activeCount,
                        subCtx.getMaxActiveJobs(),
                        "You have reached the active job-posting limit (" + subCtx.getMaxActiveJobs() + ") for your current plan. Upgrade your subscription to post more jobs."
                );
            }

            recordLedgerEntry(null, companyId, jobId, "COMPANY", subCtx.getPlanTier(),
                    "ACTIVE_SLOT_RESERVED", 0, (int) jobPostingRepository.countByCompanyId(companyId), (int) activeCount + 1,
                    subCtx.getPeriodStart(), subCtx.getPeriodEnd(), idempotencyKey, actorUsername, workflow);

            invalidateCache(companyId, null);
            log.info("Reserved active slot for companyId={}, activeCount={}/{}",
                    companyId, activeCount + 1, subCtx.getMaxActiveJobs());
        }
    }

    private void releaseCompanyActiveSlot(Long companyId, Long jobId, String actorUsername, String reason) {
        Object lock = companyLocks.computeIfAbsent(companyId, k -> new Object());
        synchronized (lock) {
            long activeCount = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(companyId, "ACTIVE");
            int resultingActive = (int) Math.max(0, activeCount - 1);

            recordLedgerEntry(null, companyId, jobId, "COMPANY", "COMPANY",
                    "ACTIVE_SLOT_RELEASED", 0, (int) jobPostingRepository.countByCompanyId(companyId), resultingActive,
                    null, null, null, actorUsername, reason);

            invalidateCache(companyId, null);
            log.info("Released active slot for companyId={}, activeCount now={}", companyId, resultingActive);
        }
    }

    private CompanySubscriptionContext resolveCompanySubscription(Long companyId) {
        Optional<SubscriptionEntity> subOpt = subscriptionRepository.findByCompanyIdAndStatus(companyId, SubscriptionStatus.ACTIVE);
        if (subOpt.isEmpty()) {
            return new CompanySubscriptionContext(null, "FREE", "Free Company Plan", "NONE", 5, 1, null, null);
        }

        SubscriptionEntity sub = subOpt.get();
        Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(sub.getPlanId());
        if (planOpt.isEmpty()) {
            return new CompanySubscriptionContext(sub.getPlanId(), "DEFAULT", "Default Company Plan", sub.getStatus().name(), 5, 1, sub.getCurrentPeriodStart(), sub.getCurrentPeriodEnd());
        }

        SubscriptionPlanEntity plan = planOpt.get();
        Map<String, Object> limits = parsePlanLimits(plan);

        int maxActive = 5;
        int totalAllowance = 1;

        // Dynamic PlanCapabilityRepository check (Module 57 Plan Builder)
        if (planCapabilityRepository != null && plan.getId() != null) {
            var actCapOpt = planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(plan.getId(), "recruiter.jobs.active_concurrency");
            if (actCapOpt.isPresent()) {
                var cap = actCapOpt.get();
                if (Boolean.TRUE.equals(cap.getIsUnlimited())) {
                    maxActive = Integer.MAX_VALUE;
                } else if (cap.getNumericLimit() != null && cap.getNumericLimit() > 0) {
                    maxActive = cap.getNumericLimit().intValue();
                }
            }
            var totCapOpt = planCapabilityRepository.findByPlanIdAndPlanVersionIdIsNullAndFeatureCode(plan.getId(), "recruiter.jobs.posting_total");
            if (totCapOpt.isPresent()) {
                var cap = totCapOpt.get();
                if (Boolean.TRUE.equals(cap.getIsUnlimited())) {
                    totalAllowance = Integer.MAX_VALUE;
                } else if (cap.getNumericLimit() != null && cap.getNumericLimit() > 0) {
                    totalAllowance = cap.getNumericLimit().intValue();
                }
            }
        }

        // 1. Check feature limits JSON
        if (limits.containsKey("recruiter.jobs.active_concurrency")) {
            Object val = limits.get("recruiter.jobs.active_concurrency");
            if (val != null) {
                if ("unlimited".equalsIgnoreCase(String.valueOf(val))) {
                    maxActive = Integer.MAX_VALUE;
                } else {
                    try { maxActive = Integer.parseInt(String.valueOf(val)); } catch (Exception ignored) {}
                }
            }
        } else if (limits.containsKey("jobPostings") || limits.containsKey("jobs")) {
            Object val = limits.getOrDefault("jobPostings", limits.get("jobs"));
            if (val != null) {
                if ("unlimited".equalsIgnoreCase(String.valueOf(val))) {
                    maxActive = Integer.MAX_VALUE;
                } else {
                    try { maxActive = Integer.parseInt(String.valueOf(val)); } catch (Exception ignored) {}
                }
            }
        } else {
            String planCode = plan.getCode() != null ? plan.getCode().toLowerCase() : "";
            String planName = plan.getName() != null ? plan.getName().toLowerCase() : "";
            if (planCode.contains("enterprise") || planName.contains("enterprise") || planCode.contains("business") || planName.contains("business")) {
                maxActive = Integer.MAX_VALUE;
            } else if (planCode.contains("starter") || planCode.contains("basic")) {
                maxActive = 15;
            } else if (planCode.contains("premium")) {
                maxActive = 5;
            } else if (planCode.contains("pro")) {
                maxActive = 15;
            }
        }

        if (limits.containsKey("recruiter.jobs.posting_total")) {
            Object val = limits.get("recruiter.jobs.posting_total");
            if (val != null) {
                if ("unlimited".equalsIgnoreCase(String.valueOf(val))) {
                    totalAllowance = Integer.MAX_VALUE;
                } else {
                    try { totalAllowance = Integer.parseInt(String.valueOf(val)); } catch (Exception ignored) {}
                }
            }
        } else if (limits.containsKey("totalJobAllowance") || limits.containsKey("totalJobs") || limits.containsKey("postingAllowance")) {
            Object val = limits.getOrDefault("totalJobAllowance", limits.getOrDefault("totalJobs", limits.get("postingAllowance")));
            if (val != null) {
                if ("unlimited".equalsIgnoreCase(String.valueOf(val))) {
                    totalAllowance = Integer.MAX_VALUE;
                } else {
                    try { totalAllowance = Integer.parseInt(String.valueOf(val)); } catch (Exception ignored) {}
                }
            }
        } else {
            String planCode = plan.getCode() != null ? plan.getCode().toLowerCase() : "";
            String planName = plan.getName() != null ? plan.getName().toLowerCase() : "";
            if (planCode.contains("enterprise") || planName.contains("enterprise") || planCode.contains("business") || planName.contains("business")) {
                totalAllowance = Integer.MAX_VALUE;
            } else if (planCode.contains("pro")) {
                totalAllowance = 30;
            } else if (planCode.contains("premium") || planCode.contains("starter")) {
                totalAllowance = 15;
            }
        }

        String tier = "COMPANY";
        String planCode = plan.getCode() != null ? plan.getCode().toLowerCase() : "";
        if (planCode.contains("enterprise")) {
            tier = "ENTERPRISE";
        } else if (planCode.contains("business")) {
            tier = "BUSINESS";
        } else if (planCode.contains("starter") || planCode.contains("basic")) {
            tier = "STARTER";
        } else if (planCode.contains("premium")) {
            tier = "PREMIUM";
        } else if (planCode.contains("pro")) {
            tier = "PRO";
        } else if (plan.getCode() != null) {
            tier = plan.getCode().toUpperCase();
        }
        return new CompanySubscriptionContext(plan.getId(), tier, plan.getName(), sub.getStatus().name(),
                maxActive, totalAllowance, sub.getCurrentPeriodStart(), sub.getCurrentPeriodEnd());
    }

    private Map<String, Object> parsePlanLimits(SubscriptionPlanEntity plan) {
        if (plan == null || plan.getFeatureLimitsJson() == null || plan.getFeatureLimitsJson().isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(plan.getFeatureLimitsJson(), new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    private void recordLedgerEntry(Long userId, Long companyId, Long jobId, String accountType, String planTier,
                                   String opType, int creditDelta, int consumedAfter, int activeAfter,
                                   LocalDateTime start, LocalDateTime end, String idempotencyKey,
                                   String actorUsername, String workflow) {
        try {
            JobQuotaUsageLedger entry = JobQuotaUsageLedger.builder()
                    .userId(userId)
                    .companyId(companyId)
                    .jobId(jobId)
                    .accountType(accountType)
                    .planTier(planTier)
                    .operationType(opType)
                    .creditDelta(creditDelta)
                    .postsConsumedAfter(consumedAfter)
                    .activeJobsAfter(activeAfter)
                    .billingPeriodStart(start)
                    .billingPeriodEnd(end)
                    .idempotencyKey(idempotencyKey)
                    .actorUsername(actorUsername)
                    .workflow(workflow)
                    .build();

            ledgerRepository.save(entry);
        } catch (Exception e) {
            log.error("Failed to persist job quota usage ledger entry: {}", e.getMessage(), e);
        }
    }

    private void invalidateCache(Long companyId, Long userId) {
        CacheInvalidationService cacheService = cacheInvalidationServiceProvider != null ? cacheInvalidationServiceProvider.getIfAvailable() : null;
        if (cacheService != null) {
            try {
                if (companyId != null) {
                    cacheService.invalidateJobCache(companyId, null);
                }
            } catch (Exception e) {
                log.warn("Redis cache invalidation encountered non-fatal error: {}", e.getMessage());
            }
        }
    }

    // Helper Value Objects
    @lombok.Value
    private static class IndividualSubscriptionContext {
        Long planId;
        String planTier;
        String planName;
        String status;
        int allocatedPosts;
        int maxActiveJobs;
        boolean lifetime;
        LocalDateTime periodStart;
        LocalDateTime periodEnd;
    }

    @lombok.Value
    private static class CompanySubscriptionContext {
        Long planId;
        String planTier;
        String planName;
        String status;
        int maxActiveJobs;
        int totalAllowance;
        LocalDateTime periodStart;
        LocalDateTime periodEnd;
    }
}
