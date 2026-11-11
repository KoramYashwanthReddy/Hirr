package com.hyrrapp.modules.referral.maturation.scheduler;

import com.hyrrapp.modules.referral.workers.model.WorkerExecutionSummaryDto;
import com.hyrrapp.modules.referral.workers.service.ReliableCreditLifecycleWorkerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Scheduled background tasks for referral reward maturation batch evaluation,
 * coordinated across instances via distributed leases (Module 93).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReferralRewardMaturationScheduler {

    private final ReliableCreditLifecycleWorkerService workerService;

    /**
     * Periodically discovers and processes overdue pending payables whose retention period has expired.
     * Defaults to running once per hour.
     */
    @Scheduled(cron = "${app.referral.maturation.cron:0 0 * * * ?}")
    public void processOverdueRewardMaturation() {
        log.info("Triggering coordinated referral reward maturation batch evaluation...");
        try {
            WorkerExecutionSummaryDto summary = workerService.executeCoordinatedRewardMaturationBatch(50);
            if (summary.isLeaderAcquired()) {
                log.info("Coordinated maturation batch completed: evaluated={}, matured={}, failed={}",
                        summary.getProcessedCount(), summary.getSucceededCount(), summary.getFailedCount());
            }
        } catch (Exception ex) {
            log.error("Fatal error during scheduled referral reward maturation batch: {}", ex.getMessage(), ex);
        }
    }
}
