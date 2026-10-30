# Module 41: Recruitment Data Invariants & Integrity Guarantees

## 1. Core Architectural Invariants

The HirrApp recruitment lifecycle enforces strict relational and state-machine invariants that must never be violated under any level of concurrency or operational failure.

---

## 2. Invariant Catalog

### INV-01: Exactly-One Active Application Per (Job, Candidate)
* **Rule:** A candidate user may have at most one active (non-terminal) application for a specific job posting at any given moment.
* **Terminal Statuses:** `WITHDRAWN`, `REJECTED`, `HIRED`.
* **Database Constraint:**
  ```sql
  CREATE UNIQUE INDEX idx_job_apps_active_unique
  ON job_applications (job_id, user_id)
  WHERE status NOT IN ('WITHDRAWN', 'REJECTED');
  ```
* **Concurrency Protection:** PostgreSQL unique index enforces immediate serialization. Even under simultaneous identical requests, only one thread commits; losing threads catch `DataIntegrityViolationException` and return safe idempotent reponse or `DuplicateResourceException`.

### INV-02: 90-Day Cooldown Policy (REC-001)
* **Rule:** A candidate whose application was rejected cannot reapply for the same job until 90 full calendar days have elapsed from `rejected_at`.
* **State Invariant:** No application row in status `APPLIED` may exist if `latestRejected.rejectedAt + 90 days > CURRENT_DATE`.
* **Enforcement:** Evaluated inside pessimistic write lock on the job posting and checked against historical status history.

### INV-03: Monotonic Application Counter
* **Rule:** `job_postings.applications_count` must exactly equal the total number of non-withdrawn applications created for that job.
* **Enforcement:** Incremented atomically within the same transaction that inserts the `JobApplication` row, protected by row lock on `job_postings`.

### INV-04: Non-Overlapping Interviewer Schedule
* **Rule:** An interviewer cannot be booked for two overlapping interviews across any candidates or jobs.
* **Interval:** `[scheduled_at, scheduled_at + duration_minutes]`.
* **Enforcement:**
  ```sql
  SELECT COUNT(i) FROM Interview i
  WHERE i.interviewer = :interviewer
    AND i.status NOT IN ('CANCELLED', 'RESCHEDULED')
    AND i.scheduledAt < :endInstant
    AND i.scheduledAt + i.durationMinutes * INTERVAL '1 minute' > :startInstant
  ```
  Evaluated before committing any new or rescheduled interview.

### INV-05: Exactly-One Scorecard Per Interviewer Per Interview
* **Rule:** An interviewer may submit at most one evaluation scorecard for a given interview.
* **Constraint:** Unique constraint on `(interview_id, interviewer_user_id)`.
* **Enforcement:** Secondary submissions reject with `DuplicateResourceException` or update existing in-draft evaluation.

### INV-06: Single Non-Superseded Hiring Decision
* **Rule:** At any point in time, a job application must have at most one active hiring decision where `is_superseded = false`.
* **Enforcement:** Pessimistic lock `jobApplicationRepository.findByIdForUpdate(applicationId)` serializes decision submissions. All existing decisions are updated to `is_superseded = true` before the new decision is inserted.

### INV-07: Mutually Exclusive Terminal Offer State
* **Rule:** A `JobOffer` may be in `ACCEPTED`, `DECLINED`, or `EXPIRED`, but never a combination thereof.
* **Enforcement:** Hibernate `@Version` optimistic locking on `JobOffer`. Any concurrent status modification after the offer leaves `SENT` or `DRAFT` status fails immediately with `OptimisticLockException`.

### INV-08: Exactly-Once Outbox Delivery Guarantee
* **Rule:** An outbox event must be delivered to each downstream consumer exactly once without duplicate processing side-effects.
* **Enforcement:**
  - Producer: Atomic write of entity + `OutboxEvent` in single local transaction.
  - Relayer: `SELECT ... FOR UPDATE SKIP LOCKED` claims outbox batches without worker contention.
  - Consumer: Consumer Inbox deduplication table with `UNIQUE(consumer_name, event_id)` lease.

### INV-09: Strict Tenant Partitioning
* **Rule:** No recruitment transaction may read, mutate, or associate entities across different `company_id` / `tenant_id` boundaries.
* **Enforcement:** Evaluated via Spring Security `@PreAuthorize`, multi-tenant query filters, and runtime verification in repository queries.

