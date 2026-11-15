package com.hyrrapp.modules.support.job.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.job.dto.BackgroundJobDto;
import com.hyrrapp.modules.support.job.dto.JobExecutionHistoryDto;
import com.hyrrapp.modules.support.job.entity.BackgroundJobEntity;
import com.hyrrapp.modules.support.job.entity.JobDeadLetterEntity;
import com.hyrrapp.modules.support.job.entity.JobExecutionHistoryEntity;
import com.hyrrapp.modules.support.job.entity.JobRetryPolicyEntity;
import com.hyrrapp.modules.support.job.registry.JobExecutionResult;
import com.hyrrapp.modules.support.job.registry.JobHandler;
import com.hyrrapp.modules.support.job.registry.JobTypeDefinition;
import com.hyrrapp.modules.support.job.registry.JobTypeRegistry;
import com.hyrrapp.modules.support.job.repository.BackgroundJobRepository;
import com.hyrrapp.modules.support.job.repository.JobDeadLetterRepository;
import com.hyrrapp.modules.support.job.repository.JobExecutionHistoryRepository;
import com.hyrrapp.modules.support.job.repository.JobRetryPolicyRepository;
import com.hyrrapp.modules.support.job.service.BackgroundJobWorkerService;
import com.hyrrapp.modules.support.job.service.RetryPolicyEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BackgroundJobWorkerServiceImpl implements BackgroundJobWorkerService {

    private final BackgroundJobRepository jobRepository;
    private final JobExecutionHistoryRepository historyRepository;
    private final JobDeadLetterRepository deadLetterRepository;
    private final JobRetryPolicyRepository retryPolicyRepository;
    private final JobTypeRegistry jobTypeRegistry;
    private final RetryPolicyEngine retryPolicyEngine;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public Optional<BackgroundJobDto> claimNextJob(String workerId, Duration leaseDuration) {
        Instant now = Instant.now();
        List<BackgroundJobEntity> eligible = jobRepository.findEligibleJobsForClaim(now, PageRequest.of(0, 1));
        if (eligible.isEmpty()) {
            return Optional.empty();
        }

        BackgroundJobEntity job = eligible.get(0);
        job.setStatus("PROCESSING");
        job.setWorkerId(workerId);
        job.setLeaseExpiry(now.plus(leaseDuration != null ? leaseDuration : Duration.ofSeconds(60)));
        job.setStartedAt(now);
        job.setAttemptCount(job.getAttemptCount() + 1);

        BackgroundJobEntity saved = jobRepository.save(job);
        log.info("Worker {} claimed job {} (attempt {})", workerId, saved.getJobId(), saved.getAttemptCount());
        return Optional.of(toDto(saved));
    }

    @Override
    @Transactional
    public BackgroundJobDto executeJob(String jobId, String workerId) {
        Instant startTime = Instant.now();
        BackgroundJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found: " + jobId));

        // Lease Ownership Check: Prevent stale worker from overwriting state
        if (job.getWorkerId() == null || !job.getWorkerId().equals(workerId)) {
            log.error("Lease ownership mismatch for job {}. Expected worker {} but was {}",
                    jobId, workerId, job.getWorkerId());
            throw new IllegalStateException("Worker " + workerId + " does not own active lease on job " + jobId);
        }
        if (job.getLeaseExpiry() != null && job.getLeaseExpiry().isBefore(startTime)) {
            log.warn("Worker {} attempted execution with expired lease on job {}", workerId, jobId);
            throw new IllegalStateException("Execution lease expired for worker " + workerId + " on job " + jobId);
        }

        Optional<JobHandler> handlerOpt = jobTypeRegistry.getHandler(job.getJobType());
        JobExecutionResult result;

        if (handlerOpt.isEmpty()) {
            result = JobExecutionResult.terminalFailure("UNSUPPORTED_JOB_TYPE",
                    "No registered handler found for job type: " + job.getJobType());
        } else {
            try {
                result = handlerOpt.get().execute(job);
            } catch (Exception e) {
                log.error("Unhandled exception executing job {} via handler: {}", jobId, e.getMessage(), e);
                result = JobExecutionResult.retryableFailure("TIMEOUT", "Handler execution threw exception: " + e.getMessage());
            }
        }

        Instant completionTime = Instant.now();
        long durationMs = Duration.between(startTime, completionTime).toMillis();

        // Resolve retry policy
        JobRetryPolicyEntity policy = resolvePolicyForJob(job.getJobType());

        if (result.isSuccessful()) {
            job.setStatus("SUCCEEDED");
            job.setCompletedAt(completionTime);
            job.setLeaseExpiry(null);
            job.setLastErrorCategory("NONE");
            job.setSafeErrorSummary(result.getSafeErrorSummary());

            recordHistory(jobId, job.getAttemptCount(), workerId, startTime, completionTime,
                    "SUCCEEDED", "NONE", result.getSafeErrorSummary(), durationMs);

            log.info("Job {} successfully completed by worker {} in {} ms", jobId, workerId, durationMs);
        } else {
            boolean retryable = retryPolicyEngine.isRetryable(result.getErrorCategory(), policy);
            boolean attemptsRemaining = job.getAttemptCount() < job.getMaxAttempts();

            if (retryable && attemptsRemaining) {
                Duration backoff = retryPolicyEngine.calculateBackoffDelay(job.getAttemptCount(), policy);
                Instant nextAttempt = completionTime.plus(backoff);

                job.setStatus("RETRY_WAIT");
                job.setNextAttemptAt(nextAttempt);
                job.setLastErrorCategory(result.getErrorCategory());
                job.setSafeErrorSummary(result.getSafeErrorSummary());
                job.setWorkerId(null);
                job.setLeaseExpiry(null);

                recordHistory(jobId, job.getAttemptCount(), workerId, startTime, completionTime,
                        "RETRYABLE_FAILURE", result.getErrorCategory(), result.getSafeErrorSummary(), durationMs);

                log.warn("Job {} failed retryably (attempt {}/{}). Scheduled retry in {}s at {}",
                        jobId, job.getAttemptCount(), job.getMaxAttempts(), backoff.toSeconds(), nextAttempt);
            } else {
                // Terminal failure or retry exhaustion -> Dead letter
                job.setStatus("DEAD_LETTERED");
                job.setTerminalFailureAt(completionTime);
                job.setLastErrorCategory(result.getErrorCategory());
                job.setSafeErrorSummary(result.getSafeErrorSummary());
                job.setWorkerId(null);
                job.setLeaseExpiry(null);

                String deadLetterReason = attemptsRemaining
                        ? "Terminal error: " + result.getErrorCategory()
                        : "Retry attempts exhausted (" + job.getAttemptCount() + "/" + job.getMaxAttempts() + ")";

                JobDeadLetterEntity deadLetter = JobDeadLetterEntity.builder()
                        .deadLetterId("SJD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .jobId(jobId)
                        .jobType(job.getJobType())
                        .tenantId(job.getTenantId())
                        .reason(deadLetterReason)
                        .finalErrorCategory(result.getErrorCategory())
                        .safeErrorSummary(result.getSafeErrorSummary())
                        .attemptCount(job.getAttemptCount())
                        .quarantinedAt(completionTime)
                        .build();
                deadLetterRepository.save(deadLetter);

                recordHistory(jobId, job.getAttemptCount(), workerId, startTime, completionTime,
                        "TERMINAL_FAILURE", result.getErrorCategory(), result.getSafeErrorSummary(), durationMs);

                log.error("Job {} dead-lettered: {}", jobId, deadLetterReason);
            }
        }

        BackgroundJobEntity saved = jobRepository.save(job);
        return toDtoWithHistory(saved);
    }

    @Override
    @Transactional
    public boolean renewLease(String jobId, String workerId, Duration extension) {
        Optional<BackgroundJobEntity> jobOpt = jobRepository.findById(jobId);
        if (jobOpt.isEmpty()) return false;
        BackgroundJobEntity job = jobOpt.get();

        if (job.getWorkerId() == null || !job.getWorkerId().equals(workerId)) {
            return false;
        }

        Instant currentExpiry = job.getLeaseExpiry() != null ? job.getLeaseExpiry() : Instant.now();
        job.setLeaseExpiry(currentExpiry.plus(extension != null ? extension : Duration.ofSeconds(30)));
        jobRepository.save(job);
        return true;
    }

    @Override
    public int pollAndExecuteBatch(String workerId, int batchSize, Duration leaseDuration) {
        int executed = 0;
        for (int i = 0; i < batchSize; i++) {
            Optional<BackgroundJobDto> claimed = claimNextJob(workerId, leaseDuration);
            if (claimed.isEmpty()) break;
            try {
                executeJob(claimed.get().getJobId(), workerId);
                executed++;
            } catch (Exception e) {
                log.error("Error in batch execution for job {}: {}", claimed.get().getJobId(), e.getMessage());
            }
        }
        return executed;
    }

    private JobRetryPolicyEntity resolvePolicyForJob(String jobType) {
        Optional<JobTypeDefinition> defOpt = jobTypeRegistry.getDefinition(jobType);
        String policyName = defOpt.map(JobTypeDefinition::getDefaultRetryPolicy).orElse("DEFAULT_EXPONENTIAL_BACKOFF");
        return retryPolicyRepository.findByName(policyName).orElse(null);
    }

    private void recordHistory(String jobId, int attemptNumber, String workerId, Instant startedAt,
                              Instant completedAt, String outcome, String errorCategory,
                              String summary, long durationMs) {
        JobExecutionHistoryEntity history = JobExecutionHistoryEntity.builder()
                .historyId("SJH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .jobId(jobId)
                .attemptNumber(attemptNumber)
                .workerId(workerId)
                .startedAt(startedAt)
                .completedAt(completedAt)
                .outcome(outcome)
                .errorCategory(errorCategory)
                .safeErrorSummary(summary)
                .executionDurationMs(durationMs)
                .createdAt(Instant.now())
                .build();
        historyRepository.save(history);
    }

    private BackgroundJobDto toDto(BackgroundJobEntity entity) {
        return BackgroundJobDto.builder()
                .jobId(entity.getJobId())
                .jobType(entity.getJobType())
                .schemaVersion(entity.getSchemaVersion())
                .status(entity.getStatus())
                .priority(entity.getPriority())
                .payload(deserializePayload(entity.getPayloadJson()))
                .payloadChecksum(entity.getPayloadChecksum())
                .idempotencyKey(entity.getIdempotencyKey())
                .tenantId(entity.getTenantId())
                .correlationId(entity.getCorrelationId())
                .sourceEntityType(entity.getSourceEntityType())
                .sourceEntityId(entity.getSourceEntityId())
                .workerId(entity.getWorkerId())
                .leaseExpiry(entity.getLeaseExpiry())
                .scheduledAt(entity.getScheduledAt())
                .nextAttemptAt(entity.getNextAttemptAt())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .terminalFailureAt(entity.getTerminalFailureAt())
                .cancelledAt(entity.getCancelledAt())
                .attemptCount(entity.getAttemptCount())
                .maxAttempts(entity.getMaxAttempts())
                .lastErrorCategory(entity.getLastErrorCategory())
                .safeErrorSummary(entity.getSafeErrorSummary())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .createdBy(entity.getCreatedBy())
                .build();
    }

    private BackgroundJobDto toDtoWithHistory(BackgroundJobEntity entity) {
        BackgroundJobDto dto = toDto(entity);
        List<JobExecutionHistoryEntity> history = historyRepository.findByJobIdOrderByAttemptNumberAsc(entity.getJobId());
        dto.setExecutionHistory(history.stream().map(h -> JobExecutionHistoryDto.builder()
                .historyId(h.getHistoryId())
                .jobId(h.getJobId())
                .attemptNumber(h.getAttemptNumber())
                .workerId(h.getWorkerId())
                .startedAt(h.getStartedAt())
                .completedAt(h.getCompletedAt())
                .outcome(h.getOutcome())
                .errorCategory(h.getErrorCategory())
                .safeErrorSummary(h.getSafeErrorSummary())
                .executionDurationMs(h.getExecutionDurationMs())
                .createdAt(h.getCreatedAt())
                .build()).collect(Collectors.toList()));
        return dto;
    }

    private Map<String, Object> deserializePayload(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) return Collections.emptyMap();
        try {
            return objectMapper.readValue(payloadJson, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }
}

