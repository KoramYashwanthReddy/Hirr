package com.hyrrapp.modules.support.job.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.job.dto.BackgroundJobDto;
import com.hyrrapp.modules.support.job.dto.EnqueueJobRequest;
import com.hyrrapp.modules.support.job.dto.JobExecutionHistoryDto;
import com.hyrrapp.modules.support.job.entity.BackgroundJobEntity;
import com.hyrrapp.modules.support.job.entity.JobAuditEventEntity;
import com.hyrrapp.modules.support.job.entity.JobExecutionHistoryEntity;
import com.hyrrapp.modules.support.job.registry.JobTypeDefinition;
import com.hyrrapp.modules.support.job.registry.JobTypeRegistry;
import com.hyrrapp.modules.support.job.repository.BackgroundJobRepository;
import com.hyrrapp.modules.support.job.repository.JobAuditEventRepository;
import com.hyrrapp.modules.support.job.repository.JobExecutionHistoryRepository;
import com.hyrrapp.modules.support.job.service.BackgroundJobEnqueueService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BackgroundJobEnqueueServiceImpl implements BackgroundJobEnqueueService {

    private final BackgroundJobRepository jobRepository;
    private final JobExecutionHistoryRepository historyRepository;
    private final JobAuditEventRepository auditRepository;
    private final JobTypeRegistry jobTypeRegistry;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public BackgroundJobDto enqueueJob(EnqueueJobRequest request, String performedBy) {
        if (request.getJobType() == null || request.getJobType().isBlank()) {
            throw new IllegalArgumentException("jobType is required");
        }

        JobTypeDefinition def = jobTypeRegistry.getDefinition(request.getJobType())
                .orElseThrow(() -> new IllegalArgumentException("Unsupported job type: " + request.getJobType()));

        Map<String, Object> payload = request.getPayload() != null ? request.getPayload() : Collections.emptyMap();

        // Validate required fields
        if (def.getRequiredPayloadFields() != null) {
            for (String requiredField : def.getRequiredPayloadFields()) {
                if (!payload.containsKey(requiredField) || payload.get(requiredField) == null) {
                    throw new IllegalArgumentException("Missing required payload field: " + requiredField);
                }
            }
        }

        String payloadJson = serializePayload(payload);
        String checksum = computeSha256(payloadJson);

        // Atomic idempotency check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<BackgroundJobEntity> existing = jobRepository.findByIdempotencyScope(
                    request.getJobType(), request.getTenantId(), request.getIdempotencyKey());

            if (existing.isPresent()) {
                BackgroundJobEntity existingJob = existing.get();
                if (!existingJob.getPayloadChecksum().equals(checksum)) {
                    log.warn("Conflicting payload detected for idempotency key {} on job type {}",
                            request.getIdempotencyKey(), request.getJobType());
                    throw new IllegalArgumentException("Conflicting payload for existing idempotency key: " + request.getIdempotencyKey());
                }
                log.info("Idempotent enqueue request deduplicated for key {}. Returning existing job {}",
                        request.getIdempotencyKey(), existingJob.getJobId());
                return toDtoWithHistory(existingJob);
            }
        }

        String jobId = "SBJ-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        Instant now = Instant.now();
        String initialStatus = "QUEUED";

        if (request.getScheduledAt() != null && request.getScheduledAt().isAfter(now)) {
            initialStatus = "SCHEDULED";
        }

        BackgroundJobEntity job = BackgroundJobEntity.builder()
                .jobId(jobId)
                .jobType(request.getJobType())
                .schemaVersion(def.getSchemaVersion())
                .status(initialStatus)
                .priority(request.getPriority() != null ? Math.min(100, Math.max(1, request.getPriority())) : 50)
                .payloadJson(payloadJson)
                .payloadChecksum(checksum)
                .idempotencyKey(request.getIdempotencyKey())
                .tenantId(request.getTenantId())
                .correlationId(request.getCorrelationId())
                .sourceEntityType(request.getSourceEntityType())
                .sourceEntityId(request.getSourceEntityId())
                .scheduledAt(request.getScheduledAt())
                .attemptCount(0)
                .maxAttempts(request.getMaxAttempts() != null ? Math.min(10, Math.max(1, request.getMaxAttempts())) : 3)
                .createdAt(now)
                .updatedAt(now)
                .createdBy(performedBy)
                .build();

        BackgroundJobEntity saved = jobRepository.save(job);

        recordAudit("ENQUEUE_JOB", jobId, performedBy,
                "Enqueued background job " + request.getJobType() + " with status " + initialStatus);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BackgroundJobDto> getJobById(String jobId) {
        return jobRepository.findById(jobId).map(this::toDtoWithHistory);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BackgroundJobDto> getJobs(String jobType, String status, Long tenantId, String correlationId, Pageable pageable) {
        Page<BackgroundJobEntity> page;
        if (status != null && !status.isBlank()) {
            page = jobRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
        } else if (jobType != null && !jobType.isBlank()) {
            page = jobRepository.findByJobTypeOrderByCreatedAtDesc(jobType, pageable);
        } else if (tenantId != null) {
            page = jobRepository.findByTenantIdOrderByCreatedAtDesc(tenantId, pageable);
        } else {
            page = jobRepository.findAllByOrderByCreatedAtDesc(pageable);
        }
        return page.map(this::toDto);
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

    private String serializePayload(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            return "{}";
        }
    }

    private Map<String, Object> deserializePayload(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) return Collections.emptyMap();
        try {
            return objectMapper.readValue(payloadJson, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }

    private String computeSha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                String h = Integer.toHexString(0xff & b);
                if (h.length() == 1) hex.append('0');
                hex.append(h);
            }
            return hex.toString();
        } catch (Exception e) {
            return String.valueOf(input.hashCode());
        }
    }
}

