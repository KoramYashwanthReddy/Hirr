package com.hyrrapp.modules.automation.engine.impl;

import com.hyrrapp.modules.automation.action.AutomationActionHandler;
import com.hyrrapp.modules.automation.action.AutomationActionRegistry;
import com.hyrrapp.modules.automation.config.AutomationProperties;
import com.hyrrapp.modules.automation.engine.ConditionEvaluator;
import com.hyrrapp.modules.automation.engine.EventProcessor;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.automation.repository.OutboxEventRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class EventProcessorImpl implements EventProcessor {

    private final OutboxEventRepository outboxEventRepository;
    private final AutomationRuleRepository automationRuleRepository;
    private final AutomationExecutionRepository automationExecutionRepository;
    private final AutomationActionRegistry actionRegistry;
    private final ConditionEvaluator conditionEvaluator;
    private final AutomationProperties automationProperties;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public int processPendingEvents() {
        if (!automationProperties.isEnabled()) {
            return 0;
        }

        List<OutboxEvent> pendingEvents = outboxEventRepository.findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(
                OutboxStatus.PENDING,
                LocalDateTime.now(),
                PageRequest.of(0, automationProperties.getBatchSize())
        );

        if (pendingEvents.isEmpty()) {
            return 0;
        }

        int processedCount = 0;
        for (OutboxEvent event : pendingEvents) {
            processSingleEvent(event);
            processedCount++;
        }

        return processedCount;
    }

    @Override
    @Transactional
    public int processRetryableExecutions() {
        if (!automationProperties.isEnabled()) {
            return 0;
        }

        List<AutomationExecution> retryableList = automationExecutionRepository
                .findByStatusAndNextAttemptAtBeforeOrderByNextAttemptAtAsc(
                        ExecutionStatus.RETRYING,
                        LocalDateTime.now(),
                        PageRequest.of(0, automationProperties.getBatchSize())
                );

        int retryCount = 0;
        for (AutomationExecution execution : retryableList) {
            OutboxEvent event = outboxEventRepository.findByEventId(execution.getEventId()).orElse(null);
            if (event != null) {
                AutomationRule rule = automationRuleRepository.findById(execution.getRuleId()).orElse(null);
                if (rule != null && rule.isEnabled()) {
                    executeAction(event, rule, execution, parsePayload(event.getPayload()));
                    retryCount++;
                }
            }
        }
        return retryCount;
    }

    private void processSingleEvent(OutboxEvent event) {
        event.setStatus(OutboxStatus.PROCESSING);
        event.setLastAttemptAt(LocalDateTime.now());
        event.setAttemptCount(event.getAttemptCount() + 1);
        outboxEventRepository.save(event);

        Map<String, Object> payload = parsePayload(event.getPayload());
        List<AutomationRule> rules = automationRuleRepository.findByEventTypeAndEnabledTrueOrderByPriorityAsc(event.getEventType());

        boolean hasFailures = false;

        for (AutomationRule rule : rules) {
            boolean matches = conditionEvaluator.evaluate(rule.getConditions(), payload);
            if (!matches) {
                log.debug("Rule '{}' (ID: {}) condition evaluation failed for eventId: {}", rule.getName(), rule.getId(), event.getEventId());
                continue;
            }

            AutomationExecution execution = automationExecutionRepository
                    .findByEventIdAndRuleIdAndActionType(event.getEventId(), rule.getId(), rule.getActionType())
                    .orElseGet(() -> AutomationExecution.builder()
                            .eventId(event.getEventId())
                            .ruleId(rule.getId())
                            .actionType(rule.getActionType())
                            .userId(event.getUserId())
                            .status(ExecutionStatus.PENDING)
                            .attemptCount(0)
                            .build());

            if (execution.getStatus() == ExecutionStatus.SUCCESS || execution.getStatus() == ExecutionStatus.SKIPPED) {
                // Idempotent skip
                continue;
            }

            boolean success = executeAction(event, rule, execution, payload);
            if (!success) {
                hasFailures = true;
            }
        }

        if (hasFailures) {
            event.setStatus(OutboxStatus.FAILED);
            event.setFailureReason("One or more automation actions failed or scheduled for retry");
        } else {
            event.setStatus(OutboxStatus.PROCESSED);
            event.setProcessedAt(LocalDateTime.now());
            event.setFailureReason(null);
        }

        outboxEventRepository.save(event);
    }

    private boolean executeAction(OutboxEvent event, AutomationRule rule, AutomationExecution execution, Map<String, Object> payload) {
        AutomationActionHandler handler = actionRegistry.getHandler(rule.getActionType());
        if (handler == null) {
            execution.setStatus(ExecutionStatus.FAILED);
            execution.setFailureReason("No handler found for actionType: " + rule.getActionType());
            automationExecutionRepository.save(execution);
            return false;
        }

        execution.setStatus(ExecutionStatus.RUNNING);
        execution.setStartedAt(LocalDateTime.now());
        execution.setAttemptCount(execution.getAttemptCount() + 1);
        automationExecutionRepository.save(execution);

        try {
            handler.execute(event, rule, execution, payload);
            execution.setStatus(ExecutionStatus.SUCCESS);
            execution.setCompletedAt(LocalDateTime.now());
            execution.setFailureReason(null);
            execution.setNextAttemptAt(null);
            automationExecutionRepository.save(execution);
            return true;
        } catch (Exception ex) {
            log.error("Action '{}' failed for eventId: {}: {}", rule.getActionType(), event.getEventId(), ex.getMessage());
            int maxAttempts = automationProperties.getMaxAttempts();
            if (execution.getAttemptCount() < maxAttempts) {
                execution.setStatus(ExecutionStatus.RETRYING);
                long delaySeconds = (long) (automationProperties.getRetryDelaySeconds() * Math.pow(2, execution.getAttemptCount() - 1));
                delaySeconds = Math.min(delaySeconds, automationProperties.getMaxRetryDelaySeconds());
                execution.setNextAttemptAt(LocalDateTime.now().plusSeconds(delaySeconds));
            } else {
                execution.setStatus(ExecutionStatus.FAILED);
                execution.setNextAttemptAt(null);
            }
            execution.setFailureReason(ex.getMessage());
            automationExecutionRepository.save(execution);
            return false;
        }
    }

    private Map<String, Object> parsePayload(String payloadJson) {
        if (payloadJson == null || payloadJson.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(payloadJson, new TypeReference<>() {});
        } catch (Exception ex) {
            log.warn("Failed to parse event payload JSON: {}", ex.getMessage());
            return Collections.emptyMap();
        }
    }
}
