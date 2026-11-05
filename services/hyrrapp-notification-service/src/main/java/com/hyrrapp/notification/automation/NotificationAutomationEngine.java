package com.hyrrapp.notification.automation;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.notification.dto.CreateNotificationCommand;
import com.hyrrapp.notification.dto.ScheduleJobRequest;
import com.hyrrapp.notification.entity.NotificationChannel;
import com.hyrrapp.notification.entity.NotificationPriority;
import com.hyrrapp.notification.entity.NotificationType;
import com.hyrrapp.notification.entity.ScheduledJobType;
import com.hyrrapp.notification.service.BackgroundJobSchedulerService;
import com.hyrrapp.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Module 33: Core Notification Automation Engine.
 * Evaluates inbound events against active rules and executes approved actions idempotently.
 */
@Slf4j
@Service
public class NotificationAutomationEngine {

    private final NotificationAutomationRuleRepository ruleRepository;
    private final NotificationAutomationExecutionRepository executionRepository;
    private final AutomationConditionEvaluator conditionEvaluator;
    private final NotificationService notificationService;
    private final ObjectProvider<BackgroundJobSchedulerService> schedulerServiceProvider;
    private final ObjectProvider<com.hyrrapp.notification.observability.NotificationObservabilityMetrics> metricsProvider;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired
    public NotificationAutomationEngine(
            NotificationAutomationRuleRepository ruleRepository,
            NotificationAutomationExecutionRepository executionRepository,
            AutomationConditionEvaluator conditionEvaluator,
            NotificationService notificationService,
            ObjectProvider<BackgroundJobSchedulerService> schedulerServiceProvider,
            ObjectProvider<com.hyrrapp.notification.observability.NotificationObservabilityMetrics> metricsProvider,
            ObjectMapper objectMapper) {
        this.ruleRepository = ruleRepository;
        this.executionRepository = executionRepository;
        this.conditionEvaluator = conditionEvaluator;
        this.notificationService = notificationService;
        this.schedulerServiceProvider = schedulerServiceProvider;
        this.metricsProvider = metricsProvider;
        this.objectMapper = objectMapper;
    }

    public NotificationAutomationEngine(
            NotificationAutomationRuleRepository ruleRepository,
            NotificationAutomationExecutionRepository executionRepository,
            AutomationConditionEvaluator conditionEvaluator,
            NotificationService notificationService,
            ObjectProvider<BackgroundJobSchedulerService> schedulerServiceProvider,
            ObjectMapper objectMapper) {
        this(ruleRepository, executionRepository, conditionEvaluator, notificationService, schedulerServiceProvider, null, objectMapper);
    }

    @Transactional
    public List<NotificationAutomationExecution> processEvent(
            String eventType,
            String eventId,
            Long tenantId,
            Long userId,
            String userEmail,
            Map<String, Object> payload,
            String correlationId
    ) {
        if (eventType == null || eventType.isBlank()) {
            return Collections.emptyList();
        }

        List<NotificationAutomationRule> matchingRules = ruleRepository.findActiveRulesForEvent(eventType, tenantId);
        if (matchingRules.isEmpty()) {
            return Collections.emptyList();
        }

        List<NotificationAutomationExecution> executions = new ArrayList<>();
        Map<String, Object> effectivePayload = new HashMap<>(payload != null ? payload : Collections.emptyMap());
        if (userId != null && !effectivePayload.containsKey("userId")) effectivePayload.put("userId", userId);
        if (userEmail != null && !effectivePayload.containsKey("userEmail")) effectivePayload.put("userEmail", userEmail);
        if (tenantId != null && !effectivePayload.containsKey("tenantId")) effectivePayload.put("tenantId", tenantId);

        for (NotificationAutomationRule rule : matchingRules) {
            String idempotencyKey = "exec-" + rule.getRuleKey() + "-v" + rule.getVersion() + "-" + (eventId != null ? eventId : UUID.randomUUID());

            // Deduplication guard
            if (executionRepository.findByIdempotencyKey(idempotencyKey).isPresent()) {
                log.info("Automation rule [{}] already executed for event [{}]; skipping duplicate", rule.getRuleKey(), eventId);
                continue;
            }

            List<AutomationCondition> conditions = parseConditions(rule.getConditionsJson());
            boolean matches = conditionEvaluator.evaluate(conditions, effectivePayload);

            NotificationAutomationExecution execution = NotificationAutomationExecution.builder()
                    .executionId("exec-" + UUID.randomUUID())
                    .ruleId(rule.getId())
                    .ruleKey(rule.getRuleKey())
                    .ruleVersion(rule.getVersion())
                    .tenantId(tenantId)
                    .triggerEventId(eventId)
                    .triggerEventType(eventType)
                    .correlationId(correlationId)
                    .idempotencyKey(idempotencyKey)
                    .startedAt(LocalDateTime.now())
                    .status(matches ? ExecutionStatus.RUNNING : ExecutionStatus.SKIPPED)
                    .build();

            if (!matches) {
                execution.setCompletedAt(LocalDateTime.now());
                executions.add(executionRepository.save(execution));
                log.info("Automation rule [{}] conditions not met for event [{}]; skipped", rule.getRuleKey(), eventId);
                continue;
            }

            // Execute approved actions
            try {
                List<AutomationAction> actions = parseActions(rule.getActionsJson());
                int executedCount = 0;

                for (AutomationAction action : actions) {
                    executeAction(action, rule, effectivePayload, correlationId);
                    executedCount++;
                }

                execution.setStatus(ExecutionStatus.COMPLETED);
                execution.setActionsExecutedCount(executedCount);
                execution.setCompletedAt(LocalDateTime.now());
                log.info("Automation rule [{}] executed successfully ({} actions)", rule.getRuleKey(), executedCount);
                if (metricsProvider != null && metricsProvider.getIfAvailable() != null) {
                    metricsProvider.getIfAvailable().recordAutomationExecution(
                            rule.getTriggerType() != null ? rule.getTriggerType().name() : "DOMAIN_EVENT",
                            "COMPLETED",
                            java.time.Duration.ofMillis(5)
                    );
                }
            } catch (Exception ex) {
                log.error("Failed to execute automation rule [{}]: {}", rule.getRuleKey(), ex.getMessage(), ex);
                execution.setStatus(ExecutionStatus.FAILED);
                execution.setFailureReason(ex.getMessage());
                execution.setCompletedAt(LocalDateTime.now());
            }

            executions.add(executionRepository.save(execution));
        }

        return executions;
    }

    private void executeAction(
            AutomationAction action,
            NotificationAutomationRule rule,
            Map<String, Object> payload,
            String correlationId
    ) {
        if (action.getActionType() == ActionType.DISPATCH_NOTIFICATION) {
            Long recipientId = resolveRecipientUserId(action, payload);
            String recipientEmail = resolveRecipientEmail(action, payload);
            if (recipientId == null && (recipientEmail == null || recipientEmail.isBlank())) {
                log.warn("Cannot dispatch automation notification: missing recipient userId and email in payload");
                return;
            }

            String title = resolveTemplate(action.getTitle(), payload);
            String message = resolveTemplate(action.getMessage(), payload);

            NotificationType type = action.getNotificationType() != null
                    ? action.getNotificationType()
                    : NotificationType.GENERAL;

            NotificationPriority priority = action.getPriority() != null
                    ? action.getPriority()
                    : NotificationPriority.NORMAL;

            NotificationChannel channel = action.getTargetChannel() != null
                    ? action.getTargetChannel()
                    : NotificationChannel.IN_APP;

            String idempotencyKey = "auto-dispatch-" + rule.getRuleKey() + "-" + UUID.randomUUID();

            CreateNotificationCommand command = CreateNotificationCommand.builder()
                    .tenantId(rule.getTenantId())
                    .userId(recipientId != null ? recipientId : 0L)
                    .userEmail(recipientEmail)
                    .recipientEmail(recipientEmail)
                    .type(type)
                    .channel(channel)
                    .requestedPriority(priority)
                    .title(title != null ? title : "Automated Notification")
                    .message(message != null ? message : "Action triggered by automation rule " + rule.getRuleName())
                    .correlationId(correlationId)
                    .idempotencyKey(idempotencyKey)
                    .build();

            notificationService.createNotification(command);
        } else if (action.getActionType() == ActionType.SCHEDULE_REMINDER) {
            if (schedulerServiceProvider != null && schedulerServiceProvider.getIfAvailable() != null) {
                BackgroundJobSchedulerService scheduler = schedulerServiceProvider.getIfAvailable();
                Long recipientId = resolveRecipientUserId(action, payload);
                String recipientEmail = resolveRecipientEmail(action, payload);
                int delayMinutes = action.getDelayMinutes() != null ? action.getDelayMinutes() : 60;
                LocalDateTime scheduledTime = LocalDateTime.now().plusMinutes(delayMinutes);

                ScheduledJobType jobType = action.getReminderJobType() != null
                        ? action.getReminderJobType()
                        : ScheduledJobType.CANDIDATE_ACTION_REMINDER;

                ScheduleJobRequest jobRequest = ScheduleJobRequest.builder()
                        .jobType(jobType)
                        .tenantId(rule.getTenantId())
                        .recipientId(recipientId != null ? recipientId : 0L)
                        .recipientEmail(recipientEmail)
                        .scheduledTime(scheduledTime)
                        .businessEntityId("auto-rule-" + rule.getRuleKey())
                        .businessEntityType("AUTOMATION_RULE")
                        .payload("rule=" + rule.getRuleKey())
                        .correlationId(correlationId)
                        .idempotencyKey("reminder-" + rule.getRuleKey() + "-" + (correlationId != null ? correlationId : UUID.randomUUID().toString()))
                        .build();

                scheduler.scheduleJob(jobRequest);
            }
        }
    }

    private Long resolveRecipientUserId(AutomationAction action, Map<String, Object> payload) {
        String field = action.getRecipientUserIdField() != null ? action.getRecipientUserIdField() : "userId";
        Object val = payload.get(field);
        if (val == null && !field.equals("candidateId")) {
            val = payload.get("candidateId");
        }
        if (val == null) {
            val = payload.get("id");
        }
        if (val instanceof Number n) return n.longValue();
        if (val instanceof String s && !s.isBlank()) {
            try {
                return Long.parseLong(s);
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private String resolveRecipientEmail(AutomationAction action, Map<String, Object> payload) {
        String field = action.getRecipientEmailField() != null ? action.getRecipientEmailField() : "userEmail";
        Object val = payload.get(field);
        if (val == null) val = payload.get("recipientEmail");
        if (val == null) val = payload.get("email");
        return val != null ? String.valueOf(val) : null;
    }

    private String resolveTemplate(String template, Map<String, Object> payload) {
        if (template == null || !template.contains("{")) {
            return template;
        }
        String result = template;
        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            if (entry.getValue() != null) {
                result = result.replace("{" + entry.getKey() + "}", String.valueOf(entry.getValue()));
            }
        }
        return result;
    }

    private List<AutomationCondition> parseConditions(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<AutomationCondition>>() {});
        } catch (Exception ex) {
            log.warn("Failed to parse conditions JSON: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private List<AutomationAction> parseActions(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, new TypeReference<List<AutomationAction>>() {});
        } catch (Exception ex) {
            log.warn("Failed to parse actions JSON: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }
}
