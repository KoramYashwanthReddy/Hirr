package com.hyrrapp.notification.automation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Module 33: Declarative condition specification.
 * Evaluates without arbitrary code execution (no SpEL, eval, JS, or SQL).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AutomationCondition {

    private String field;
    private ConditionOperator operator;
    private Object value;

    @Builder.Default
    private ConditionCombinator combinator = ConditionCombinator.AND;

    private List<AutomationCondition> nestedConditions;
}

