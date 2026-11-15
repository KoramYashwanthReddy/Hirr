package com.hyrrapp.modules.support.monitoring.adapter;

import com.hyrrapp.modules.support.job.dto.BackgroundJobDto;
import com.hyrrapp.modules.support.job.dto.RequeueJobRequest;
import com.hyrrapp.modules.support.job.entity.BackgroundJobEntity;
import com.hyrrapp.modules.support.job.repository.BackgroundJobRepository;
import com.hyrrapp.modules.support.job.service.BackgroundJobRecoveryService;
import com.hyrrapp.modules.support.monitoring.dto.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class BackgroundJobSourceAdapter implements AutomationSourceAdapter {

    private final BackgroundJobRepository jobRepository;
    private final BackgroundJobRecoveryService recoveryService;

    @Override
    public AutomationSource getSource() {
        return AutomationSource.BACKGROUND_JOB;
    }

    @Override
    public List<UnifiedExecutionDto> findExecutions(MonitoringQueryFilter filter) {
        int limit = filter.getSize() != null ? filter.getSize() : 50;
        List<BackgroundJobEntity> list;

        if (filter.getCorrelationId() != null && !filter.getCorrelationId().isBlank()) {
            list = jobRepository.findByCorrelationIdOrderByCreatedAtDesc(filter.getCorrelationId(), PageRequest.of(0, limit)).getContent();
        } else if (filter.getTenantId() != null) {
            list = jobRepository.findByTenantIdOrderByCreatedAtDesc(filter.getTenantId(), PageRequest.of(0, limit)).getContent();
        } else {
            list = jobRepository.findAll(PageRequest.of(0, limit)).getContent();
        }

        return list.stream()
                .filter(e -> matchesFilter(e, filter))
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<UnifiedExecutionDto> findExecutionById(String recordId) {
        return jobRepository.findById(recordId).map(this::toDto);
    }

    @Override
    public List<ExecutionTimelineEventDto> getTimelineEvents(String correlationId, String sourceRecordId) {
        List<ExecutionTimelineEventDto> events = new ArrayList<>();
        Optional<BackgroundJobEntity> entityOpt = Optional.empty();

        if (sourceRecordId != null && !sourceRecordId.isBlank()) {
            entityOpt = jobRepository.findById(sourceRecordId);
        } else if (correlationId != null && !correlationId.isBlank()) {
            List<BackgroundJobEntity> list = jobRepository.findByCorrelationIdOrderByCreatedAtDesc(correlationId, PageRequest.of(0, 1)).getContent();
            if (!list.isEmpty()) entityOpt = Optional.of(list.get(0));
        }

        if (entityOpt.isPresent()) {
            BackgroundJobEntity j = entityOpt.get();
            events.add(ExecutionTimelineEventDto.builder()
                    .timestamp(j.getCreatedAt())
                    .eventCategory("JOB_LIFECYCLE")
                    .sourceModule("BACKGROUND_JOB")
                    .sourceRecordReference(j.getJobId())
                    .outcome("ENQUEUED")
                    .safeSummary("Enqueued background job type " + j.getJobType() + " (priority=" + j.getPriority() + ")")
                    .correlationId(j.getCorrelationId())
                    .build());

            if (j.getStartedAt() != null) {
                events.add(ExecutionTimelineEventDto.builder()
                        .timestamp(j.getStartedAt())
                        .eventCategory("JOB_LIFECYCLE")
                        .sourceModule("BACKGROUND_JOB")
                        .sourceRecordReference(j.getJobId())
                        .outcome("PROCESSING")
                        .safeSummary("Job execution claimed by worker " + (j.getWorkerId() != null ? j.getWorkerId() : "cluster-node"))
                        .correlationId(j.getCorrelationId())
                        .build());
            }

            if (j.getCompletedAt() != null || j.getTerminalFailureAt() != null) {
                Instant completedTs = j.getCompletedAt() != null ? j.getCompletedAt() : j.getTerminalFailureAt();
                events.add(ExecutionTimelineEventDto.builder()
                        .timestamp(completedTs)
                        .eventCategory("JOB_LIFECYCLE")
                        .sourceModule("BACKGROUND_JOB")
                        .sourceRecordReference(j.getJobId())
                        .outcome(j.getStatus())
                        .safeSummary("Job finalized with status " + j.getStatus() + (j.getSafeErrorSummary() != null ? ": " + j.getSafeErrorSummary() : ""))
                        .correlationId(j.getCorrelationId())
                        .build());
            }
        }
        return events;
    }

    @Override
    public boolean supportsRecovery() {
        return true;
    }

    @Override
    public RecoveryResultDto executeRecovery(RecoveryRequestDto request, String performedBy) {
        try {
            RequeueJobRequest req = RequeueJobRequest.builder()
                    .reason(request.getReason() != null ? request.getReason() : "Delegated recovery from Module 95 investigation")
                    .build();

            BackgroundJobDto recovered = recoveryService.requeueDeadLetterJob(request.getSourceRecordId(), req, performedBy);

            return RecoveryResultDto.builder()
                    .success(true)
                    .sourceModule(getSource().name())
                    .sourceRecordId(recovered.getJobId())
                    .recoveryAction(request.getRecoveryAction())
                    .outcomeStatus(recovered.getStatus())
                    .message("Successfully requeued background job " + recovered.getJobId() + " via Module 93")
                    .executedAt(Instant.now())
                    .correlationId(recovered.getCorrelationId())
                    .build();
        } catch (Exception ex) {
            log.error("Failed to execute delegated recovery on job {}: {}", request.getSourceRecordId(), ex.getMessage());
            return RecoveryResultDto.builder()
                    .success(false)
                    .sourceModule(getSource().name())
                    .sourceRecordId(request.getSourceRecordId())
                    .recoveryAction(request.getRecoveryAction())
                    .outcomeStatus("FAILED")
                    .message("Recovery delegation failed: " + ex.getMessage())
                    .executedAt(Instant.now())
                    .build();
        }
    }

    private boolean matchesFilter(BackgroundJobEntity entity, MonitoringQueryFilter filter) {
        if (filter.getStatus() != null && !filter.getStatus().isBlank()) {
            NormalizedExecutionStatus norm = normalizeStatus(entity.getStatus());
            if (!norm.name().equalsIgnoreCase(filter.getStatus()) && !entity.getStatus().equalsIgnoreCase(filter.getStatus())) {
                return false;
            }
        }
        if (filter.getFailureCategory() != null && !filter.getFailureCategory().isBlank()) {
            if (entity.getLastErrorCategory() == null || !entity.getLastErrorCategory().equalsIgnoreCase(filter.getFailureCategory())) {
                return false;
            }
        }
        if (filter.getTenantId() != null) {
            if (entity.getTenantId() == null || !entity.getTenantId().equals(filter.getTenantId())) {
                return false;
            }
        }
        return true;
    }

    private UnifiedExecutionDto toDto(BackgroundJobEntity j) {
        NormalizedExecutionStatus norm = normalizeStatus(j.getStatus());
        Long duration = null;
        if (j.getStartedAt() != null && j.getCompletedAt() != null) {
            duration = j.getCompletedAt().toEpochMilli() - j.getStartedAt().toEpochMilli();
        }

        boolean canRecover = "DEAD_LETTERED".equalsIgnoreCase(j.getStatus()) || "FAILED".equalsIgnoreCase(j.getStatus());

        return UnifiedExecutionDto.builder()
                .sourceModule(getSource().name())
                .sourceRecordId(j.getJobId())
                .executionType(j.getJobType())
                .normalizedStatus(norm.name())
                .canonicalStatus(j.getStatus())
                .startTime(j.getStartedAt() != null ? j.getStartedAt() : j.getCreatedAt())
                .completionTime(j.getCompletedAt())
                .durationMs(duration)
                .attemptCount(j.getAttemptCount())
                .maxAttempts(j.getMaxAttempts())
                .failureCategory(j.getLastErrorCategory() != null ? j.getLastErrorCategory() : "NONE")
                .safeErrorSummary(j.getSafeErrorSummary())
                .correlationId(j.getCorrelationId())
                .targetEntityReference(j.getSourceEntityId())
                .tenantId(j.getTenantId())
                .recoverySupported(canRecover)
                .availableRecoveryAction(canRecover ? "REQUEUE_JOB" : "NONE")
                .build();
    }

    private NormalizedExecutionStatus normalizeStatus(String status) {
        if (status == null) return NormalizedExecutionStatus.UNKNOWN;
        switch (status.toUpperCase()) {
            case "QUEUED":
            case "SCHEDULED":
                return NormalizedExecutionStatus.PENDING;
            case "PROCESSING":
                return NormalizedExecutionStatus.RUNNING;
            case "RETRY_WAIT":
                return NormalizedExecutionStatus.RETRYING;
            case "SUCCEEDED":
                return NormalizedExecutionStatus.SUCCEEDED;
            case "DEAD_LETTERED":
                return NormalizedExecutionStatus.DEAD_LETTERED;
            case "FAILED":
                return NormalizedExecutionStatus.FAILED;
            case "CANCELLED":
                return NormalizedExecutionStatus.CANCELLED;
            default:
                return NormalizedExecutionStatus.UNKNOWN;
        }
    }
}

