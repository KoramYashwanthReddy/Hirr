# Module 18 — Task Management & Assignment Report

## 1. Scope & Objective

This document covers the recruitment task assignment lifecycle, reassignment logic, cancellation constraints, overdue tracking, and tenant isolation within the HirrApp recruitment platform.

---

## 2. Recruitment Task Domain Model

The canonical task entity is `RecruitmentTaskAssignment` backed by PostgreSQL table `recruitment_task_assignments`:

- **`id`**: Unique primary key (`BIGSERIAL`).
- **`application_id`**: Associated job application (`BIGINT`).
- **`job_id`**: Associated job posting (`BIGINT`).
- **`company_id`**: Tenant isolation partition key (`BIGINT`).
- **`assignee_id`**: User assigned to execute the task (`BIGINT`).
- **`assignee_name`**: Name / display identifier of assignee (`VARCHAR(255)`).
- **`assignee_role`**: Role required for assignment (e.g., `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`).
- **`task_type`**: Enumeration `RecruitmentTaskType`:
  * `APPLICATION_SCREENING`: Initial candidate resume & qualification review.
  * `INTERVIEW_EVALUATION`: Conducting and logging formal interview evaluations.
  * `HIRING_DECISION`: Reviewing candidate dossier for final offer or rejection.
  * `SECOND_OPINION`: Peer review or hiring manager escalation on borderline screening results.
- **`status`**: Enumeration `TaskAssignmentStatus`:
  * `PENDING`: Initial state upon creation.
  * `IN_PROGRESS`: Actively under evaluation.
  * `COMPLETED`: Work fulfilled and finalized.
  * `CANCELLED`: Aborted due to candidate withdrawal or role closure.
  * `OVERDUE`: Surpassed `due_at` deadline before completion.
- **`due_at`**: Target SLA deadline (`TIMESTAMP`).
- **`completed_at`**: Timestamp when marked completed (`TIMESTAMP`).
- **`assigned_by_user_id`**: Actor who created or triggered the assignment (`BIGINT`).
- **`notes`**: Append-only log of notes, reassignment reasons, or cancellation details (`TEXT`).

---

## 3. Task State Transition Matrix

```mermaid
stateDiagram-v2
    [*] --> PENDING : Task Assigned
    PENDING --> IN_PROGRESS : Evaluator Starts Work
    PENDING --> COMPLETED : Completed Directly
    PENDING --> OVERDUE : dueAt Exceeded
    PENDING --> CANCELLED : Cancelled (with reason)
    IN_PROGRESS --> COMPLETED : Work Finalized
    IN_PROGRESS --> OVERDUE : dueAt Exceeded
    IN_PROGRESS --> CANCELLED : Cancelled (with reason)
    OVERDUE --> PENDING : Reassigned with new deadline
    OVERDUE --> COMPLETED : Submitted Late
    OVERDUE --> CANCELLED : Cancelled
    COMPLETED --> [*] : Terminal (Immutable)
    CANCELLED --> [*] : Terminal (Immutable)
```

---

## 4. Reassignment & Cancellation Semantics

1. **Reassignment Rules**:
   - Only non-terminal tasks (`PENDING`, `IN_PROGRESS`, `OVERDUE`) can be reassigned. Reassigning a `COMPLETED` or `CANCELLED` task throws `BadRequestException` (HTTP 400).
   - New assignee must exist and belong to the authorized role pool.
   - When deadline is extended past the current time, an `OVERDUE` task transitions cleanly back to `PENDING`.
   - Notes are preserved: `[REASSIGNED from {PreviousAssignee}]: {reason}`.
   - Real-time in-app notification is delivered to the newly assigned user.

2. **Cancellation Rules**:
   - Only non-completed tasks can be cancelled. Cancelling a `COMPLETED` task throws `BadRequestException` (HTTP 400).
   - A mandatory reason must be provided (`CancelTaskRequest.reason`).
   - Recorded as `[CANCELLED by {user}]: {reason}` in task notes.
   - Triggers audit logging into `SuperAdminAuditLog`.

