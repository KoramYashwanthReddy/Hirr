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
import java.util.ArrayList;
import java.util.Collections;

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
            "interviewId",
            "eventId",
            "title",
            "calendarId",
            "companyId",
            "eventType",
            "isAllDay",
            "meetingMode",
            "meetingProvider",
            "participantRole",
            "rsvpStatus",
            "priority",
            "durationMinutes",
            "location",
            "interviewStatus",
            "jobId",
            "jobStatus",
            "recruiterId",
            "assignedRecruiterId",
            "candidateId",
            "actor",
            "score",
            "matchScore",
            "stage",
            "evaluationResult",
            "recommendationId",
            "findingType",
            "severity"
    );

    private static final Set<String> WHITELISTED_OPERATORS = Set.of(
            "EQUALS",
            "NOT_EQUALS",
            "IN",
            "CONTAINS",
            "GREATER_THAN",
            "LESS_THAN",
            "GREATER_THAN_OR_EQUAL",
            "LESS_THAN_OR_EQUAL"
    );

    public List<String> validate(String conditionsJson) {
        if (conditionsJson == null || conditionsJson.isBlank() || conditionsJson.trim().equals("[]") || conditionsJson.trim().equals("{}")) {
            return Collections.emptyList();
        }
        if (conditionsJson.length() > 16_384) {
            return List.of("conditions must not exceed 16KB");
        }
        try {
            com.fasterxml.jackson.databind.JsonNode root = objectMapper.readTree(conditionsJson);
            List<com.fasterxml.jackson.databind.JsonNode> conditionNodes = extractConditionNodes(root);
            if (conditionNodes == null) {
                return List.of("conditions must be a JSON array or object with 'conditions' array of {field, operator, value} objects");
            }
            if (conditionNodes.size() > 10) return List.of("at most 10 conditions are allowed");
            List<String> errors = new ArrayList<>();
            for (int i = 0; i < conditionNodes.size(); i++) {
                com.fasterxml.jackson.databind.JsonNode node = conditionNodes.get(i);
                String field = node.has("field") ? node.get("field").asText(null) : null;
                String operator = node.has("operator") ? node.get("operator").asText(null) : null;
                String value = node.has("value") ? node.get("value").asText(null) : null;
                if (field == null || !WHITELISTED_FIELDS.contains(field)) errors.add("condition " + i + ": unsupported field");
                if (operator == null || !WHITELISTED_OPERATORS.contains(operator.toUpperCase())) errors.add("condition " + i + ": unsupported operator");
                if (value == null || value.length() > 512) errors.add("condition " + i + ": value is required and must be <= 512 characters");
            }
            return errors;
        } catch (Exception ex) {
            return List.of("conditions must be a JSON array of {field, operator, value} objects");
        }
    }

    private List<com.fasterxml.jackson.databind.JsonNode> extractConditionNodes(com.fasterxml.jackson.databind.JsonNode root) {
        if (root == null || root.isNull()) return Collections.emptyList();
        if (root.isArray()) {
            List<com.fasterxml.jackson.databind.JsonNode> list = new ArrayList<>();
            root.forEach(list::add);
            return list;
        }
        if (root.isObject() && root.has("conditions") && root.get("conditions").isArray()) {
            List<com.fasterxml.jackson.databind.JsonNode> list = new ArrayList<>();
            root.get("conditions").forEach(list::add);
            return list;
        }
        return null;
    }

    public boolean evaluate(String conditionsJson, Map<String, Object> payload) {
        if (conditionsJson == null || conditionsJson.isBlank() || conditionsJson.trim().equals("[]") || conditionsJson.trim().equals("{}")) {
            return true;
        }
        if (payload == null || payload.isEmpty()) {
            return false;
        }

        try {
            if (!validate(conditionsJson).isEmpty()) return false;
            com.fasterxml.jackson.databind.JsonNode root = objectMapper.readTree(conditionsJson);
            List<com.fasterxml.jackson.databind.JsonNode> conditions = extractConditionNodes(root);
            if (conditions == null || conditions.isEmpty()) {
                return true;
            }

            for (com.fasterxml.jackson.databind.JsonNode condition : conditions) {
                String field = condition.has("field") ? condition.get("field").asText(null) : null;
                String operator = condition.has("operator") ? condition.get("operator").asText(null) : null;
                String expectedValue = condition.has("value") ? condition.get("value").asText(null) : null;

                if (field == null || operator == null || expectedValue == null) return false;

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
            case "GREATER_THAN" -> compareNumbers(actual, expected) > 0;
            case "LESS_THAN" -> compareNumbers(actual, expected) < 0;
            case "GREATER_THAN_OR_EQUAL" -> compareNumbers(actual, expected) >= 0;
            case "LESS_THAN_OR_EQUAL" -> compareNumbers(actual, expected) <= 0;
            default -> false;
        };
    }

    private int compareNumbers(String actual, String expected) {
        try {
            double a = Double.parseDouble(actual.trim());
            double e = Double.parseDouble(expected.trim());
            return Double.compare(a, e);
        } catch (Exception ex) {
            return actual.compareToIgnoreCase(expected);
        }
    }
}

