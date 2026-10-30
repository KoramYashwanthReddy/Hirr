# Module 51 — Architecture & Domain Design

## 1. Domain Model Overview

Module 51 is designed around candidate agency, complete confidentiality, and workflow decoupling:
1. **Candidate Autonomy**: A candidate can tag applications with internal priorities and notes that express their subjective interest without signaling anything to the hiring organization.
2. **Decoupled Lifecycle**: The application lifecycle (`APPLIED` -> `SCREENING` -> `INTERVIEWING` -> `OFFER` -> `HIRED` / `REJECTED` / `WITHDRAWN`) progresses according to company workflows. The candidate's personal priority and planner tasks exist in a distinct candidate personal schema and lifecycle.
3. **Task-Application/Interview Association**:
   - A task can be standalone (personal career action, e.g. "Update LinkedIn portfolio").
   - A task can be associated with an application (e.g. "Follow up with HR recruiter if no email received by Thursday").
   - A task can be associated with an interview (e.g. "Review Redis caching and Spring Security concepts before Technical Round 1").

---

## 2. Invariant Rules & Guardrails

| Invariant | Enforcement Mechanism |
|-----------|------------------------|
| **Zero Recruiter Visibility** | Neither `CandidateApplicationPriority`, `CandidatePlannerTask`, nor `CandidatePlannerReminder` is joined or exposed in employer/recruiter endpoints. Candidate ID check strictly required. |
| **Ownership Verification** | Prior to creating or updating a priority or task linked to `applicationId` or `interviewId`, the service validates that `application.getCandidate().getId().equals(currentCandidate.getId())`. Any violation throws `AccessDeniedException` (HTTP 403). |
| **Cascade Reminder Lifecycle** | When a task is marked `completed = true` or is deleted, all pending (`SCHEDULED`) reminders are automatically transitioned to `CANCELLED` (or deleted). Reopening a task does not reactivate past expired reminders. |
| **Centralized Entitlements** | Plan allowances are fetched via `FeatureEntitlementMatrixService.evaluate(...)`. Free tier is capped at 50 active tasks and standard offsets; Pro/Enterprise tier users have unlimited tasks and custom minute/hour reminder timing. |
| **Deterministic Follow-Up Logic (Zero-AI)** | Tasks marked as `FOLLOW_UP` or applications flagged as requiring follow-up are evaluated through deterministic timestamp arithmetic (e.g., `lastUpdated > 5 days` without candidate notification or terminal status). No ML or LLM ranking is permitted. |

---

## 3. Entity Relationships

```mermaid
erDiagram
    User ||--o{ CandidateApplicationPriority : "owns"
    JobApplication ||--o{ CandidateApplicationPriority : "referenced by"
    User ||--o{ CandidatePlannerTask : "owns"
    JobApplication ||--o{ CandidatePlannerTask : "optionally links"
    InterviewSchedule ||--o{ CandidatePlannerTask : "optionally links"
    CandidatePlannerTask ||--o{ CandidatePlannerReminder : "schedules"

    CandidateApplicationPriority {
        bigint id PK
        bigint candidate_user_id FK
        bigint job_application_id FK
        varchar priority_level
        timestamp target_decision_deadline
        text personal_notes
        timestamp created_at
        timestamp updated_at
    }

    CandidatePlannerTask {
        bigint id PK
        bigint candidate_user_id FK
        bigint job_application_id FK
        bigint interview_id FK
        varchar title
        text description
        varchar category
        varchar priority
        timestamp due_at
        boolean completed
        timestamp completed_at
        timestamp created_at
        timestamp updated_at
    }

    CandidatePlannerReminder {
        bigint id PK
        bigint task_id FK
        bigint candidate_user_id FK
        timestamp remind_at
        varchar reminder_type
        varchar status
        varchar idempotency_key
        text error_message
        timestamp dispatched_at
        timestamp created_at
        timestamp updated_at
    }
```

