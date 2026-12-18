# Module 91 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/support-workflow-automation-catalog.json`
```json
{
  "module": {
    "id": 91,
    "code": "MODULE-91",
    "name": "Support Workflow Automation Service & Configurable Rule Execution",
    "phase": 19,
    "phaseName": "Automation, Notifications & Integrations",
    "status": "ACTIVE",
    "version": "1.0.0"
  },
  "capabilities": {
    "workflowRules": {
      "enabled": true,
      "lifecycleStates": [
        "DRAFT",
        "VALIDATED",
        "PENDING_APPROVAL",
        "PUBLISHED",
        "PAUSED",
        "RETIRED"
      ],
      "immutableVersionedPublication": true,
      "approvalRequiredForConsequentialRules": true
    },
    "triggers": {
      "supportedEventTypes": [
        "TICKET_CREATED",
        "TICKET_UPDATED",
        "TICKET_ASSIGNED",
        "TICKET_PRIORITY_CHANGED",
        "TICKET_STATUS_CHANGED",
        "TICKET_RESOLVED",
        "TICKET_REOPENED",
        "TICKET_CATEGORY_CHANGED"
      ],
      "provenancePreserved": true
    },
    "conditionEvaluation": {
      "enabled": true,
      "allowlistedFields": [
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
        "ticket.tags"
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
        "STARTS_WITH"
      ],
      "booleanCombinators": [
        "AND",
        "OR"
      ],
      "arbitraryCodeExecutionProhibited": true,
      "sqlInjectionProhibited": true
    },
    "actionExecution": {
      "enabled": true,
      "supportedActions": [
        "ASSIGN_TO_QUEUE",
        "ASSIGN_TO_AGENT",
        "CHANGE_PRIORITY",
        "CHANGE_CATEGORY",
        "ADD_TAG",
        "ADD_INTERNAL_NOTE",
        "TRIGGER_ESCALATION",
        "REQUEST_NOTIFICATION"
      ],
      "canonicalServicesInvoked": true,
      "crossCompanyMutationsProhibited": true,
      "dryRunSupported": true
    },
    "rulePriorityAndConflictHandling": {
      "enabled": true,
      "deterministicOrdering": "PRIORITY_ASC_RULE_ID_ASC",
      "conflictPolicies": [
        "STOP_AFTER_FIRST_MATCH",
        "EXECUTE_ALL_MATCHING"
      ],
      "maxEventChainDepth": 5,
      "loopPreventionEnforced": true,
      "reentrantCycleDetection": true
    },
    "executionRecords": {
      "enabled": true,
      "ruleLevelRecordsPersisted": true,
      "actionLevelRecordsPersisted": true,
      "module95EvidenceExportable": true
    },
    "securityAndGovernance": {
      "auditorZeroMutationGuard": true,
      "roleSupportAuditorReadOnly": true,
      "separationOfDuties": {
        "authorCannotApproveOwnRule": true
      },
      "tenantIsolationStrict": true,
      "tamperEvidentAuditLedger": true
    }
  },
  "roles": {
    "SUPER_ADMIN": [
      "VIEW_ALL_RULES",
      "MANAGE_GLOBAL_RULES",
      "MANAGE_COMPANY_RULES",
      "PUBLISH_RULES",
      "APPROVE_RULES",
      "EXECUTE_RULES",
      "VIEW_EXECUTIONS"
    ],
    "ADMIN": [
      "VIEW_ALL_RULES",
      "MANAGE_GLOBAL_RULES",
      "MANAGE_COMPANY_RULES",
      "PUBLISH_RULES",
      "APPROVE_RULES",
      "EXECUTE_RULES",
      "VIEW_EXECUTIONS"
    ],
    "SUPPORT_ADMIN": [
      "VIEW_ALL_RULES",
      "MANAGE_GLOBAL_RULES",
      "MANAGE_COMPANY_RULES",
      "PUBLISH_RULES",
      "APPROVE_RULES",
      "EXECUTE_RULES",
      "VIEW_EXECUTIONS"
    ],
    "SUPPORT_MANAGER": [
      "VIEW_COMPANY_RULES",
      "CREATE_COMPANY_RULES",
      "EDIT_COMPANY_RULES",
      "EXECUTE_RULES",
      "VIEW_EXECUTIONS"
    ],
    "SUPPORT_TEAM_LEAD": [
      "VIEW_COMPANY_RULES",
      "EXECUTE_TEST_RULES",
      "VIEW_EXECUTIONS"
    ],
    "SUPPORT_AGENT": [
      "VIEW_PERMITTED_RULES"
    ],
    "SUPPORT_AUDITOR": [
      "READ_ONLY_AUDIT_ALL",
      "ZERO_MUTATION"
    ]
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_5__support_workflow_automation_service_and_configurable_rule_execution.sql` (tables: aut_rules, aut_rule_versions, aut_rule_approvals, aut_executions, aut_action_executions, aut_audit_events)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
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
