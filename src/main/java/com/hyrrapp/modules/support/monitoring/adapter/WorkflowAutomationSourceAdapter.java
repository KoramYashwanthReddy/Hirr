package com.hyrrapp.modules.support.monitoring.adapter;

import com.hyrrapp.modules.support.automation.entity.AutomationExecutionEntity;
import com.hyrrapp.modules.support.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.support.monitoring.dto.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class WorkflowAutomationSourceAdapter implements AutomationSourceAdapter {

    private final AutomationExecutionRepository executionRepository;

    @Override
    public AutomationSource getSource() {
        return AutomationSource.WORKFLOW_AUTOMATION;
    }

    @Override
    public List<UnifiedExecutionDto> findExecutions(MonitoringQueryFilter filter) {
        int limit = filter.getSize() != null ? filter.getSize() : 50;
        List<AutomationExecutionEntity> list;

        if (filter.getCorrelationId() != null && !filter.getCorrelationId().isBlank()) {
            list = executionRepository.findByCorrelationId(filter.getCorrelationId());
        } else {
            list = executionRepository.findAll(PageRequest.of(0, limit)).getContent();
        }

        return list.stream()
                .filter(e -> matchesFilter(e, filter))
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<UnifiedExecutionDto> findExecutionById(String recordId) {
        return executionRepository.findByExecutionId(recordId).map(this::toDto);
    }

    @Override
    public List<ExecutionTimelineEventDto> getTimelineEvents(String correlationId, String sourceRecordId) {
        List<ExecutionTimelineEventDto> events = new ArrayList<>();
        Optional<AutomationExecutionEntity> entityOpt = Optional.empty();

        if (sourceRecordId != null && !sourceRecordId.isBlank()) {
            entityOpt = executionRepository.findByExecutionId(sourceRecordId);
        } else if (correlationId != null && !correlationId.isBlank()) {
            List<AutomationExecutionEntity> list = executionRepository.findByCorrelationId(correlationId);
            if (!list.isEmpty()) entityOpt = Optional.of(list.get(0));
        }

        if (entityOpt.isPresent()) {
            AutomationExecutionEntity e = entityOpt.get();
            Instant ts = e.getStartTime() != null ? e.getStartTime().toInstant(ZoneOffset.UTC) : Instant.now();
            events.add(ExecutionTimelineEventDto.builder()
                    .timestamp(ts)
                    .eventCategory("WORKFLOW_EVALUATION")
                    .sourceModule("WORKFLOW_AUTOMATION")
                    .sourceRecordReference(e.getExecutionId())
                    .outcome(normalizeStatus(e.getOverallOutcome()).name())
                    .safeSummary("Evaluated rule " + (e.getRule() != null ? e.getRule().getRuleKey() : "AUT") + " for " + e.getTargetEntityReference())
                    .correlationId(e.getCorrelationId())
                    .build());
        }
        return events;
    }

    @Override
    public boolean supportsRecovery() {
        return false;
    }

    @Override
    public RecoveryResultDto executeRecovery(RecoveryRequestDto request, String performedBy) {
        return RecoveryResultDto.builder()
                .success(false)
                .sourceModule(getSource().name())
                .sourceRecordId(request.getSourceRecordId())
                .recoveryAction(request.getRecoveryAction())
                .outcomeStatus("UNSUPPORTED")
                .message("Automated recovery is not supported directly on historical workflow evaluation records")
                .executedAt(Instant.now())
                .build();
    }

    private boolean matchesFilter(AutomationExecutionEntity entity, MonitoringQueryFilter filter) {
        if (filter.getStatus() != null && !filter.getStatus().isBlank()) {
            NormalizedExecutionStatus norm = normalizeStatus(entity.getOverallOutcome());
            if (!norm.name().equalsIgnoreCase(filter.getStatus()) && !entity.getOverallOutcome().equalsIgnoreCase(filter.getStatus())) {
                return false;
            }
        }
        if (filter.getFailureCategory() != null && !filter.getFailureCategory().isBlank()) {
            if (entity.getFailureCategory() == null || !entity.getFailureCategory().equalsIgnoreCase(filter.getFailureCategory())) {
                return false;
            }
        }
        if (filter.getTenantId() != null) {
            try {
                if (entity.getCompanyId() == null || Long.parseLong(entity.getCompanyId()) != filter.getTenantId()) {
                    return false;
                }
            } catch (NumberFormatException ignored) {
                return false;
            }
        }
        return true;
    }

    private UnifiedExecutionDto toDto(AutomationExecutionEntity e) {
        NormalizedExecutionStatus norm = normalizeStatus(e.getOverallOutcome());
        Long tenantId = null;
        try {
            if (e.getCompanyId() != null) tenantId = Long.parseLong(e.getCompanyId());
        } catch (NumberFormatException ignored) {}

        Instant start = e.getStartTime() != null ? e.getStartTime().toInstant(ZoneOffset.UTC) : null;
        Instant end = e.getCompletionTime() != null ? e.getCompletionTime().toInstant(ZoneOffset.UTC) : null;

        return UnifiedExecutionDto.builder()
                .sourceModule(getSource().name())
                .sourceRecordId(e.getExecutionId())
                .executionType("WORKFLOW_RULE_" + (e.getRule() != null ? e.getRule().getRuleKey() : "AUTOMATION"))
                .normalizedStatus(norm.name())
                .canonicalStatus(e.getOverallOutcome())
                .startTime(start)
                .completionTime(end)
                .durationMs(e.getDurationMs())
                .attemptCount(1)
                .maxAttempts(1)
                .failureCategory(e.getFailureCategory() != null ? e.getFailureCategory() : "NONE")
                .safeErrorSummary(e.getFailureSummary())
                .correlationId(e.getCorrelationId())
                .targetEntityReference(e.getTargetEntityReference())
                .tenantId(tenantId)
                .recoverySupported(false)
                .availableRecoveryAction("NONE")
                .build();
    }

    private NormalizedExecutionStatus normalizeStatus(String outcome) {
        if (outcome == null) return NormalizedExecutionStatus.UNKNOWN;
        switch (outcome.toUpperCase()) {
            case "COMPLETED":
            case "DRY_RUN_COMPLETED":
                return NormalizedExecutionStatus.SUCCEEDED;
            case "FAILED":
            case "COMPLETED_WITH_ERRORS":
            case "EVALUATION_FAILED":
                return NormalizedExecutionStatus.FAILED;
            case "SKIPPED":
            case "NOT_MATCHED":
                return NormalizedExecutionStatus.CANCELLED;
            case "IN_PROGRESS":
                return NormalizedExecutionStatus.RUNNING;
            default:
                return NormalizedExecutionStatus.UNKNOWN;
        }
    }
}

