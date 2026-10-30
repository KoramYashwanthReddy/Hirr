package com.hyrrapp.modules.jobs.service;

import com.hyrrapp.modules.jobs.entity.BackgroundJobEntity;
import com.hyrrapp.modules.jobs.entity.BackgroundJobExecutionEntity;
import com.hyrrapp.modules.jobs.enums.ErrorCategory;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.handler.*;
import com.hyrrapp.modules.jobs.repository.BackgroundJobExecutionRepository;
import com.hyrrapp.modules.jobs.repository.BackgroundJobRepository;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Production-grade background job orchestration engine executing, coordinating,
 * and retrying jobs across multiple application instances.
 *
 * Guarantees:
 * - Multi-instance concurrency safety via database row leases & fencing tokens.
 * - Out-of-transaction handler dispatching (zero database locks held across network work).
 * - Exponential backoff with randomized jitter on transient failures.
 * - Dead-letter queue routing upon retry exhaustion.
 * - Stale worker / abandoned lease detection and fencing protection.
 */
@Service
@Slf4j
public class BackgroundJobOrchestrationEngine {

    private static final int DEFAULT_BATCH_SIZE = 20;
    private static final int DEFAULT_LEASE_SECONDS = 60;

    private final BackgroundJobRepository jobRepository;
    private final BackgroundJobExecutionRepository executionRepository;
    private final JobHandlerRegistry handlerRegistry;
    private final TransactionTemplate transactionTemplate;
    private final String workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);

    // Live Metrics
    @Getter private final AtomicLong jobsClaimedCount = new AtomicLong(0);
    @Getter private final AtomicLong jobsCompletedSuccessCount = new AtomicLong(0);
    @Getter private final AtomicLong jobsFailedCount = new AtomicLong(0);
    @Getter private final AtomicLong jobsRetriedCount = new AtomicLong(0);
    @Getter private final AtomicLong jobsDeadLetterCount = new AtomicLong(0);
    @Getter private final AtomicLong staleClaimsRecoveredCount = new AtomicLong(0);

    public BackgroundJobOrchestrationEngine(BackgroundJobRepository jobRepository,
                                            BackgroundJobExecutionRepository executionRepository,
                                            JobHandlerRegistry handlerRegistry) {
        this(jobRepository, executionRepository, handlerRegistry, null);
    }

    @Autowired
    public BackgroundJobOrchestrationEngine(BackgroundJobRepository jobRepository,
                                            BackgroundJobExecutionRepository executionRepository,
                                            JobHandlerRegistry handlerRegistry,
                                            @Autowired(required = false) PlatformTransactionManager transactionManager) {
        this.jobRepository = jobRepository;
        this.executionRepository = executionRepository;
        this.handlerRegistry = handlerRegistry;
        this.transactionTemplate = transactionManager != null ? new TransactionTemplate(transactionManager) : null;
    }

    /**
     * Periodic poller discovering and dispatching eligible pending jobs.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.jobs.poll-interval-ms:5000}")
    public int pollAndDispatchEligibleJobs() {
        return pollAndDispatchEligibleJobs(DEFAULT_BATCH_SIZE);
    }

    public int pollAndDispatchEligibleJobs(int batchSize) {
        List<ClaimedJob> claimedJobs = claimEligibleJobsBatch(batchSize);
        if (claimedJobs == null || claimedJobs.isEmpty()) {
            return 0;
        }

        int processed = 0;
        for (ClaimedJob claimed : claimedJobs) {
            executeJob(claimed);
            processed++;
        }
        return processed;
    }

    /**
     * Phase 1: Atomically claim a batch of eligible jobs in an isolated short transaction.
     */
    public synchronized List<ClaimedJob> claimEligibleJobsBatch(int batchSize) {
        if (transactionTemplate != null) {
            List<ClaimedJob> result = transactionTemplate.execute(status -> doClaimEligibleJobsBatch(batchSize));
            return result != null ? result : Collections.emptyList();
        }
        return doClaimEligibleJobsBatch(batchSize);
    }

    protected List<ClaimedJob> doClaimEligibleJobsBatch(int batchSize) {
        LocalDateTime now = LocalDateTime.now();
        List<JobStatus> eligibleStatuses = List.of(JobStatus.PENDING, JobStatus.RETRY_WAIT, JobStatus.SCHEDULED);

        List<BackgroundJobEntity> candidates = jobRepository.findEligibleJobsForClaim(
                eligibleStatuses, now, PageRequest.of(0, Math.min(batchSize, 50))
        );

        List<ClaimedJob> claimed = new ArrayList<>();
        for (BackgroundJobEntity job : candidates) {
            String token = UUID.randomUUID().toString();
            long nextFencingToken = (job.getExecutionVersion() != null ? job.getExecutionVersion() : 1L) + 1L;

            job.setStatus(JobStatus.RUNNING);
            job.setClaimToken(token);
            job.setClaimUntil(now.plusSeconds(DEFAULT_LEASE_SECONDS));
            job.setOwnerWorkerId(workerId);
            job.setExecutionVersion(nextFencingToken);
            job.setStartedAt(now);
            job.setLastHeartbeatAt(now);
            job.setAttemptCount(job.getAttemptCount() + 1);

            jobRepository.save(job);
            claimed.add(new ClaimedJob(job, token, nextFencingToken));
            jobsClaimedCount.incrementAndGet();
        }

        return claimed;
    }

    /**
     * Phase 2: Execute JobHandler outside transaction locks.
     */
    public void executeJob(ClaimedJob claimed) {
        BackgroundJobEntity job = claimed.job();
        JobType jobType = job.getJobType();
        long startTime = System.currentTimeMillis();

        Optional<JobHandler> handlerOpt = handlerRegistry.getHandler(jobType);
        if (handlerOpt.isEmpty()) {
            String errorMsg = "No JobHandler registered for type: " + jobType;
            log.error(errorMsg);
            recordExecutionOutcome(claimed, false, errorMsg, ErrorCategory.PERMANENT_INVALID_INPUT,
                    System.currentTimeMillis() - startTime);
            return;
        }

        JobExecutionContext context = JobExecutionContext.builder()
                .jobId(job.getJobId())
                .jobType(jobType)
                .attemptNumber(job.getAttemptCount())
                .payload(job.getPayload())
                .tenantId(job.getTenantId())
                .correlationId(job.getCorrelationId())
                .idempotencyKey(job.getIdempotencyKey())
                .aggregateId(job.getAggregateId())
                .aggregateType(job.getAggregateType())
                .scheduledAt(job.getScheduledAt())
                .build();

        JobExecutionResult result;
        try {
            result = handlerOpt.get().execute(context);
        } catch (Exception ex) {
            log.warn("JobHandler execution threw exception for jobId={}: {}", job.getJobId(), ex.getMessage());
            result = JobExecutionResult.failure(ex.getMessage(), ErrorCategory.TRANSIENT_NETWORK);
        }

        long durationMs = System.currentTimeMillis() - startTime;
        recordExecutionOutcome(claimed, result.isSuccess(), result.getMessage(), result.getErrorCategory(), durationMs);
    }

    /**
     * Phase 3: Atomically persist execution outcome with fencing token verification.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordExecutionOutcome(ClaimedJob claimed,
                                       boolean success,
                                       String details,
                                       ErrorCategory errorCategory,
                                       long durationMs) {
        String jobId = claimed.job().getJobId();
        Optional<BackgroundJobEntity> currentOpt = jobRepository.findByJobId(jobId);
        if (currentOpt.isEmpty()) {
            log.warn("Cannot record outcome: job not found {}", jobId);
            return;
        }

        BackgroundJobEntity job = currentOpt.get();

        // Fencing check: verify token matches
        if (!Objects.equals(job.getExecutionVersion(), claimed.fencingToken()) ||
            !Objects.equals(job.getClaimToken(), claimed.claimToken())) {
            if (job.getStatus() == JobStatus.SUCCEEDED) {
                log.info("Job {} was already completed by another worker execution attempt (current version={}, claimed version={})",
                        jobId, job.getExecutionVersion(), claimed.fencingToken());
            } else {
                log.warn("Stale worker attempt detected for jobId={}: attempted token={}, current token={}",
                        jobId, claimed.fencingToken(), job.getExecutionVersion());
            }
            return;
        }

        job.setClaimToken(null);
        job.setClaimUntil(null);
        job.setOwnerWorkerId(null);
        job.setCompletedAt(LocalDateTime.now());

        JobStatus finalExecutionStatus;
        if (success) {
            finalExecutionStatus = JobStatus.SUCCEEDED;
            if (Boolean.TRUE.equals(job.getRecurring())) {
                job.setStatus(JobStatus.PENDING);
                job.setNextAttemptAt(LocalDateTime.now().plusSeconds(60)); // Schedule next occurrence
                job.setFailureReason(null);
            } else {
                job.setStatus(JobStatus.SUCCEEDED);
                job.setFailureReason(null);
            }
            jobsCompletedSuccessCount.incrementAndGet();
            log.info("Job completed successfully: jobId={}, type={}", jobId, job.getJobType());
        } else {
            finalExecutionStatus = JobStatus.FAILED;
            jobsFailedCount.incrementAndGet();

            boolean permanent = errorCategory != null && !errorCategory.isTransient();
            if (job.getAttemptCount() >= job.getMaxAttempts() || permanent) {
                job.setStatus(JobStatus.DEAD_LETTER);
                job.setErrorCategory(errorCategory != null ? errorCategory : ErrorCategory.UNKNOWN);
                job.setFailureReason(sanitizeErrorMessage(details != null ? details : "Max retry attempts exhausted"));
                jobsDeadLetterCount.incrementAndGet();
                log.error("Job transitioned to DEAD_LETTER: jobId={}, attempts={}, reason={}",
                        jobId, job.getAttemptCount(), job.getFailureReason());
            } else {
                job.setStatus(JobStatus.RETRY_WAIT);
                job.setErrorCategory(errorCategory != null ? errorCategory : ErrorCategory.TRANSIENT_NETWORK);
                job.setFailureReason(sanitizeErrorMessage(details));
                long backoffSeconds = calculateBackoffSeconds(job);
                job.setNextAttemptAt(LocalDateTime.now().plusSeconds(backoffSeconds));
                jobsRetriedCount.incrementAndGet();
                log.warn("Job scheduled for retry: jobId={}, attempt={}, nextRetryIn={}s",
                        jobId, job.getAttemptCount(), backoffSeconds);
            }
        }

        jobRepository.save(job);

        // Record execution history
        BackgroundJobExecutionEntity execHistory = BackgroundJobExecutionEntity.builder()
                .jobId(jobId)
                .attemptNumber(job.getAttemptCount())
                .workerId(workerId)
                .fencingToken(claimed.fencingToken())
                .status(finalExecutionStatus)
                .startedAt(claimed.job().getStartedAt() != null ? claimed.job().getStartedAt() : LocalDateTime.now())
                .completedAt(LocalDateTime.now())
                .durationMs(durationMs)
                .errorCategory(errorCategory)
                .errorDetails(sanitizeErrorMessage(details))
                .build();

        executionRepository.save(execHistory);
    }

    /**
     * Calculates exponential backoff with randomized jitter.
     */
    public long calculateBackoffSeconds(BackgroundJobEntity job) {
        int attempt = Math.max(1, job.getAttemptCount());
        int initial = job.getInitialDelaySeconds() != null ? job.getInitialDelaySeconds() : 5;
        int maxDelay = job.getMaxDelaySeconds() != null ? job.getMaxDelaySeconds() : 3600;
        double multiplier = job.getBackoffMultiplier() != null ? job.getBackoffMultiplier() : 2.0;
        int jitter = job.getRetryJitterSeconds() != null ? job.getRetryJitterSeconds() : 3;

        long exponential = (long) Math.min(initial * Math.pow(multiplier, attempt - 1), maxDelay);
        long randomJitter = (long) (Math.random() * (jitter + 1));
        return exponential + randomJitter;
    }

    /**
     * Sweeps abandoned or crashed worker leases.
     */
    @Scheduled(fixedDelayString = "${hyrrapp.jobs.recovery-interval-ms:60000}")
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int recoverStaleWorkerClaims() {
        LocalDateTime now = LocalDateTime.now();
        List<BackgroundJobEntity> expired = jobRepository.findByStatusAndClaimUntilBefore(JobStatus.RUNNING, now);
        int recovered = 0;

        for (BackgroundJobEntity job : expired) {
            log.warn("Recovering abandoned job claim: jobId={}, owner={}, expiredAt={}",
                    job.getJobId(), job.getOwnerWorkerId(), job.getClaimUntil());

            job.setClaimToken(null);
            job.setClaimUntil(null);
            job.setOwnerWorkerId(null);
            job.setExecutionVersion(job.getExecutionVersion() + 1); // Increment fencing token

            if (job.getAttemptCount() >= job.getMaxAttempts()) {
                job.setStatus(JobStatus.DEAD_LETTER);
                job.setFailureReason("Worker lease expired and max retry attempts exhausted");
                jobsDeadLetterCount.incrementAndGet();
            } else {
                job.setStatus(JobStatus.PENDING);
                job.setNextAttemptAt(now);
            }

            jobRepository.save(job);
            recovered++;
            staleClaimsRecoveredCount.incrementAndGet();
        }

        if (recovered > 0) {
            log.info("Recovered {} stale background job claims", recovered);
        }
        return recovered;
    }

    private String sanitizeErrorMessage(String msg) {
        if (msg == null) return null;
        String trimmed = msg.trim();
        return trimmed.length() > 950 ? trimmed.substring(0, 950) + "..." : trimmed;
    }

    public record ClaimedJob(BackgroundJobEntity job, String claimToken, Long fencingToken) {}
}
