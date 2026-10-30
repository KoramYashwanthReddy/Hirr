# Module 14 — Application Lifecycle & State Transition Engine

## 1. Executive Summary

Module 14 establishes the authoritative, centralized **Application Lifecycle & State Transition Engine** for the HirrApp recruitment platform. Prior to this module, application status mutations were fragmented across multiple service methods and controllers without centralized invariant checking, allowing potential bypasses, non-canonical state mutations, and inconsistent audit history recording.

The Module 14 implementation introduces the `ApplicationLifecycleEngine`, which acts as the single gateway for all lifecycle transitions across candidate self-service actions, recruiter pipeline workflows, hiring manager evaluations, and administrative oversight. The engine strictly enforces:
1. **Canonical 8-State Model**: `APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`.
2. **Terminal State Immutability**: Applications in `HIRED`, `REJECTED`, or `WITHDRAWN` states cannot transition to any other status. In-place reopening is strictly prohibited; candidate re-engagement requires fresh application submission subject to REC-001 cooldown policies.
3. **Transition Authorization & Preconditions**: Role-scoped permissions (Candidate, Recruiter, Hiring Manager, Company Admin, Platform Admin) and mandatory precondition gates (e.g., non-blank rejection reasons, tenant boundary enforcement, executive approval for hires).
4. **Optimistic Concurrency Control**: Integration with JPA `@Version` on `JobApplication` to eliminate lost updates, race conditions, and concurrent stale overwrites.
5. **Durable Audit History**: Synchronous recording of `ApplicationStatusHistory` capturing actors, roles, previous/new states, timestamps, and business justifications.
6. **Transactional Outbox & Notifications**: Emitting `job_application.status_changed` and `job_application.withdrawn` events and alerting candidates.

---

## 2. Core Architectural Architecture

```mermaid
flowchart TD
    subgraph Clients["Clients & Ingress"]
        CAND["Candidate UI (Withdraw)"]
        REC["Recruiter UI (Stage Move / Status)"]
        ADM["Admin Console (Status / Intervention)"]
    end

    subgraph API["API Controllers"]
        APC["ApplicationPipelineController"]
        RJC["RecruiterJobApplicationController"]
        JAC["JobApplicationController"]
        AJC["AdminJobApplicationController"]
    end

    subgraph Engine["Authoritative Lifecycle Engine"]
        ALE["ApplicationLifecycleEngineImpl"]
        VAL["Transition Validator"]
        AUTH["Role & Tenant Authorization"]
        OCC["Optimistic Concurrency Check"]
    end

    subgraph Data["Persistence & Integration"]
        REPO["JobApplicationRepository (@Version increment)"]
        HIST["ApplicationStatusHistoryRepository"]
        OUT["Transactional Outbox Service"]
        NOTIF["Notification Service"]
        CACHE["Cache Eviction Manager"]
    end

    CAND --> APC
    CAND --> JAC
    REC --> RJC
    ADM --> AJC

    APC --> ALE
    RJC --> ALE
    JAC --> ALE
    AJC --> ALE

    ALE --> OCC
    ALE --> AUTH
    ALE --> VAL
    VAL --> REPO
    VAL --> HIST
    VAL --> OUT
    VAL --> NOTIF
    VAL --> CACHE
```

---

## 3. Component Inventory

| Component | Class / Path | Responsibility |
| :--- | :--- | :--- |
| **Lifecycle Interface** | `com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine` | Contract defining transition matrix, role permissions, and execution entry points. |
| **Lifecycle Implementation** | `com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngineImpl` | Authoritative transition execution, invariant validation, audit logging, outbox dispatch. |
| **Transition Command** | `com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand` | Encapsulated payload: `applicationId`, `targetStatus`, `reason`, `notes`, `expectedVersion`, `actorEmail`. |
| **Canonical Status Enum** | `com.hyrrapp.modules.application.entity.ApplicationStatus` | Canonical 8-state enum with `isTerminal()` and `isActive()` domain helper methods. |
| **Application Entity** | `com.hyrrapp.modules.application.entity.JobApplication` | Core aggregate root carrying `@Version Long version` and terminal timestamps (`rejectedAt`, `withdrawnAt`). |
| **Audit Entity** | `com.hyrrapp.modules.application.entity.ApplicationStatusHistory` | Durable audit log capturing `previousStatus`, `newStatus`, `changedBy`, `actorRole`, `reason`, `changedAt`. |
| **Recruiter Controller** | `com.hyrrapp.modules.application.controller.RecruiterJobApplicationController` | Exposes `PATCH/PUT /api/v1/recruiter/applications/{id}/status`. |
| **Pipeline Service** | `com.hyrrapp.modules.application.service.impl.ApplicationPipelineServiceImpl` | Delegates candidate withdrawals and status updates to `ApplicationLifecycleEngine`. |
| **Recruiter Service** | `com.hyrrapp.modules.application.service.impl.JobApplicationServiceImpl` | Delegates recruiter and administrative updates to `ApplicationLifecycleEngine`. |

---

## 4. Architectural Invariants Enforced

1. **INV-LIFECYCLE-01: Terminal State Immutability**:
   - Outgoing transitions from `HIRED`, `REJECTED`, or `WITHDRAWN` are strictly rejected with HTTP 409 / `InvalidApplicationStatusTransitionException`.
   - Reopening a terminal application in-place is prohibited.
2. **INV-LIFECYCLE-02: Authorized Progression Only**:
   - Direct status skips (e.g., `APPLIED -> HIRED` or `APPLIED -> OFFER`) are structurally forbidden.
3. **INV-LIFECYCLE-03: Candidate Action Boundary**:
   - Candidates may only invoke `WITHDRAWN` on applications they own. All other mutations are forbidden with HTTP 403 Forbidden.
4. **INV-LIFECYCLE-04: Mandatory Rejection Reason**:
   - Transition to `REJECTED` requires a non-blank, meaningful justification string (minimum 3 characters).
5. **INV-LIFECYCLE-05: Executive Hire Authority**:
   - Advancing an application to `HIRED` is strictly restricted to `COMPANY_OWNER`, `COMPANY_ADMIN`, or Platform `ADMIN`. Normal recruiters and hiring managers receive HTTP 403 Forbidden.
6. **INV-LIFECYCLE-06: Optimistic Concurrency**:
   - If `expectedVersion` is provided and does not match `application.getVersion()`, the transition aborts with `OptimisticLockingFailureException` (HTTP 409 Conflict).
7. **INV-LIFECYCLE-07: Durable Atomic Audit**:
   - Every status transition creates a corresponding `ApplicationStatusHistory` row in the same database transaction.

