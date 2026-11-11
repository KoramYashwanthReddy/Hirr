package com.hyrrapp.modules.referral.workers.service;

import com.hyrrapp.modules.referral.credits.dto.CreditLifecycleSweepRequest;
import com.hyrrapp.modules.referral.workers.model.WorkerExecutionSummaryDto;

/**
 * Service contract for reliable credit lifecycle background workers coordinated
 * via distributed leases, emergency suspension checks, and authoritative domain execution (Module 93).
 */
public interface ReliableCreditLifecycleWorkerService {

    /**
     * Executes coordinated pending credit maturation sweep across worker instances.
     */
    WorkerExecutionSummaryDto executeCoordinatedMaturationSweep(CreditLifecycleSweepRequest request);

    /**
     * Executes coordinated credit expiration sweep across worker instances.
     */
    WorkerExecutionSummaryDto executeCoordinatedExpirationSweep(CreditLifecycleSweepRequest request);

    /**
     * Executes coordinated reservation expiration sweep across worker instances.
     */
    WorkerExecutionSummaryDto executeCoordinatedReservationExpirationSweep(Integer batchSize);

    /**
     * Executes coordinated referral reward maturation batch evaluation across worker instances.
     */
    WorkerExecutionSummaryDto executeCoordinatedRewardMaturationBatch(int batchLimit);

    /**
     * Discovers and reclaims expired worker leases.
     */
    int recoverAbandonedWorkerLeases();
}

