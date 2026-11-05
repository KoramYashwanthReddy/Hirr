package com.hyrrapp.modules.automation.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.dto.ConditionEvaluationDetailDto;
import com.hyrrapp.modules.automation.dto.WorkflowDryRunRequest;
import com.hyrrapp.modules.automation.dto.WorkflowDryRunResultDto;
import com.hyrrapp.modules.automation.engine.ConditionEvaluator;
import com.hyrrapp.modules.automation.entity.AutomationRule;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.repository.AutomationRuleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * First-Class Dry-Run Execution Service with Strict No-Side-Effect Guarantees (Module 33).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorkflowDryRunService {

    private final AutomationRuleRepository ruleRepository;
    private final ConditionEvaluator conditionEvaluator;
    private final WorkflowCatalog catalog;
    private final ObjectMapper objectMapper;
    private final WorkflowEmergencyControlService emergencyControlService;

    @Transactional(readOnly = true)
    public WorkflowDryRunResultDto executeDryRun(WorkflowDryRunRequest request, UserPrincipal principal) {
        AutomationRule rule = ruleRepository.findById(request.getWorkflowId())
                .orElseThrow(() -> new ResourceNotFoundException("Workflow rule not found with ID: " + request.getWorkflowId()));

        List<String> validationErrors = new ArrayList<>();
        validationErrors.addAll(conditionEvaluator.validate(rule.getConditions()));

        EventType inputEventType = request.getEventType() != null ? request.getEventType() : rule.getEventType();
        boolean triggerMatched = Objects.equals(rule.getEventType(), inputEventType);

        Map<String, Object> payload = request.getPayload() != null ? request.getPayload() : new HashMap<>();
        List<ConditionEvaluationDetailDto> conditionDetails = evaluateConditionDetails(rule.getConditions(), payload);

        boolean conditionsMatched = !conditionDetails.isEmpty()
                && conditionDetails.stream().allMatch(ConditionEvaluationDetailDto::isMatched);

        if (rule.getConditions() == null || rule.getConditions().isBlank() || rule.getConditions().trim().equals("[]")) {
            conditionsMatched = true;
        }

        // Action simulation
        Map<String, Object> proposedPayload = new HashMap<>();
        List<String> simulatedSideEffects = new ArrayList<>();

        if (rule.getActionConfig() != null && !rule.getActionConfig().isBlank()) {
            try {
                proposedPayload = objectMapper.readValue(rule.getActionConfig(), new TypeReference<>() {});
            } catch (Exception ex) {
                validationErrors.add("Malformed action configuration JSON: " + ex.getMessage());
            }
        }

        if (triggerMatched && conditionsMatched) {
            simulatedSideEffects.add("Simulated Action: " + rule.getActionType());
            simulatedSideEffects.add("Simulated Notification/Dispatch: Zero emails, SMS, or pushes transmitted (Side-effect guard active)");
            simulatedSideEffects.add("Simulated Mutation: Zero database recruitment state changes committed");
            simulatedSideEffects.add("Simulated Entitlement: Zero subscription quotas consumed");
        } else {
            simulatedSideEffects.add("Action would NOT execute: " +
                    (!triggerMatched ? "Trigger mismatch (" + inputEventType + " vs rule " + rule.getEventType() + ")" : "Conditions not met"));
        }

        String overallStatus = "MATCHED";
        if (!validationErrors.isEmpty()) {
            overallStatus = "VALIDATION_FAILED";
        } else if (!triggerMatched || !conditionsMatched) {
            overallStatus = "NOT_MATCHED";
        }

        if (emergencyControlService.isGlobalKillSwitchActive()) {
            simulatedSideEffects.add("Notice: Global automation kill switch is currently active; in production, execution would be immediately cancelled.");
        }
        if (emergencyControlService.isActionTypeDisabled(rule.getActionType())) {
            simulatedSideEffects.add("Notice: Action type " + rule.getActionType() + " is currently disabled via emergency controls.");
        }

        return WorkflowDryRunResultDto.builder()
                .workflowId(rule.getId())
                .workflowName(rule.getName())
                .workflowVersion(rule.getWorkflowVersion())
                .eventType(inputEventType)
                .triggerMatched(triggerMatched)
                .conditionsMatched(conditionsMatched)
                .conditionDetails(conditionDetails)
                .proposedAction(rule.getActionType())
                .proposedActionPayload(proposedPayload)
                .simulatedSideEffects(simulatedSideEffects)
                .prohibitedSideEffectsPrevented(true)
                .overallStatus(overallStatus)
                .validationErrors(validationErrors)
                .evaluationTimestamp(LocalDateTime.now())
                .build();
    }

    private List<ConditionEvaluationDetailDto> evaluateConditionDetails(String conditionsJson, Map<String, Object> payload) {
        List<ConditionEvaluationDetailDto> details = new ArrayList<>();
        if (conditionsJson == null || conditionsJson.isBlank() || conditionsJson.trim().equals("[]")) {
            return details;
        }

        try {
            JsonNode root = objectMapper.readTree(conditionsJson);
            List<JsonNode> nodes = new ArrayList<>();
            if (root.isArray()) {
                root.forEach(nodes::add);
            } else if (root.isObject() && root.has("conditions") && root.get("conditions").isArray()) {
                root.get("conditions").forEach(nodes::add);
            }

            for (JsonNode node : nodes) {
                String field = node.has("field") ? node.get("field").asText(null) : null;
                String operator = node.has("operator") ? node.get("operator").asText(null) : null;
                String expected = node.has("value") ? node.get("value").asText(null) : null;

                if (field == null || operator == null) continue;

                Object actualRaw = payload.get(field);
                String actual = actualRaw != null ? String.valueOf(actualRaw) : "";

                boolean match = checkMatch(actual, operator.toUpperCase(), expected != null ? expected : "");
                String reason = match
                        ? "Field '" + field + "' with value '" + actual + "' satisfies " + operator + " '" + expected + "'"
                        : "Field '" + field + "' with value '" + actual + "' did not satisfy " + operator + " '" + expected + "'";

                details.add(ConditionEvaluationDetailDto.builder()
                        .field(field)
                        .operator(operator)
                        .expectedValue(expected)
                        .actualValue(actual)
                        .matched(match)
                        .reason(reason)
                        .build());
            }
        } catch (Exception ex) {
            log.warn("Dry-run condition parsing error: {}", ex.getMessage());
        }

        return details;
    }

    private boolean checkMatch(String actual, String operator, String expected) {
        return switch (operator) {
            case "EQUALS" -> actual.equalsIgnoreCase(expected);
            case "NOT_EQUALS" -> !actual.equalsIgnoreCase(expected);
            case "CONTAINS" -> actual.toLowerCase().contains(expected.toLowerCase());
            case "IN" -> {
                String[] values = expected.split(",");
                yield Arrays.stream(values).map(String::trim).anyMatch(v -> v.equalsIgnoreCase(actual));
            }
            case "GREATER_THAN" -> compareNumbers(actual, expected) > 0;
            case "LESS_THAN" -> compareNumbers(actual, expected) < 0;
            case "GREATER_THAN_OR_EQUAL" -> compareNumbers(actual, expected) >= 0;
            case "LESS_THAN_OR_EQUAL" -> compareNumbers(actual, expected) <= 0;
            case "EXISTS" -> actual != null && !actual.isBlank();
            case "DOES_NOT_EXIST" -> actual == null || actual.isBlank();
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
