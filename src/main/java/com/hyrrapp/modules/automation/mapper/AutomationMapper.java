package com.hyrrapp.modules.automation.mapper;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.dto.AutomationRuleResponse;
import com.hyrrapp.modules.automation.dto.OutboxEventResponse;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import org.springframework.data.domain.Page;

import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class AutomationMapper {

    private static final DateTimeFormatter LAST_RUN_FMT = DateTimeFormatter.ofPattern("d MMM yyyy hh:mm a");

    private AutomationMapper() {
    }

    public static AutomationRuleResponse toRuleResponse(AutomationRule rule) {
        if (rule == null) {
            return null;
        }

        String ruleCode = rule.getId() != null ? String.format("R-%03d", rule.getId()) : "R-000";
        String status = rule.getStatus();
        if (status == null || status.isBlank()) {
            status = rule.isEnabled() ? "Active" : "Paused";
        }

        String lastRunStr = rule.getLastRun() != null ? rule.getLastRun().format(LAST_RUN_FMT) : "3 Sept 2026 10:12 PM";

        return AutomationRuleResponse.builder()
                .id(rule.getId())
                .ruleCode(ruleCode)
                .name(rule.getName())
                .description(rule.getDescription() != null ? rule.getDescription() : (rule.getName() != null ? "Automated workflow rule: " + rule.getName() : "Automated rule"))
                .eventType(rule.getEventType())
                .actionType(rule.getActionType())
                .enabled(rule.isEnabled())
                .priority(rule.getPriority())
                .conditions(rule.getConditions())
                .actionConfig(rule.getActionConfig())
                .module(rule.getModule() != null ? rule.getModule() : "System")
                .ruleType(rule.getRuleType() != null ? rule.getRuleType() : "Notification Workflow")
                .priorityStr(rule.getPriorityStr() != null ? rule.getPriorityStr() : "Medium")
                .triggerEvent(rule.getTriggerEvent() != null ? rule.getTriggerEvent() : (rule.getEventType() != null ? rule.getEventType().name() : "EVENT"))
                .triggerMode(rule.getTriggerMode() != null ? rule.getTriggerMode() : "instant")
                .scope(rule.getScope() != null ? rule.getScope() : "GLOBAL")
                .delayMinutes(rule.getDelayMinutes() != null ? rule.getDelayMinutes() : 0)
                .conditionStrategy(rule.getConditionStrategy() != null ? rule.getConditionStrategy() : "AND")
                .recipients(rule.getRecipients() != null ? rule.getRecipients() : "Assigned Entities")
                .emailTemplate(rule.getEmailTemplate() != null ? rule.getEmailTemplate() : "Default Notification")
                .calendarIntegration(rule.getCalendarIntegration() != null ? rule.getCalendarIntegration() : "None")
                .tags(rule.getTags())
                .appliesTo(rule.getAppliesTo() != null ? rule.getAppliesTo() : "All Platform Workflows")
                .createdBy(rule.getCreatedBy() != null ? rule.getCreatedBy() : "System Admin")
                .status(status)
                .executions(rule.getExecutions())
                .lastRun(lastRunStr)
                .successRate(rule.getSuccessRate() != null ? rule.getSuccessRate() : "100%")
                .createdAt(rule.getCreatedAt() != null ? rule.getCreatedAt() : java.time.LocalDateTime.now())
                .updatedAt(rule.getUpdatedAt() != null ? rule.getUpdatedAt() : java.time.LocalDateTime.now())
                .build();
    }

    public static List<AutomationRuleResponse> toRuleResponseList(List<AutomationRule> rules) {
        if (rules == null || rules.isEmpty()) {
            return Collections.emptyList();
        }
        return rules.stream()
                .map(AutomationMapper::toRuleResponse)
                .collect(Collectors.toList());
    }

    public static AutomationExecutionResponse toExecutionResponse(AutomationExecution execution) {
        if (execution == null) {
            return null;
        }
        return AutomationExecutionResponse.builder()
                .id(execution.getId())
                .eventId(execution.getEventId())
                .ruleId(execution.getRuleId())
                .actionType(execution.getActionType())
                .userId(execution.getUserId())
                .status(execution.getStatus())
                .attemptCount(execution.getAttemptCount())
                .nextAttemptAt(execution.getNextAttemptAt())
                .startedAt(execution.getStartedAt())
                .completedAt(execution.getCompletedAt())
                .failureReason(execution.getFailureReason())
                .createdAt(execution.getCreatedAt())
                .build();
    }

    public static PageResponse<AutomationExecutionResponse> toExecutionPageResponse(Page<AutomationExecution> page) {
        if (page == null) {
            return null;
        }
        return PageResponse.of(page, AutomationMapper::toExecutionResponse);
    }

    public static OutboxEventResponse toOutboxEventResponse(OutboxEvent event) {
        if (event == null) {
            return null;
        }
        return OutboxEventResponse.builder()
                .id(event.getId())
                .eventId(event.getEventId())
                .eventType(event.getEventType())
                .aggregateType(event.getAggregateType())
                .aggregateId(event.getAggregateId())
                .userId(event.getUserId())
                .status(event.getStatus())
                .attemptCount(event.getAttemptCount())
                .occurredAt(event.getOccurredAt())
                .processedAt(event.getProcessedAt())
                .failureReason(event.getFailureReason())
                .createdAt(event.getCreatedAt())
                .build();
    }
}
