# Module 41: Critical Recruitment Operation Inventory

## 1. Executive Summary
This document catalogs every critical state-changing operation in the HirrApp recruitment lifecycle. For each operation, it specifies the concurrent actors, failure modes, race hazards, locking strategies, and idempotency mechanisms required to uphold strict data integrity under enterprise load.

---

## 2. Operation Matrix

| Operation ID | Operation Name | Primary Entities | Concurrency Mechanism | Idempotency Key / Guard | State Transition |
|---|---|---|---|---|---|
| **OP-01** | Candidate Job Application | `JobApplication`, `JobPosting`, `JobApplicationSubmissionLedger` | PostgreSQL unique index `idx_job_apps_active_unique` + Pessimistic Lock on `JobPosting` + Submission Ledger hash | SHA-256 Request Hash / `Idempotency-Key` header | `NULL` &rarr; `APPLIED` |
| **OP-02** | Application Lifecycle Transition | `JobApplication`, `ApplicationStatusHistory` | Optimistic Locking (`@Version`) + Application-level state validation | Deterministic event causality ID | Current &rarr; Target |
| **OP-03** | Interview Slot Booking | `Interview`, `User` (Interviewer) | Overlapping interval query with Pessimistic Read/Write Lock | Client request token / deduplication key | `NULL` &rarr; `SCHEDULED` |
| **OP-04** | Interview Reschedule vs Cancel | `Interview` | Optimistic Locking (`@Version` on `Interview`) | Reschedule idempotency token | `SCHEDULED` &rarr; `RESCHEDULED` vs `CANCELLED` |
| **OP-05** | Scorecard / Feedback Submission | `InterviewFeedback`, `Interview` | Unique constraint `(interview_id, interviewer_user_id)` | Feedback form idempotency key | In-Progress &rarr; Submitted |
| **OP-06** | Stage Transition & Hiring Decision | `HiringDecision`, `JobApplication` | Pessimistic Lock (`findByIdForUpdate` on `JobApplication`) | Single non-superseded decision invariant | Evaluated &rarr; Decision Recorded |
| **OP-07** | Offer Generation & Delivery | `JobOffer`, `JobApplication` | Unique active offer index `idx_job_offers_app_active` | Offer generation correlation token | `DRAFT` &rarr; `SENT` |
| **OP-08** | Offer Response vs Expiry Worker | `JobOffer` | Optimistic Locking (`@Version` on `JobOffer`) | Decision payload fingerprint | `SENT` &rarr; `ACCEPTED` / `DECLINED` vs `EXPIRED` |
| **OP-09** | Final Hiring Confirmation | `FinalHiringConfirmation`, `JobApplication`, `JobPosting` | Unique constraint `(application_id)` + Pessimistic Lock on `JobPosting` | Confirmation idempotency token | `OFFER_ACCEPTED` &rarr; `HIRED` |
| **OP-10** | Outbox Event Processing | `OutboxEvent` | PostgreSQL `SELECT ... FOR UPDATE SKIP LOCKED` | Unique `event_id` constraint | `PENDING` &rarr; `PUBLISHED` |
| **OP-11** | Consumer Inbox Deduplication | `ConsumerInbox` | Unique constraint `(consumer_name, event_id)` | Event ID + Consumer ID | `CLAIMED` &rarr; `PROCESSED` |
| **OP-12** | Multi-Tenant Data Isolation | All Recruitment Tables | Tenant discriminator (`company_id` / `tenant_id`) in WHERE clauses | JWT Claims + Security Context validation | Tenant-isolated boundary |

---

## 3. Detailed Failure Hazards & Mitigations

### 3.1 Candidate Double-Click & Fast-Replay (OP-01)
* **Hazard:** A candidate double-clicks the "Submit Application" button or experiences a temporary network lag, triggering two identical POST requests concurrently within 10ms.
* **Failure Impact Without Guard:** Two distinct `JobApplication` rows created, duplicate resume parsing, double email notification dispatch, and corrupted application counters on `JobPosting`.
* **Mitigation Strategy:**
  1. Primary Guard: Pre-insert SHA-256 fingerprint verification against `job_application_submission_ledger`.
  2. Database Invariant: Partial unique index `idx_job_apps_active_unique` on `(job_id, user_id)` where status not in `('WITHDRAWN', 'REJECTED')`.
  3. Replay Contract: Winning transaction saves application and returns HTTP 201; concurrent identical request receives cached response or returns existing application with HTTP 200/201.

### 3.2 Competing Hiring Decisions (OP-06)
* **Hazard:** Two recruiters simultaneously submit final hiring decisions (one votes HIRE, one votes REJECT) for the same candidate.
* **Failure Impact Without Guard:** Race condition where both decisions are recorded with `is_superseded = false`, leaving the application in an ambiguous dual state.
* **Mitigation Strategy:**
  1. Pessimistic lock `jobApplicationRepository.findByIdForUpdate(applicationId)` acquired at start of decision transaction.
  2. Sequential execution verifies active decision history before inserting new row and superseding prior entries.

### 3.3 Offer Expiry vs Candidate Acceptance Race (OP-08)
* **Hazard:** The automated background expiry cron triggers at 23:59:59.999 while the candidate clicks "Accept Offer" at 23:59:59.998.
* **Failure Impact Without Guard:** Offer marked both `EXPIRED` and `ACCEPTED`; candidate believes offer is valid while system marks candidate disqualified.
* **Mitigation Strategy:**
  1. Optimistic Locking: `@Version` column on `JobOffer`.
  2. Whichever transaction commits first increments the version; the losing transaction receives `OptimisticLockingFailureException` and safely aborts without data corruption.

