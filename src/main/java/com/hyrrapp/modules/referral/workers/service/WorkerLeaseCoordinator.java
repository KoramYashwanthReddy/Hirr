package com.hyrrapp.modules.referral.workers.service;

import com.hyrrapp.modules.referral.workers.entity.WorkerTaskLeaseEntity;
import com.hyrrapp.modules.referral.workers.enums.WorkerTaskStatus;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import com.hyrrapp.modules.referral.workers.model.WorkerClaim;
import com.hyrrapp.modules.referral.workers.model.WorkerLeaseMetricsDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Duration;
import java.util.Optional;

/**
 * Service contract for distributed worker lease acquisition, execution tracking,
 * fencing token enforcement, and expired lease recovery (Module 93).
 */
public interface WorkerLeaseCoordinator {

    /**
     * Atomically acquires a mutual exclusion leader lease for a scheduled batch or sweep job.
     * Prevents overlapping executions when multiple application instances trigger the same schedule.
     */
    Optional<WorkerClaim> acquireJobLeaderLease(String jobKey, WorkerType workerType, Duration leaseDuration);

    /**
     * Atomically claims an individual task item with fencing token protection.
     */
    Optional<WorkerClaim> acquireTaskClaim(
            String taskKey,
            WorkerType workerType,
            String aggregateType,
            Long aggregateId,
            String tenantId,
            Duration leaseDuration
    );

    /**
     * Marks a claimed task as successfully completed.
     * Enforces fencing token match to reject stale worker writes.
     */
    void completeClaim(WorkerClaim claim);

    /**
     * Records failure and schedules backoff retry or dead-letter transition.
     */
    void failClaim(WorkerClaim claim, Throwable error, boolean isTransient);

    /**
     * Gracefully releases an active claim back to READY status without incrementing failure counts.
     */
    void releaseClaim(WorkerClaim claim);

    /**
     * Periodically discovers expired active leases, fences stale workers, and restores tasks to RETRY_WAIT or DEAD_LETTER.
     */
    int recoverExpiredLeases();

    /**
     * Checks if a held claim is still authoritative and unexpired.
     */
    boolean isClaimValid(WorkerClaim claim);

    /**
     * Retrieves telemetry metrics for background worker leases and recovery.
     */
    WorkerLeaseMetricsDto getMetrics();

    /**
     * Retrieves paginated leases for operational inspection.
     */
    Page<WorkerTaskLeaseEntity> getLeases(WorkerTaskStatus status, WorkerType workerType, Pageable pageable);
}

