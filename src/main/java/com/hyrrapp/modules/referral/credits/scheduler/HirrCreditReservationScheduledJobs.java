package com.hyrrapp.modules.referral.credits.scheduler;

import com.hyrrapp.modules.referral.workers.model.WorkerExecutionSummaryDto;
import com.hyrrapp.modules.referral.workers.service.ReliableCreditLifecycleWorkerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Scheduled background tasks for Hirr Credits reservation expiration sweeps,
 * coordinated across instances via distributed leases (Module 93).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "hirrapp.credits.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class HirrCreditReservationScheduledJobs {

    private final ReliableCreditLifecycleWorkerService workerService;

    /**
     * Executes sweep of timed-out reservations periodically.
     * Defaults to every 5 minutes.
     */
    @Scheduled(cron = "${hirrapp.credits.reservation-expiration-sweep.cron:0 */5 * * * *}")
    public void runReservationExpirationSweep() {
        log.info("Triggering coordinated reservation expiration sweep at {}", LocalDateTime.now());
        try {
            WorkerExecutionSummaryDto summary = workerService.executeCoordinatedReservationExpirationSweep(50);
            if (summary.isLeaderAcquired()) {
                log.info("Coordinated reservation expiration sweep completed: processed={}, released={}, failed={}",
                        summary.getProcessedCount(), summary.getSucceededCount(), summary.getFailedCount());
            }
        } catch (Exception ex) {
            log.error("Scheduled reservation expiration sweep failed: {}", ex.getMessage(), ex);
        }
    }
}
