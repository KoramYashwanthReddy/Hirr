package com.hyrrapp.notification.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.notification.dto.*;
import com.hyrrapp.notification.entity.FailureClassification;
import com.hyrrapp.notification.entity.ScheduledJob;
import com.hyrrapp.notification.entity.ScheduledJobStatus;
import com.hyrrapp.notification.entity.ScheduledJobType;
import com.hyrrapp.notification.exception.JobExecutionException;
import com.hyrrapp.notification.exception.JobExecutionException.QuietHoursDeferralException;
import com.hyrrapp.notification.exception.JobExecutionException.TerminalJobException;
import com.hyrrapp.notification.exception.JobExecutionException.TransientJobException;
import com.hyrrapp.notification.repository.ScheduledJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Module 24: Distributed, Durable Background Job and Scheduling Service.
 * Implements atomic lease-based claiming, fencing tokens, stale-job recovery,
 * exponential retries with jitter, cancellation, and overdue escalations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BackgroundJobSchedulerService {

    private final ScheduledJobRepository jobRepository;
    private final BackgroundJobExecutionService executionService;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.notification.redis.NotificationDistributedLockService> lockServiceProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.notification.recovery.NotificationRecoveryStateService> recoveryStateServiceProvider;

    @Value("${hyrrapp.scheduler.lease-duration-seconds:60}")
    private int leaseDurationSeconds = 60;

    @Value("${hyrrapp.scheduler.max-batch-size:50}")
    private int maxBatchSize = 50;

    @Value("${hyrrapp.scheduler.base-backoff-seconds:10}")
    private int baseBackoffSeconds = 10;

    @Value("${hyrrapp.scheduler.max-backoff-seconds:3600}")
    private int maxBackoffSeconds = 3600;

    @Value("${hyrrapp.scheduler.worker-id:#{null}}")
    private String configuredWorkerId;

    private final String instanceWorkerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);

    public String getWorkerId() {
        return configuredWorkerId != null && !configuredWorkerId.isBlank() ? configuredWorkerId : instanceWorkerId;
    }

    /**
     * Schedules a new background job or reminder durably.
     * Enforces uniqueness on idempotencyKey to prevent duplicate scheduling.
     */
    @Transactional
    public ScheduledJobResponse scheduleJob(ScheduleJobRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("ScheduleJobRequest cannot be null");
        }
        if (request.getJobType() == null) {
            throw new IllegalArgumentException("jobType is required");
        }
        if (request.getRecipientId() == null) {
            throw new IllegalArgumentException("recipientId is required");
        }
        if (request.getScheduledTime() == null) {
            throw new IllegalArgumentException("scheduledTime is required");
        }

        // Idempotency: return existing job if key already exists
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<ScheduledJob> existingOpt = jobRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existingOpt.isPresent()) {
                log.info("Job already scheduled with idempotency key '{}'; returning existing job ID {}",
                        request.getIdempotencyKey(), existingOpt.get().getId());
                return ScheduledJobResponse.fromEntity(existingOpt.get());
            }
        }

        String jobKey = "job-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        int maxAttempts = request.getMaxAttempts() > 0 ? Math.min(request.getMaxAttempts(), 10) : 3;

        ScheduledJob job = ScheduledJob.builder()
                .jobKey(jobKey)
                .jobType(request.getJobType())
                .tenantId(request.getTenantId())
                .recipientId(request.getRecipientId())
                .recipientEmail(request.getRecipientEmail())
                .businessEntityId(request.getBusinessEntityId())
                .businessEntityType(request.getBusinessEntityType())
                .scheduledTime(request.getScheduledTime())
                .status(ScheduledJobStatus.SCHEDULED)
                .attemptCount(0)
                .maxAttempts(maxAttempts)
                .fencingToken(0L)
                .idempotencyKey(request.getIdempotencyKey())
                .correlationId(request.getCorrelationId())
                .payload(request.getPayload())
                .build();

        ScheduledJob saved = jobRepository.save(job);
        log.info("Persisted scheduled job [id={}, key={}, type={}, scheduledTime={}]",
                saved.getId(), saved.getJobKey(), saved.getJobType(), saved.getScheduledTime());
        return ScheduledJobResponse.fromEntity(saved);
    }

    /**
     * Retrieves a single scheduled job by ID.
     */
    @Transactional(readOnly = true)
    public ScheduledJobResponse getJobById(Long id) {
        ScheduledJob job = jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled job not found with id: " + id));
        return ScheduledJobResponse.fromEntity(job);
    }

    /**
     * Cancels an eligible scheduled job atomically.
     */
    @Transactional
    public ScheduledJobResponse cancelJob(Long id, String reason, String actor) {
        ScheduledJob job = jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled job not found with id: " + id));

        if (job.getStatus() == ScheduledJobStatus.COMPLETED) {
            throw new IllegalStateException("Cannot cancel an already completed job");
        }
        if (job.getStatus() == ScheduledJobStatus.CANCELLED) {
            return ScheduledJobResponse.fromEntity(job);
        }

        String effectiveActor = actor != null ? actor : "system";
        String effectiveReason = reason != null ? reason : "Cancelled by operator";
        LocalDateTime now = LocalDateTime.now();

        int rows = jobRepository.cancelJobAtomic(id, effectiveActor, effectiveReason, now);
        if (rows > 0) {
            log.info("Cancelled scheduled job [id={}, key={}] by actor '{}'", id, job.getJobKey(), effectiveActor);
            job.setStatus(ScheduledJobStatus.CANCELLED);
            job.setCancelledAt(now);
            job.setCancelledBy(effectiveActor);
            job.setLastError(effectiveReason);
            job.setUpdatedAt(now);
        }

        return ScheduledJobResponse.fromEntity(job);
    }

    /**
     * Cancels all pending jobs associated with a business entity (e.g. cancelled interview).
     */
    @Transactional
    public int cancelJobsByBusinessEntity(String entityType, String entityId, String reason, String actor) {
        if (entityType == null || entityId == null) return 0;
        LocalDateTime now = LocalDateTime.now();
        int count = jobRepository.cancelJobsByBusinessEntity(entityType, entityId, actor != null ? actor : "system",
                reason != null ? reason : "Associated business event cancelled", now);
        log.info("Cancelled {} background jobs for business entity [{}:{}]", count, entityType, entityId);
        return count;
    }

    /**
     * Reschedules an eligible job to a new execution instant.
     */
    @Transactional
    public ScheduledJobResponse rescheduleJob(Long id, LocalDateTime newScheduledTime, String actor) {
        if (newScheduledTime == null) {
            throw new IllegalArgumentException("newScheduledTime cannot be null");
        }
        ScheduledJob job = jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled job not found with id: " + id));

        if (job.getStatus() == ScheduledJobStatus.COMPLETED) {
            throw new IllegalStateException("Cannot reschedule an already completed job");
        }
        if (job.getStatus() == ScheduledJobStatus.CANCELLED) {
            throw new IllegalStateException("Cannot reschedule a cancelled job");
        }

        job.setScheduledTime(newScheduledTime);
        job.setStatus(ScheduledJobStatus.SCHEDULED);
        job.setLeaseOwner(null);
        job.setLeaseExpiresAt(null);
        job.setNextAttemptTime(null);
        job.setUpdatedAt(LocalDateTime.now());

        ScheduledJob saved = jobRepository.save(job);
        log.info("Rescheduled job [id={}, key={}] to new instant {} by actor '{}'",
                id, job.getJobKey(), newScheduledTime, actor);
        return ScheduledJobResponse.fromEntity(saved);
    }

    /**
     * Manually triggers a retry for a FAILED or EXPIRED job.
     */
    @Transactional
    public ScheduledJobResponse retryJobManually(Long id, String actor) {
        ScheduledJob job = jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled job not found with id: " + id));

        job.setStatus(ScheduledJobStatus.RETRY_WAIT);
        job.setNextAttemptTime(LocalDateTime.now());
        job.setLeaseOwner(null);
        job.setLeaseExpiresAt(null);
        job.setUpdatedAt(LocalDateTime.now());

        ScheduledJob saved = jobRepository.save(job);
        log.info("Manually re-queued job [id={}, key={}] for immediate retry by actor '{}'",
                id, job.getJobKey(), actor);
        return ScheduledJobResponse.fromEntity(saved);
    }

    /**
     * Periodic & on-demand sweeper: atomically claims due jobs and executes them.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.scheduler.sweep-delay-ms:15000}", initialDelay = 10000)
    public int sweepAndExecuteDueJobs() {
        return sweepAndExecuteDueJobs(maxBatchSize);
    }

    @Transactional
    public int sweepAndExecuteDueJobs(int batchSize) {
        var lockService = lockServiceProvider != null ? lockServiceProvider.getIfAvailable() : null;
        if (lockService != null) {
            try (var lock = lockService.acquireLock("scheduler", "sweep", 10)) {
                if (lock != null && !lock.isAcquired()) {
                    log.debug("Another scheduler node holds the sweep lock; skipping this tick");
                    return 0;
                }
                return doSweepAndExecuteDueJobs(batchSize);
            }
        }
        return doSweepAndExecuteDueJobs(batchSize);
    }

    private int doSweepAndExecuteDueJobs(int batchSize) {
        var recoveryService = recoveryStateServiceProvider != null ? recoveryStateServiceProvider.getIfAvailable() : null;
        if (recoveryService != null && !recoveryService.isWorkerProcessingAllowed()) {
            log.info("Recovery mode active [{}]: skipping background scheduler sweep", recoveryService.getRecoveryMode());
            return 0;
        }

        LocalDateTime now = LocalDateTime.now();
        int effectiveBatchSize = Math.clamp(batchSize, 1, 200);
        List<ScheduledJob> dueCandidates = jobRepository.findDueJobsToClaim(now, PageRequest.of(0, effectiveBatchSize));

        if (dueCandidates.isEmpty()) {
            return 0;
        }

        log.debug("Found {} due jobs eligible for worker claiming", dueCandidates.size());
        String currentWorkerId = getWorkerId();
        int executedCount = 0;

        for (ScheduledJob candidate : dueCandidates) {
            LocalDateTime leaseExpiresAt = now.plusSeconds(leaseDurationSeconds);
            // Concurrency-safe atomic claim query
            int claimed = jobRepository.claimJobAtomic(candidate.getId(), currentWorkerId, leaseExpiresAt, now);
            if (claimed > 0) {
                ScheduledJob claimedJob = jobRepository.findById(candidate.getId()).orElse(null);
                if (claimedJob != null) {
                    processClaimedJob(claimedJob, currentWorkerId);
                    executedCount++;
                }
            }
        }
        return executedCount;
    }

    private void processClaimedJob(ScheduledJob job, String workerId) {
        LocalDateTime now = LocalDateTime.now();
        Long claimedFencingToken = job.getFencingToken();

        try {
            // Execute business logic outside claim transaction
            executionService.executeJob(job, workerId);

            // Atomic finalization verifying fencing token match
            int finalized = jobRepository.finalizeJobAtomic(
                    job.getId(),
                    claimedFencingToken,
                    ScheduledJobStatus.COMPLETED,
                    now,
                    null,
                    null,
                    now
            );

            if (finalized == 0) {
                log.warn("Fencing check failed for job [id={}, token={}]! Worker was fenced out by recovery/cancellation.",
                        job.getId(), claimedFencingToken);
            } else {
                log.info("Successfully completed job [id={}, key={}]", job.getId(), job.getJobKey());
            }
        } catch (QuietHoursDeferralException qex) {
            log.info("Job [id={}] deferred until quiet hours end at {}", job.getId(), qex.getResumeAt());
            job.setScheduledTime(qex.getResumeAt());
            job.setStatus(ScheduledJobStatus.SCHEDULED);
            job.setLeaseOwner(null);
            job.setLeaseExpiresAt(null);
            job.setNextAttemptTime(null);
            job.setLastError("Deferred by quiet hours: " + qex.getMessage());
            job.setLastErrorCategory(FailureClassification.POLICY_REJECTED);
            job.setUpdatedAt(now);
            jobRepository.save(job);
        } catch (TerminalJobException tex) {
            ScheduledJobStatus targetStatus = (tex.getClassification() == FailureClassification.SUPPRESSED_OR_UNCONSENTED
                    || tex.getClassification() == FailureClassification.CANCELLED_BUSINESS_EVENT)
                    ? ScheduledJobStatus.EXPIRED
                    : ScheduledJobStatus.FAILED;

            log.warn("Terminal failure for job [id={}, key={}]: {} ({})",
                    job.getId(), job.getJobKey(), tex.getMessage(), tex.getClassification());

            jobRepository.finalizeJobAtomic(
                    job.getId(),
                    claimedFencingToken,
                    targetStatus,
                    now,
                    tex.getMessage(),
                    tex.getClassification(),
                    now
            );
        } catch (TransientJobException tjex) {
            handleTransientFailure(job, claimedFencingToken, tjex.getMessage(), tjex.getClassification(), now);
        } catch (Exception ex) {
            handleTransientFailure(job, claimedFencingToken, ex.getMessage(), FailureClassification.UNKNOWN, now);
        }
    }

    private void handleTransientFailure(ScheduledJob job, Long claimedFencingToken, String errorMsg,
                                        FailureClassification classification, LocalDateTime now) {
        if (job.getAttemptCount() >= job.getMaxAttempts()) {
            log.error("Job [id={}, key={}] exhausted max retries ({}/{}). Marking FAILED.",
                    job.getId(), job.getJobKey(), job.getAttemptCount(), job.getMaxAttempts());

            jobRepository.finalizeJobAtomic(
                    job.getId(),
                    claimedFencingToken,
                    ScheduledJobStatus.FAILED,
                    now,
                    "Max attempts exhausted: " + errorMsg,
                    classification,
                    now
            );
        } else {
            long backoffSeconds = calculateExponentialBackoff(job.getAttemptCount());
            LocalDateTime nextAttempt = now.plusSeconds(backoffSeconds);
            log.warn("Job [id={}, key={}] encountered retryable error (attempt {}/{}). Next retry in {}s at {}",
                    job.getId(), job.getJobKey(), job.getAttemptCount(), job.getMaxAttempts(), backoffSeconds, nextAttempt);

            jobRepository.recordRetryWaitAtomic(
                    job.getId(),
                    claimedFencingToken,
                    nextAttempt,
                    errorMsg,
                    classification,
                    now
            );
        }
    }

    public long calculateExponentialBackoff(int attemptCount) {
        // baseDelay * 2^(attempt - 1) + jitter
        long exp = (long) Math.pow(2, Math.max(0, attemptCount - 1));
        long delay = Math.min(maxBackoffSeconds, (long) baseBackoffSeconds * exp);
        // Add up to 10% random jitter to avoid thundering herd
        long jitter = (long) (Math.random() * Math.max(1, delay * 0.1));
        return Math.min(maxBackoffSeconds, delay + jitter);
    }

    /**
     * Stale-job recovery sweeper: identifies stuck RUNNING jobs whose worker lease expired.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.scheduler.recovery-delay-ms:30000}", initialDelay = 15000)
    public int recoverStaleJobs() {
        return recoverStaleJobs(maxBatchSize);
    }

    @Transactional
    public int recoverStaleJobs(int batchSize) {
        LocalDateTime now = LocalDateTime.now();
        List<ScheduledJob> staleJobs = jobRepository.findStaleJobs(now, PageRequest.of(0, Math.clamp(batchSize, 1, 100)));

        if (staleJobs.isEmpty()) {
            return 0;
        }

        log.warn("Found {} stale running jobs with expired leases eligible for recovery", staleJobs.size());
        int recoveredCount = 0;

        for (ScheduledJob stale : staleJobs) {
            if (stale.getAttemptCount() >= stale.getMaxAttempts()) {
                int updated = jobRepository.recoverStaleJobAtomic(
                        stale.getId(),
                        ScheduledJobStatus.FAILED,
                        null,
                        "Worker lease expired and attempt limit reached (" + stale.getAttemptCount() + "/" + stale.getMaxAttempts() + ")",
                        FailureClassification.DOWNSTREAM_TIMEOUT,
                        now
                );
                if (updated > 0) {
                    recoveredCount++;
                    log.info("Recovered and marked FAILED stale job [id={}, key={}]", stale.getId(), stale.getJobKey());
                }
            } else {
                long backoffSeconds = calculateExponentialBackoff(stale.getAttemptCount());
                LocalDateTime nextAttempt = now.plusSeconds(backoffSeconds);
                int updated = jobRepository.recoverStaleJobAtomic(
                        stale.getId(),
                        ScheduledJobStatus.RETRY_WAIT,
                        nextAttempt,
                        "Recovered stale job: worker lease expired. Re-queued for retry.",
                        FailureClassification.TRANSIENT_NETWORK,
                        now
                );
                if (updated > 0) {
                    recoveredCount++;
                    log.info("Recovered and re-queued stale job [id={}, key={}] for retry at {}",
                            stale.getId(), stale.getJobKey(), nextAttempt);
                }
            }
        }
        return recoveredCount;
    }

    /**
     * Escalation sweeper: escalates overdue jobs or repeatedly failed unescalated jobs.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.scheduler.escalation-delay-ms:60000}", initialDelay = 30000)
    @Transactional
    public int escalateOverdueAndFailedJobs() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime overdueThreshold = now.minusHours(2);
        int escalatedCount = 0;

        // 1. Escalate failed jobs that reached max attempts
        List<ScheduledJob> failedJobs = jobRepository.findUnescalatedFailedJobs(PageRequest.of(0, 50));
        for (ScheduledJob job : failedJobs) {
            job.setEscalated(true);
            job.setEscalationLevel(1);
            job.setEscalatedAt(now);
            job.setUpdatedAt(now);
            jobRepository.save(job);
            escalatedCount++;
            log.warn("Escalated permanently failed job [id={}, key={}, type={}]", job.getId(), job.getJobKey(), job.getJobType());
        }

        // 2. Escalate overdue jobs
        List<ScheduledJob> overdueJobs = jobRepository.findOverdueJobsForEscalation(overdueThreshold, PageRequest.of(0, 50));
        for (ScheduledJob job : overdueJobs) {
            job.setEscalated(true);
            job.setEscalationLevel(1);
            job.setEscalatedAt(now);
            job.setUpdatedAt(now);
            jobRepository.save(job);
            escalatedCount++;
            log.warn("Escalated overdue scheduled job [id={}, key={}, scheduledTime={}]", job.getId(), job.getJobKey(), job.getScheduledTime());
        }

        return escalatedCount;
    }

    /**
     * Aggregates real-time scheduler health metrics and queue statistics.
     */
    @Transactional(readOnly = true)
    public JobExecutionStatsResponse getStats() {
        long scheduled = jobRepository.countByStatus(ScheduledJobStatus.SCHEDULED);
        long running = jobRepository.countByStatus(ScheduledJobStatus.RUNNING);
        long retryWait = jobRepository.countByStatus(ScheduledJobStatus.RETRY_WAIT);
        long completed = jobRepository.countByStatus(ScheduledJobStatus.COMPLETED);
        long failed = jobRepository.countByStatus(ScheduledJobStatus.FAILED);
        long cancelled = jobRepository.countByStatus(ScheduledJobStatus.CANCELLED);
        long expired = jobRepository.countByStatus(ScheduledJobStatus.EXPIRED);
        long staleRecovered = jobRepository.countByStatus(ScheduledJobStatus.STALE_RECOVERED);
        long escalated = jobRepository.countByEscalatedTrue();
        long total = jobRepository.count();

        return JobExecutionStatsResponse.builder()
                .scheduled(scheduled)
                .running(running)
                .retryWait(retryWait)
                .completed(completed)
                .failed(failed)
                .cancelled(cancelled)
                .expired(expired)
                .staleRecovered(staleRecovered)
                .escalated(escalated)
                .total(total)
                .build();
    }

    /**
     * Filtered paged querying of scheduled jobs with tenant scoping.
     */
    @Transactional(readOnly = true)
    public PageResponse<ScheduledJobResponse> filterJobs(Long tenantId, ScheduledJobStatus status,
                                                        ScheduledJobType jobType, String search,
                                                        int page, int size, String sortDirection) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, 100);
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(boundedPage, boundedSize, Sort.by(direction, "scheduledTime"));

        Page<ScheduledJob> result = jobRepository.filterJobs(tenantId, status, jobType, search, pageable);
        return PageResponse.of(result, ScheduledJobResponse::fromEntity);
    }
}

