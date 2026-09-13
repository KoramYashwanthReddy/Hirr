package com.hyrrapp.modules.automation.mapper;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.dto.AutomationRuleResponse;
import com.hyrrapp.modules.automation.dto.OutboxEventResponse;
import com.hyrrapp.modules.automation.entity.AutomationExecution;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.entity.OutboxEvent;
import org.springframework.data.domain.Page;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class AutomationMapper {

    private AutomationMapper() {
    }

    public static AutomationRuleResponse toRuleResponse(AutomationRule rule) {
        if (rule == null) {
            return null;
        }
        return AutomationRuleResponse.builder()
                .id(rule.getId())
                .name(rule.getName())
                .eventType(rule.getEventType())
                .actionType(rule.getActionType())
                .enabled(rule.isEnabled())
                .priority(rule.getPriority())
                .conditions(rule.getConditions())
                .actionConfig(rule.getActionConfig())
                .createdAt(rule.getCreatedAt())
                .updatedAt(rule.getUpdatedAt())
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
