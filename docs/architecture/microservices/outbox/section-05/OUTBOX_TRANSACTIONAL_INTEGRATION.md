# OUTBOX TRANSACTIONAL INTEGRATION

## Module 18: Atomic Business & Outbox Persistence Integration

---

## 1. Atomic Transaction Mechanics

The central requirement of Module 18 is to eliminate dual-write hazards by coupling the persistence of domain state changes with the outbox event record within the identical database transaction:

```java
@Transactional(propagation = Propagation.REQUIRED)
public <T> OutboxEvent recordEnvelope(EventEnvelope<T> envelope) { ... }
```

When an application service method (e.g. `JobApplicationServiceImpl.applyForJob`) executes under `@Transactional`, Spring's `PlatformTransactionManager` opens a single database connection and transaction.

```
+-------------------------------------------------------------------+
|               Active Local Database Transaction                   |
|                                                                   |
|   1. INSERT INTO job_applications (...)                           |
|   2. INSERT INTO application_status_history (...)                 |
|   3. UPDATE job_postings SET applications_count = count + 1       |
|   4. INSERT INTO job_application_submission_ledger (...)          |
|   5. INSERT INTO outbox_events (event_id, payload, status...)     |
|                                                                   |
+-------------------------------------------------------------------+
                                  |
                                  v
              COMMIT or ROLLBACK (All 5 writes atomic)
```

---

## 2. Verified Business Workflows

### 2.1 Candidate Application Submission (`job_application.submitted`)
* **Location:** `JobApplicationServiceImpl.java:779`
* **Trigger:** Candidate submits job application.
* **Payload:** Contains `applicationId`, `jobId`, `companyId`, candidate summary, and Dynamic Job Form answers snapshot (`formVersionId`, `formAnswersJson`).
* **Atomicity:** Application row, ledger row, status history, counter increment, and outbox record participate in the same transaction.

### 2.2 Candidate Application Withdrawal (`job_application.withdrawn`)
* **Location:** `JobApplicationServiceImpl.java:860`
* **Trigger:** Candidate withdraws active application.
* **Atomicity:** Status update to `WITHDRAWN`, status history row, and outbox record commit atomically.

### 2.3 Recruiter Status Progression (`job_application.status_changed`)
* **Location:** `JobApplicationServiceImpl.java:974`
* **Trigger:** Recruiter advances applicant status (`SHORTLISTED`, `INTERVIEW_SCHEDULED`, `OFFERED`, `REJECTED`).
* **Atomicity:** `JobApplication.status` update, audit log row, and outbox event commit atomically.

---

## 3. Failure Path Analysis

| Failure Scenario | Behavior | Outcome |
| :--- | :--- | :--- |
| **Business Validation Fails** | Exception thrown before outbox insert | Transaction aborts; no outbox record written; no entity written. |
| **Database Disk Full / Deadlock** | DB throws SQLExceptions | Transaction rolls back completely; neither entity nor event is persisted. |
| **Duplicate Event ID / Unique Violation** | `outbox_events_event_id_key` violation | Outbox service throws `DataIntegrityViolationException`; transaction rolls back; business entity update is cancelled. |
| **Kafka Broker Unavailable** | No impact on local transaction | Outbox record is saved as `PENDING`; client receives HTTP 200/201; Relay dispatches to Kafka asynchronously when restored. |\n