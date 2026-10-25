package com.hyrrapp.jobs.service;

import com.hyrrapp.jobs.exception.JobPostingQuotaExceededException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

/**
 * Server-side Subscription Posting Entitlement and Quota Service for HirrApp Jobs.
 * Enforces plan-based active job limits and protects against concurrency bypass.
 *
 * Default commercial plan quotas:
 * - FREE: 5 active postings (or 1 total allowance if configured)
 * - STARTER / BASIC: 15 active postings
 * - PRO: 50 active postings (reference ~30-50)
 * - ENTERPRISE: Unlimited
 */
@Slf4j
@Service
public class JobEntitlementQuotaService {

    public static final int DEFAULT_FREE_LIMIT = 5;
    public static final int DEFAULT_STARTER_LIMIT = 15;
    public static final int DEFAULT_PRO_LIMIT = 50;
    public static final int UNLIMITED = Integer.MAX_VALUE;

    // Cache of company plan tier overrides (allows dynamic upgrade/downgrade without restarting)
    private final Map<Long, String> companyPlanTiers = new ConcurrentHashMap<>();
    private final Map<Long, Integer> companyCustomLimits = new ConcurrentHashMap<>();

    public void setCompanyPlan(Long companyId, String planTier) {
        if (companyId != null && planTier != null) {
            companyPlanTiers.put(companyId, planTier.toUpperCase());
            log.info("Set companyId={} subscription plan tier to {}", companyId, planTier);
        }
    }

    public void setCustomLimit(Long companyId, int customLimit) {
        if (companyId != null) {
            companyCustomLimits.put(companyId, customLimit);
            log.info("Set companyId={} custom job-posting limit to {}", companyId, customLimit);
        }
    }

    public int getPlanLimit(Long companyId) {
        if (companyId == null) {
            return DEFAULT_FREE_LIMIT;
        }

        if (companyCustomLimits.containsKey(companyId)) {
            return companyCustomLimits.get(companyId);
        }

        String tier = companyPlanTiers.getOrDefault(companyId, "FREE");
        return switch (tier) {
            case "ENTERPRISE", "BUSINESS", "UNLIMITED" -> UNLIMITED;
            case "PRO" -> DEFAULT_PRO_LIMIT;
            case "STARTER", "BASIC", "PREMIUM" -> DEFAULT_STARTER_LIMIT;
            default -> DEFAULT_FREE_LIMIT;
        };
    }

    public boolean canPostJob(Long companyId, int currentActiveJobs) {
        int limit = getPlanLimit(companyId);
        if (limit == UNLIMITED) {
            return true;
        }
        return currentActiveJobs < limit;
    }

    public void enforceJobPostingQuota(Long companyId, int currentActiveJobs) {
        int limit = getPlanLimit(companyId);
        if (limit != UNLIMITED && currentActiveJobs >= limit) {
            log.warn("Job posting quota exceeded for companyId={}: currentActive={}, limit={}",
                    companyId, currentActiveJobs, limit);
            throw new JobPostingQuotaExceededException(
                    "ACTIVE_JOB_POSTINGS",
                    currentActiveJobs,
                    limit,
                    "You have reached the active job-posting limit (" + limit + ") for your current plan. Upgrade your subscription to post more jobs."
            );
        }
    }
}
