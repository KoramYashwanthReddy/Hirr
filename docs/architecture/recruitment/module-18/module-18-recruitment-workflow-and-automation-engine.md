# Module 18 — Recruitment Workflow & Automation Engine Architecture

## 1. Executive Summary

Module 18 establishes the enterprise **Recruitment Workflow, Task Assignment & Automation Engine** in HirrApp. Building upon the recruitment foundation established in Modules 11–17, Module 18 introduces configurable recruitment workflow rules, task lifecycle assignment/reassignment, SLA tracking, automated overdue detection, and seamless lifecycle integration.

In strict compliance with architectural governance:
- **Sole Source of State Transitions**: All state changes to candidate applications are delegated exclusively to Module 14 (`ApplicationLifecycleEngine.executeTransition(...)`). No auxiliary lifecycle engines exist.
- **Zero AI Dependency**: All workflow rules, trigger evaluations, and routing criteria are 100% deterministic, transparent, and auditable.
- **Multi-Tenant Isolation**: Strict tenant scoping ensures tasks, applications, workflows, and audit records remain isolated by `companyId`.
- **ATS & SLA Integration**: Real-time SLA metrics (screening turnaround, decision speed, compliance percentages) and overdue task scanning integrate directly with the Module 15 ATS workspace.

---

## 2. High-Level Architecture & Domain Topology

```mermaid
flowchart TD
    subgraph TriggerSources["1. Trigger Sources"]
        T1["Candidate Application Submitted"]
        T2["Candidate Screening Evaluated"]
        T3["Interview Feedback Logged"]
        T4["Manual Recruiter Action"]
        T5["Scheduled SLA Scanner"]
    end

    subgraph WorkflowEngine["2. Recruitment Workflow Automation Engine"]
        W1["RecruitmentWorkflowController"]
        W2["RecruitmentWorkflowAutomationService"]
        W3["Deterministic Rule Evaluation"]
    end

    subgraph TaskEngine["3. Task Management Engine"]
        K1["RecruitmentTaskController"]
        K2["RecruitmentTaskService"]
        K3["Task Assignment & Reassignment"]
        K4["SLA Overdue Scanner"]
    end

    subgraph LifecycleEngine["4. Authoritative Lifecycle Engine (Module 14)"]
        L1["ApplicationLifecycleEngine"]
        L2["Invariant & Transition Matrix Check"]
        L3["Durable Audit Trail"]
    end

    subgraph NotificationAndAudit["5. Governance & Notifications"]
        N1["NotificationService"]
        A1["SuperAdminAuditLogRepository"]
    end

    TriggerSources --> W1
    W1 --> W2
    W2 --> W3
    W3 -- "Auto-Transition" --> L1
    W3 -- "Create Task" --> K2
    TriggerSources --> K1
    K1 --> K2
    K2 --> K3
    K2 --> K4
    K2 --> N1
    K2 --> A1
    L1 --> L2
    L2 --> L3
```

---

## 3. Core Engine Components

1. **`RecruitmentWorkflowAutomationService`**:
   - Manages workflow rules definitions (`RULE_AUTO_SCREEN_ON_APPLY`, `RULE_AUTO_ADVANCE_QUALIFIED`, `RULE_AUTO_REJECT_DISQUALIFIED`, `RULE_ESCALATE_NEEDS_REVIEW`).
   - Evaluates triggered actions deterministically against screening evaluation outcomes from Module 17 (`CandidateScreeningRulesEngine`).
   - Delegates state changes directly to `ApplicationLifecycleEngine.executeTransition(...)`.
   - Spawns follow-up tasks (`APPLICATION_SCREENING`, `INTERVIEW_EVALUATION`, `SECOND_OPINION`) via `RecruitmentTaskService`.

2. **`RecruitmentTaskService`**:
   - Manages task creation, status updates (`PENDING`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`, `OVERDUE`).
   - Reassigns tasks with validation, deadlining, and notification.
   - Cancels tasks with mandatory reason logging.
   - Executes overdue scanning and SLA metric aggregation.

3. **`RecruitmentTaskController` & `RecruitmentWorkflowController`**:
   - Exposes REST endpoints guarded by Spring Security `@PreAuthorize` (`RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `ADMIN`).
   - Enforces company membership verification and tenant scoping.

---

## 4. Key Performance and Reliability Characteristics

- **Predictable SLAs**: Automated overdue scanners flag tasks exceeding target turnaround (default 48 hours for screening, 72 hours for interview decisions).
- **Audit Completeness**: All assignments, status transitions, reassignments, and cancellations record immutable logs into `SuperAdminAuditLog`.
- **Data Integrity**: Concurrency protection and transactional safety guaranteed across relational PostgreSQL tables.

