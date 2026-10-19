package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.VerificationBackgroundJob;
import com.hyrrapp.modules.company.entity.VerificationJobFailureCategory;
import com.hyrrapp.modules.company.entity.VerificationJobStatus;
import com.hyrrapp.modules.company.entity.VerificationJobType;
import com.hyrrapp.modules.company.repository.VerificationAuditEventRepository;
import com.hyrrapp.modules.company.repository.VerificationBackgroundJobRepository;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.modules.company.metrics.VerificationMetrics;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
public class VerificationJobService {

    private final VerificationBackgroundJobRepository jobRepository;
    private final VerificationRetryPolicy retryPolicy;
    private final List<VerificationJobHandler> handlers;
    private final VerificationAuditEventRepository auditEventRepository;
    private final VerificationMetrics verificationMetrics;

    @Value("${hirr.verification.jobs.lease-duration-ms:300000}")
    private long defaultLeaseDurationMs = 300000; // 5 minutes

    @Autowired
    public VerificationJobService(
            VerificationBackgroundJobRepository jobRepository,
            VerificationRetryPolicy retryPolicy,
            List<VerificationJobHandler> handlers,
            VerificationAuditEventRepository auditEventRepository,
            VerificationMetrics verificationMetrics) {
        this.jobRepository = jobRepository;
        this.retryPolicy = retryPolicy;
        this.handlers = handlers;
        this.auditEventRepository = auditEventRepository;
        this.verificationMetrics = verificationMetrics;
    }

    public VerificationJobService(
            VerificationBackgroundJobRepository jobRepository,
            VerificationRetryPolicy retryPolicy,
            List<VerificationJobHandler> handlers,
            VerificationAuditEventRepository auditEventRepository) {
        this(jobRepository, retryPolicy, handlers, auditEventRepository,
                new VerificationMetrics(new io.micrometer.core.instrument.simple.SimpleMeterRegistry()));
    }

    @PostConstruct
    public void registerMeters() {
        try {
            verificationMetrics.registerJobQueueGauges(
                    () -> jobRepository.countByStatus(VerificationJobStatus.QUEUED),
                    () -> jobRepository.countByStatus(VerificationJobStatus.DEAD_LETTERED),
                    () -> {
                        Optional<LocalDateTime> oldest = jobRepository.findOldestPendingScheduledAt();
                        return oldest.map(dt -> Math.max(0, Duration.between(dt, LocalDateTime.now()).getSeconds())).orElse(0L);
                    }
            );
        } catch (Exception ex) {
            log.warn("Failed to register verification job gauges: {}", ex.getMessage());
        }
    }

    /**
     * Atomically enqueues a durable background job with idempotency protection.
     */
    @Transactional
    public VerificationJobDto enqueueJob(EnqueueJobRequest request, String actorEmail) {
        if (request.getJobType() == null) {
            throw new BadRequestException("Job type is required");
        }

        // Idempotency check: if existing non-cancelled job exists with the same idempotency key, return it
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<VerificationBackgroundJob> existing = jobRepository.findByIdempotencyKey(request.getIdempotencyKey());
            if (existing.isPresent()) {
                VerificationBackgroundJob job = existing.get();
                if (job.getStatus() != VerificationJobStatus.CANCELLED) {
                    log.info("Returning existing background job {} for idempotency key {}", job.getJobId(), request.getIdempotencyKey());
                    return mapToDto(job);
                }
            }
        }

        String jobId = "job_" + UUID.randomUUID().toString().replace("-", "");
        VerificationBackgroundJob job = VerificationBackgroundJob.builder()
                .jobId(jobId)
                .jobType(request.getJobType())
                .status(VerificationJobStatus.QUEUED)
                .priority(request.getPriority() != null ? request.getPriority() : 5)
                .companyId(request.getCompanyId())
                .referenceId(request.getReferenceId())
                .referenceType(request.getReferenceType())
                .payloadJson(request.getPayloadJson())
                .idempotencyKey(request.getIdempotencyKey())
                .correlationId(request.getCorrelationId() != null ? request.getCorrelationId() : UUID.randomUUID().toString())
                .attempts(0)
                .maxAttempts(retryPolicy.getDefaultMaxAttempts())
                .scheduledAt(LocalDateTime.now())
                .build();

        VerificationBackgroundJob saved = jobRepository.save(job);
        try {
            verificationMetrics.recordJobEnqueued(saved.getJobType().name());
        } catch (Exception ex) {
            log.debug("Metric recording failed for enqueued job: {}", ex.getMessage());
        }

        log.info("Enqueued background job {} of type {} for company {} (Actor: {})",
                saved.getJobId(), saved.getJobType(), saved.getCompanyId(), actorEmail);

        return mapToDto(saved);
    }

    /**
     * Claims a bounded batch of eligible jobs atomically.
     */
    @Transactional
    public List<VerificationBackgroundJob> claimNextJobs(int batchSize, String workerId) {
        LocalDateTime now = LocalDateTime.now();
        List<VerificationBackgroundJob> eligible = jobRepository.findClaimableJobs(now, PageRequest.of(0, batchSize));
        List<VerificationBackgroundJob> claimed = new ArrayList<>();

        for (VerificationBackgroundJob job : eligible) {
            try {
                job.setStatus(VerificationJobStatus.PROCESSING);
                job.setClaimedBy(workerId);
                job.setLeaseToken(UUID.randomUUID().toString());
                job.setLeaseExpiresAt(now.plusNanos(defaultLeaseDurationMs * 1_000_000));
                job.setStartedAt(now);

                VerificationBackgroundJob updated = jobRepository.save(job);
                claimed.add(updated);
            } catch (Exception ex) {
                log.warn("Failed to claim job {}: concurrent claim or version conflict: {}", job.getJobId(), ex.getMessage());
            }
        }

        return claimed;
    }

    /**
     * Executes a claimed job in an isolated transaction.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void executeClaimedJob(String jobId, String leaseToken) {
        VerificationBackgroundJob job = jobRepository.findByJobId(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));

        // Validate active lease ownership
        if (!leaseToken.equals(job.getLeaseToken())) {
            log.warn("Aborting execution of job {}: lease token mismatch (expected {}, found {})",
                    jobId, leaseToken, job.getLeaseToken());
            return;
        }

        if (job.getLeaseExpiresAt() != null && job.getLeaseExpiresAt().isBefore(LocalDateTime.now())) {
            log.warn("Aborting execution of job {}: lease expired at {}", jobId, job.getLeaseExpiresAt());
            return;
        }

        VerificationJobHandler handler = handlers.stream()
                .filter(h -> h.supports(job.getJobType()))
                .findFirst()
                .orElse(null);

        if (handler == null) {
            log.error("No handler registered for job type {}", job.getJobType());
            markJobDeadLetter(job, new IllegalStateException("Unsupported job type: " + job.getJobType()), 0L);
            return;
        }

        long startTime = System.currentTimeMillis();
        String correlationId = (job.getCorrelationId() != null && !job.getCorrelationId().isBlank())
                ? job.getCorrelationId()
                : UUID.randomUUID().toString();

        MDC.put(CorrelationContext.MDC_KEY_CORRELATION_ID, correlationId);
        MDC.put(CorrelationContext.MDC_KEY_REQUEST_ID, correlationId);
        MDC.put(CorrelationContext.MDC_KEY_JOB_ID, jobId);
        MDC.put(CorrelationContext.MDC_KEY_JOB_TYPE, job.getJobType().name());

        try {
            log.debug("Executing handler for job {} (type: {})", jobId, job.getJobType());
            handler.handle(job);

            long duration = System.currentTimeMillis() - startTime;

            // Success
            job.setStatus(VerificationJobStatus.COMPLETED);
            job.setCompletedAt(LocalDateTime.now());
            job.setLeaseToken(null);
            job.setLeaseExpiresAt(null);
            job.setFailureMessage(null);
            job.setStackTrace(null);
            jobRepository.save(job);

            try {
                verificationMetrics.recordJobExecution(job.getJobType().name(), "SUCCESS", duration);
            } catch (Exception ex) {
                log.debug("Metric recording failed for completed job: {}", ex.getMessage());
            }

            log.info("Job {} completed successfully in {} attempts (duration: {} ms)", jobId, job.getAttempts() + 1, duration);
        } catch (Exception ex) {
            long duration = System.currentTimeMillis() - startTime;
            log.error("Error executing job {}: {}", jobId, ex.getMessage(), ex);
            handleJobFailure(job, ex, duration);
        } finally {
            MDC.remove(CorrelationContext.MDC_KEY_CORRELATION_ID);
            MDC.remove(CorrelationContext.MDC_KEY_REQUEST_ID);
            MDC.remove(CorrelationContext.MDC_KEY_JOB_ID);
            MDC.remove(CorrelationContext.MDC_KEY_JOB_TYPE);
        }
    }

    private void handleJobFailure(VerificationBackgroundJob job, Throwable ex, long duration) {
        int currentAttempts = job.getAttempts() + 1;
        job.setAttempts(currentAttempts);

        VerificationJobFailureCategory category = retryPolicy.classifyFailure(ex);
        job.setFailureCategory(category);
        job.setFailureMessage(sanitizeErrorMessage(ex.getMessage()));
        job.setStackTrace(extractStackTraceSnippet(ex));

        boolean canRetry = category.isRecoverable() && (currentAttempts < job.getMaxAttempts());

        if (canRetry) {
            job.setStatus(VerificationJobStatus.RETRY_WAIT);
            job.setScheduledAt(retryPolicy.calculateNextScheduledAt(currentAttempts));
            job.setLeaseToken(null);
            job.setLeaseExpiresAt(null);
            jobRepository.save(job);

            try {
                verificationMetrics.recordJobExecution(job.getJobType().name(), "RETRY", duration);
            } catch (Exception metricEx) {
                log.debug("Metric recording failed for retried job: {}", metricEx.getMessage());
            }

            log.warn("Job {} scheduled for retry attempt {} at {}", job.getJobId(), currentAttempts + 1, job.getScheduledAt());
        } else {
            markJobDeadLetter(job, ex, duration);
        }
    }

    private void markJobDeadLetter(VerificationBackgroundJob job, Throwable ex, long duration) {
        job.setStatus(VerificationJobStatus.DEAD_LETTERED);
        job.setCompletedAt(LocalDateTime.now());
        job.setLeaseToken(null);
        job.setLeaseExpiresAt(null);
        jobRepository.save(job);

        try {
            verificationMetrics.recordJobExecution(job.getJobType().name(), "DEAD_LETTER", duration);
        } catch (Exception metricEx) {
            log.debug("Metric recording failed for dead-letter job: {}", metricEx.getMessage());
        }

        log.error("Job {} dead-lettered after {} attempts. Reason: {}",
                job.getJobId(), job.getAttempts(), job.getFailureMessage());
    }

    /**
     * Recovers expired leases where workers may have crashed or timed out.
     */
    @Transactional
    public int recoverStaleLeases() {
        LocalDateTime now = LocalDateTime.now();
        List<VerificationBackgroundJob> staleJobs = jobRepository.findByStatusAndLeaseExpiresAtBefore(
                VerificationJobStatus.PROCESSING, now);

        int recovered = 0;
        for (VerificationBackgroundJob job : staleJobs) {
            log.warn("Recovering stale job lease {} (worker: {}, expired: {})",
                    job.getJobId(), job.getClaimedBy(), job.getLeaseExpiresAt());

            int attempts = job.getAttempts() + 1;
            job.setAttempts(attempts);
            job.setLeaseToken(null);
            job.setLeaseExpiresAt(null);

            if (attempts < job.getMaxAttempts()) {
                job.setStatus(VerificationJobStatus.RETRY_WAIT);
                job.setScheduledAt(now.plusSeconds(5));
            } else {
                job.setStatus(VerificationJobStatus.DEAD_LETTERED);
                job.setCompletedAt(now);
                job.setFailureCategory(VerificationJobFailureCategory.TRANSIENT_TIMEOUT);
                job.setFailureMessage("Worker lease timed out and max attempts reached");
            }

            jobRepository.save(job);
            recovered++;
        }

        if (recovered > 0) {
            log.info("Recovered {} stale background job leases", recovered);
        }
        return recovered;
    }

    /**
     * Manually retries a dead-lettered or failed job by an authorized operator.
     */
    @Transactional
    public VerificationJobDto retryDeadLetterJob(String jobId, String operatorEmail) {
        VerificationBackgroundJob job = jobRepository.findByJobId(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));

        if (job.getStatus() != VerificationJobStatus.DEAD_LETTERED
                && job.getStatus() != VerificationJobStatus.FAILED) {
            throw new BadRequestException("Only DEAD_LETTERED or FAILED jobs can be manually retried. Current status: " + job.getStatus());
        }

        job.setStatus(VerificationJobStatus.QUEUED);
        job.setScheduledAt(LocalDateTime.now());
        job.setLeaseToken(null);
        job.setLeaseExpiresAt(null);
        job.setFailureMessage("Manually re-queued by " + operatorEmail);
        job.setStackTrace(null);

        VerificationBackgroundJob updated = jobRepository.save(job);
        log.info("Job {} manually retried by operator {}", jobId, operatorEmail);

        return mapToDto(updated);
    }

    /**
     * Cancels an eligible background job.
     */
    @Transactional
    public VerificationJobDto cancelJob(String jobId, String reason, String operatorEmail) {
        VerificationBackgroundJob job = jobRepository.findByJobId(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));

        if (job.getStatus() == VerificationJobStatus.COMPLETED) {
            throw new BadRequestException("Completed jobs cannot be cancelled.");
        }

        job.setStatus(VerificationJobStatus.CANCELLED);
        job.setCompletedAt(LocalDateTime.now());
        job.setLeaseToken(null);
        job.setLeaseExpiresAt(null);
        job.setFailureMessage("Cancelled by " + operatorEmail + ": " + (reason != null ? reason : "No reason provided"));

        VerificationBackgroundJob updated = jobRepository.save(job);
        log.info("Job {} cancelled by operator {}", jobId, operatorEmail);

        return mapToDto(updated);
    }

    /**
     * Calculates operational metrics for the background job processing pipeline.
     */
    @Transactional(readOnly = true)
    public VerificationJobMetricsDto getMetrics() {
        long queued = jobRepository.countByStatus(VerificationJobStatus.QUEUED);
        long processing = jobRepository.countByStatus(VerificationJobStatus.PROCESSING);
        long retryWait = jobRepository.countByStatus(VerificationJobStatus.RETRY_WAIT);
        long completed = jobRepository.countByStatus(VerificationJobStatus.COMPLETED);
        long failed = jobRepository.countByStatus(VerificationJobStatus.FAILED);
        long deadLetter = jobRepository.countByStatus(VerificationJobStatus.DEAD_LETTERED);
        long cancelled = jobRepository.countByStatus(VerificationJobStatus.CANCELLED);

        long total = queued + processing + retryWait + completed + failed + deadLetter + cancelled;

        Optional<LocalDateTime> oldest = jobRepository.findOldestPendingScheduledAt();
        Long oldestPendingSeconds = null;
        if (oldest.isPresent()) {
            oldestPendingSeconds = Math.max(0, Duration.between(oldest.get(), LocalDateTime.now()).getSeconds());
        }

        String healthStatus = "HEALTHY";
        if (deadLetter > 50 || (oldestPendingSeconds != null && oldestPendingSeconds > 3600)) {
            healthStatus = "CRITICAL";
        } else if (deadLetter > 0 || (oldestPendingSeconds != null && oldestPendingSeconds > 600)) {
            healthStatus = "WARNING";
        }

        return VerificationJobMetricsDto.builder()
                .totalJobs(total)
                .queuedCount(queued)
                .processingCount(processing)
                .retryWaitCount(retryWait)
                .completedCount(completed)
                .failedCount(failed)
                .deadLetterCount(deadLetter)
                .cancelledCount(cancelled)
                .oldestPendingSeconds(oldestPendingSeconds)
                .healthStatus(healthStatus)
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Transactional(readOnly = true)
    public VerificationJobDetailDto getJobDetail(String jobId) {
        VerificationBackgroundJob job = jobRepository.findByJobId(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job not found: " + jobId));
        return mapToDetailDto(job);
    }

    @Transactional(readOnly = true)
    public Page<VerificationJobDto> listJobs(VerificationJobStatus status, Pageable pageable) {
        if (status != null) {
            return jobRepository.findByStatusOrderByCreatedAtDesc(status, pageable).map(this::mapToDto);
        }
        return jobRepository.findAll(pageable).map(this::mapToDto);
    }

    @Transactional(readOnly = true)
    public Page<VerificationJobDto> listDeadLetterJobs(Pageable pageable) {
        return jobRepository.findByStatusOrderByCreatedAtDesc(VerificationJobStatus.DEAD_LETTERED, pageable).map(this::mapToDto);
    }

    @Transactional(readOnly = true)
    public Page<VerificationJobDto> listCompanyJobs(Long companyId, Pageable pageable) {
        return jobRepository.findByCompanyIdOrderByCreatedAtDesc(companyId, pageable).map(this::mapToDto);
    }

    private VerificationJobDto mapToDto(VerificationBackgroundJob j) {
        return VerificationJobDto.builder()
                .id(j.getId())
                .jobId(j.getJobId())
                .jobType(j.getJobType())
                .status(j.getStatus())
                .priority(j.getPriority())
                .companyId(j.getCompanyId())
                .referenceId(j.getReferenceId())
                .referenceType(j.getReferenceType())
                .idempotencyKey(j.getIdempotencyKey())
                .correlationId(j.getCorrelationId())
                .attempts(j.getAttempts())
                .maxAttempts(j.getMaxAttempts())
                .scheduledAt(j.getScheduledAt())
                .startedAt(j.getStartedAt())
                .completedAt(j.getCompletedAt())
                .claimedBy(j.getClaimedBy())
                .failureCategory(j.getFailureCategory())
                .failureMessage(j.getFailureMessage())
                .createdAt(j.getCreatedAt())
                .updatedAt(j.getUpdatedAt())
                .build();
    }

    private VerificationJobDetailDto mapToDetailDto(VerificationBackgroundJob j) {
        return VerificationJobDetailDto.builder()
                .id(j.getId())
                .jobId(j.getJobId())
                .jobType(j.getJobType())
                .status(j.getStatus())
                .priority(j.getPriority())
                .companyId(j.getCompanyId())
                .referenceId(j.getReferenceId())
                .referenceType(j.getReferenceType())
                .payloadJson(j.getPayloadJson())
                .idempotencyKey(j.getIdempotencyKey())
                .correlationId(j.getCorrelationId())
                .attempts(j.getAttempts())
                .maxAttempts(j.getMaxAttempts())
                .scheduledAt(j.getScheduledAt())
                .startedAt(j.getStartedAt())
                .completedAt(j.getCompletedAt())
                .leaseToken(j.getLeaseToken())
                .leaseExpiresAt(j.getLeaseExpiresAt())
                .claimedBy(j.getClaimedBy())
                .failureCategory(j.getFailureCategory())
                .failureMessage(j.getFailureMessage())
                .stackTrace(j.getStackTrace())
                .version(j.getVersion())
                .createdAt(j.getCreatedAt())
                .updatedAt(j.getUpdatedAt())
                .build();
    }

    private String sanitizeErrorMessage(String msg) {
        if (msg == null) return "Unknown error";
        // truncate to 500 chars to avoid storing huge logs
        return msg.length() > 500 ? msg.substring(0, 497) + "..." : msg;
    }

    private String extractStackTraceSnippet(Throwable ex) {
        if (ex == null) return null;
        StringWriter sw = new StringWriter();
        ex.printStackTrace(new PrintWriter(sw));
        String full = sw.toString();
        // truncate to 2000 chars
        return full.length() > 2000 ? full.substring(0, 1997) + "..." : full;
    }
}
