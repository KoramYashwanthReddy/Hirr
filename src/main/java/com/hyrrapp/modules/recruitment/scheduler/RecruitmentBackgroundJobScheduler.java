package com.hyrrapp.modules.recruitment.scheduler;

import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.service.BackgroundJobOrchestrationEngine;
import com.hyrrapp.modules.jobs.service.BackgroundJobSchedulerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Scheduled coordinator for durable recruitment background operations,
 * periodic job dispatching, time-sensitive expiration scans, and lease recovery.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecruitmentBackgroundJobScheduler {

    private final BackgroundJobOrchestrationEngine orchestrationEngine;
    private final BackgroundJobSchedulerService schedulerService;

    /**
     * Dispatches pending recruitment and general background jobs across worker instances.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.recruitment.jobs.dispatch-interval-ms:5000}")
    public int runPendingJobDispatcher() {
        try {
            int dispatched = orchestrationEngine.pollAndDispatchEligibleJobs(20);
            if (dispatched > 0) {
                log.debug("RecruitmentBackgroundJobScheduler dispatched {} background jobs", dispatched);
            }
            return dispatched;
        } catch (Exception ex) {
            log.error("Error in scheduled background job dispatch: {}", ex.getMessage(), ex);
            return 0;
        }
    }

    /**
     * Scheduled trigger queuing an interview reminder scan across active schedules.
     */
    @Scheduled(cron = "${hyrrapp.recruitment.jobs.interview-reminder-cron:0 */30 * * * *}")
    public void scheduleInterviewReminders() {
        log.debug("Triggering scheduled interview reminder background job...");
        try {
            schedulerService.scheduleOneTimeJob(
                    JobType.INTERVIEW_REMINDER_DISPATCH,
                    "Periodic Interview Reminder Scan",
                    LocalDateTime.now(),
                    3,
                    "SYSTEM",
                    "INTERVIEW_SCAN",
                    0L,
                    UUID.randomUUID().toString(),
                    "interview-reminder-scan-" + System.currentTimeMillis() / (1000 * 60 * 30),
                    Map.of("windowMinutes", 60)
            );
        } catch (Exception ex) {
            log.error("Failed to schedule interview reminder job: {}", ex.getMessage(), ex);
        }
    }

    /**
     * Scheduled trigger queuing offer expiration inspection.
     */
    @Scheduled(cron = "${hyrrapp.recruitment.jobs.offer-expiration-cron:0 */15 * * * *}")
    public void scheduleOfferExpirationScan() {
        log.debug("Triggering scheduled offer expiration background job...");
        try {
            schedulerService.scheduleOneTimeJob(
                    JobType.OFFER_EXPIRATION_SCAN,
                    "Periodic Offer Expiration Scan",
                    LocalDateTime.now(),
                    3,
                    "SYSTEM",
                    "OFFER_EXPIRATION",
                    0L,
                    UUID.randomUUID().toString(),
                    "offer-expiration-scan-" + System.currentTimeMillis() / (1000 * 60 * 15),
                    Map.of("checkTimestamp", LocalDateTime.now().toString())
            );
        } catch (Exception ex) {
            log.error("Failed to schedule offer expiration scan: {}", ex.getMessage(), ex);
        }
    }

    /**
     * Scheduled trigger executing retry sweep for failed recruitment notifications and tasks.
     */
    @Scheduled(cron = "${hyrrapp.recruitment.jobs.retry-cron:0 */10 * * * *}")
    public void scheduleRetryProcessing() {
        log.debug("Triggering scheduled recruitment retry sweep...");
        try {
            schedulerService.scheduleOneTimeJob(
                    JobType.RECRUITMENT_RETRY_PROCESSOR,
                    "Periodic Recruitment Retry Sweep",
                    LocalDateTime.now(),
                    5,
                    "SYSTEM",
                    "RETRY_SWEEP",
                    0L,
                    UUID.randomUUID().toString(),
                    "recruitment-retry-sweep-" + System.currentTimeMillis() / (1000 * 60 * 10),
                    Map.of("sweepTimestamp", LocalDateTime.now().toString())
            );
        } catch (Exception ex) {
            log.error("Failed to schedule recruitment retry processor: {}", ex.getMessage(), ex);
        }
    }

    /**
     * Periodically sweeps and recovers abandoned worker leases to guarantee fencing safety.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.recruitment.jobs.lease-recovery-interval-ms:60000}")
    public int recoverStaleLeases() {
        try {
            return orchestrationEngine.recoverStaleWorkerClaims();
        } catch (Exception ex) {
            log.error("Failed to recover stale background job worker leases: {}", ex.getMessage(), ex);
            return 0;
        }
    }
}

