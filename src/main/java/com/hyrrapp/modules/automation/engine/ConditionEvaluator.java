package com.hyrrapp.modules.automation.engine;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class ConditionEvaluator {

    private final ObjectMapper objectMapper;

    private static final Set<String> WHITELISTED_FIELDS = Set.of(
            "status",
            "newStatus",
            "previousStatus",
            "round",
            "interviewType",
            "company",
            "jobTitle",
            "applicationId",
            "interviewId"
    );

    private static final Set<String> WHITELISTED_OPERATORS = Set.of(
            "EQUALS",
            "NOT_EQUALS",
            "IN",
            "CONTAINS"
    );

    public boolean evaluate(String conditionsJson, Map<String, Object> payload) {
        if (conditionsJson == null || conditionsJson.isBlank() || conditionsJson.trim().equals("[]") || conditionsJson.trim().equals("{}")) {
            return true;
        }
        if (payload == null || payload.isEmpty()) {
            return false;
        }

        try {
            List<Map<String, String>> conditions = objectMapper.readValue(conditionsJson, new TypeReference<>() {});
            if (conditions.isEmpty()) {
                return true;
            }

            for (Map<String, String> condition : conditions) {
                String field = condition.get("field");
                String operator = condition.get("operator");
                String expectedValue = condition.get("value");

                if (field == null || operator == null || expectedValue == null) {
                    continue;
                }

                if (!WHITELISTED_FIELDS.contains(field)) {
                    log.warn("Ignored non-whitelisted condition field: {}", field);
                    return false;
                }

                if (!WHITELISTED_OPERATORS.contains(operator.toUpperCase())) {
                    log.warn("Ignored non-whitelisted condition operator: {}", operator);
                    return false;
                }

                Object actualRaw = payload.get(field);
                String actualValue = actualRaw != null ? String.valueOf(actualRaw) : "";

                boolean matches = checkMatch(actualValue, operator.toUpperCase(), expectedValue);
                if (!matches) {
                    return false;
                }
            }
            return true;
        } catch (Exception ex) {
            log.error("Failed to parse or evaluate automation rule conditions: {}", ex.getMessage());
            return false;
        }
    }

    private boolean checkMatch(String actual, String operator, String expected) {
        return switch (operator) {
            case "EQUALS" -> actual.equalsIgnoreCase(expected);
            case "NOT_EQUALS" -> !actual.equalsIgnoreCase(expected);
            case "CONTAINS" -> actual.toLowerCase().contains(expected.toLowerCase());
            case "IN" -> {
                String[] values = expected.split(",");
                yield Arrays.stream(values)
                        .map(String::trim)
                        .anyMatch(v -> v.equalsIgnoreCase(actual));
            }
            default -> false;
        };
    }
}
