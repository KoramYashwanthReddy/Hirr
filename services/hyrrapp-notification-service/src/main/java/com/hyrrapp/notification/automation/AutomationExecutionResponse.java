package com.hyrrapp.notification.automation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationExecutionResponse {

    private String executionId;
    private Long ruleId;
    private String ruleKey;
    private Integer ruleVersion;
    private Long tenantId;
    private String triggerEventId;
    private String triggerEventType;
    private ExecutionStatus status;
    private LocalDateTime scheduledTime;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private int attemptCount;
    private String correlationId;
    private String failureReason;
    private int actionsExecutedCount;
    private LocalDateTime createdAt;

    public static AutomationExecutionResponse fromEntity(NotificationAutomationExecution entity) {
        if (entity == null) return null;
        return AutomationExecutionResponse.builder()
                .executionId(entity.getExecutionId())
                .ruleId(entity.getRuleId())
                .ruleKey(entity.getRuleKey())
                .ruleVersion(entity.getRuleVersion())
                .tenantId(entity.getTenantId())
                .triggerEventId(entity.getTriggerEventId())
                .triggerEventType(entity.getTriggerEventType())
                .status(entity.getStatus())
                .scheduledTime(entity.getScheduledTime())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .attemptCount(entity.getAttemptCount())
                .correlationId(entity.getCorrelationId())
                .failureReason(entity.getFailureReason())
                .actionsExecutedCount(entity.getActionsExecutedCount())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

