# Module 14 — Application History & Audit Report

## 1. Audit Framework Architecture

In compliance with enterprise recruitment governance and regulatory standards (such as EEOC, GDPR candidate rights, and SOC2 auditability), every application status transition is treated as an **immutable, append-only domain event**.

Status mutations must never overwrite or purge previous states without leaving an auditable trail. Module 14 establishes durable, chronological tracking via the `application_status_history` repository.

```mermaid
sequenceDiagram
    autonumber
    actor Recruiter as Recruiter / Actor
    participant Engine as ApplicationLifecycleEngine
    participant AppRepo as JobApplicationRepository
    participant HistRepo as ApplicationStatusHistoryRepository
    participant Outbox as TransactionalOutboxService
    participant Notif as NotificationService

    Recruiter->>Engine: executeTransition(command)
    Engine->>Engine: Validate Preconditions & Authorization
    Engine->>AppRepo: save(JobApplication with targetStatus, incremented version)
    Engine->>HistRepo: save(ApplicationStatusHistory)
    Note over HistRepo: Records previousStatus, newStatus, changedBy, actorRole, reason, timestamp
    Engine->>Notif: createNotification(APPLICATION_STATUS_CHANGED)
    Engine->>Outbox: recordEnvelope(job_application.status_changed)
    Engine-->>Recruiter: JobApplicationResponse
```

---

## 2. Audit Table Schema: `application_status_history`

| Column | Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `PRIMARY KEY GENERATED ALWAYS AS IDENTITY` | Unique sequential audit record identifier. |
| `application_id` | `BIGINT` | `NOT NULL, REFERENCES job_applications(id)` | Foreign key identifying the subject job application. |
| `previous_status` | `VARCHAR(30)` | `NULLABLE` | State before the transition (null on initial creation). |
| `new_status` | `VARCHAR(30)` | `NOT NULL` | State after the transition. |
| `changed_by_user_id` | `BIGINT` | `NULLABLE, REFERENCES users(id)` | Identity of the user who initiated the transition. |
| `actor_role` | `VARCHAR(50)` | `NULLABLE` | Resolved role at time of change (`CANDIDATE`, `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `ADMIN`). |
| `reason` | `VARCHAR(500)` | `NULLABLE` | Justification or context provided by the actor. |
| `changed_at` | `TIMESTAMP` | `NOT NULL` | Exact wall-clock timestamp of the transition. |

### Indexing Strategy
* `idx_status_history_app_id` ON `(application_id)`: Rapid lookup of all transitions for a given application.
* `idx_status_history_app_changed` ON `(application_id, changed_at)`: Chronological ordering for timeline rendering.
* `idx_status_history_changed_at` ON `(changed_at)`: Platform audit compliance queries and SLA tracking.
* `idx_status_history_changed_by` ON `(changed_by_user_id)`: Recruiter activity reporting and performance auditing.

---

## 3. History Retrieval Endpoints

1. **Candidate View**:
   - `GET /api/v1/applications/{id}/history`
   - Returns sanitized chronological history for candidate transparency (reasons sanitized if marked internal).
2. **Recruiter / Hiring Team View**:
   - `GET /api/v1/recruiter/applications/{id}/history`
   - Returns full status audit history including recruiter notes, actor roles, and internal rejection justifications.

---

## 4. Verification Evidence

In automated test `ApplicationLifecycleAndStateTransitionTest`:
* When `APPLIED -> SCREENING` was executed:
  ```java
  assertThat(history.getPreviousStatus()).isEqualTo(ApplicationStatus.APPLIED);
  assertThat(history.getNewStatus()).isEqualTo(ApplicationStatus.SCREENING);
  assertThat(history.getActorRole()).isEqualTo("RECRUITER");
  assertThat(history.getReason()).contains("Resume matches technical requirements");
  ```
* When `INTERVIEW -> REJECTED` was executed:
  ```java
  assertThat(history.getNewStatus()).isEqualTo(ApplicationStatus.REJECTED);
  assertThat(history.getReason()).contains("Failed system design round");
  ```
* When candidate self-withdrew:
  ```java
  assertThat(history.getActorRole()).isEqualTo("CANDIDATE");
  assertThat(history.getNewStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
  ```
All records persisted atomically within the application update transaction.

