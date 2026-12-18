# Module 139 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/support-automation-escalation-catalog.json`
```json
{
  "module": {
    "id": 139,
    "code": "MODULE-139",
    "phase": 139,
    "name": "Support Automation Rules, Event-Driven Workflows & Intelligent Escalation",
    "package": "com.hyrrapp.modules.support.automation",
    "migration": "V295_53__support_automation_rules_event_workflows_intelligent_escalation.sql"
  },
  "invariants": [
    {
      "id": "INV-AUT-01",
      "title": "Allowlisted Safe Condition & Action Evaluation (Zero Arbitrary Code Execution)",
      "description": "All rule conditions and actions must use allowlisted fields, structured operators, and registered action schemas. User-supplied JavaScript, SpEL, SQL, shell commands, or unbounded payloads (> 15 actions or depth > 10) are rejected.",
      "enforcementPoint": "RuleValidator & ConditionEvaluator"
    },
    {
      "id": "INV-AUT-02",
      "title": "Immutable Rule Version Pinning & Separation of Duties",
      "description": "Published rules execute against their immutable AutomationRuleVersionEntity snapshot so draft edits never alter active or in-progress executions. High-impact actions (e.g., CLOSE_TICKET) require explicit approval and rule authors cannot approve their own rules.",
      "enforcementPoint": "AutomationRuleServiceImpl & AutomationExecutionServiceImpl"
    },
    {
      "id": "INV-AUT-03",
      "title": "Deterministic Event Deduplication & Idempotency",
      "description": "Event-driven executions compute a deterministic idempotency key from (ruleId, versionNumber, eventId, targetEntityReference) and prevent duplicate ticket mutations, notifications, or escalations when events are re-delivered.",
      "enforcementPoint": "AutomationExecutionServiceImpl.processEvent & app_automation_event_dedup"
    },
    {
      "id": "INV-AUT-04",
      "title": "Loop Prevention, Provenance Tracking & Bounded Nesting",
      "description": "Tracks visited rule IDs and chainDepth (MAX_CHAIN_DEPTH = 5) across nested workflows and event cascades, rejecting self-referential or circular EXECUTE_CHILD_WORKFLOW chains.",
      "enforcementPoint": "RuleValidator & AutomationExecutionServiceImpl"
    },
    {
      "id": "INV-AUT-05",
      "title": "Workload-Aware Routing & Assignment Safeguards",
      "description": "Integrates with SupportAssignmentService, SupportQueueService, SupportRoutingService, and AgentWorkloadService. Respects tenant boundaries, active agent status, and capacity, falling back to fallbackQueueId or recording an explicit result when no eligible agent exists.",
      "enforcementPoint": "AutomationExecutionServiceImpl.dispatchAction"
    },
    {
      "id": "INV-AUT-06",
      "title": "SLA Engine Reuse, Paused-Clock Respect & Escalation Idempotency",
      "description": "Reuses TicketSlaClockService, SlaBreachDetectionService, and EscalationExecutionService. Suppresses SLA warning/breach escalations while the ticket SLA clock is PAUSED and prevents duplicate escalations for the same breach event.",
      "enforcementPoint": "AutomationExecutionServiceImpl & EscalationExecutionServiceImpl"
    },
    {
      "id": "INV-AUT-07",
      "title": "Honest Execution Outcomes, Partial Failure Representation & Bounded Retries",
      "description": "Never reports an execution as SUCCEEDED/COMPLETED when required actions fail. Distinguishes SUCCEEDED, PARTIALLY_SUCCEEDED, RETRY_PENDING, FAILED, CANCELLED, and SKIPPED, and retries only failed actions up to maxRetries (3).",
      "enforcementPoint": "AutomationExecutionServiceImpl"
    },
    {
      "id": "INV-AUT-08",
      "title": "Strict Tenant Isolation, Customer Communication Consent & Auditor Zero-Mutation Guard",
      "description": "Prevents cross-company rule management or cross-company ticket automation, checks customer communication consent before SEND_CUSTOMER_REMINDER, and enforces the Auditor Zero-Mutation Guard (ROLE_SUPPORT_AUDITOR read-only).",
      "enforcementPoint": "SupportSecurityEvaluator, AutomationRuleServiceImpl & AutomationExecutionServiceImpl"
    }
  ],
  "supportedTriggers": [
    "TICKET_CREATED",
    "TICKET_UPDATED",
    "TICKET_ASSIGNED",
    "TICKET_REASSIGNED",
    "TICKET_PRIORITY_CHANGED",
    "TICKET_STATUS_CHANGED",
    "TICKET_REOPENED",
    "TICKET_RESOLVED",
    "TICKET_CLOSED",
    "TICKET_CATEGORY_CHANGED",
    "SLA_WARNING_THRESHOLD_REACHED",
    "SLA_BREACHED",
    "TICKET_UNASSIGNED_DURATION_EXCEEDED",
    "TICKET_INACTIVE_DURATION_EXCEEDED",
    "CUSTOMER_RESPONSE_OVERDUE",
    "AGENT_RESPONSE_OVERDUE",
    "CUSTOMER_MESSAGE_RECEIVED",
    "AGENT_REPLY_SENT",
    "MESSAGE_DELIVERY_FAILED",
    "CONVERSATION_HANDED_OFF",
    "QUEUE_WORKLOAD_THRESHOLD_REACHED"
  ],
  "supportedOperators": [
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
  ],
  "supportedActions": [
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
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_53__support_automation_rules_event_workflows_intelligent_escalation.sql` (tables: app_automation_event_dedup, app_automation_escalation_records)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/automation/controller/SupportWorkflowAutomationController.java`
  - Endpoints: /api/v1/support/automation/api/v1/support/automation, /api/v1/support/automation/dashboard, /api/v1/support/automation/metadata, /api/v1/support/automation/rules, /api/v1/support/automation/rules/{ruleId}, /api/v1/support/automation/rules/{ruleId}/clone, /api/v1/support/automation/rules/{ruleId}/validate, /api/v1/support/automation/rules/{ruleId}/submit, /api/v1/support/automation/rules/{ruleId}/review, /api/v1/support/automation/rules/{ruleId}/publish, /api/v1/support/automation/rules/{ruleId}/pause, /api/v1/support/automation/rules/{ruleId}/resume, /api/v1/support/automation/rules/{ruleId}/retire, /api/v1/support/automation/rules/{ruleId}/versions, /api/v1/support/automation/rules/{ruleId}/versions/{versionNumber}, /api/v1/support/automation/rules/{ruleId}/approvals, /api/v1/support/automation/rules/{ruleId}/execute, /api/v1/support/automation/rules/{ruleId}/dry-run, /api/v1/support/automation/events, /api/v1/support/automation/executions, /api/v1/support/automation/executions/{executionId}, /api/v1/support/automation/executions/{executionId}/actions, /api/v1/support/automation/executions/{executionId}/retry, /api/v1/support/automation/executions/{executionId}/cancel, /api/v1/support/automation/escalations
  - Methods: getDashboard, getMetadataRegistry, searchRules, getRule, createDraft, updateDraft, cloneRule, validateRule, submitForApproval, reviewRule, publishRule, pauseRule, resumeRule, retireRule, getRuleVersions, getRuleVersion, getRuleApprovals, executeRule, dryRun, ingestEvent, searchExecutions, getExecution, getActionExecutions, retryExecution, cancelExecution
- `src/main/java/com/hyrrapp/modules/support/automation/engine/ConditionEvaluator.java`
  - Constants: MAX_EVALUATION_DEPTH = 10
  - Methods: evaluate, evaluate, extractFieldValue, extractFieldValue
- `src/main/java/com/hyrrapp/modules/support/automation/engine/RuleValidator.java`
  - Constants: MAX_CONDITION_DEPTH = 10; MAX_EVALUATION_DEPTH = 10; MAX_ACTIONS_PER_RULE = 15; SUPPORTED_TRIGGERS = Set.of(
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
    ); ALLOWLISTED_FIELDS = Set.of(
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
    ); SUPPORTED_OPERATORS = Set.of(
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
    ); SUPPORTED_ACTIONS = Set.of(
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
    ); SUPPORTED_CONFLICT_POLICIES = Set.of(
            "STOP_AFTER_FIRST_MATCH",
            "EXECUTE_ALL_MATCHING"
    ); SUPPORTED_EXECUTION_MODES = Set.of(
            "AUTOMATIC",
            "MANUAL_RUN",
            "DRY_RUN"
    ); DANGEROUS_EXPRESSION_TOKENS = List.of(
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
            "
  - Methods: validate, validate, containsDangerousExpression
- `src/main/java/com/hyrrapp/modules/support/automation/service/impl/AutomationExecutionServiceImpl.java`
  - Constants: MAX_CHAIN_DEPTH = 5; DEFAULT_MAX_RETRIES = 3
  - Methods: executeRule, dryRun, processEvent, retryExecution, cancelExecution, getEscalationRecords, getExecution, searchExecutions, getActionExecutions
