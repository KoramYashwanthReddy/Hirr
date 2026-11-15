# Module 139 — Support Automation Rules, Event-Driven Workflows & Intelligent Escalation: Phase One Repository Audit & Implementation Map

## 1. Repository Audit Findings

### 1.1 Existing Support Automation & Workflow Infrastructure Inspected
- **Existing Support Workflow Automation (`com.hyrrapp.modules.support.automation`, Module 91)**:
  - `AutomationRuleEntity`, `AutomationRuleVersionEntity`, `AutomationRuleApprovalEntity`, `AutomationExecutionEntity`, `AutomationActionExecutionEntity`, and `AutomationAuditEventEntity` (`V295_5__support_workflow_automation_service_and_configurable_rule_execution.sql`).
  - `RuleValidator`, `ConditionEvaluator`, `AutomationRuleServiceImpl`, `AutomationExecutionServiceImpl`, `AutomationMetadataServiceImpl`, `AutomationDashboardServiceImpl`, and `SupportWorkflowAutomationController` (`/api/v1/support/automation`).
  - Supports baseline `TICKET_CREATED..TICKET_CATEGORY_CHANGED` triggers, basic `AND`/`OR` combinators, and basic actions (`ASSIGN_TO_QUEUE`, `ASSIGN_TO_AGENT`, `CHANGE_PRIORITY`, `ADD_TAG`, `ADD_INTERNAL_NOTE`, `TRIGGER_ESCALATION`, `REQUEST_NOTIFICATION`).
- **Existing Support Ticket & Lifecycle Services (`com.hyrrapp.modules.support.ticket`)**:
  - `SupportTicketService` (`findTicketByReference`, `updateTicketClassification`, `transitionTicketStatus`, `getAvailableTransitions`) and `TicketDto`.
- **Existing Queue Routing, Agent Assignment & Workload Services (`com.hyrrapp.modules.support.queue`, `assignment`, `workload`)**:
  - `SupportQueueService` and `SupportRoutingService` (`manualRerouteTicket`, `evaluateAndRouteTicket`).
  - `SupportAssignmentService` (`assignTicket`, `transferTicket`, `getCurrentAssignment`, `getEligibleAgents`).
  - `AgentWorkloadService` (`getAgentWorkload`, `getTeamWorkloadSummary`, `getAssignmentRecommendations`) — ranks candidates deterministically by eligibility, suitability score, active ticket load, and verified skills.
- **Existing SLA Clocks, Deadlines & Escalation Engine (`com.hyrrapp.modules.support.sla`, `escalation`)**:
  - `TicketSlaClockService` (`getClocksForTicket` — tracks `SlaClockState.RUNNING`, `PAUSED`, `COMPLETED`, `CANCELLED`).
  - `SlaDeadlineCalculationService` and `SlaBreachDetectionService` (`evaluateTicketBreaches`, `listBreaches`).
  - `EscalationPolicyService` and `EscalationExecutionService` (`triggerEscalation`, `getEscalationsForTicket`, `listEscalations`) — provides idempotent escalation creation (`uq_esc_trigger_event`), circular routing protection, and fallback target resolution.
- **Existing Notification & Omnichannel Services (`com.hyrrapp.modules.notification`, `com.hyrrapp.modules.support.omnichannel`)**:
  - `NotificationService` (`createNotification` with `idempotencyKey`) and `OmnichannelSupportContinuityService` (`getCustomerPreferences` for customer communication consent).
- **Existing Security & Authorization (`com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator`)**:
  - Enforces RBAC and the **Auditor Zero-Mutation Guard** (`ROLE_SUPPORT_AUDITOR` / `ROLE_SUPPORT_QUALITY_AUDITOR` strictly read-only).

---

## 2. Gaps Identified in Existing Module 91 Implementation

1. **Missing SLA, Inactivity, Communication, and Workload Event Triggers**:
   - `RuleValidator` only supported 8 ticket lifecycle triggers; it lacked `TICKET_REASSIGNED`, `TICKET_CLOSED`, `SLA_WARNING_THRESHOLD_REACHED`, `SLA_BREACHED`, `TICKET_UNASSIGNED_DURATION_EXCEEDED`, `TICKET_INACTIVE_DURATION_EXCEEDED`, `CUSTOMER_RESPONSE_OVERDUE`, `AGENT_RESPONSE_OVERDUE`, `CUSTOMER_MESSAGE_RECEIVED`, `AGENT_REPLY_SENT`, `MESSAGE_DELIVERY_FAILED`, `CONVERSATION_HANDED_OFF`, and `QUEUE_WORKLOAD_THRESHOLD_REACHED`.
2. **Missing Safe Condition Operators & Fields**:
   - `ConditionEvaluator` and `RuleValidator` lacked logical negation (`NOT`), timestamp/duration operators (`BEFORE_TIMESTAMP`, `AFTER_TIMESTAMP`, `DURATION_EXCEEDS_MINUTES`), SLA/time fields (`ticket.createdAt`, `ticket.updatedAt`, `ticket.slaState`, `ticket.unassignedMinutes`, `ticket.inactiveMinutes`, `ticket.customerResponseOverdueMinutes`), and explicit blocks against arbitrary expression/regex/script injection or excessive rule payload sizes.
3. **Missing Workload-Aware Routing, SLA Warning, Customer Reminder & Nested Workflow Actions**:
   - Lacked `ASSIGN_WORKLOAD_AWARE` (integrating `AgentWorkloadService.getAssignmentRecommendations` with fallback queue routing when no eligible agent has capacity), `TRIGGER_SLA_WARNING`, `SEND_CUSTOMER_REMINDER` (enforcing customer communication opt-in policy), `CLOSE_TICKET` (high-impact action requiring explicit `allowDestructiveAutoClose` + `requiresApproval = true`), `EXECUTE_CHILD_WORKFLOW` (bounded nested workflow with cycle detection), and `REQUEST_HUMAN_REVIEW`.
4. **Silent Failure Swallowing & Missing Retry/Cancel Lifecycle**:
   - `AutomationExecutionServiceImpl.dispatchAction` previously caught and logged exceptions from `routingService`, `assignmentService`, and `escalationService` while still returning `"SUCCESS"`, violating Rule 17 ("Do not claim that an automation ran successfully without execution evidence") and Section 12 ("Do not report the entire workflow as successful if required actions failed").
   - Lacked persistent event deduplication by `(rule_id, version_number, event_id, target_entity_reference)`, pinned immutable rule version execution when an enabled rule is later edited, bounded retry (`RETRY_PENDING`, `PARTIALLY_SUCCEEDED`, `CANCELLED`), and SLA paused-clock guard (`SlaClockState.PAUSED`).
5. **Frontend Administration UI Safe Rendering**:
   - `frontend/app/support-workflow-automation/dashboard.js` used `innerHTML` and lacked dedicated views for Module 139 event ingestion, retry/cancel controls, SLA escalation ledger, and rule cloning.

---

## 3. Module 139 Architecture & Invariants (`INV-AUT-01` .. `INV-AUT-08`)

- **`INV-AUT-01` (Allowlisted Safe Condition & Action Evaluation — Zero Arbitrary Code Execution)**:
  - Rejects any unallowlisted field, operator, action type, script/SQL/SpEL/regex injection token (`<script>`, `javascript:`, `eval(`, `Runtime.getRuntime`, `ProcessBuilder`, `${`, `#{`), condition depth `> 10`, or action count `> 15`.
- **`INV-AUT-02` (Immutable Version Pinning & Separation of Duties)**:
  - Executing a rule resolves and pins the published `AutomationRuleVersionEntity` snapshot (`VER-{ruleId}-{version}`) so subsequent draft edits never alter in-flight or active executions. High-impact rules (such as `CLOSE_TICKET` or `SEND_CUSTOMER_REMINDER`) require `requiresApproval = true`, and rule authors cannot approve their own rules.
- **`INV-AUT-03` (Event Idempotency & Duplicate Prevention)**:
  - Enforces deterministic deduplication key `DEDUP-{ruleId}-V{version}-{eventId}-{targetRef}`. Repeated deliveries of the same event return the existing execution (`deduplicated = true`) without re-running ticket mutations, notifications, or escalations.
- **`INV-AUT-04` (Loop Prevention, Chain Depth & Circular Workflow Detection)**:
  - Rejects self-referencing or circular `EXECUTE_CHILD_WORKFLOW` chains during validation and runtime, enforces `MAX_CHAIN_DEPTH = 5`, and tracks visited `ruleIds` in the execution provenance chain.
- **`INV-AUT-05` (Workload-Aware Routing & Assignment Safeguards)**:
  - Reuses `SupportAssignmentService`, `SupportQueueService`, `SupportRoutingService`, and `AgentWorkloadService`. Never invents availability/capacity metrics, blocks inactive or cross-tenant agents, prevents assignment ping-pong loops, and routes to a configured `fallbackQueueId` (or records `NO_ELIGIBLE_ASSIGNEE`) when no eligible agent has remaining capacity.
- **`INV-AUT-06` (SLA Calculation Reuse, Paused-Clock Respect & Escalation Idempotency)**:
  - Reuses `TicketSlaClockService`, `SlaBreachDetectionService`, and `EscalationExecutionService`. Skips SLA warning/breach escalations when the ticket's SLA clock is `PAUSED`, prevents duplicate escalations for the same breach event, and records the responsible `ruleId` and `versionNumber`.
- **`INV-AUT-07` (Honest Execution Outcomes, Partial Failure Tracking & Bounded Retries)**:
  - Never swallows downstream service exceptions. Distinguishes `SUCCEEDED` (`COMPLETED`), `PARTIALLY_SUCCEEDED` (`COMPLETED_WITH_ERRORS`), `RETRY_PENDING`, `FAILED`, `CANCELLED`, and `SKIPPED`. Supports bounded manual/scheduled retry (`maxRetries = 3`) and retries only failed/retry-eligible actions without re-running already succeeded actions.
- **`INV-AUT-08` (Backend Tenant Isolation, Customer Communication Policy & Auditor Zero-Mutation Guard)**:
  - Enforces company scope (`companyId`) on rule management, event ingestion, target queues/agents, and execution history queries. Enforces `ROLE_SUPPORT_AUDITOR` zero-mutation guard across all mutating endpoints.

---

## 4. Database Schema & Migration (`V295_53`)

- **Migration File**: `src/main/resources/db/manual/V295_53__support_automation_rules_event_workflows_intelligent_escalation.sql`
- **Tables Created / Extended**:
  - `aut_rules`, `aut_executions`, `app_automation_event_dedup`, `app_automation_escalation_records`

