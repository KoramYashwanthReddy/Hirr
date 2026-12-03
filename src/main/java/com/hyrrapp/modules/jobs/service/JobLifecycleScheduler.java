package com.hyrrapp.modules.jobs.service;

import com.hyrrapp.config.redis.LockService;
import com.hyrrapp.config.redis.NoOpLockService;
import com.hyrrapp.config.redis.RedisLockService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import org.springframework.context.annotation.Lazy;

/**
 * Enterprise Job Lifecycle Scheduler (Module 07 & Module 27).
 * Automates time-based transitions:
 * 1. Scheduled Publication Poller: Dispatches due SCHEDULED jobs into ACTIVE listing.
 * 2. Automatic Expiration Sweeper: Transitions ACTIVE/PAUSED jobs with passed deadlines to EXPIRED.
 * 3. Closing Soon Reminders: Dispatches daily deduplicated closing reminders.
 *
 * Guarantees:
 * - Multi-instance concurrency safety via database row lock / isolated transactions.
 * - Idempotent processing with zero duplicate audit events or double publishing.
 * - Deterministic testing via injectable java.time.Clock.
 */
@Slf4j
@Service
public class JobLifecycleScheduler {

    private final JobPostingRepository jobPostingRepository;
    private final JobManagementService jobManagementService;
    private final NotificationService notificationService;
    private final com.hyrrapp.modules.notification.repository.NotificationRepository notificationRepository;
    private final LockService lockService;

    @Getter
    @Setter
    private Clock clock = Clock.systemDefaultZone();

    // Metrics for observability
    @Getter private final AtomicLong scheduledJobsPublishedCount = new AtomicLong(0);
    @Getter private final AtomicLong expiredJobsProcessedCount = new AtomicLong(0);
    @Getter private final AtomicLong closingRemindersCount = new AtomicLong(0);
    @Getter private final AtomicLong schedulerErrorsCount = new AtomicLong(0);

    @Autowired(required = false)
    @Setter
    private com.hyrrapp.modules.jobs.observability.JobsSubsystemHealthIndicator healthIndicator;

    @Autowired(required = false)
    @Setter
    private com.hyrrapp.modules.jobs.observability.JobObservabilityMetrics jobObservabilityMetrics;

    public JobLifecycleScheduler(JobPostingRepository jobPostingRepository,
                                 JobManagementService jobManagementService) {
        this(jobPostingRepository, jobManagementService, null, null, new NoOpLockService());
    }

    public JobLifecycleScheduler(JobPostingRepository jobPostingRepository,
                                 JobManagementService jobManagementService,
                                 @Lazy NotificationService notificationService,
                                 @Lazy com.hyrrapp.modules.notification.repository.NotificationRepository notificationRepository) {
        this(jobPostingRepository, jobManagementService, notificationService, notificationRepository, new NoOpLockService());
    }

    @Autowired
    public JobLifecycleScheduler(JobPostingRepository jobPostingRepository,
                                 JobManagementService jobManagementService,
                                 @Lazy NotificationService notificationService,
                                 @Lazy com.hyrrapp.modules.notification.repository.NotificationRepository notificationRepository,
                                 LockService lockService) {
        this.jobPostingRepository = jobPostingRepository;
        this.jobManagementService = jobManagementService;
        this.notificationService = notificationService;
        this.notificationRepository = notificationRepository;
        this.lockService = lockService != null ? lockService : new NoOpLockService();
    }

    /**
     * Polls and publishes jobs whose scheduled publication timestamp has arrived.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.jobs.lifecycle.publish-interval-ms:15000}")
    public int pollAndPublishScheduledJobs() {
        long startTime = System.currentTimeMillis();
        boolean success = true;
        try {
            try (RedisLockService.LockHandle ignored = lockService.acquireLock("job-lifecycle", "publish-scheduled", 45)) {
                if (ignored == null) {
                    log.debug("Skipping scheduled publication poll because another instance owns the distributed lock");
                    return 0;
                }
            LocalDateTime now = LocalDateTime.now(clock);
            List<JobPosting> dueJobs = jobPostingRepository.findDueScheduledJobs(now);
            if (dueJobs.isEmpty()) {
                return 0;
            }

            int publishedCount = 0;
            for (JobPosting job : dueJobs) {
                try {
                    if (processScheduledPublication(job.getId(), now)) {
                        publishedCount++;
                        scheduledJobsPublishedCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    schedulerErrorsCount.incrementAndGet();
                    log.error("Failed to process scheduled publication for job id={}: {}", job.getId(), e.getMessage());
                }
            }
            return publishedCount;
            }
        } catch (Exception e) {
            success = false;
            throw e;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            if (healthIndicator != null) {
                if (success) {
                    healthIndicator.recordSchedulerSuccess();
                } else {
                    healthIndicator.recordSchedulerFailure();
                }
            }
            if (jobObservabilityMetrics != null) {
                jobObservabilityMetrics.recordSchedulerExecution("publish_scheduled_jobs", java.time.Duration.ofMillis(duration), success);
            }
        }
    }

    /**
     * Sweeps and marks expired jobs whose listing duration or expiresAt deadline has elapsed.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.jobs.lifecycle.expire-interval-ms:30000}")
    public int sweepAndExpireJobs() {
        long startTime = System.currentTimeMillis();
        boolean success = true;
        try {
            try (RedisLockService.LockHandle ignored = lockService.acquireLock("job-lifecycle", "expire-jobs", 60)) {
                if (ignored == null) {
                    log.debug("Skipping expiration sweep because another instance owns the distributed lock");
                    return 0;
                }
            LocalDateTime now = LocalDateTime.now(clock);
            List<JobPosting> expiredJobs = jobPostingRepository.findExpiredJobs(now);
            if (expiredJobs.isEmpty()) {
                return 0;
            }

            int expiredCount = 0;
            for (JobPosting job : expiredJobs) {
                try {
                    if (processJobExpiration(job.getId(), now)) {
                        expiredCount++;
                        expiredJobsProcessedCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    schedulerErrorsCount.incrementAndGet();
                    log.error("Failed to process expiration for job id={}: {}", job.getId(), e.getMessage());
                }
            }
            return expiredCount;
            }
        } catch (Exception e) {
            success = false;
            throw e;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            if (healthIndicator != null) {
                if (success) {
                    healthIndicator.recordSchedulerSuccess();
                } else {
                    healthIndicator.recordSchedulerFailure();
                }
            }
            if (jobObservabilityMetrics != null) {
                jobObservabilityMetrics.recordSchedulerExecution("sweep_and_expire_jobs", java.time.Duration.ofMillis(duration), success);
            }
        }
    }

    /**
     * Polls jobs that are approaching their expiration deadline (closing soon)
     * and dispatches deduplicated notification reminders to the job owner / recruiter.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.jobs.lifecycle.reminder-interval-ms:60000}")
    public int pollAndSendClosingReminders() {
        try (RedisLockService.LockHandle ignored = lockService.acquireLock("job-lifecycle", "closing-reminders", 90)) {
            if (ignored == null) {
                log.debug("Skipping closing reminder poll because another instance owns the distributed lock");
                return 0;
            }
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime threshold = now.plusDays(3);
        List<JobPosting> closingSoonJobs = jobPostingRepository.findJobsExpiringSoon(now, threshold);
        if (closingSoonJobs == null || closingSoonJobs.isEmpty()) {
            return 0;
        }

        int reminderCount = 0;
        String dateKey = now.toLocalDate().toString();
        for (JobPosting job : closingSoonJobs) {
            try {
                Long recipientId = job.getAssignedRecruiterId() != null ? job.getAssignedRecruiterId() : job.getUserId();
                if (recipientId == null) {
                    continue;
                }
                String idempotencyKey = "notif-job-closing-soon-" + job.getId() + "-" + dateKey;
                if (notificationRepository != null && notificationRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
                    continue;
                }
                CreateNotificationCommand command = CreateNotificationCommand.builder()
                        .userId(recipientId)
                        .type(NotificationType.JOB_CLOSING_SOON)
                        .title("Job Posting Closing Soon")
                        .message(String.format("Job posting '%s' is approaching its closing date (%s).", job.getTitle(), job.getExpiresAt()))
                        .relatedResourceType(RelatedResourceType.JOB)
                        .relatedResourceId(job.getId())
                        .idempotencyKey(idempotencyKey)
                        .build();

                if (notificationService != null) {
                    notificationService.createNotification(command);
                    reminderCount++;
                    closingRemindersCount.incrementAndGet();
                }
            } catch (Exception e) {
                log.warn("Failed to dispatch closing reminder for job id={}: {}", job.getId(), e.getMessage());
            }
        }
        return reminderCount;
        }
    }

    /**
     * Executes atomic, single-job scheduled publication in an isolated short transaction.
     * Prevents duplicate execution across multiple application instances.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean processScheduledPublication(Long jobId, LocalDateTime now) {
        return jobPostingRepository.findByIdForUpdate(jobId)
                .map(job -> {
                    if (!"SCHEDULED".equalsIgnoreCase(job.getStatus())) {
                        log.debug("Job id={} is no longer in SCHEDULED status (current: {}). Skipping scheduled publish.",
                                jobId, job.getStatus());
                        return false;
                    }
                    if (job.getScheduledPublishAt() != null && job.getScheduledPublishAt().isAfter(now)) {
                        log.debug("Job id={} scheduled time {} is in future. Skipping.", jobId, job.getScheduledPublishAt());
                        return false;
                    }

                    jobManagementService.publishJob(jobId, "system-scheduler", null, job.getCompanyId());
                    log.info("System scheduler successfully published scheduled job id={} title='{}'", jobId, job.getTitle());

                    if (notificationService != null && job.getUserId() != null) {
                        try {
                            notificationService.createNotification(CreateNotificationCommand.builder()
                                    .userId(job.getUserId())
                                    .type(NotificationType.JOB_PUBLISHED)
                                    .title("Job Posting Published")
                                    .message(String.format("Your scheduled job posting '%s' is now active and published.", job.getTitle()))
                                    .relatedResourceType(RelatedResourceType.JOB)
                                    .relatedResourceId(job.getId())
                                    .idempotencyKey("notif-job-published-" + job.getId())
                                    .build());
                        } catch (Exception ex) {
                            log.warn("Failed to dispatch publication notification for job id={}: {}", jobId, ex.getMessage());
                        }
                    }
                    return true;
                }).orElse(false);
    }

    /**
     * Executes atomic, single-job expiration transition in an isolated short transaction.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean processJobExpiration(Long jobId, LocalDateTime now) {
        return jobPostingRepository.findByIdForUpdate(jobId)
                .map(job -> {
                    String status = job.getStatus() != null ? job.getStatus().toUpperCase() : "";
                    if (!"ACTIVE".equals(status) && !"PUBLISHED".equals(status) && !"PAUSED".equals(status)) {
                        return false;
                    }
                    if (job.getExpiresAt() != null && job.getExpiresAt().isAfter(now)) {
                        return false;
                    }

                    jobManagementService.expireJob(jobId, "system-scheduler");
                    log.info("System scheduler successfully transitioned job id={} title='{}' to EXPIRED (deadline was {})",
                            jobId, job.getTitle(), job.getExpiresAt());

                    if (notificationService != null && job.getUserId() != null) {
                        try {
                            notificationService.createNotification(CreateNotificationCommand.builder()
                                    .userId(job.getUserId())
                                    .type(NotificationType.JOB_EXPIRED)
                                    .title("Job Posting Expired")
                                    .message(String.format("Your job posting '%s' has reached its expiration deadline and is now closed.", job.getTitle()))
                                    .relatedResourceType(RelatedResourceType.JOB)
                                    .relatedResourceId(job.getId())
                                    .idempotencyKey("notif-job-expired-" + job.getId())
                                    .build());
                        } catch (Exception ex) {
                            log.warn("Failed to dispatch expiration notification for job id={}: {}", jobId, ex.getMessage());
                        }
                    }
                    return true;
                }).orElse(false);
    }
}
