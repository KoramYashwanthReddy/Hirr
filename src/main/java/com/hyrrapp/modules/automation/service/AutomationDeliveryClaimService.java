package com.hyrrapp.modules.automation.service;

import com.hyrrapp.modules.automation.config.AutomationProperties;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ActionType;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AutomationDeliveryClaimService {
    private final OutboxEventRepository outboxRepository;
    private final AutomationExecutionRepository executionRepository;
    private final AutomationProperties properties;

    @Transactional
    public Optional<OutboxClaim> claimEvent(String eventId, LocalDateTime now) {
        OutboxEvent event = outboxRepository.findWithLockByEventId(eventId).orElse(null);
        if (event == null) return Optional.empty();
        if (event.getStatus() == OutboxStatus.PROCESSED || event.getStatus() == OutboxStatus.FAILED) return Optional.empty();
        if (event.getClaimUntil() != null && event.getClaimUntil().isAfter(now)) return Optional.empty();
        String token = UUID.randomUUID().toString();
        event.setStatus(OutboxStatus.PROCESSING);
        event.setClaimToken(token);
        event.setClaimUntil(now.plusSeconds(properties.getClaimLeaseSeconds()));
        event.setLastAttemptAt(now);
        event.setAttemptCount(event.getAttemptCount() + 1);
        outboxRepository.save(event);
        return Optional.of(new OutboxClaim(eventId, token));
    }

    @Transactional
    public Optional<ExecutionClaim> claimExecution(OutboxEvent event, AutomationRule rule, LocalDateTime now) {
        Optional<AutomationExecution> existing = executionRepository.findWithLockByEventIdAndRuleIdAndActionType(event.getEventId(), rule.getId(), rule.getActionType());
        AutomationExecution execution = existing.orElseGet(() -> AutomationExecution.builder()
                .eventId(event.getEventId()).ruleId(rule.getId()).companyId(rule.getCompanyId()).actionType(rule.getActionType()).userId(event.getUserId())
                .workflowVersion(rule.getWorkflowVersion()).status(ExecutionStatus.PENDING).attemptCount(0).build());
        if (execution.getStatus() == ExecutionStatus.SUCCESS || execution.getStatus() == ExecutionStatus.SKIPPED || execution.getStatus() == ExecutionStatus.FAILED) return Optional.empty();
        if (execution.getClaimUntil() != null && execution.getClaimUntil().isAfter(now)) return Optional.empty();
        if (execution.getNextAttemptAt() != null && execution.getNextAttemptAt().isAfter(now)) return Optional.empty();
        if (execution.getAttemptCount() >= properties.getMaxAttempts()) { execution.setStatus(ExecutionStatus.FAILED); execution.setClaimToken(null); execution.setClaimUntil(null); executionRepository.save(execution); return Optional.empty(); }
        String token = UUID.randomUUID().toString();
        execution.setStatus(ExecutionStatus.RUNNING);
        execution.setClaimToken(token);
        execution.setClaimUntil(now.plusSeconds(properties.getClaimLeaseSeconds()));
        execution.setStartedAt(now);
        execution.setAttemptCount(execution.getAttemptCount() + 1);
        executionRepository.save(execution);
        return Optional.of(new ExecutionClaim(execution.getId(), token, execution));
    }

    @Transactional
    public boolean completeExecution(Long id, String token, boolean success, String failureReason, LocalDateTime nextAttemptAt) {
        AutomationExecution execution = executionRepository.findByIdAndClaimToken(id, token).orElse(null);
        if (execution == null) return false;
        execution.setClaimToken(null); execution.setClaimUntil(null);
        if (success) { execution.setStatus(ExecutionStatus.SUCCESS); execution.setCompletedAt(LocalDateTime.now()); execution.setFailureReason(null); execution.setNextAttemptAt(null); }
        else { execution.setStatus(nextAttemptAt == null ? ExecutionStatus.FAILED : ExecutionStatus.RETRYING); execution.setFailureReason(failureReason == null ? "Action failed" : failureReason.substring(0, Math.min(1000, failureReason.length()))); execution.setNextAttemptAt(nextAttemptAt); }
        executionRepository.save(execution); return true;
    }

    @Transactional
    public boolean completeExecutionBlocked(Long id, String token, String reason) {
        AutomationExecution execution = executionRepository.findByIdAndClaimToken(id, token).orElse(null);
        if (execution == null) return false;
        execution.setClaimToken(null);
        execution.setClaimUntil(null);
        execution.setStatus(ExecutionStatus.BLOCKED);
        execution.setFailureReason(reason != null ? reason.substring(0, Math.min(1000, reason.length())) : "Action disabled");
        execution.setNextAttemptAt(null);
        executionRepository.save(execution);
        return true;
    }

    @Transactional
    public boolean completeEvent(String eventId, String token, boolean failed) {
        OutboxEvent event = outboxRepository.findByEventIdAndClaimToken(eventId, token).orElse(null);
        if (event == null) return false;
        event.setClaimToken(null); event.setClaimUntil(null);
        event.setStatus(failed ? OutboxStatus.FAILED : OutboxStatus.PROCESSED);
        event.setProcessedAt(failed ? null : LocalDateTime.now());
        event.setFailureReason(failed ? "One or more automation actions failed or scheduled for retry" : null);
        outboxRepository.save(event); return true;
    }

    @Transactional
    public void recoverExpiredClaims(LocalDateTime now) {
        for (AutomationExecution execution : executionRepository.findByStatusAndClaimUntilBefore(ExecutionStatus.RUNNING, now)) {
            execution.setClaimToken(null); execution.setClaimUntil(null);
            execution.setStatus(execution.getAttemptCount() >= properties.getMaxAttempts() ? ExecutionStatus.FAILED : ExecutionStatus.RETRYING);
            if (execution.getStatus() == ExecutionStatus.RETRYING) execution.setNextAttemptAt(now);
            executionRepository.save(execution);
        }
        for (OutboxEvent event : outboxRepository.findByStatusAndClaimUntilBefore(OutboxStatus.PROCESSING, now)) {
            event.setClaimToken(null); event.setClaimUntil(null); event.setStatus(OutboxStatus.PENDING); event.setAvailableAt(now); outboxRepository.save(event);
        }
    }

    public record OutboxClaim(String eventId, String token) {}
    public record ExecutionClaim(Long id, String token, AutomationExecution execution) {}
}
