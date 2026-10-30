# HirrApp — Module 05 Deliverable D: Transaction & Consistency Boundaries Architecture

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 05 — Recruitment Domain Model, Service Boundaries & Data Ownership Architecture
- **Deliverable:** Deliverable D — Transaction & Consistency Boundaries Architecture
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, PostgreSQL Database Architect, Distributed Systems Specialist
- **Status:** APPROVED / CANONICAL TRANSACTION GOVERNANCE BASELINE

### Executive Overview
This document specifies the exact transaction boundaries, consistency models, concurrency controls, and failure recovery mechanisms for HirrApp's recruitment operations. It strictly defines which operations demand **local ACID atomicity** within a single PostgreSQL database transaction and which operations are handled via **eventual consistency** through the transactional outbox pattern.

---

## 2. Local ACID Atomic Boundaries vs Eventual Consistency

```mermaid
graph TD
    subgraph Local ACID Atomic Boundary (PostgreSQL)
        T1[Begin Transaction] --> T2[Check Business Invariants & Locks]
        T2 --> T3[Mutate Primary Aggregate]
        T3 --> T4[Write Historical Snapshot / Ledger]
        T4 --> T5[Insert outbox_events Record]
        T5 --> T6[Commit Transaction]
    end

    subgraph Eventual Consistency (Asynchronous Workers)
        T6 -.->|Poll Outbox| E1[Outbox Poller / Kafka Publisher]
        E1 --> E2[Send SMTP Notification Email]
        E1 --> E3[Push WebSocket UI Update]
        E1 --> E4[Sync External Google/Outlook Calendar]
        E1 --> E5[Update Analytics Read Models]
    end
```

---

## 3. Workflow Transaction Specifications

### 3.1 Workflow 1: Application Submission & Idempotent Ledger Write
- **Consistency Model:** **STRICT LOCAL ACID**
- **Transaction Scope:** Spans `job_application_submission_ledger`, `job_applications`, and `outbox_events`.
- **Invariants Enforced:**
  1. `Idempotency-Key` must be unique across all submissions.
  2. Candidate cannot hold an existing active application for the same `jobId`.
  3. Dynamic form answers must satisfy mandatory schema constraints.
- **Concurrency Control:** PostgreSQL `UNIQUE (idempotency_key)` and `UNIQUE (user_id, job_id)` partial index.
- **External Side Effects:** Async email confirmation to candidate dispatched exclusively via `outbox_events` post-commit.
- **Failure Mode & Recovery:** Any constraint failure rolls back entire transaction cleanly; ledger marks status `FAILED` with error message.

---

### 3.2 Workflow 2: Application Lifecycle Status Transition
- **Consistency Model:** **STRICT LOCAL ACID**
- **Transaction Scope:** Spans `job_applications` update, `job_application_status_history` append, and `outbox_events` insert.
- **Invariants Enforced:**
  1. Single-writer transition validation: current status must permit requested target status (REC-002, REC-003).
  2. Optimistic locking check: `WHERE id = ? AND version = ?`.
  3. Reason text mandatory for terminal `REJECTED` state.
- **Concurrency Control:** Hibernate `@Version` on `JobApplication.java`. Clashing updates trigger `OptimisticLockException` mapped to HTTP 409 Conflict.
- **Side Effects:** Kanban board WebSocket push and candidate notification email queued via outbox.

---

### 3.3 Workflow 3: Interview Scheduling & Double-Booking Mutual Exclusion
- **Consistency Model:** **STRICT LOCAL ACID**
- **Transaction Scope:** Spans `interviews` insert, `interview_panelists` insert, and `outbox_events` insert.
- **Invariants Enforced:**
  1. Start time must be in the future ($\text{start} > \text{now}$).
  2. Interviewer mutual exclusion: no overlapping active interview exists for the assigned primary interviewer.
- **Concurrency Control:** Pessimistic lock or PostgreSQL exclusion constraint:
  `EXCLUDE USING gist (interviewer_id WITH =, tsrange(scheduled_start, scheduled_end) WITH &&) WHERE (status IN ('SCHEDULED', 'RESCHEDULED'))`.
- **External Side Effects:** Google/Outlook calendar synchronization is asynchronous. Calendar failure does NOT roll back the internal interview booking; outbox retries external sync with exponential backoff.

---

### 3.4 Workflow 4: Scorecard Submission & Immutability Lockdown
- **Consistency Model:** **STRICT LOCAL ACID**
- **Transaction Scope:** Spans `interview_evaluations` insert/update, `interview_evaluation_items`, and `outbox_events`.
- **Invariants Enforced:**
  1. Exactly one evaluation per evaluator per interview round.
  2. All required rubric items scored 1–5 with justifications.
  3. Once submitted, sets `is_locked = TRUE` permanently (REC-006).
- **Concurrency Control:** Database trigger preventing `UPDATE` or `DELETE` when `is_locked = TRUE`.
- **External Side Effects:** Hiring Manager committee alert queued via outbox.

---

### 3.5 Workflow 5: Formal Offer Extension & Version Archiving
- **Consistency Model:** **STRICT LOCAL ACID**
- **Transaction Scope:** Spans `job_offers` update, `job_offer_version_history` insert, and `outbox_events`.
- **Invariants Enforced:**
  1. At most one active offer per application.
  2. Proposed salary validated against job requisition salary bands; triggers executive escalation if out of band.
  3. Counter-offer increments `version = version + 1` and archives prior version snapshot.
- **Concurrency Control:** Optimistic locking on `JobOffer.version`.
- **Side Effects:** Candidate offer letter email and push alert queued via outbox.

---

### 3.6 Workflow 6: Pre-Hire Clearance & Final `HIRED` Transition
- **Consistency Model:** **MULTI-PHASE ACID + EVENTUAL SAGA**
- **Step 1 (Pre-Hire Clearance):** Third-party verification webhook completes -> local transaction sets `pre_hire_verifications.status = 'CLEARED'`.
- **Step 2 (Atomic Final Hire):**
  - Verify `PreHireVerification` is `CLEARED` (REC-005).
  - Update `job_applications.status = 'HIRED'`.
  - Atomically update `job_postings.openings_count = openings_count - 1`.
  - If `openings_count == 0`, set `job_postings.status = 'FILLED'`.
  - Insert `CandidateHiredEvent` into `outbox_events`.
- **Compensating Action:** If opening decrement fails due to zero remaining headcount, transaction rolls back; candidate status remains `OFFER_ACCEPTED`, alerting recruiter.

---

## 4. Master Transaction Boundary Matrix

| Operation | Transaction Boundary Type | Isolation Level | Primary Tables Involved | Invariant Checks | External Side Effects |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Submit Application** | Local ACID | READ_COMMITTED | `job_applications`, `submission_ledger` | Dynamic answers, cooldown, active check | Candidate email (via outbox) |
| **Withdraw Application** | Local ACID | READ_COMMITTED | `job_applications`, `interviews` | Candidate ownership, non-terminal check | Cancel calendar (via outbox) |
| **Advance Pipeline Stage**| Local ACID | READ_COMMITTED | `job_applications`, `status_history` | Single-writer state machine, version lock | Kanban push (via outbox) |
| **Schedule Interview** | Local ACID | SERIALIZABLE / Lock | `interviews`, `interview_panelists` | Double-booking mutual exclusion | Calendar sync (via outbox) |
| **Submit Scorecard** | Local ACID | READ_COMMITTED | `interview_evaluations`, items | Rubric completion, lock immutability | HM alert (via outbox) |
| **Record Hiring Decision**| Local ACID | READ_COMMITTED | `hiring_decisions`, `job_applications` | Consensus sign-off, consensus reasons | Offer queue (via outbox) |
| **Create / Revise Offer** | Local ACID | READ_COMMITTED | `job_offers`, `version_history` | Salary bands, single active offer | Comp approval (via outbox) |
| **Candidate Accept Offer**| Local ACID | READ_COMMITTED | `job_offers`, `job_applications` | Token validity, expiration check | Pre-hire trigger (via outbox) |
| **Confirm Final Hire** | Local ACID | READ_COMMITTED | `job_applications`, `job_postings` | Pre-hire clearance, requisition openings | Onboarding push (via outbox) |

