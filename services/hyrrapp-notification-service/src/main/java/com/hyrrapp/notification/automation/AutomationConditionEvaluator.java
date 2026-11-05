package com.hyrrapp.notification.automation;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Module 33: Declarative Condition Evaluator.
 * Evaluates rule conditions against domain event payloads deterministically.
 */
@Slf4j
@Component
public class AutomationConditionEvaluator {

    public boolean evaluate(List<AutomationCondition> conditions, Map<String, Object> payload) {
        if (conditions == null || conditions.isEmpty()) {
            return true; // No conditions = unconditional trigger
        }

        Map<String, Object> safePayload = payload != null ? payload : Collections.emptyMap();

        for (AutomationCondition cond : conditions) {
            boolean matches = evaluateSingle(cond, safePayload);
            if (cond.getCombinator() == ConditionCombinator.OR) {
                if (matches) return true;
            } else { // Default: AND
                if (!matches) return false;
            }
        }
        return true;
    }

    private boolean evaluateSingle(AutomationCondition cond, Map<String, Object> payload) {
        if (cond.getNestedConditions() != null && !cond.getNestedConditions().isEmpty()) {
            return evaluate(cond.getNestedConditions(), payload);
        }

        if (cond.getField() == null) {
            return true;
        }

        Object actualVal = resolveFieldValue(cond.getField(), payload);
        ConditionOperator op = cond.getOperator() != null ? cond.getOperator() : ConditionOperator.EQUALS;
        Object expectedVal = cond.getValue();

        return switch (op) {
            case EXISTS -> actualVal != null;
            case NOT_EXISTS -> actualVal == null;
            case EQUALS -> compareEquals(actualVal, expectedVal);
            case NOT_EQUALS -> !compareEquals(actualVal, expectedVal);
            case IN -> compareIn(actualVal, expectedVal);
            case NOT_IN -> !compareIn(actualVal, expectedVal);
            case CONTAINS -> compareContains(actualVal, expectedVal);
            case GREATER_THAN -> compareNumeric(actualVal, expectedVal) > 0;
            case LESS_THAN -> compareNumeric(actualVal, expectedVal) < 0;
            case GREATER_OR_EQUAL -> compareNumeric(actualVal, expectedVal) >= 0;
            case LESS_OR_EQUAL -> compareNumeric(actualVal, expectedVal) <= 0;
        };
    }

    private Object resolveFieldValue(String fieldPath, Map<String, Object> payload) {
        if (!fieldPath.contains(".")) {
            return payload.get(fieldPath);
        }
        String[] parts = fieldPath.split("\\.");
        Object current = payload;
        for (String part : parts) {
            if (current instanceof Map<?, ?> m) {
                current = m.get(part);
            } else {
                return null;
            }
        }
        return current;
    }

    private boolean compareEquals(Object actual, Object expected) {
        if (actual == null && expected == null) return true;
        if (actual == null || expected == null) return false;
        return String.valueOf(actual).equalsIgnoreCase(String.valueOf(expected));
    }

    private boolean compareIn(Object actual, Object expected) {
        if (actual == null || expected == null) return false;
        String actualStr = String.valueOf(actual).toLowerCase();

        if (expected instanceof Collection<?> coll) {
            return coll.stream().anyMatch(e -> String.valueOf(e).equalsIgnoreCase(actualStr));
        }
        if (expected instanceof String s) {
            String[] tokens = s.split(",");
            return Arrays.stream(tokens).map(String::trim).anyMatch(e -> e.equalsIgnoreCase(actualStr));
        }
        return false;
    }

    private boolean compareContains(Object actual, Object expected) {
        if (actual == null || expected == null) return false;
        return String.valueOf(actual).toLowerCase().contains(String.valueOf(expected).toLowerCase());
    }

    private int compareNumeric(Object actual, Object expected) {
        if (actual == null || expected == null) return 0;
        try {
            double a = Double.parseDouble(String.valueOf(actual));
            double b = Double.parseDouble(String.valueOf(expected));
            return Double.compare(a, b);
        } catch (NumberFormatException ex) {
            return String.valueOf(actual).compareTo(String.valueOf(expected));
        }
    }
}

