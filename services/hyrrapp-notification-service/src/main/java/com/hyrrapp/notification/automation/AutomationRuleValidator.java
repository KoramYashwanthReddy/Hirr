package com.hyrrapp.notification.automation;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Module 33: Strict Rule Validator.
 * Prevents arbitrary code execution, script injection, unbounded condition recursion,
 * and malformed automation rules.
 */
@Component
public class AutomationRuleValidator {

    private static final int MAX_CONDITION_DEPTH = 5;
    private static final int MAX_CONDITIONS_COUNT = 20;
    private static final Pattern SAFE_IDENTIFIER_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]{1,64}$");
    private static final Pattern SAFE_KEY_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{3,64}$");

    public void validateRule(
            String ruleKey,
            String ruleName,
            RuleTriggerType triggerType,
            List<AutomationCondition> conditions,
            List<AutomationAction> actions,
            String cronExpression
    ) {
        if (ruleKey == null || !SAFE_KEY_PATTERN.matcher(ruleKey.trim()).matches()) {
            throw new IllegalArgumentException("Invalid ruleKey: must be 3-64 alphanumeric characters, underscores, or hyphens");
        }
        if (ruleName == null || ruleName.isBlank() || ruleName.length() > 150) {
            throw new IllegalArgumentException("Invalid ruleName: must be between 1 and 150 characters");
        }
        if (triggerType == null) {
            throw new IllegalArgumentException("triggerType is required");
        }
        if (actions == null || actions.isEmpty()) {
            throw new IllegalArgumentException("Rule must define at least one approved action");
        }

        // Validate conditions AST
        if (conditions != null && !conditions.isEmpty()) {
            int totalCount = countConditions(conditions, 1);
            if (totalCount > MAX_CONDITIONS_COUNT) {
                throw new IllegalArgumentException("Condition count exceeds maximum permitted limit (" + MAX_CONDITIONS_COUNT + ")");
            }
            validateConditionsRecursive(conditions, 1);
        }

        // Validate actions
        for (AutomationAction action : actions) {
            validateAction(action);
        }

        // Validate cron if present
        if (cronExpression != null && !cronExpression.isBlank()) {
            String[] parts = cronExpression.trim().split("\\s+");
            if (parts.length < 5 || parts.length > 6) {
                throw new IllegalArgumentException("Invalid cron expression: must have 5 or 6 fields");
            }
        }
    }

    private void validateConditionsRecursive(List<AutomationCondition> conditions, int currentDepth) {
        if (currentDepth > MAX_CONDITION_DEPTH) {
            throw new IllegalArgumentException("Condition tree depth exceeds maximum permitted depth (" + MAX_CONDITION_DEPTH + ")");
        }

        for (AutomationCondition cond : conditions) {
            if (cond.getField() != null && !cond.getField().isBlank()) {
                if (!SAFE_IDENTIFIER_PATTERN.matcher(cond.getField().trim()).matches()) {
                    throw new IllegalArgumentException("Invalid condition field name: " + cond.getField());
                }
            }
            if (cond.getOperator() == null && (cond.getNestedConditions() == null || cond.getNestedConditions().isEmpty())) {
                throw new IllegalArgumentException("Condition must specify an operator or nested conditions");
            }
            if (cond.getNestedConditions() != null && !cond.getNestedConditions().isEmpty()) {
                validateConditionsRecursive(cond.getNestedConditions(), currentDepth + 1);
            }
        }
    }

    private int countConditions(List<AutomationCondition> conditions, int currentCount) {
        int count = 0;
        for (AutomationCondition cond : conditions) {
            count++;
            if (cond.getNestedConditions() != null) {
                count += countConditions(cond.getNestedConditions(), 0);
            }
        }
        return count;
    }

    private void validateAction(AutomationAction action) {
        if (action.getActionType() == null) {
            throw new IllegalArgumentException("Action must specify an actionType");
        }
        if (action.getActionType() == ActionType.DISPATCH_NOTIFICATION) {
            if (action.getNotificationType() == null && (action.getTitle() == null || action.getTitle().isBlank())) {
                throw new IllegalArgumentException("DISPATCH_NOTIFICATION action must specify a notificationType or title");
            }
        }
    }
}

