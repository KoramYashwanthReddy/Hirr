package com.hyrrapp.notification.automation;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationScheduledWorkflowManager {

    private final NotificationAutomationRuleRepository ruleRepository;
    private final NotificationAutomationExecutionRepository executionRepository;
    private final NotificationAutomationEngine automationEngine;

    @Transactional
    public AutomationExecutionResponse scheduleWorkflow(ScheduleWorkflowRequest request, Long callerTenantId) {
        if (request == null || request.getRuleId() == null || request.getScheduledTime() == null) {
            throw new IllegalArgumentException("ScheduleWorkflowRequest, ruleId, and scheduledTime are required");
        }

        NotificationAutomationRule rule = ruleRepository.findById(request.getRuleId())
                .orElseThrow(() -> new ResourceNotFoundException("NotificationAutomationRule", "id", request.getRuleId()));

        if (callerTenantId != null && rule.getTenantId() != null && !callerTenantId.equals(rule.getTenantId())) {
            throw new AccessDeniedException("Tenant isolation violation: cannot schedule execution for another company's rule");
        }

        ZoneId zone = ZoneId.of(request.getTimeZone() != null ? request.getTimeZone() : "UTC");
        ZonedDateTime scheduledZoned = request.getScheduledTime().atZone(zone);
        LocalDateTime normalizedUtc = scheduledZoned.withZoneSameInstant(ZoneId.of("UTC")).toLocalDateTime();

        String executionId = "sched-" + UUID.randomUUID();
        String idempotencyKey = "sched-" + rule.getRuleKey() + "-" + normalizedUtc;

        NotificationAutomationExecution execution = NotificationAutomationExecution.builder()
                .executionId(executionId)
                .ruleId(rule.getId())
                .ruleKey(rule.getRuleKey())
                .ruleVersion(rule.getVersion())
                .tenantId(rule.getTenantId())
                .triggerEventType(rule.getTriggerEventType() != null ? rule.getTriggerEventType() : "scheduled.trigger")
                .status(ExecutionStatus.PENDING)
                .scheduledTime(normalizedUtc)
                .correlationId(request.getCorrelationId())
                .idempotencyKey(idempotencyKey)
                .build();

        NotificationAutomationExecution saved = executionRepository.save(execution);
        log.info("Scheduled workflow execution [{}] for rule [{}] at {}", executionId, rule.getRuleKey(), normalizedUtc);
        return AutomationExecutionResponse.fromEntity(saved);
    }

    @Transactional
    public int processDueScheduledWorkflows() {
        LocalDateTime now = LocalDateTime.now(ZoneId.of("UTC"));
        List<NotificationAutomationExecution> dueExecutions = executionRepository.findPendingScheduledExecutions(
                now, PageRequest.of(0, 50));

        if (dueExecutions.isEmpty()) {
            return 0;
        }

        int processed = 0;
        for (NotificationAutomationExecution execution : dueExecutions) {
            try {
                automationEngine.processEvent(
                        execution.getTriggerEventType(),
                        execution.getExecutionId(),
                        execution.getTenantId(),
                        null,
                        null,
                        Collections.emptyMap(),
                        execution.getCorrelationId()
                );
                execution.setStatus(ExecutionStatus.COMPLETED);
                execution.setCompletedAt(LocalDateTime.now());
                executionRepository.save(execution);
                processed++;
            } catch (Exception ex) {
                log.error("Failed executing scheduled workflow [{}]: {}", execution.getExecutionId(), ex.getMessage(), ex);
                execution.setStatus(ExecutionStatus.FAILED);
                execution.setFailureReason(ex.getMessage());
                execution.setCompletedAt(LocalDateTime.now());
                executionRepository.save(execution);
            }
        }
        return processed;
    }

    @Transactional
    public void cancelScheduledWorkflow(String executionId, Long callerTenantId) {
        NotificationAutomationExecution execution = executionRepository.findByExecutionId(executionId)
                .orElseThrow(() -> new ResourceNotFoundException("NotificationAutomationExecution", "executionId", executionId));

        if (callerTenantId != null && execution.getTenantId() != null && !callerTenantId.equals(execution.getTenantId())) {
            throw new AccessDeniedException("Tenant isolation violation: cannot cancel execution for another tenant");
        }

        if (execution.getStatus() == ExecutionStatus.PENDING) {
            execution.setStatus(ExecutionStatus.CANCELLED);
            execution.setCompletedAt(LocalDateTime.now());
            executionRepository.save(execution);
            log.info("Cancelled pending scheduled workflow execution [{}]", executionId);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<AutomationExecutionResponse> listScheduledWorkflows(Long tenantId, ExecutionStatus status, Pageable pageable) {
        Page<NotificationAutomationExecution> page = executionRepository.findTenantSafe(tenantId, status, pageable);
        return PageResponse.of(page, AutomationExecutionResponse::fromEntity);
    }
}

