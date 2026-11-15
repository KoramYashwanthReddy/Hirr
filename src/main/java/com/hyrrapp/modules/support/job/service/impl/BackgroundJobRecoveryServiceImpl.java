package com.hyrrapp.modules.support.job.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.job.dto.*;
import com.hyrrapp.modules.support.job.entity.*;
import com.hyrrapp.modules.support.job.registry.JobTypeDefinition;
import com.hyrrapp.modules.support.job.registry.JobTypeRegistry;
import com.hyrrapp.modules.support.job.repository.*;
import com.hyrrapp.modules.support.job.service.BackgroundJobRecoveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BackgroundJobRecoveryServiceImpl implements BackgroundJobRecoveryService {

    private final BackgroundJobRepository jobRepository;
    private final JobDeadLetterRepository deadLetterRepository;
    private final JobRetryPolicyRepository retryPolicyRepository;
    private final JobAuditEventRepository auditRepository;
    private final JobTypeRegistry jobTypeRegistry;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public int recoverStaleLeases() {
        Instant now = Instant.now();
        List<BackgroundJobEntity> stale = jobRepository.findStaleLeasedJobs(now, PageRequest.of(0, 50));
        int recovered = 0;

        for (BackgroundJobEntity job : stale) {
            String prevWorker = job.getWorkerId();
            job.setWorkerId(null);
            job.setLeaseExpiry(null);

            if (job.getAttemptCount() < job.getMaxAttempts()) {
                job.setStatus("QUEUED");
                job.setSafeErrorSummary("Recovered from expired lease on worker " + prevWorker);
                log.warn("Recovered stale job {} from worker {}. Reset to QUEUED.", job.getJobId(), prevWorker);
            } else {
                job.setStatus("DEAD_LETTERED");
                job.setTerminalFailureAt(now);
                job.setLastErrorCategory("TIMEOUT");
                job.setSafeErrorSummary("Lease expired and attempts exhausted (" + job.getAttemptCount() + "/" + job.getMaxAttempts() + ")");

                JobDeadLetterEntity dl = JobDeadLetterEntity.builder()
                        .deadLetterId("SJD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .jobId(job.getJobId())
                        .jobType(job.getJobType())
                        .tenantId(job.getTenantId())
                        .reason("Lease expired on worker " + prevWorker + " and max attempts reached")
                        .finalErrorCategory("TIMEOUT")
                        .safeErrorSummary("Lease expired on worker " + prevWorker)
                        .attemptCount(job.getAttemptCount())
                        .quarantinedAt(now)
                        .build();
                deadLetterRepository.save(dl);
                log.error("Stale job {} dead-lettered after attempts exhausted.", job.getJobId());
            }

            jobRepository.save(job);
            recordAudit("RECOVER_STALE_LEASE", job.getJobId(), "SYSTEM",
                    "Recovered stale lease originally owned by worker " + prevWorker);
            recovered++;
        }

        return recovered;
    }

    @Override
    @Transactional
    public BackgroundJobDto requeueDeadLetterJob(String jobId, RequeueJobRequest request, String performedBy) {
        BackgroundJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found: " + jobId));

        if (!"DEAD_LETTERED".equals(job.getStatus()) && !"FAILED".equals(job.getStatus())) {
            throw new IllegalStateException("Only DEAD_LETTERED or FAILED jobs can be requeued. Current status: " + job.getStatus());
        }

        JobTypeDefinition def = jobTypeRegistry.getDefinition(job.getJobType())
                .orElseThrow(() -> new IllegalArgumentException("Job type " + job.getJobType() + " is no longer supported"));

        // Revalidate payload
        Map<String, Object> payload = deserializePayload(job.getPayloadJson());
        if (def.getRequiredPayloadFields() != null) {
            for (String f : def.getRequiredPayloadFields()) {
                if (!payload.containsKey(f) || payload.get(f) == null) {
                    throw new IllegalArgumentException("Cannot requeue: payload is missing required field '" + f + "'");
                }
            }
        }

        job.setStatus("QUEUED");
        job.setAttemptCount(0);
        job.setWorkerId(null);
        job.setLeaseExpiry(null);
        job.setNextAttemptAt(null);
        job.setTerminalFailureAt(null);
        job.setSafeErrorSummary("Requeued by " + performedBy + ": " + request.getReason());
        BackgroundJobEntity saved = jobRepository.save(job);

        // Update dead letter record if present
        deadLetterRepository.findByJobId(jobId).ifPresent(dl -> {
            dl.setRequeuedAt(Instant.now());
            dl.setRequeuedBy(performedBy);
            dl.setRequeueReason(request.getReason());
            deadLetterRepository.save(dl);
        });

        recordAudit("REQUEUE_JOB", jobId, performedBy, "Requeued dead-letter job: " + request.getReason());
        log.info("Job {} successfully requeued by {}", jobId, performedBy);
        return toDto(saved);
    }

    @Override
    @Transactional
    public BackgroundJobDto cancelJob(String jobId, CancelJobRequest request, String performedBy) {
        BackgroundJobEntity job = jobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found: " + jobId));

        String currentStatus = job.getStatus();
        if (!"QUEUED".equals(currentStatus) && !"SCHEDULED".equals(currentStatus) && !"RETRY_WAIT".equals(currentStatus)) {
            throw new IllegalStateException("Job cannot be cancelled in status " + currentStatus + ". Only QUEUED, SCHEDULED, or RETRY_WAIT can be safely cancelled.");
        }

        job.setStatus("CANCELLED");
        job.setCancelledAt(Instant.now());
        job.setSafeErrorSummary("Cancelled by " + performedBy + ": " + request.getReason());
        job.setWorkerId(null);
        job.setLeaseExpiry(null);
        BackgroundJobEntity saved = jobRepository.save(job);

        recordAudit("CANCEL_JOB", jobId, performedBy, "Cancelled job: " + request.getReason());
        log.info("Job {} cancelled by {}", jobId, performedBy);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<JobDeadLetterDto> getDeadLetterJobs(Pageable pageable) {
        return deadLetterRepository.findAllByOrderByQuarantinedAtDesc(pageable).map(dl -> JobDeadLetterDto.builder()
                .deadLetterId(dl.getDeadLetterId())
                .jobId(dl.getJobId())
                .jobType(dl.getJobType())
                .tenantId(dl.getTenantId())
                .reason(dl.getReason())
                .finalErrorCategory(dl.getFinalErrorCategory())
                .safeErrorSummary(dl.getSafeErrorSummary())
                .attemptCount(dl.getAttemptCount())
                .quarantinedAt(dl.getQuarantinedAt())
                .requeuedAt(dl.getRequeuedAt())
                .requeuedBy(dl.getRequeuedBy())
                .requeueReason(dl.getRequeueReason())
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public List<JobRetryPolicyDto> getAllRetryPolicies() {
        return retryPolicyRepository.findAll().stream().map(this::toPolicyDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public JobRetryPolicyDto createRetryPolicy(CreateRetryPolicyRequest request, String performedBy) {
        if (retryPolicyRepository.findByName(request.getName()).isPresent()) {
            throw new IllegalArgumentException("Retry policy with name '" + request.getName() + "' already exists");
        }

        String categories = request.getRetryableErrorCategories() != null
                ? String.join(",", request.getRetryableErrorCategories())
                : "TIMEOUT,PROVIDER_UNAVAILABLE,RATE_LIMITED";

        JobRetryPolicyEntity entity = JobRetryPolicyEntity.builder()
                .policyId("SRP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .name(request.getName())
                .maxAttempts(request.getMaxAttempts())
                .initialDelaySeconds(request.getInitialDelaySeconds())
                .backoffMultiplier(request.getBackoffMultiplier())
                .maxDelaySeconds(request.getMaxDelaySeconds())
                .jitterPercent(request.getJitterPercent())
                .retryableErrorCategories(categories)
                .status("ACTIVE")
                .version(1)
                .description(request.getDescription())
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        JobRetryPolicyEntity saved = retryPolicyRepository.save(entity);
        recordAudit("CREATE_RETRY_POLICY", saved.getPolicyId(), performedBy, "Created retry policy " + saved.getName());
        return toPolicyDto(saved);
    }

    @Override
    @Transactional
    public JobRetryPolicyDto updateRetryPolicy(String policyId, UpdateRetryPolicyRequest request, String performedBy) {
        JobRetryPolicyEntity entity = retryPolicyRepository.findById(policyId)
                .orElseThrow(() -> new IllegalArgumentException("Retry policy not found: " + policyId));

        if (request.getMaxAttempts() != null) entity.setMaxAttempts(request.getMaxAttempts());
        if (request.getInitialDelaySeconds() != null) entity.setInitialDelaySeconds(request.getInitialDelaySeconds());
        if (request.getBackoffMultiplier() != null) entity.setBackoffMultiplier(request.getBackoffMultiplier());
        if (request.getMaxDelaySeconds() != null) entity.setMaxDelaySeconds(request.getMaxDelaySeconds());
        if (request.getJitterPercent() != null) entity.setJitterPercent(request.getJitterPercent());
        if (request.getRetryableErrorCategories() != null) {
            entity.setRetryableErrorCategories(String.join(",", request.getRetryableErrorCategories()));
        }
        if (request.getStatus() != null) entity.setStatus(request.getStatus());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        entity.setVersion(entity.getVersion() + 1);
        entity.setUpdatedBy(performedBy);

        JobRetryPolicyEntity updated = retryPolicyRepository.save(entity);
        recordAudit("UPDATE_RETRY_POLICY", policyId, performedBy, "Updated retry policy " + updated.getName());
        return toPolicyDto(updated);
    }

    private void recordAudit(String action, String jobId, String performedBy, String details) {
        JobAuditEventEntity audit = JobAuditEventEntity.builder()
                .auditId("SJA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .action(action)
                .jobId(jobId)
                .performedBy(performedBy != null ? performedBy : "SYSTEM")
                .details(details)
                .createdAt(Instant.now())
                .build();
        auditRepository.save(audit);
    }

    private JobRetryPolicyDto toPolicyDto(JobRetryPolicyEntity entity) {
        List<String> categories = entity.getRetryableErrorCategories() != null
                ? Arrays.asList(entity.getRetryableErrorCategories().split(","))
                : Collections.emptyList();

        return JobRetryPolicyDto.builder()
                .policyId(entity.getPolicyId())
                .name(entity.getName())
                .maxAttempts(entity.getMaxAttempts())
                .initialDelaySeconds(entity.getInitialDelaySeconds())
                .backoffMultiplier(entity.getBackoffMultiplier())
                .maxDelaySeconds(entity.getMaxDelaySeconds())
                .jitterPercent(entity.getJitterPercent())
                .retryableErrorCategories(categories)
                .status(entity.getStatus())
                .version(entity.getVersion())
                .description(entity.getDescription())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .build();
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

    private Map<String, Object> deserializePayload(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) return Collections.emptyMap();
        try {
            return objectMapper.readValue(payloadJson, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }
}

