package com.hyrrapp.modules.support.automation.service.impl;

import com.hyrrapp.modules.support.automation.dto.*;
import com.hyrrapp.modules.support.automation.engine.RuleValidator;
import com.hyrrapp.modules.support.automation.service.AutomationMetadataService;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class AutomationMetadataServiceImpl implements AutomationMetadataService {

    @Override
    public AutomationMetadataRegistryDto getMetadataRegistry() {
        List<TriggerDefinitionDto> triggers = List.of(
                new TriggerDefinitionDto("TICKET_CREATED", "Ticket Created", "Fires when a new support ticket is submitted", "TICKET", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("TICKET_UPDATED", "Ticket Updated", "Fires when a ticket property is updated", "TICKET", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("TICKET_ASSIGNED", "Ticket Assigned", "Fires when a ticket ownership changes", "TICKET", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("TICKET_PRIORITY_CHANGED", "Ticket Priority Changed", "Fires when ticket priority or urgency changes", "TICKET", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("TICKET_STATUS_CHANGED", "Ticket Status Changed", "Fires when ticket lifecycle state transitions", "TICKET", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("TICKET_RESOLVED", "Ticket Resolved", "Fires when a ticket is marked resolved", "TICKET", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("TICKET_REOPENED", "Ticket Reopened", "Fires when a resolved ticket is reopened by customer", "TICKET", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("TICKET_CATEGORY_CHANGED", "Ticket Category Changed", "Fires when ticket classification changes", "TICKET", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("TICKET_REASSIGNED", "Ticket Reassigned", "Fires when a ticket is reassigned from one agent or queue to another", "TICKET", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("TICKET_ESCALATED", "Ticket Escalated", "Fires when a ticket undergoes manual or automated escalation", "TICKET", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("TICKET_CLOSED", "Ticket Closed", "Fires when a ticket transitions to terminal CLOSED state", "TICKET", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("SLA_WARNING_THRESHOLD_REACHED", "SLA Warning Threshold Reached", "Fires when an active ticket SLA clock crosses its warning threshold", "SLA", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("SLA_BREACHED", "SLA Breached", "Fires when an active ticket SLA response or resolution clock breaches", "SLA", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("TICKET_UNASSIGNED_DURATION_EXCEEDED", "Unassigned Duration Exceeded", "Fires when an open ticket remains unassigned past configured threshold", "TIMER", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("TICKET_INACTIVE_DURATION_EXCEEDED", "Ticket Inactive Duration Exceeded", "Fires when no agent or customer activity occurs within threshold", "TIMER", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("CUSTOMER_RESPONSE_OVERDUE", "Customer Response Overdue", "Fires when a ticket in WAITING_FOR_CUSTOMER exceeds response reminder window", "TIMER", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("AGENT_RESPONSE_OVERDUE", "Agent Response Overdue", "Fires when a customer reply awaits agent response beyond threshold", "TIMER", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("CUSTOMER_MESSAGE_RECEIVED", "Customer Message Received", "Fires when a customer sends an inbound message on any channel", "CONVERSATION", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("AGENT_REPLY_SENT", "Agent Reply Sent", "Fires when a support agent sends an outbound reply", "CONVERSATION", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("MESSAGE_DELIVERY_FAILED", "Message Delivery Failed", "Fires when an outbound omnichannel message fails delivery", "CONVERSATION", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("CONVERSATION_HANDED_OFF", "Conversation Handed Off", "Fires when a conversation is handed off across channels or agents", "CONVERSATION", List.of("all"), List.of("all")),
                new TriggerDefinitionDto("QUEUE_WORKLOAD_THRESHOLD_REACHED", "Queue Workload Threshold Reached", "Fires when queue backlog or agent utilization crosses threshold", "WORKLOAD", List.of("all"), List.of("all"))
        );

        List<ConditionFieldDefinitionDto> fields = List.of(
                new ConditionFieldDefinitionDto("ticket.status", "Ticket Status", "ENUM", List.of("EQUALS", "NOT_EQUALS", "IN", "NOT_IN"), List.of("OPEN", "ASSIGNED", "IN_PROGRESS", "WAITING_FOR_CUSTOMER", "WAITING_FOR_INTERNAL_INFO", "ESCALATED", "RESOLVED", "CLOSED", "REOPENED")),
                new ConditionFieldDefinitionDto("ticket.priority", "Ticket Priority", "ENUM", List.of("EQUALS", "NOT_EQUALS", "IN", "NOT_IN"), List.of("LOW", "MEDIUM", "HIGH", "URGENT", "CRITICAL")),
                new ConditionFieldDefinitionDto("ticket.severity", "Ticket Severity", "ENUM", List.of("EQUALS", "NOT_EQUALS", "IN", "NOT_IN"), List.of("LOW", "MEDIUM", "HIGH", "CRITICAL")),
                new ConditionFieldDefinitionDto("ticket.urgency", "Ticket Urgency", "ENUM", List.of("EQUALS", "NOT_EQUALS", "IN", "NOT_IN"), List.of("LOW", "MEDIUM", "HIGH", "CRITICAL")),
                new ConditionFieldDefinitionDto("ticket.customerImpact", "Customer Impact", "ENUM", List.of("EQUALS", "NOT_EQUALS", "IN", "NOT_IN"), List.of("INDIVIDUAL", "TEAM", "ORGANIZATION", "CRITICAL_BUSINESS_HALT")),
                new ConditionFieldDefinitionDto("ticket.channel", "Support Channel", "ENUM", List.of("EQUALS", "NOT_EQUALS", "IN", "NOT_IN"), List.of("WEB_PORTAL", "EMAIL", "LIVE_CHAT", "IN_APP", "SLACK", "API")),
                new ConditionFieldDefinitionDto("ticket.categoryCode", "Category Code", "STRING", List.of("EQUALS", "NOT_EQUALS", "IN", "NOT_IN", "STARTS_WITH", "CONTAINS"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.subcategoryCode", "Subcategory Code", "STRING", List.of("EQUALS", "NOT_EQUALS", "IN", "NOT_IN", "STARTS_WITH", "CONTAINS"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.assignedQueueId", "Assigned Queue ID", "STRING", List.of("EQUALS", "NOT_EQUALS", "IS_EMPTY", "IS_NOT_EMPTY"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.assignedTeamId", "Assigned Team ID", "STRING", List.of("EQUALS", "NOT_EQUALS", "IS_EMPTY", "IS_NOT_EMPTY"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.assignedAgentId", "Assigned Agent ID", "NUMBER", List.of("EQUALS", "NOT_EQUALS", "IS_EMPTY", "IS_NOT_EMPTY"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.companyId", "Company ID", "STRING", List.of("EQUALS", "NOT_EQUALS", "IN", "NOT_IN"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.subject", "Ticket Subject", "STRING", List.of("EQUALS", "NOT_EQUALS", "CONTAINS", "STARTS_WITH"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.tags", "Ticket Tags", "ARRAY", List.of("CONTAINS", "IS_EMPTY", "IS_NOT_EMPTY"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.slaState", "SLA Clock State", "ENUM", List.of("EQUALS", "NOT_EQUALS", "IN", "NOT_IN"), List.of("RUNNING", "PAUSED", "WARNING", "BREACHED", "COMPLETED")),
                new ConditionFieldDefinitionDto("ticket.escalationLevel", "Escalation Level", "NUMBER", List.of("EQUALS", "NOT_EQUALS", "GREATER_THAN", "GREATER_THAN_OR_EQUAL", "LESS_THAN", "LESS_THAN_OR_EQUAL"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.reopenCount", "Reopen Count", "NUMBER", List.of("EQUALS", "NOT_EQUALS", "GREATER_THAN", "GREATER_THAN_OR_EQUAL", "LESS_THAN", "LESS_THAN_OR_EQUAL"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.inactivityMinutes", "Inactivity Duration (Minutes)", "NUMBER", List.of("GREATER_THAN", "GREATER_THAN_OR_EQUAL", "LESS_THAN", "LESS_THAN_OR_EQUAL", "DURATION_EXCEEDS_MINUTES"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.unassignedMinutes", "Unassigned Duration (Minutes)", "NUMBER", List.of("GREATER_THAN", "GREATER_THAN_OR_EQUAL", "LESS_THAN", "LESS_THAN_OR_EQUAL", "DURATION_EXCEEDS_MINUTES"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.createdAt", "Created Timestamp", "TIMESTAMP", List.of("BEFORE_TIMESTAMP", "AFTER_TIMESTAMP", "DURATION_EXCEEDS_MINUTES"), Collections.emptyList()),
                new ConditionFieldDefinitionDto("ticket.updatedAt", "Updated Timestamp", "TIMESTAMP", List.of("BEFORE_TIMESTAMP", "AFTER_TIMESTAMP", "DURATION_EXCEEDS_MINUTES"), Collections.emptyList())
        );

        List<ActionTypeDefinitionDto> actions = List.of(
                new ActionTypeDefinitionDto("ASSIGN_TO_QUEUE", "Assign to Queue", "Routes ticket to a target support queue", Map.of("queueId", "STRING", "reason", "STRING"), List.of("queueId"), true),
                new ActionTypeDefinitionDto("ASSIGN_TO_AGENT", "Assign to Agent", "Assigns ticket ownership to an agent", Map.of("agentId", "NUMBER", "reason", "STRING", "overrideExistingAssignee", "BOOLEAN"), List.of("agentId"), true),
                new ActionTypeDefinitionDto("ASSIGN_WORKLOAD_AWARE", "Workload-Aware Assignment", "Routes ticket to the highest-suitability eligible agent with available capacity or fallback queue", Map.of("fallbackQueueId", "STRING", "overrideExistingAssignee", "BOOLEAN"), Collections.emptyList(), true),
                new ActionTypeDefinitionDto("CHANGE_PRIORITY", "Change Priority", "Updates ticket priority", Map.of("priority", "STRING", "overrideReason", "STRING"), List.of("priority"), true),
                new ActionTypeDefinitionDto("CHANGE_CATEGORY", "Change Category", "Updates ticket category/subcategory", Map.of("categoryCode", "STRING", "subcategoryCode", "STRING"), List.of("categoryCode"), true),
                new ActionTypeDefinitionDto("ADD_TAG", "Add Tag", "Appends a tag to the ticket", Map.of("tag", "STRING"), List.of("tag"), true),
                new ActionTypeDefinitionDto("ADD_INTERNAL_NOTE", "Add Internal Note", "Records a private internal note", Map.of("noteText", "STRING"), List.of("noteText"), false),
                new ActionTypeDefinitionDto("TRIGGER_SLA_WARNING", "Trigger SLA Warning", "Dispatches an SLA warning alert when SLA clock is active", Map.of("warningMessage", "STRING"), List.of("warningMessage"), false),
                new ActionTypeDefinitionDto("TRIGGER_ESCALATION", "Trigger Escalation", "Initiates support escalation protocol with paused-clock and duplicate-breach protection", Map.of("escalationReason", "STRING", "targetLevel", "STRING", "targetQueueId", "STRING"), List.of("escalationReason"), false),
                new ActionTypeDefinitionDto("REQUEST_NOTIFICATION", "Request Notification", "Dispatches an alert via notification service", Map.of("recipientUserId", "NUMBER", "title", "STRING", "message", "STRING"), List.of("title", "message"), false),
                new ActionTypeDefinitionDto("SEND_CUSTOMER_REMINDER", "Send Customer Reminder", "Sends a policy-checked customer response reminder honoring channel consent", Map.of("message", "STRING", "channel", "STRING"), List.of("message"), false),
                new ActionTypeDefinitionDto("EXECUTE_CHILD_WORKFLOW", "Execute Child Workflow", "Chains execution to another published rule with cycle and max-depth protection", Map.of("targetRuleId", "STRING"), List.of("targetRuleId"), false),
                new ActionTypeDefinitionDto("REQUEST_HUMAN_REVIEW", "Request Human Review", "Flags ticket for supervisor review with an internal audit note", Map.of("reviewReason", "STRING"), List.of("reviewReason"), false),
                new ActionTypeDefinitionDto("CLOSE_TICKET", "Close Ticket (Requires Approval)", "Transitions ticket to CLOSED when rule is approved and confirmAutoClose=true", Map.of("resolutionSummary", "STRING", "confirmAutoClose", "BOOLEAN"), List.of("resolutionSummary", "confirmAutoClose"), true)
        );

        return AutomationMetadataRegistryDto.builder()
                .supportedTriggers(triggers)
                .allowlistedFields(fields)
                .supportedOperators(new ArrayList<>(RuleValidator.SUPPORTED_OPERATORS))
                .supportedActions(actions)
                .conflictPolicies(new ArrayList<>(RuleValidator.SUPPORTED_CONFLICT_POLICIES))
                .executionModes(new ArrayList<>(RuleValidator.SUPPORTED_EXECUTION_MODES))
                .build();
    }
}
