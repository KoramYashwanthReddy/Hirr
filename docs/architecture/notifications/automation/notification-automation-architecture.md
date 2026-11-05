# Module 33: Notification Automation Architecture

## 1. Overview and Architectural Purpose
The **HirrApp Notification Automation Engine** provides an event-driven, declarative rule execution system embedded directly within `hyrrapp-notification-service`. It automates business notification triggers, workflow reminders, and lifecycle-driven messaging across tenant recruitment workflows, interview scheduling, and subscription events without introducing external heavy orchestration tools or unverified distributed dependencies.

The architecture emphasizes:
1. **Zero Unverified Code Execution**: Elimination of SpEL, JavaScript eval, dynamic Groovy, or raw SQL interpreters. All condition evaluation is strictly declarative via typed abstract syntax trees (ASTs).
2. **Deterministic Multi-Tenant Isolation**: Hard boundaries enforced through database constraints, repository query parameters (`tenant_id = :tenantId`), and `InternalTenantContext`.
3. **Strict Resource and Recursion Safeguards**: AST depth constrained to $\le 5$ levels, condition counts constrained to $\le 20$ conditions per rule, and strict identifier validation regex `^[a-zA-Z0-9_.-]+$`.
4. **Idempotency and Exactly-Once Execution Semantics**: Unique compound deduplication keys (`exec-${ruleKey}-v${version}-${eventId}`) recorded transactionally before notification dispatch.
5. **Seamless Pipeline Integration**: Direct handoff to existing Notification Service dispatch pipelines (`notificationService.createNotification`), which immediately routes into Module 26-29 Entitlements, Module 31 Relevance, Priority & Channel Selection, and Module 32 Policy Explainability.

---

## 2. Component Architecture & System Boundaries

```mermaid
flowchart TD
    subgraph EventSources ["Inbound Event Ingestion"]
        E1["Domain Event / Canonical Envelope"]
        E2["Recruitment / Interview Events"]
        E3["Subscription Lifecycle Events"]
    end

    subgraph MessagingLayer ["Messaging & Consumer Boundary"]
        C1["NotificationDomainEventConsumer"]
    end

    subgraph AutomationEngine ["Module 33: Notification Automation Engine"]
        AE["NotificationAutomationEngine"]
        ACE["AutomationConditionEvaluator (Safe Declarative AST)"]
        ARV["AutomationRuleValidator (Depth <= 5, Count <= 20)"]
        NSW["NotificationScheduledWorkflowManager (UTC Normalized)"]
        ARR["NotificationAutomationRuleRepository"]
        AER["NotificationAutomationExecutionRepository"]
    end

    subgraph DownstreamPipelines ["Notification & Governance Pipelines"]
        NS["NotificationService.createNotification(...)"]
        ENT["Module 28: Entitlement Enforcement"]
        REL["Module 31: Relevance & Priority Evaluation"]
        CHAN["Module 31: Channel Selection & Fallback"]
        EXP["Module 32: Decision Explainability & Audit"]
        BJS["Module 24: BackgroundJobSchedulerService"]
    end

    EventSources -->|RabbitMQ / Outbox| C1
    C1 -->|Trigger Event Matching| AE
    AE -->|Parse & Validate AST| ACE
    ACE -->|Evaluate Conditions Safe Map Lookups| AE
    AE -->|Check Idempotency| AER
    AE -->|Increment & Save State| ARR
    AE -->|Dispatch Action| NS
    AE -->|Schedule Reminder Action| BJS
    NSW -->|Poll Due Workflows| AER
    NSW -->|Trigger Scheduled Rule Execution| AE
    NS --> ENT
    ENT --> REL
    REL --> CHAN
    CHAN --> EXP
```

### Component Roles & Responsibilities

| Component | Responsibility | Boundary / Package |
|---|---|---|
| `NotificationDomainEventConsumer` | Ingests raw domain events & canonical envelopes, extracts event metadata and passes them to the engine. | `com.hyrrapp.notification.messaging` |
| `NotificationAutomationEngine` | Orchestrates rule matching, execution idempotency checks, condition evaluation, template variable interpolation, and action execution. | `com.hyrrapp.notification.automation` |
| `AutomationConditionEvaluator` | Executes safe, deterministic comparison operations (`EQUALS`, `NOT_EQUALS`, `IN`, `NOT_IN`, `GREATER_THAN`, `LESS_THAN`, `CONTAINS`, `EXISTS`, etc.) on JSON payload structures without runtime code evaluation. | `com.hyrrapp.notification.automation` |
| `AutomationRuleValidator` | Validates rule names, keys, trigger types, actions, maximum AST depth ($\le 5$), maximum condition counts ($\le 20$), and field names against injection attacks. | `com.hyrrapp.notification.automation` |
| `NotificationScheduledWorkflowManager` | Manages recurring and delayed workflow schedules, normalizes all timestamps to UTC, monitors due workflows, and provides safe cancellation. | `com.hyrrapp.notification.automation` |
| `NotificationAutomationRuleService` | Manages rule creation, updates, automated version increments (`version++`), archiving, and dry-run evaluation testing. | `com.hyrrapp.notification.automation` |
| `AdminNotificationAutomationController` | Exposes authenticated REST endpoints under `/api/admin/notification-automation` and `/api/v1/admin/notification-automation` with RBAC enforcement (`COMPANY_ADMIN`, `SUPER_ADMIN`). | `com.hyrrapp.notification.automation` |

---

## 3. Data Flow & Execution Lifecycle

1. **Event Reception**: A domain event (e.g. `INTERVIEW_SCHEDULED`, `APPLICATION_STAGE_CHANGED`, `SUBSCRIPTION_UPGRADED`) arrives via `NotificationDomainEventConsumer`.
2. **Rule Selection**: `NotificationAutomationRuleRepository.findActiveRulesForEvent(tenantId, triggerType, eventType)` retrieves all active rules matching the event type and tenant.
3. **Idempotency Guard**: For each candidate rule, the engine computes `deduplicationKey = "exec-" + rule.getRuleKey() + "-v" + rule.getVersion() + "-" + eventId`. If an execution record with this key already exists, execution is skipped and marked `SKIPPED`.
4. **Declarative Evaluation**: The engine invokes `AutomationConditionEvaluator.evaluate(rule.getConditions(), eventPayload)`.
   - If conditions evaluate to `false`, an execution record is created with `status = SKIPPED` and `reason = "Conditions not met"`.
5. **Action Dispatch**: If conditions evaluate to `true`, the engine processes the defined actions:
   - `DISPATCH_NOTIFICATION`: Extracts recipients, interpolates `{variable}` placeholders against event payload keys, and constructs `CreateNotificationCommand`. Invokes `notificationService.createNotification(command)`.
   - `SCHEDULE_REMINDER`: Constructs a `ScheduleJobRequest` and dispatches to `BackgroundJobSchedulerService`.
   - `CANCEL_PENDING_NOTIFICATION`: Locates pending scheduled jobs or workflows by entity reference and marks them `CANCELLED`.
6. **Execution Audit**: Records an entry in `notification_automation_executions` with `status = COMPLETED`, runtime duration, and action output summary.

