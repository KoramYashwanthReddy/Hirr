# Module 33 — Workflow Automation Architecture & Event-Driven Engine

## 1. Executive Summary & Core Objectives
HirrApp Module 33 establishes an enterprise-grade, deterministic, event-driven Workflow Automation Service. Built natively on Java 21, Spring Boot, and PostgreSQL, Module 33 provides automated business logic orchestration across the recruitment lifecycle without introducing arbitrary code execution, external AI dependencies, or fragile runtime scripting.

Key architectural objectives achieved:
1. **Event-Driven Reactive Processing:** Listens to recruitment lifecycle events (applications, interviews, evaluations, offers, and governance alerts) emitted via transactional outbox.
2. **Declarative Rule Builder & Condition Engine:** Type-safe condition evaluation validating against strictly whitelisted fields and operators.
3. **Dry-Run Sandbox Simulation:** Evaluates trigger eligibility, condition matches, and simulated outcomes with guaranteed zero side-effects (`prohibitedSideEffectsPrevented: true`).
4. **Multi-Tier Emergency Controls & Kill Switches:** Three independent layers of operational safety: Global Kill Switch, Per-Action-Type Disablement, and Per-Workflow Pause with immutable audit logging.
5. **Strict Multi-Tenant Isolation:** Prevents cross-tenant workflow execution, ensuring data partitioning across enterprise companies.

```mermaid
flowchart TD
    subgraph Events["Event Ingestion Layer"]
        OutboxEvent["Transactional Outbox Event<br/>(OutboxEvent Entity)"]
        EventProcessor["EventProcessorImpl<br/>(Poller / Reliable Claims)"]
    end

    subgraph Emergency["Emergency Safety Gate"]
        GlobalSwitch{"Global Kill Switch Active?"}
        WorkflowPaused{"Workflow Paused?"}
        ActionDisabled{"Action Type Disabled?"}
    end

    subgraph Evaluation["Condition Evaluation & Rule Engine"]
        Rule["AutomationRule<br/>(Lifecycle: PUBLISHED)"]
        ConditionEval["ConditionEvaluator<br/>(Whitelisted Fields & Operators)"]
    end

    subgraph Dispatch["Action Dispatcher & Handlers"]
        ActionRegistry["AutomationActionRegistry"]
        NotificationHandler["NotificationActionHandler"]
        EmailHandler["EmailActionHandler"]
        TaskHandler["TaskActionHandler"]
    end

    subgraph Results["Execution & Audit Persistence"]
        ExecSuccess["AutomationExecution (SUCCESS)"]
        ExecBlocked["AutomationExecution (BLOCKED)"]
        AuditLog["WorkflowEmergencyAuditEntity"]
    end

    OutboxEvent --> EventProcessor
    EventProcessor --> GlobalSwitch
    GlobalSwitch -- "Yes" --> Abort[Halt Event Processing]
    GlobalSwitch -- "No" --> Rule
    Rule --> WorkflowPaused
    WorkflowPaused -- "Yes" --> Skip[Skip Workflow]
    WorkflowPaused -- "No" --> ActionDisabled
    ActionDisabled -- "Yes" --> ExecBlocked
    ActionDisabled -- "No" --> ConditionEval
    ConditionEval -- "Matched" --> ActionRegistry
    ActionRegistry --> NotificationHandler
    ActionRegistry --> EmailHandler
    ActionRegistry --> TaskHandler
    NotificationHandler --> ExecSuccess
    EmailHandler --> ExecSuccess
    TaskHandler --> ExecSuccess
```

## 2. Component Architecture
- **`EventProcessorImpl`:** Coordinates event processing batches. Checks global emergency controls prior to batch acquisition, evaluates rule eligibility, checks action-type disablements, and handles reliable distributed delivery claims.
- **`ConditionEvaluator`:** Evaluates JSON condition trees safely. Whitelists fields (`matchScore`, `score`, `stage`, `status`, etc.) and operators (`EQUALS`, `GREATER_THAN`, `IN`, `CONTAINS`, `IS_NOT_NULL`), preventing injection attacks.
- **`WorkflowDryRunService`:** Provides a sandboxed simulation engine that executes condition matching and produces action plans without persisting executions, sending messages, or mutating database records.
- **`WorkflowEmergencyControlService`:** Manages persisted kill switches and immutable audit records, maintaining real-time status across cluster nodes.
- **`WorkflowService`:** Enforces enterprise governance states (`DRAFT` -> `VALIDATING` -> `READY_FOR_APPROVAL` -> `APPROVED` -> `PUBLISHED` -> `PAUSED` -> `RETIRED`) and version increments on revision.

## 3. Technology Alignment
- **Java 21 LTS:** Pattern matching switch statements, virtual thread readiness, records, and strongly typed enums.
- **Spring Boot 3.x:** Dependency injection, Spring Security, REST controllers, and Spring Data JPA.
- **PostgreSQL 16:** Relational persistence with ACID transaction guarantees on port 5432.
- **Zero-AI Mandate:** Purely deterministic business rules; no generative AI or external LLM dependencies.

