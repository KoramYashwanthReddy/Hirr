package com.hyrrapp.modules.jobs.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.jobs.entity.BackgroundJobDefinitionEntity;
import com.hyrrapp.modules.jobs.entity.BackgroundJobEntity;
import com.hyrrapp.modules.jobs.enums.JobStatus;
import com.hyrrapp.modules.jobs.enums.JobType;
import com.hyrrapp.modules.jobs.repository.BackgroundJobDefinitionRepository;
import com.hyrrapp.modules.jobs.repository.BackgroundJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * High-level scheduler service for submitting, rescheduling, cancelling,
 * and retrying background jobs with durable PostgreSQL persistence.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BackgroundJobSchedulerService {

    private final BackgroundJobRepository jobRepository;
    private final BackgroundJobDefinitionRepository definitionRepository;
    private final ObjectMapper objectMapper;

    /**
     * Submits a one-time background job for immediate or future execution.
     * Enforces idempotency via idempotencyKey if provided.
     */
    @Transactional
    public BackgroundJobEntity scheduleOneTimeJob(JobType jobType,
                                                  String jobName,
                                                  LocalDateTime scheduledAt,
                                                  Integer priority,
                                                  String tenantId,
                                                  String aggregateType,
                                                  Long aggregateId,
                                                  String correlationId,
                                                  String idempotencyKey,
                                                  Map<String, Object> payload) {
        if (jobType == null) {
            throw new IllegalArgumentException("JobType cannot be null");
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<BackgroundJobEntity> existing = jobRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                log.info("Idempotent hit for job idempotencyKey={}: returning existing jobId={}",
                        idempotencyKey, existing.get().getJobId());
                return existing.get();
            }
        }

        String payloadJson = "{}";
        if (payload != null && !payload.isEmpty()) {
            try {
                payloadJson = objectMapper.writeValueAsString(payload);
            } catch (Exception ex) {
                log.error("Failed to serialize job payload: {}", ex.getMessage());
            }
        }

        LocalDateTime execTime = scheduledAt != null ? scheduledAt : LocalDateTime.now();
        JobStatus initialStatus = execTime.isAfter(LocalDateTime.now().plusSeconds(1)) ? JobStatus.SCHEDULED : JobStatus.PENDING;

        BackgroundJobEntity job = BackgroundJobEntity.builder()
                .jobId(UUID.randomUUID().toString())
                .jobType(jobType)
                .jobName(jobName != null ? jobName : jobType.name())
                .status(initialStatus)
                .priority(priority != null ? priority : 5)
                .tenantId(tenantId)
                .aggregateType(aggregateType)
                .aggregateId(aggregateId)
                .correlationId(correlationId)
                .idempotencyKey(idempotencyKey)
                .payload(payloadJson)
                .scheduledAt(execTime)
                .nextAttemptAt(execTime)
                .attemptCount(0)
                .maxAttempts(5)
                .initialDelaySeconds(5)
                .maxDelaySeconds(3600)
                .backoffMultiplier(2.0)
                .retryJitterSeconds(3)
                .executionVersion(1L)
                .recurring(false)
                .paused(false)
                .build();

        BackgroundJobEntity saved = jobRepository.save(job);
        log.info("Scheduled one-time background job: jobId={}, type={}, scheduledAt={}",
                saved.getJobId(), saved.getJobType(), saved.getScheduledAt());
        return saved;
    }

    /**
     * Submits a delayed background job (convenience helper).
     */
    @Transactional
    public BackgroundJobEntity scheduleDelayedJob(JobType jobType,
                                                  String jobName,
                                                  long delaySeconds,
                                                  String tenantId,
                                                  String aggregateType,
                                                  Long aggregateId,
                                                  String idempotencyKey,
                                                  Map<String, Object> payload) {
        LocalDateTime execTime = LocalDateTime.now().plusSeconds(delaySeconds);
        return scheduleOneTimeJob(jobType, jobName, execTime, 5, tenantId, aggregateType, aggregateId,
                UUID.randomUUID().toString(), idempotencyKey, payload);
    }

    /**
     * Registers or updates a recurring background job definition and occurrence.
     */
    @Transactional
    public BackgroundJobEntity registerRecurringJob(JobType jobType,
                                                    String jobName,
                                                    String cronExpression,
                                                    Long fixedDelaySeconds,
                                                    String tenantId) {
        BackgroundJobDefinitionEntity def = definitionRepository.findByJobType(jobType)
                .orElseGet(() -> BackgroundJobDefinitionEntity.builder()
                        .jobType(jobType)
                        .jobName(jobName != null ? jobName : jobType.name())
                        .build());

        def.setJobName(jobName != null ? jobName : jobType.name());
        def.setCronExpression(cronExpression);
        def.setFixedDelaySeconds(fixedDelaySeconds);
        def.setActive(true);
        definitionRepository.save(def);

        // Ensure a recurring job occurrence exists
        String recurringJobId = "rec_" + jobType.name().toLowerCase();
        Optional<BackgroundJobEntity> existing = jobRepository.findByJobId(recurringJobId);
        if (existing.isPresent()) {
            BackgroundJobEntity job = existing.get();
            job.setCronExpression(cronExpression);
            job.setRecurring(true);
            job.setPaused(false);
            return jobRepository.save(job);
        }

        BackgroundJobEntity job = BackgroundJobEntity.builder()
                .jobId(recurringJobId)
                .jobType(jobType)
                .jobName(jobName != null ? jobName : jobType.name())
                .status(JobStatus.PENDING)
                .priority(3) // Recurring jobs get higher priority
                .tenantId(tenantId)
                .scheduledAt(LocalDateTime.now())
                .nextAttemptAt(LocalDateTime.now())
                .attemptCount(0)
                .maxAttempts(10)
                .cronExpression(cronExpression)
                .recurring(true)
                .paused(false)
                .executionVersion(1L)
                .build();

        return jobRepository.save(job);
    }

    /**
     * Cancels a pending or scheduled background job.
     */
    @Transactional
    public BackgroundJobEntity cancelJob(String jobId, String reason, String actor) {
        BackgroundJobEntity job = jobRepository.findByJobId(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found: " + jobId));

        if (job.getStatus() == JobStatus.SUCCEEDED) {
            throw new IllegalStateException("Cannot cancel an already completed job: " + jobId);
        }

        job.setStatus(JobStatus.CANCELLED);
        job.setClaimToken(null);
        job.setClaimUntil(null);
        job.setFailureReason("Cancelled by " + (actor != null ? actor : "admin") + ": " + reason);
        log.info("Job {} cancelled by {}: {}", jobId, actor, reason);
        return jobRepository.save(job);
    }

    /**
     * Schedules an immediate manual retry for a failed or dead-letter job.
     */
    @Transactional
    public BackgroundJobEntity retryJob(String jobId, String actor) {
        BackgroundJobEntity job = jobRepository.findByJobId(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found: " + jobId));

        job.setStatus(JobStatus.PENDING);
        job.setNextAttemptAt(LocalDateTime.now());
        job.setClaimToken(null);
        job.setClaimUntil(null);
        job.setFailureReason("Manual retry scheduled by " + (actor != null ? actor : "super-admin"));
        log.info("Job {} rescheduled for immediate retry by {}", jobId, actor);
        return jobRepository.save(job);
    }

    /**
     * Pauses or resumes recurring schedule definitions.
     */
    @Transactional
    public void setRecurringJobActive(JobType jobType, boolean active) {
        definitionRepository.findByJobType(jobType).ifPresent(def -> {
            def.setActive(active);
            definitionRepository.save(def);
        });

        String recurringJobId = "rec_" + jobType.name().toLowerCase();
        jobRepository.findByJobId(recurringJobId).ifPresent(job -> {
            job.setPaused(!active);
            jobRepository.save(job);
        });
        log.info("Recurring job {} active status set to {}", jobType, active);
    }
}
