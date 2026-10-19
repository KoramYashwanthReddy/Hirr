package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.dto.EnqueueJobRequest;
import com.hyrrapp.modules.company.entity.VerificationBackgroundJob;
import com.hyrrapp.modules.company.entity.VerificationJobType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Enterprise polling and lease recovery worker for Company Verification background jobs (Module 26).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "hirr.verification.jobs", name = "enabled", havingValue = "true", matchIfMissing = true)
public class VerificationJobPoller {

    private final VerificationJobService jobService;
    private final String workerId = "verif-worker-" + UUID.randomUUID().toString().substring(0, 8);

    @Value("${hirr.verification.jobs.batch-size:10}")
    private int batchSize = 10;

    /**
     * Periodically polls and claims eligible background jobs.
     */
    @Scheduled(fixedDelayString = "${hirr.verification.jobs.poll-interval-ms:5000}")
    public void pollAndProcessJobs() {
        try {
            List<VerificationBackgroundJob> claimed = jobService.claimNextJobs(batchSize, workerId);
            if (!claimed.isEmpty()) {
                log.debug("Worker {} claimed {} background jobs for processing", workerId, claimed.size());
            }

            for (VerificationBackgroundJob job : claimed) {
                try {
                    jobService.executeClaimedJob(job.getJobId(), job.getLeaseToken());
                } catch (Exception ex) {
                    log.error("Unhandled error processing claimed job {}: {}", job.getJobId(), ex.getMessage(), ex);
                }
            }
        } catch (Exception ex) {
            log.error("Error during background job poll cycle: {}", ex.getMessage(), ex);
        }
    }

    /**
     * Periodically recovers expired leases from crashed or timed-out instances.
     */
    @Scheduled(fixedDelayString = "${hirr.verification.jobs.recovery-interval-ms:60000}")
    public void recoverStaleLeases() {
        try {
            int recovered = jobService.recoverStaleLeases();
            if (recovered > 0) {
                log.info("Lease recovery cycle: repaired {} expired background job leases", recovered);
            }
        } catch (Exception ex) {
            log.error("Error during background job lease recovery: {}", ex.getMessage(), ex);
        }
    }

    /**
     * Periodically enqueues SLA deadline evaluation job.
     */
    @Scheduled(fixedDelayString = "${hirr.verification.jobs.sla-eval-interval-ms:60000}")
    public void schedulePeriodicSlaEvaluation() {
        try {
            String idempKey = "SLA-EVAL-" + (System.currentTimeMillis() / 60000);
            jobService.enqueueJob(
                    EnqueueJobRequest.builder()
                            .jobType(VerificationJobType.SLA_DEADLINE_EVALUATION)
                            .idempotencyKey(idempKey)
                            .priority(7)
                            .build(),
                    "SystemScheduler"
            );
        } catch (Exception ex) {
            log.warn("Failed to enqueue periodic SLA evaluation job: {}", ex.getMessage());
        }
    }

    /**
     * Periodically enqueues Data Retention cleanup job.
     */
    @Scheduled(fixedDelayString = "${hirr.verification.jobs.retention-interval-ms:3600000}")
    public void schedulePeriodicDataRetentionCleanup() {
        try {
            String idempKey = "RETENTION-" + (System.currentTimeMillis() / 3600000);
            jobService.enqueueJob(
                    EnqueueJobRequest.builder()
                            .jobType(VerificationJobType.DATA_RETENTION_CLEANUP)
                            .idempotencyKey(idempKey)
                            .priority(3)
                            .build(),
                    "RetentionScheduler"
            );
        } catch (Exception ex) {
            log.warn("Failed to enqueue periodic data retention job: {}", ex.getMessage());
        }
    }
}
