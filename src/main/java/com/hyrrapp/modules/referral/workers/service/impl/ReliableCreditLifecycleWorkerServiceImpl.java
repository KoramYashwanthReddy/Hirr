package com.hyrrapp.modules.referral.workers.service.impl;

import com.hyrrapp.modules.referral.credits.dto.CreditExpirationSweepResultDto;
import com.hyrrapp.modules.referral.credits.dto.CreditLifecycleSweepRequest;
import com.hyrrapp.modules.referral.credits.dto.CreditMaturationSweepResultDto;
import com.hyrrapp.modules.referral.credits.dto.ReservationExpirationSweepResultDto;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLifecycleService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditReservationService;
import com.hyrrapp.modules.referral.maturation.dto.BatchMaturationExecutionSummaryDto;
import com.hyrrapp.modules.referral.maturation.service.ReferralRewardMaturationService;
import com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService;
import com.hyrrapp.modules.referral.workers.config.WorkerCoordinationProperties;
import com.hyrrapp.modules.referral.workers.enums.WorkerType;
import com.hyrrapp.modules.referral.workers.model.WorkerClaim;
import com.hyrrapp.modules.referral.workers.model.WorkerExecutionSummaryDto;
import com.hyrrapp.modules.referral.workers.service.ReliableCreditLifecycleWorkerService;
import com.hyrrapp.modules.referral.workers.service.WorkerLeaseCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReliableCreditLifecycleWorkerServiceImpl implements ReliableCreditLifecycleWorkerService {

    private final WorkerLeaseCoordinator leaseCoordinator;
    private final HirrCreditLifecycleService creditLifecycleService;
    private final HirrCreditReservationService reservationService;
    private final ReferralRewardMaturationService rewardMaturationService;
    private final ObjectProvider<ReferralEmergencyControlService> emergencyControlServiceProvider;
    private final WorkerCoordinationProperties properties;

    @Override
    public WorkerExecutionSummaryDto executeCoordinatedMaturationSweep(CreditLifecycleSweepRequest request) {
        long startTime = System.currentTimeMillis();
        String taskKey = "SWEEP:CREDIT_MATURATION";

        if (isEmergencySuspended()) {
            log.warn("Credit maturation sweep skipped: background processing is suspended by emergency control");
            return buildSuspendedSummary("CREDIT_MATURATION_SWEEP", taskKey, startTime);
        }

        Duration leaseDuration = Duration.ofSeconds(properties.getLeaderLeaseSeconds());
        Optional<WorkerClaim> leaseOpt = leaseCoordinator.acquireJobLeaderLease(taskKey, WorkerType.CREDIT_MATURATION_SWEEP, leaseDuration);

        if (leaseOpt.isEmpty()) {
            log.info("Credit maturation sweep skipped: another instance holds the leader lease");
            return buildSkippedSummary("CREDIT_MATURATION_SWEEP", taskKey, startTime, "Leader lease held by another instance");
        }

        WorkerClaim claim = leaseOpt.get();
        try {
            int batchSize = (request != null && request.getBatchSize() != null && request.getBatchSize() > 0)
                    ? request.getBatchSize()
                    : properties.getMaturationBatchSize();

            CreditLifecycleSweepRequest sweepReq = request != null ? request : CreditLifecycleSweepRequest.builder()
                    .batchSize(batchSize)
                    .triggeredBy("COORDINATED_MATURATION_WORKER")
                    .build();

            CreditMaturationSweepResultDto result = creditLifecycleService.executeMaturationSweep(sweepReq, null);
            leaseCoordinator.completeClaim(claim);

            return WorkerExecutionSummaryDto.builder()
                    .workerType("CREDIT_MATURATION_SWEEP")
                    .taskKey(taskKey)
                    .leaderAcquired(true)
                    .processedCount(result.getProcessedCount())
                    .succeededCount(result.getMaturedCount())
                    .skippedCount(result.getSkippedCount())
                    .failedCount(result.getFailedCount())
                    .executionDurationMs(System.currentTimeMillis() - startTime)
                    .executedAt(LocalDateTime.now())
                    .details(result.getMaturedAwardReferences())
                    .build();
        } catch (Exception ex) {
            log.error("Error executing coordinated maturation sweep: {}", ex.getMessage(), ex);
            leaseCoordinator.failClaim(claim, ex, true);
            throw ex;
        }
    }

    @Override
    public WorkerExecutionSummaryDto executeCoordinatedExpirationSweep(CreditLifecycleSweepRequest request) {
        long startTime = System.currentTimeMillis();
        String taskKey = "SWEEP:CREDIT_EXPIRATION";

        if (isEmergencySuspended()) {
            log.warn("Credit expiration sweep skipped: background processing is suspended by emergency control");
            return buildSuspendedSummary("CREDIT_EXPIRATION_SWEEP", taskKey, startTime);
        }

        Duration leaseDuration = Duration.ofSeconds(properties.getLeaderLeaseSeconds());
        Optional<WorkerClaim> leaseOpt = leaseCoordinator.acquireJobLeaderLease(taskKey, WorkerType.CREDIT_EXPIRATION_SWEEP, leaseDuration);

        if (leaseOpt.isEmpty()) {
            log.info("Credit expiration sweep skipped: another instance holds the leader lease");
            return buildSkippedSummary("CREDIT_EXPIRATION_SWEEP", taskKey, startTime, "Leader lease held by another instance");
        }

        WorkerClaim claim = leaseOpt.get();
        try {
            int batchSize = (request != null && request.getBatchSize() != null && request.getBatchSize() > 0)
                    ? request.getBatchSize()
                    : properties.getExpirationBatchSize();

            CreditLifecycleSweepRequest sweepReq = request != null ? request : CreditLifecycleSweepRequest.builder()
                    .batchSize(batchSize)
                    .triggeredBy("COORDINATED_EXPIRATION_WORKER")
                    .build();

            CreditExpirationSweepResultDto result = creditLifecycleService.executeExpirationSweep(sweepReq, null);
            leaseCoordinator.completeClaim(claim);

            return WorkerExecutionSummaryDto.builder()
                    .workerType("CREDIT_EXPIRATION_SWEEP")
                    .taskKey(taskKey)
                    .leaderAcquired(true)
                    .processedCount(result.getProcessedCount())
                    .succeededCount(result.getExpiredCount())
                    .skippedCount(result.getSkippedCount())
                    .failedCount(result.getFailedCount())
                    .executionDurationMs(System.currentTimeMillis() - startTime)
                    .executedAt(LocalDateTime.now())
                    .details(result.getExpiredAwardReferences())
                    .build();
        } catch (Exception ex) {
            log.error("Error executing coordinated expiration sweep: {}", ex.getMessage(), ex);
            leaseCoordinator.failClaim(claim, ex, true);
            throw ex;
        }
    }

    @Override
    public WorkerExecutionSummaryDto executeCoordinatedReservationExpirationSweep(Integer batchSize) {
        long startTime = System.currentTimeMillis();
        String taskKey = "SWEEP:RESERVATION_EXPIRATION";

        if (isEmergencySuspended()) {
            log.warn("Reservation expiration sweep skipped: background processing is suspended by emergency control");
            return buildSuspendedSummary("RESERVATION_EXPIRATION_SWEEP", taskKey, startTime);
        }

        Duration leaseDuration = Duration.ofSeconds(properties.getLeaderLeaseSeconds());
        Optional<WorkerClaim> leaseOpt = leaseCoordinator.acquireJobLeaderLease(taskKey, WorkerType.RESERVATION_EXPIRATION_SWEEP, leaseDuration);

        if (leaseOpt.isEmpty()) {
            log.info("Reservation expiration sweep skipped: another instance holds the leader lease");
            return buildSkippedSummary("RESERVATION_EXPIRATION_SWEEP", taskKey, startTime, "Leader lease held by another instance");
        }

        WorkerClaim claim = leaseOpt.get();
        try {
            int effectiveBatch = (batchSize != null && batchSize > 0) ? batchSize : properties.getReservationBatchSize();
            ReservationExpirationSweepResultDto result = reservationService.sweepExpiredReservations(effectiveBatch, null);
            leaseCoordinator.completeClaim(claim);

            return WorkerExecutionSummaryDto.builder()
                    .workerType("RESERVATION_EXPIRATION_SWEEP")
                    .taskKey(taskKey)
                    .leaderAcquired(true)
                    .processedCount(result.getProcessedCount())
                    .succeededCount(result.getReleasedCount())
                    .skippedCount(0)
                    .failedCount(result.getFailedCount())
                    .executionDurationMs(System.currentTimeMillis() - startTime)
                    .executedAt(LocalDateTime.now())
                    .details(result.getReleasedReservationReferences())
                    .build();
        } catch (Exception ex) {
            log.error("Error executing coordinated reservation expiration sweep: {}", ex.getMessage(), ex);
            leaseCoordinator.failClaim(claim, ex, true);
            throw ex;
        }
    }

    @Override
    public WorkerExecutionSummaryDto executeCoordinatedRewardMaturationBatch(int batchLimit) {
        long startTime = System.currentTimeMillis();
        String taskKey = "SWEEP:REWARD_MATURATION";

        if (isEmergencySuspended()) {
            log.warn("Referral reward maturation batch skipped: background processing is suspended by emergency control");
            return buildSuspendedSummary("REWARD_MATURATION_BATCH", taskKey, startTime);
        }

        Duration leaseDuration = Duration.ofSeconds(properties.getLeaderLeaseSeconds());
        Optional<WorkerClaim> leaseOpt = leaseCoordinator.acquireJobLeaderLease(taskKey, WorkerType.REWARD_MATURATION_BATCH, leaseDuration);

        if (leaseOpt.isEmpty()) {
            log.info("Referral reward maturation batch skipped: another instance holds the leader lease");
            return buildSkippedSummary("REWARD_MATURATION_BATCH", taskKey, startTime, "Leader lease held by another instance");
        }

        WorkerClaim claim = leaseOpt.get();
        try {
            int limit = batchLimit > 0 ? batchLimit : properties.getMaturationBatchSize();
            BatchMaturationExecutionSummaryDto result = rewardMaturationService.executeScheduledMaturationRun(limit);
            leaseCoordinator.completeClaim(claim);

            return WorkerExecutionSummaryDto.builder()
                    .workerType("REWARD_MATURATION_BATCH")
                    .taskKey(taskKey)
                    .leaderAcquired(true)
                    .processedCount(result.getTotalEvaluated())
                    .succeededCount(result.getTotalMatured())
                    .skippedCount(result.getTotalHeldOrDeferred() + result.getTotalDisqualified())
                    .failedCount(result.getTotalFailed())
                    .executionDurationMs(System.currentTimeMillis() - startTime)
                    .executedAt(LocalDateTime.now())
                    .details(List.of("Discovered=" + result.getTotalDiscovered(), "Matured=" + result.getTotalMatured()))
                    .build();
        } catch (Exception ex) {
            log.error("Error executing coordinated reward maturation batch: {}", ex.getMessage(), ex);
            leaseCoordinator.failClaim(claim, ex, true);
            throw ex;
        }
    }

    @Override
    public int recoverAbandonedWorkerLeases() {
        return leaseCoordinator.recoverExpiredLeases();
    }

    private boolean isEmergencySuspended() {
        var emergencyService = emergencyControlServiceProvider != null ? emergencyControlServiceProvider.getIfAvailable() : null;
        return emergencyService != null && emergencyService.isBackgroundProcessingSuspended();
    }

    private WorkerExecutionSummaryDto buildSuspendedSummary(String workerType, String taskKey, long startTime) {
        return WorkerExecutionSummaryDto.builder()
                .workerType(workerType)
                .taskKey(taskKey)
                .leaderAcquired(false)
                .processedCount(0)
                .succeededCount(0)
                .skippedCount(1)
                .failedCount(0)
                .executionDurationMs(System.currentTimeMillis() - startTime)
                .executedAt(LocalDateTime.now())
                .details(List.of("Suspended by emergency referral control"))
                .build();
    }

    private WorkerExecutionSummaryDto buildSkippedSummary(String workerType, String taskKey, long startTime, String reason) {
        return WorkerExecutionSummaryDto.builder()
                .workerType(workerType)
                .taskKey(taskKey)
                .leaderAcquired(false)
                .processedCount(0)
                .succeededCount(0)
                .skippedCount(1)
                .failedCount(0)
                .executionDurationMs(System.currentTimeMillis() - startTime)
                .executedAt(LocalDateTime.now())
                .details(List.of(reason))
                .build();
    }
}

