package com.hyrrapp.modules.jobs.service;

import com.hyrrapp.modules.jobs.dto.JobPostingEntitlementDto;
import com.hyrrapp.modules.jobs.dto.JobPostingPreflightDto;

/**
 * Authoritative Centralized Job Subscription Entitlement & Quota Service (Module 17).
 * Single source of truth for:
 * - Resolving individual and company subscription entitlements
 * - Enforcing new-post credit limits (Free: 1 lifetime, Premium: 5/mo, Pro: 10/mo)
 * - Enforcing concurrent active-job limits (Free: 1, Premium: 3, Pro: 7; Company: 5/15/unlimited)
 * - Atomic transactional reservation, idempotency, and concurrency safety
 * - Maintaining immutable usage metering ledger records
 * - Handling upgrades, downgrades, and period resets
 */
public interface JobEntitlementService {

    /**
     * Resolves effective subscription entitlements and current usage for the poster.
     * Dispatches between Individual poster and Company poster based on context.
     *
     * @param userId        Authenticated user ID (or null if company-scoped)
     * @param companyId     Target company ID (or null if individual-scoped)
     * @param actorUsername Initiating actor username for audit and role verification
     * @return Authoritative entitlement DTO
     */
    JobPostingEntitlementDto resolvePostingEntitlements(Long userId, Long companyId, String actorUsername);

    /**
     * Advisory preflight validation before user attempts an operation in the workspace.
     *
     * @param userId        Authenticated user ID
     * @param companyId     Target company ID
     * @param actorUsername Initiating actor
     * @param operation     Operation type: "CREATE_JOB", "PUBLISH_JOB", "REACTIVATE_JOB"
     * @param jobId         Target job ID (optional, for reactivation)
     * @return Advisory preflight DTO
     */
    JobPostingPreflightDto preflightCheck(Long userId, Long companyId, String actorUsername, String operation, Long jobId);

    /**
     * Atomically enforces and consumes a new-post credit within a transaction.
     * Throws UsageLimitExceededException if credit quota is exhausted.
     *
     * @param userId         User ID
     * @param companyId      Company ID
     * @param actorUsername  Actor username
     * @param jobId          Job ID
     * @param idempotencyKey Optional idempotency key to prevent double consumption on retries
     * @param workflow       Workflow identifier ("CREATE_JOB", "PUBLISH_JOB", "SCHEDULE_JOB")
     */
    void enforceAndConsumePostingCredit(Long userId, Long companyId, String actorUsername, Long jobId, String idempotencyKey, String workflow);

    default void enforceAndConsumePostingCredit(Long userId, Long companyId, Long jobId, String actorUsername, String idempotencyKey) {
        enforceAndConsumePostingCredit(userId, companyId, actorUsername, jobId, idempotencyKey, "POST_JOB");
    }

    /**
     * Atomically checks and reserves an active job slot.
     * Throws UsageLimitExceededException if max concurrent active job limit is reached.
     *
     * @param userId         User ID
     * @param companyId      Company ID
     * @param actorUsername  Actor username
     * @param jobId          Job ID
     * @param idempotencyKey Optional idempotency key
     * @param workflow       Workflow identifier
     */
    void enforceAndReserveActiveSlot(Long userId, Long companyId, String actorUsername, Long jobId, String idempotencyKey, String workflow);

    default void enforceAndReserveActiveSlot(Long userId, Long companyId, Long jobId, String actorUsername) {
        enforceAndReserveActiveSlot(userId, companyId, actorUsername, jobId, null, "RESERVE_ACTIVE_SLOT");
    }

    /**
     * Atomically releases an active job slot when a job is CLOSED, EXPIRED, ARCHIVED, or SUSPENDED.
     *
     * @param userId        User ID
     * @param companyId     Company ID
     * @param jobId         Job ID
     * @param actorUsername Actor username
     * @param reason        Close/expiration reason
     */
    void releaseActiveSlot(Long userId, Long companyId, Long jobId, String actorUsername, String reason);

    default void releaseActiveSlot(Long userId, Long companyId, Long jobId, String actorUsername) {
        releaseActiveSlot(userId, companyId, jobId, actorUsername, null);
    }

    default JobPostingPreflightDto preflightJobOperation(Long userId, Long companyId, String operation, Long jobId, String actorUsername) {
        return preflightCheck(userId, companyId, actorUsername, operation, jobId);
    }

    /**
     * Reconciles persisted quota counters against actual canonical job records in the database.
     *
     * @param userId    User ID
     * @param companyId Company ID
     */
    void reconcileQuotaCounters(Long userId, Long companyId);
}
