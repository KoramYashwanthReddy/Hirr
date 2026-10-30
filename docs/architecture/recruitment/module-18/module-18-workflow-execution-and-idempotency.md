# Module 18 — Workflow Execution & Idempotency Report

## 1. Scope & Objective

This report details the execution mechanics, concurrency controls, idempotency guarantees, and SLA escalation policies for the recruitment workflow engine.

---

## 2. Idempotent Execution Model

Recruitment workflow triggers must be safe against duplicate event submissions (such as network retries or repeated webhook/UI triggers).

Module 18 achieves idempotency through a multi-tier defense:
1. **Module 14 Lifecycle Idempotency**:
   When `ApplicationLifecycleEngine.executeTransition(command)` is invoked:
   - If the application is already in the target state, the engine detects this condition, logs an informational audit, and returns the existing state without raising duplicate mutation errors.
   - Optimistic concurrency control via the `@Version` field on `JobApplication` prevents concurrent updates from stomping state.
2. **Terminal Status Immutability**:
   Once an application reaches a terminal state (`HIRED`, `REJECTED`, `WITHDRAWN`), subsequent transitions are strictly rejected by `ApplicationLifecycleEngine.ALLOWED_TRANSITIONS`.
3. **Task Deduplication & Safe Reassignment**:
   - Automated workflows verify existing active tasks for the same `(applicationId, taskType)` before generating redundant work items.
   - Reassignment and cancellation operations verify the current status before applying state updates.

---

## 3. SLA Metric & Overdue Processing

```mermaid
sequenceDiagram
    autonumber
    participant Client as Recruiter / Scheduled Job
    participant Controller as RecruitmentTaskController
    participant Service as RecruitmentTaskServiceImpl
    participant Repo as RecruitmentTaskAssignmentRepository
    participant Notif as NotificationService
    participant Audit as SuperAdminAuditLog

    Client->>Controller: POST /api/recruitment/tasks/overdue/scan?companyId=10
    Controller->>Service: scanAndMarkOverdueTasks(companyId, username)
    Service->>Repo: findByCompanyIdAndStatusInAndDueAtBefore(companyId, [PENDING, IN_PROGRESS], now())
    Repo-->>Service: List<RecruitmentTaskAssignment> overdueList
    loop For Each Overdue Task
        Service->>Service: task.setStatus(OVERDUE)
        Service->>Repo: save(task)
        Service->>Notif: createNotification(APPLICATION_STATUS_CHANGED, "Task Overdue")
    end
    Service->>Audit: save(SCAN_OVERDUE_TASKS audit record)
    Service-->>Controller: updatedCount (e.g. 2)
    Controller-->>Client: HTTP 200 { data: 2, success: true }
```

### Metrics Calculation:
- **`averageScreeningHours`**: Evaluated as the average duration between `ApplicationScreeningAssessment.createdAt` and `submittedAt`.
- **`averageInterviewDecisionDays`**: Average duration between `HiringDecision.createdAt` and `decidedAt`.
- **`slaCompliancePercentage`**:
  $$\text{SLA Compliance} = \max\left(0, \left(1.0 - \frac{\text{Overdue Tasks}}{\text{Total Assigned Tasks}}\right) \times 100\right)$$
  Yielding a deterministic percentage adherence score displayed on the ATS dashboard.

