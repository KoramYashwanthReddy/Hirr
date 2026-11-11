package com.hyrrapp.modules.referral.credits.scheduler;

import com.hyrrapp.modules.referral.credits.dto.CreditLifecycleSweepRequest;
import com.hyrrapp.modules.referral.workers.model.WorkerExecutionSummaryDto;
import com.hyrrapp.modules.referral.workers.service.ReliableCreditLifecycleWorkerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Scheduled background tasks for Hirr Credits lifecycle sweeps (maturation, expiration, and recovery),
 * coordinated across instances via distributed leases and fencing tokens (Module 93).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "hirrapp.credits.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class HirrCreditLifecycleScheduledJobs {

    private final ReliableCreditLifecycleWorkerService workerService;

    /**
     * Executes pending credit maturation sweep periodically.
     * Defaults to every 30 minutes.
     */
    @Scheduled(cron = "${hirrapp.credits.maturation-sweep.cron:0 */30 * * * *}")
    public void runMaturationSweep() {
        log.info("Triggering coordinated credit maturation sweep at {}", LocalDateTime.now());
        try {
            CreditLifecycleSweepRequest request = CreditLifecycleSweepRequest.builder()
                    .batchSize(100)
                    .triggeredBy("SCHEDULED_MATURATION_SWEEP")
                    .build();
            WorkerExecutionSummaryDto summary = workerService.executeCoordinatedMaturationSweep(request);
            if (summary.isLeaderAcquired()) {
                log.info("Coordinated maturation sweep completed: processed={}, matured={}, failed={}",
                        summary.getProcessedCount(), summary.getSucceededCount(), summary.getFailedCount());
            }
        } catch (Exception ex) {
            log.error("Scheduled credit maturation sweep failed: {}", ex.getMessage(), ex);
        }
    }

    /**
     * Executes credit expiration sweep daily.
     * Defaults to 01:00 AM every night.
     */
    @Scheduled(cron = "${hirrapp.credits.expiration-sweep.cron:0 0 1 * * *}")
    public void runExpirationSweep() {
        log.info("Triggering coordinated credit expiration sweep at {}", LocalDateTime.now());
        try {
            CreditLifecycleSweepRequest request = CreditLifecycleSweepRequest.builder()
                    .batchSize(100)
                    .triggeredBy("SCHEDULED_EXPIRATION_SWEEP")
                    .build();
            WorkerExecutionSummaryDto summary = workerService.executeCoordinatedExpirationSweep(request);
            if (summary.isLeaderAcquired()) {
                log.info("Coordinated expiration sweep completed: processed={}, expired={}, failed={}",
                        summary.getProcessedCount(), summary.getSucceededCount(), summary.getFailedCount());
            }
        } catch (Exception ex) {
            log.error("Scheduled credit expiration sweep failed: {}", ex.getMessage(), ex);
        }
    }

    /**
     * Periodically discovers and recovers abandoned or expired background worker task leases.
     * Defaults to running every 60 seconds.
     */
    @Scheduled(fixedDelayString = "${hirrapp.workers.recovery-interval-ms:60000}", initialDelay = 30000)
    public void runAbandonedLeaseRecovery() {
        try {
            int recovered = workerService.recoverAbandonedWorkerLeases();
            if (recovered > 0) {
                log.info("Coordinated lease recovery: recovered {} abandoned worker leases", recovered);
            }
        } catch (Exception ex) {
            log.error("Error during scheduled abandoned lease recovery: {}", ex.getMessage(), ex);
        }
    }
}
