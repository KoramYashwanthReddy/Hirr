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
import com.hyrrapp.modules.automation.service.AutomationDeliveryClaimService;
import com.hyrrapp.modules.automation.service.WorkflowEmergencyControlService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class EventProcessorImpl implements EventProcessor {

    private final OutboxEventRepository outboxEventRepository;
    private final AutomationRuleRepository automationRuleRepository;
    private final AutomationExecutionRepository automationExecutionRepository;
    private final AutomationActionRegistry actionRegistry;
    private final ConditionEvaluator conditionEvaluator;
    private final AutomationProperties automationProperties;
    private final ObjectMapper objectMapper;
    private final AutomationDeliveryClaimService claimService;
    private final WorkflowEmergencyControlService emergencyControlService;

    public EventProcessorImpl(OutboxEventRepository outboxEventRepository, AutomationRuleRepository automationRuleRepository,
                              AutomationExecutionRepository automationExecutionRepository, AutomationActionRegistry actionRegistry,
                              ConditionEvaluator conditionEvaluator, AutomationProperties automationProperties, ObjectMapper objectMapper) {
        this(outboxEventRepository, automationRuleRepository, automationExecutionRepository, actionRegistry, conditionEvaluator, automationProperties, objectMapper, null, null);
    }

    public EventProcessorImpl(OutboxEventRepository outboxEventRepository, AutomationRuleRepository automationRuleRepository,
                              AutomationExecutionRepository automationExecutionRepository, AutomationActionRegistry actionRegistry,
                              ConditionEvaluator conditionEvaluator, AutomationProperties automationProperties, ObjectMapper objectMapper,
                              AutomationDeliveryClaimService claimService) {
        this(outboxEventRepository, automationRuleRepository, automationExecutionRepository, actionRegistry, conditionEvaluator, automationProperties, objectMapper, claimService, null);
    }

    @Autowired
    public EventProcessorImpl(OutboxEventRepository outboxEventRepository, AutomationRuleRepository automationRuleRepository,
                              AutomationExecutionRepository automationExecutionRepository, AutomationActionRegistry actionRegistry,
                              ConditionEvaluator conditionEvaluator, AutomationProperties automationProperties, ObjectMapper objectMapper,
                              @Autowired(required = false) AutomationDeliveryClaimService claimService,
                              @Autowired(required = false) WorkflowEmergencyControlService emergencyControlService) {
        this.outboxEventRepository = outboxEventRepository;
        this.automationRuleRepository = automationRuleRepository;
        this.automationExecutionRepository = automationExecutionRepository;
        this.actionRegistry = actionRegistry;
        this.conditionEvaluator = conditionEvaluator;
        this.automationProperties = automationProperties;
        this.objectMapper = objectMapper;
        this.claimService = claimService;
        this.emergencyControlService = emergencyControlService;
    }

    @Override
    public int processPendingEvents() {
        if (!automationProperties.isEnabled()) {
            return 0;
        }

        if (emergencyControlService != null && emergencyControlService.isGlobalKillSwitchActive()) {
            log.warn("Global automation kill switch is ACTIVE. Skipping pending event processing.");
            return 0;
        }

        if (claimService != null) return processPendingEventsReliably();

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
    public int processRetryableExecutions() {
        if (!automationProperties.isEnabled()) {
            return 0;
        }

        if (emergencyControlService != null && emergencyControlService.isGlobalKillSwitchActive()) {
            log.warn("Global automation kill switch is ACTIVE. Skipping retry processing.");
            return 0;
        }

        if (claimService != null) return processRetryableExecutionsReliably();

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
                if (rule != null && rule.isEnabled() && isActiveOwnedWorkflow(rule, event)) {
                    if (emergencyControlService != null && emergencyControlService.isActionTypeDisabled(rule.getActionType())) {
                        log.warn("ActionType '{}' is disabled by emergency control. Marking retrying execution BLOCKED.", rule.getActionType());
                        execution.setStatus(ExecutionStatus.BLOCKED);
                        execution.setFailureReason("Action type " + rule.getActionType() + " is disabled by emergency kill switch");
                        execution.setNextAttemptAt(null);
                        automationExecutionRepository.save(execution);
                        continue;
                    }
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
            if (!isRuleEligibleForEvent(rule, event, payload)) {
                continue;
            }
            boolean matches = conditionEvaluator.evaluate(rule.getConditions(), payload);
            if (!matches) {
                log.debug("Rule '{}' (ID: {}) condition evaluation failed for eventId: {}", rule.getName(), rule.getId(), event.getEventId());
                continue;
            }

            if (emergencyControlService != null && emergencyControlService.isActionTypeDisabled(rule.getActionType())) {
                log.warn("ActionType '{}' is disabled by emergency control. Marking execution BLOCKED.", rule.getActionType());
                AutomationExecution execution = automationExecutionRepository
                        .findByEventIdAndRuleIdAndActionType(event.getEventId(), rule.getId(), rule.getActionType())
                        .orElseGet(() -> {
                            Long compId = rule.getCompanyId();
                            if (compId == null && payload.get("companyId") != null) {
                                try { compId = Long.valueOf(payload.get("companyId").toString()); } catch (Exception ignored) {}
                            }
                            return AutomationExecution.builder()
                                    .eventId(event.getEventId())
                                    .ruleId(rule.getId())
                                    .companyId(compId)
                                    .actionType(rule.getActionType())
                                    .workflowVersion(rule.getWorkflowVersion())
                                    .userId(event.getUserId())
                                    .status(ExecutionStatus.BLOCKED)
                                    .attemptCount(0)
                                    .failureReason("Action type " + rule.getActionType() + " is disabled by emergency kill switch")
                                    .build();
                        });
                execution.setStatus(ExecutionStatus.BLOCKED);
                execution.setFailureReason("Action type " + rule.getActionType() + " is disabled by emergency kill switch");
                automationExecutionRepository.save(execution);
                continue;
            }

            AutomationExecution execution = automationExecutionRepository
                    .findByEventIdAndRuleIdAndActionType(event.getEventId(), rule.getId(), rule.getActionType())
                    .orElseGet(() -> {
                        Long compId = rule.getCompanyId();
                        if (compId == null && payload.get("companyId") != null) {
                            try { compId = Long.valueOf(payload.get("companyId").toString()); } catch (Exception ignored) {}
                        }
                        return AutomationExecution.builder()
                                .eventId(event.getEventId())
                                .ruleId(rule.getId())
                                .companyId(compId)
                                .actionType(rule.getActionType())
                                .workflowVersion(rule.getWorkflowVersion())
                                .userId(event.getUserId())
                                .status(ExecutionStatus.PENDING)
                                .attemptCount(0)
                                .build();
                    });

            if (execution.getStatus() == ExecutionStatus.SUCCESS || execution.getStatus() == ExecutionStatus.SKIPPED || execution.getStatus() == ExecutionStatus.CANCELLED || execution.getStatus() == ExecutionStatus.BLOCKED) {
                // Idempotent skip
                continue;
            }

            if (rule.getDelayMinutes() != null && rule.getDelayMinutes() > 0 && execution.getId() == null) {
                execution.setStatus(ExecutionStatus.RETRYING);
                execution.setNextAttemptAt(LocalDateTime.now().plusMinutes(rule.getDelayMinutes()));
                automationExecutionRepository.save(execution);
                log.info("Rule '{}' (ID: {}) scheduled for delayed execution in {} minutes", rule.getName(), rule.getId(), rule.getDelayMinutes());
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

    private boolean isRuleEligibleForEvent(AutomationRule rule, OutboxEvent event, Map<String, Object> payload) {
        if (!rule.isEnabled()) {
            return false;
        }
        if (rule.getStatus() != null && !"ACTIVE".equalsIgnoreCase(rule.getStatus())) {
            return false;
        }
        if (rule.getLifecycleStatus() != null && !rule.getLifecycleStatus().isExecutable()) {
            return false;
        }
        if (emergencyControlService != null && rule.getId() != null && emergencyControlService.isWorkflowPaused(rule.getId())) {
            log.warn("Workflow ID {} is paused by emergency kill switch. Skipping.", rule.getId());
            return false;
        }
        if (rule.getCompanyId() != null) {
            Object eventCompId = payload.get("companyId");
            if (eventCompId == null || !rule.getCompanyId().toString().equals(eventCompId.toString())) {
                return false;
            }
        } else if (rule.getOwnerUserId() != null && !rule.getOwnerUserId().equals(event.getUserId())) {
            return false;
        }
        return true;
    }

    private boolean isActiveOwnedWorkflow(AutomationRule rule, OutboxEvent event) {
        if (!rule.isEnabled()) return false;
        if (rule.getStatus() != null && !"ACTIVE".equalsIgnoreCase(rule.getStatus())) return false;
        if (rule.getLifecycleStatus() != null && !rule.getLifecycleStatus().isExecutable()) return false;
        if (emergencyControlService != null && rule.getId() != null && emergencyControlService.isWorkflowPaused(rule.getId())) return false;
        if (rule.getCompanyId() != null) return true;
        return rule.getOwnerUserId() == null || rule.getOwnerUserId().equals(event.getUserId());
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

    private int processPendingEventsReliably() {
        LocalDateTime now = LocalDateTime.now();
        claimService.recoverExpiredClaims(now);
        List<OutboxEvent> candidates = outboxEventRepository.findByStatusAndAvailableAtBeforeOrderByAvailableAtAsc(OutboxStatus.PENDING, now, PageRequest.of(0, automationProperties.getBatchSize()));
        int processed = 0;
        for (OutboxEvent event : candidates) {
            var claim = claimService.claimEvent(event.getEventId(), now);
            if (claim.isEmpty()) continue;
            boolean failed = processClaimedEvent(event);
            claimService.completeEvent(event.getEventId(), claim.get().token(), failed);
            processed++;
        }
        return processed;
    }

    private boolean processClaimedEvent(OutboxEvent event) {
        boolean failed = false;
        Map<String, Object> payload = parsePayload(event.getPayload());
        List<AutomationRule> rules = automationRuleRepository.findByEventTypeAndEnabledTrueOrderByPriorityAsc(event.getEventType());
        for (AutomationRule rule : rules) {
            if (!isRuleEligibleForEvent(rule, event, payload)) continue;
            if (!conditionEvaluator.evaluate(rule.getConditions(), payload)) continue;

            if (emergencyControlService != null && emergencyControlService.isActionTypeDisabled(rule.getActionType())) {
                log.warn("ActionType '{}' is disabled by emergency control. Marking claimed execution BLOCKED.", rule.getActionType());
                var claim = claimService.claimExecution(event, rule, LocalDateTime.now());
                if (claim.isPresent()) {
                    claimService.completeExecutionBlocked(claim.get().id(), claim.get().token(), "Action type " + rule.getActionType() + " is disabled by emergency kill switch");
                }
                continue;
            }

            var claim = claimService.claimExecution(event, rule, LocalDateTime.now());
            if (claim.isEmpty()) continue;
            boolean success = false;
            String failure = null;
            LocalDateTime nextAttempt = null;
            AutomationActionHandler handler = actionRegistry.getHandler(rule.getActionType());
            try {
                if (handler == null) throw new IllegalStateException("No handler found for actionType: " + rule.getActionType());
                handler.execute(event, rule, claim.get().execution(), payload);
                success = true;
            } catch (Exception ex) {
                failure = ex.getMessage();
                int attempts = claim.get().execution().getAttemptCount();
                if (attempts < automationProperties.getMaxAttempts()) {
                    long delay = Math.min((long) (automationProperties.getRetryDelaySeconds() * Math.pow(2, attempts - 1)), automationProperties.getMaxRetryDelaySeconds());
                    nextAttempt = LocalDateTime.now().plusSeconds(delay);
                }
                failed = true;
                log.error("Action '{}' failed for eventId {}: {}", rule.getActionType(), event.getEventId(), ex.getMessage());
            }
            if (!claimService.completeExecution(claim.get().id(), claim.get().token(), success, failure, nextAttempt)) failed = true;
        }
        return failed;
    }

    private int processRetryableExecutionsReliably() {
        LocalDateTime now = LocalDateTime.now();
        claimService.recoverExpiredClaims(now);
        List<AutomationExecution> retryable = automationExecutionRepository.findByStatusAndNextAttemptAtBeforeOrderByNextAttemptAtAsc(ExecutionStatus.RETRYING, now, PageRequest.of(0, automationProperties.getBatchSize()));
        int retried = 0;
        for (AutomationExecution existing : retryable) {
            OutboxEvent event = outboxEventRepository.findByEventId(existing.getEventId()).orElse(null);
            AutomationRule rule = event == null ? null : automationRuleRepository.findById(existing.getRuleId()).orElse(null);
            if (event == null || rule == null || !rule.isEnabled() || !isActiveOwnedWorkflow(rule, event)) continue;

            if (emergencyControlService != null && emergencyControlService.isActionTypeDisabled(rule.getActionType())) {
                existing.setStatus(ExecutionStatus.BLOCKED);
                existing.setFailureReason("Action type " + rule.getActionType() + " is disabled by emergency kill switch");
                existing.setNextAttemptAt(null);
                automationExecutionRepository.save(existing);
                continue;
            }

            var claim = claimService.claimExecution(event, rule, now);
            if (claim.isEmpty()) continue;
            boolean success = false; String failure = null; LocalDateTime nextAttempt = null;
            try {
                AutomationActionHandler handler = actionRegistry.getHandler(rule.getActionType());
                if (handler == null) throw new IllegalStateException("No handler found for actionType: " + rule.getActionType());
                handler.execute(event, rule, claim.get().execution(), parsePayload(event.getPayload()));
                success = true;
            }
            catch (Exception ex) {
                failure = ex.getMessage();
                int attempts = claim.get().execution().getAttemptCount();
                if (attempts < automationProperties.getMaxAttempts()) {
                    long delay = Math.min((long) (automationProperties.getRetryDelaySeconds() * Math.pow(2, attempts - 1)), automationProperties.getMaxRetryDelaySeconds());
                    nextAttempt = LocalDateTime.now().plusSeconds(delay);
                }
            }
            claimService.completeExecution(claim.get().id(), claim.get().token(), success, failure, nextAttempt);
            retried++;
        }
        return retried;
    }
}
