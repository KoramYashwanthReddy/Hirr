package com.hyrrapp.notification.automation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAutomationRuleRequest {

    @NotBlank(message = "ruleKey is required")
    @Size(min = 3, max = 64)
    private String ruleKey;

    @NotBlank(message = "ruleName is required")
    @Size(max = 150)
    private String ruleName;

    @Size(max = 500)
    private String description;

    private Long tenantId;

    @NotNull(message = "triggerType is required")
    private RuleTriggerType triggerType;

    private String triggerEventType;

    private List<AutomationCondition> conditions;

    @NotNull(message = "actions are required")
    private List<AutomationAction> actions;

    private RuleExecutionMode executionMode;
    private String cronExpression;
    private Integer scheduleDelaySeconds;
}

