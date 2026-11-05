package com.hyrrapp.notification.automation;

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
public class UpdateAutomationRuleRequest {

    @Size(max = 150)
    private String ruleName;

    @Size(max = 500)
    private String description;

    private List<AutomationCondition> conditions;
    private List<AutomationAction> actions;
    private RuleExecutionMode executionMode;
    private String cronExpression;
    private Integer scheduleDelaySeconds;
}

