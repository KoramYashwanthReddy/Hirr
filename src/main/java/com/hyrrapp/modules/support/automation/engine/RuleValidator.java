package com.hyrrapp.modules.support.automation.engine;

import com.hyrrapp.modules.support.automation.dto.*;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;

@Component
public class RuleValidator {

    public static final int MAX_CONDITION_DEPTH = 10;
    public static final int MAX_EVALUATION_DEPTH = 10;
    public static final int MAX_ACTIONS_PER_RULE = 15;

    public static final Set<String> SUPPORTED_TRIGGERS = Set.of(
            // Ticket lifecycle triggers
            "TICKET_CREATED",
            "TICKET_UPDATED",
            "TICKET_ASSIGNED",
            "TICKET_REASSIGNED",
            "TICKET_PRIORITY_CHANGED",
            "TICKET_STATUS_CHANGED",
            "TICKET_ESCALATED",
            "TICKET_REOPENED",
            "TICKET_RESOLVED",
            "TICKET_CLOSED",
            "TICKET_CATEGORY_CHANGED",
            // SLA and time triggers
            "SLA_WARNING_THRESHOLD_REACHED",
            "SLA_BREACHED",
            "TICKET_UNASSIGNED_DURATION_EXCEEDED",
            "TICKET_INACTIVE_DURATION_EXCEEDED",
            "CUSTOMER_RESPONSE_OVERDUE",
            "AGENT_RESPONSE_OVERDUE",
            // Communication triggers
            "CUSTOMER_MESSAGE_RECEIVED",
            "AGENT_REPLY_SENT",
            "MESSAGE_DELIVERY_FAILED",
            "CONVERSATION_HANDED_OFF",
            // Support operations triggers
            "QUEUE_WORKLOAD_THRESHOLD_REACHED"
    );

    public static final Set<String> ALLOWLISTED_FIELDS = Set.of(
            "ticket.status",
            "ticket.priority",
            "ticket.severity",
            "ticket.urgency",
            "ticket.customerImpact",
            "ticket.channel",
            "ticket.categoryCode",
            "ticket.subcategoryCode",
            "ticket.assignedQueueId",
            "ticket.assignedTeamId",
            "ticket.assignedAgentId",
            "ticket.companyId",
            "ticket.subject",
            "ticket.tags",
            "ticket.createdAt",
            "ticket.updatedAt",
            "ticket.slaState",
            "ticket.escalationLevel",
            "ticket.reopenCount",
            "ticket.unassignedMinutes",
            "ticket.inactivityMinutes",
            "ticket.inactiveMinutes",
            "ticket.customerResponseOverdueMinutes"
    );

    public static final Set<String> SUPPORTED_OPERATORS = Set.of(
            "EQUALS",
            "NOT_EQUALS",
            "IN",
            "NOT_IN",
            "GREATER_THAN",
            "GREATER_THAN_OR_EQUAL",
            "LESS_THAN",
            "LESS_THAN_OR_EQUAL",
            "IS_EMPTY",
            "IS_NOT_EMPTY",
            "CONTAINS",
            "STARTS_WITH",
            "BEFORE_TIMESTAMP",
            "AFTER_TIMESTAMP",
            "DURATION_EXCEEDS_MINUTES"
    );

    public static final Set<String> SUPPORTED_ACTIONS = Set.of(
            "ASSIGN_TO_QUEUE",
            "ASSIGN_TO_AGENT",
            "ASSIGN_WORKLOAD_AWARE",
            "CHANGE_PRIORITY",
            "CHANGE_CATEGORY",
            "ADD_TAG",
            "ADD_INTERNAL_NOTE",
            "TRIGGER_SLA_WARNING",
            "TRIGGER_ESCALATION",
            "REQUEST_NOTIFICATION",
            "SEND_CUSTOMER_REMINDER",
            "EXECUTE_CHILD_WORKFLOW",
            "REQUEST_HUMAN_REVIEW",
            "CLOSE_TICKET"
    );

    public static final Set<String> SUPPORTED_CONFLICT_POLICIES = Set.of(
            "STOP_AFTER_FIRST_MATCH",
            "EXECUTE_ALL_MATCHING"
    );

    public static final Set<String> SUPPORTED_EXECUTION_MODES = Set.of(
            "AUTOMATIC",
            "MANUAL_RUN",
            "DRY_RUN"
    );

    private static final List<String> DANGEROUS_EXPRESSION_TOKENS = List.of(
            "<script",
            "javascript:",
            "eval(",
            "function(",
            "runtime.getruntime",
            "processbuilder",
            "class.forname",
            "java.lang.reflect",
            "${",
            "#{",
            "; drop table",
            "union select"
    );

    public RuleValidationResultDto validate(CreateRuleRequest req) {
        return validate(req, null);
    }

    public RuleValidationResultDto validate(CreateRuleRequest req, String currentRuleId) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (req == null) {
            errors.add("Rule request payload cannot be null.");
            return RuleValidationResultDto.builder().valid(false).errors(errors).warnings(warnings).build();
        }

        if (req.getName() == null || req.getName().trim().isEmpty()) {
            errors.add("Rule name is required.");
        } else if (req.getName().length() > 255) {
            errors.add("Rule name cannot exceed 255 characters.");
        } else if (containsDangerousExpression(req.getName()) || containsDangerousExpression(req.getDescription())) {
            errors.add("Rule metadata contains prohibited script or expression tokens (INV-AUT-01).");
        }

        if (req.getTriggerType() == null || !SUPPORTED_TRIGGERS.contains(req.getTriggerType().trim().toUpperCase(Locale.ROOT))) {
            errors.add("Invalid or unsupported triggerType: " + req.getTriggerType());
        }

        if (req.getConflictPolicy() != null && !SUPPORTED_CONFLICT_POLICIES.contains(req.getConflictPolicy())) {
            errors.add("Invalid conflictPolicy: " + req.getConflictPolicy());
        }

        if (req.getExecutionMode() != null && !SUPPORTED_EXECUTION_MODES.contains(req.getExecutionMode())) {
            errors.add("Invalid executionMode: " + req.getExecutionMode());
        }

        if (req.getEffectiveFrom() != null && req.getEffectiveTo() != null && req.getEffectiveTo().isBefore(req.getEffectiveFrom())) {
            errors.add("effectiveTo cannot be before effectiveFrom.");
        }

        // Validate conditions
        if (req.getConditions() != null) {
            validateConditionNode(req.getConditions(), req.getCompanyId(), errors, 0);
        }

        // Validate actions
        if (req.getActions() == null || req.getActions().isEmpty()) {
            errors.add("At least one action is required in a workflow rule.");
        } else if (req.getActions().size() > MAX_ACTIONS_PER_RULE) {
            errors.add("Rule exceeds maximum allowed actions (" + MAX_ACTIONS_PER_RULE + ") per execution (INV-AUT-01).");
        } else {
            validateActions(req.getActions(), req, currentRuleId, errors, warnings);
        }

        return RuleValidationResultDto.builder()
                .valid(errors.isEmpty())
                .errors(errors)
                .warnings(warnings)
                .build();
    }

    private void validateConditionNode(ConditionNodeDto node, String ruleCompanyId, List<String> errors, int depth) {
        if (depth > MAX_CONDITION_DEPTH) {
            errors.add("Condition tree exceeds maximum depth of " + MAX_CONDITION_DEPTH + ".");
            return;
        }

        if (node.getOperator() != null && !node.getOperator().isBlank()) {
            String op = node.getOperator().toUpperCase(Locale.ROOT);
            if (!"AND".equals(op) && !"OR".equals(op) && !"NOT".equals(op)) {
                errors.add("Invalid combinator operator: " + op + " (only AND / OR / NOT allowed).");
            }
            if (node.getChildren() != null) {
                for (ConditionNodeDto child : node.getChildren()) {
                    validateConditionNode(child, ruleCompanyId, errors, depth + 1);
                }
            }
        } else {
            // Leaf node validation
            String field = node.getField();
            if (field == null || !ALLOWLISTED_FIELDS.contains(field)) {
                errors.add("Invalid or unallowlisted field in condition: " + field);
            }

            String op = node.getConditionOperator();
            if (op == null || !SUPPORTED_OPERATORS.contains(op.toUpperCase(Locale.ROOT))) {
                errors.add("Unsupported operator in condition: " + op);
            }

            if (op != null && !"IS_EMPTY".equalsIgnoreCase(op) && !"IS_NOT_EMPTY".equalsIgnoreCase(op) && node.getValue() == null) {
                errors.add("Condition on field " + field + " with operator " + op + " requires a non-null comparison value.");
            }

            if (node.getValue() != null) {
                String valStr = node.getValue().toString();
                if (containsDangerousExpression(valStr)) {
                    errors.add("Condition value on field " + field + " contains prohibited script or expression injection syntax (INV-AUT-01).");
                }
                if ("BEFORE_TIMESTAMP".equalsIgnoreCase(op) || "AFTER_TIMESTAMP".equalsIgnoreCase(op)) {
                    if (!isValidTimestamp(valStr)) {
                        errors.add("Condition on field " + field + " with operator " + op + " requires a valid ISO-8601 timestamp.");
                    }
                }
                if ("DURATION_EXCEEDS_MINUTES".equalsIgnoreCase(op)) {
                    try {
                        double mins = Double.parseDouble(valStr);
                        if (mins < 0) {
                            errors.add("DURATION_EXCEEDS_MINUTES threshold must be non-negative.");
                        }
                    } catch (NumberFormatException ex) {
                        errors.add("DURATION_EXCEEDS_MINUTES requires a numeric minutes threshold.");
                    }
                }
                // Cross-tenant reference check in condition
                if ("ticket.companyId".equals(field) && ruleCompanyId != null && !ruleCompanyId.isBlank() && !"ALL".equalsIgnoreCase(ruleCompanyId)) {
                    if ("EQUALS".equalsIgnoreCase(op) && !ruleCompanyId.equalsIgnoreCase(valStr)) {
                        errors.add("Cross-tenant condition reference blocked: rule scoped to " + ruleCompanyId + " cannot target company " + valStr + " (INV-AUT-08).");
                    }
                }
            }
        }
    }

    private void validateActions(List<AutomationActionDto> actions, CreateRuleRequest req, String currentRuleId, List<String> errors, List<String> warnings) {
        int queueAssigns = 0;
        int agentAssigns = 0;

        for (int i = 0; i < actions.size(); i++) {
            AutomationActionDto action = actions.get(i);
            String type = action.getActionType();
            if (type == null || !SUPPORTED_ACTIONS.contains(type)) {
                errors.add("Action #" + (i + 1) + " has unknown or unsupported actionType: " + type);
                continue;
            }

            Map<String, Object> params = action.getParameters() != null ? action.getParameters() : Collections.emptyMap();
            for (Map.Entry<String, Object> entry : params.entrySet()) {
                if (entry.getValue() != null && containsDangerousExpression(entry.getValue().toString())) {
                    errors.add("Action #" + (i + 1) + " parameter '" + entry.getKey() + "' contains prohibited script or expression syntax (INV-AUT-01).");
                }
            }

            // Cross-tenant action parameter guard
            if (params.containsKey("companyId") && req.getCompanyId() != null && !req.getCompanyId().isBlank() && !"ALL".equalsIgnoreCase(req.getCompanyId())) {
                String targetCompany = String.valueOf(params.get("companyId"));
                if (!req.getCompanyId().equalsIgnoreCase(targetCompany)) {
                    errors.add("Action #" + (i + 1) + " references cross-tenant companyId '" + targetCompany + "' outside rule scope '" + req.getCompanyId() + "' (INV-AUT-08).");
                }
            }

            switch (type) {
                case "ASSIGN_TO_QUEUE" -> {
                    queueAssigns++;
                    if (!params.containsKey("queueId") || params.get("queueId") == null || params.get("queueId").toString().isBlank()) {
                        errors.add("ASSIGN_TO_QUEUE action requires parameter 'queueId'.");
                    }
                }
                case "ASSIGN_TO_AGENT" -> {
                    agentAssigns++;
                    if (!params.containsKey("agentId") || params.get("agentId") == null) {
                        errors.add("ASSIGN_TO_AGENT action requires parameter 'agentId'.");
                    }
                }
                case "ASSIGN_WORKLOAD_AWARE" -> {
                    agentAssigns++;
                    if ((!params.containsKey("queueId") || params.get("queueId") == null || params.get("queueId").toString().isBlank())
                            && (!params.containsKey("fallbackQueueId") || params.get("fallbackQueueId") == null || params.get("fallbackQueueId").toString().isBlank())) {
                        errors.add("ASSIGN_WORKLOAD_AWARE action requires 'queueId' or 'fallbackQueueId'.");
                    }
                }
                case "CHANGE_PRIORITY" -> {
                    if (!params.containsKey("priority") || params.get("priority") == null || params.get("priority").toString().isBlank()) {
                        errors.add("CHANGE_PRIORITY action requires parameter 'priority'.");
                    }
                }
                case "CHANGE_CATEGORY" -> {
                    if (!params.containsKey("categoryCode") && !params.containsKey("categoryId")) {
                        errors.add("CHANGE_CATEGORY action requires 'categoryCode' or 'categoryId'.");
                    }
                }
                case "ADD_TAG" -> {
                    if (!params.containsKey("tag") || params.get("tag") == null || params.get("tag").toString().isBlank()) {
                        errors.add("ADD_TAG action requires parameter 'tag'.");
                    }
                }
                case "ADD_INTERNAL_NOTE" -> {
                    if (!params.containsKey("noteText") || params.get("noteText") == null || params.get("noteText").toString().isBlank()) {
                        errors.add("ADD_INTERNAL_NOTE action requires parameter 'noteText'.");
                    }
                }
                case "TRIGGER_SLA_WARNING" -> {
                    if (!params.containsKey("warningMessage") || params.get("warningMessage") == null || params.get("warningMessage").toString().isBlank()) {
                        errors.add("TRIGGER_SLA_WARNING action requires parameter 'warningMessage'.");
                    }
                }
                case "TRIGGER_ESCALATION" -> {
                    if (!params.containsKey("escalationReason") || params.get("escalationReason") == null || params.get("escalationReason").toString().isBlank()) {
                        errors.add("TRIGGER_ESCALATION action requires parameter 'escalationReason'.");
                    }
                }
                case "REQUEST_NOTIFICATION" -> {
                    if (!params.containsKey("title") || !params.containsKey("message")
                            || params.get("title") == null || params.get("message") == null) {
                        errors.add("REQUEST_NOTIFICATION action requires 'title' and 'message' parameters.");
                    }
                }
                case "SEND_CUSTOMER_REMINDER" -> {
                    if (!params.containsKey("message") || params.get("message") == null || params.get("message").toString().isBlank()) {
                        errors.add("SEND_CUSTOMER_REMINDER action requires parameter 'message'.");
                    }
                }
                case "EXECUTE_CHILD_WORKFLOW" -> {
                    Object childIdObj = params.get("targetRuleId");
                    if (childIdObj == null || childIdObj.toString().isBlank()) {
                        errors.add("EXECUTE_CHILD_WORKFLOW action requires parameter 'targetRuleId'.");
                    } else if (currentRuleId != null && currentRuleId.equalsIgnoreCase(childIdObj.toString().trim())) {
                        errors.add("Circular workflow dependency rejected: EXECUTE_CHILD_WORKFLOW cannot reference its own ruleId '" + currentRuleId + "' (INV-AUT-04).");
                    }
                }
                case "REQUEST_HUMAN_REVIEW" -> {
                    if (!params.containsKey("reviewReason") || params.get("reviewReason") == null || params.get("reviewReason").toString().isBlank()) {
                        errors.add("REQUEST_HUMAN_REVIEW action requires parameter 'reviewReason'.");
                    }
                }
                case "CLOSE_TICKET" -> {
                    if (!params.containsKey("resolutionSummary") || params.get("resolutionSummary") == null || params.get("resolutionSummary").toString().isBlank()) {
                        errors.add("CLOSE_TICKET action requires parameter 'resolutionSummary'.");
                    }
                    boolean explicitDestructiveFlag = Boolean.parseBoolean(String.valueOf(params.getOrDefault("confirmAutoClose", "false")));
                    if (!explicitDestructiveFlag) {
                        errors.add("CLOSE_TICKET is a high-impact destructive action and requires parameter 'confirmAutoClose'=true and rule approval (INV-AUT-02).");
                    }
                }
            }
        }

        if (queueAssigns > 1) {
            warnings.add("Rule specifies multiple ASSIGN_TO_QUEUE actions; earlier assignments will be overridden.");
        }
        if (agentAssigns > 1) {
            warnings.add("Rule specifies multiple agent assignment actions; earlier assignments will be overridden.");
        }
    }

    public boolean containsDangerousExpression(String text) {
        if (text == null || text.isBlank()) return false;
        String lower = text.toLowerCase(Locale.ROOT);
        for (String token : DANGEROUS_EXPRESSION_TOKENS) {
            if (lower.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private boolean isValidTimestamp(String str) {
        if (str == null || str.isBlank()) return false;
        try {
            Instant.parse(str.trim());
            return true;
        } catch (Exception e1) {
            try {
                LocalDateTime.parse(str.trim());
                return true;
            } catch (Exception e2) {
                return false;
            }
        }
    }
}
