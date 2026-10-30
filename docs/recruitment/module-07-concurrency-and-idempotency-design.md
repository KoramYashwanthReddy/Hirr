# HirrApp — Module 07 Deliverable 7: Concurrency & Idempotency Architecture

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 07 — Recruitment State Machines, Lifecycle & Transition Architecture
- **Deliverable:** Deliverable 7 — Concurrency & Idempotency Architecture
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Principal Software Architect, High-Concurrency Systems Specialist
- **Status:** APPROVED / CANONICAL CONCURRENCY SPECIFICATION

### Executive Overview
This document specifies the concurrency control models, race condition safeguards, and idempotency guarantees for HirrApp's recruitment operations. Critical recruitment state transitions cannot rely on client-side checks or simple in-memory flags. This architecture details the exact database locks, optimistic version checks, exclusion constraints, and deduplication ledgers required to guarantee data integrity under peak concurrent load.

---

## 2. Race Condition Matrix & Concurrency Safeguards

### 2.1 Scenario 1: Concurrent Recruiter Stage Movements (Kanban Drag-and-Drop)
- **Conflicting Operations:** Recruiter A drags Candidate #101 to `INTERVIEW`; Recruiter B simultaneously drags Candidate #101 to `REJECTED`.
- **Invariant Preserved:** Exactly one valid state transition must win; lost updates are prohibited.
- **Enforcement Point:** Database Optimistic Locking via `@Version private Long version;` on `JobApplication.java`.
- **Mechanism:** Hibernate executes `UPDATE job_applications SET status = 'INTERVIEW', version = version + 1 WHERE id = 101 AND version = 1`. Recruiter B's update encounters `version = 2` and fails with `OptimisticLockingFailureException`.
- **API Response:** Winner receives HTTP 200 OK. Loser receives HTTP 409 Conflict: `{"error":"CONFLICT", "message":"Application was updated by another user. Please refresh.", "currentVersion": 2}`.
- **Automated Test:** `ApplicationConcurrencyIntegrationTest.testConcurrentStageMovements()`.

---

### 2.2 Scenario 2: Concurrent Interview Slot Booking (Double-Booking Race)
- **Conflicting Operations:** Recruiter 1 schedules Interviewer #5 for Candidate A from 2:00 PM – 3:00 PM; Recruiter 2 simultaneously schedules Interviewer #5 for Candidate B for the overlapping slot 2:30 PM – 3:30 PM.
- **Invariant Preserved:** An interviewer cannot have overlapping active interview records (INV-INT-001).
- **Enforcement Point:** PostgreSQL Exclusion Constraint on `interviews`:
  ```sql
  ALTER TABLE interviews ADD CONSTRAINT no_overlapping_interviews 
  EXCLUDE USING gist (
      interviewer_id WITH =,
      tsrange(scheduled_start, scheduled_end) WITH &&
  ) WHERE (status IN ('SCHEDULED', 'RESCHEDULED'));
  ```
- **API Response:** Exactly one transaction commits (HTTP 201 Created); the second transaction fails database constraint and returns HTTP 409 Conflict: `{"error":"DOUBLE_BOOKING"}`.
- **Automated Test:** `InterviewSchedulingConflictTest.testConcurrentDoubleBookingPrevented()`.

---

### 2.3 Scenario 3: Candidate Acceptance vs Offer Expiration Race
- **Conflicting Operations:** Candidate clicks "Accept Offer" at 11:59:59 PM; background cron job executes `voidExpiredOffers()` at 12:00:00 AM.
- **Invariant Preserved:** An offer cannot be accepted if it has expired; an expired offer cannot void an already accepted offer.
- **Enforcement Point:** Atomic conditional update:
  ```sql
  UPDATE job_offers 
  SET status = 'ACCEPTED', candidate_signed_at = NOW(), version = version + 1
  WHERE id = :offerId 
    AND status = 'OFFERED' 
    AND expires_at >= CURRENT_TIMESTAMP;
  ```
- **Outcome:**
  - If candidate transaction commits first: Status becomes `ACCEPTED`. When the expiration cron executes, its `WHERE status = 'OFFERED'` condition matches 0 rows; acceptance holds.
  - If cron commits first: Status becomes `EXPIRED`. Candidate update matches 0 rows and returns HTTP 410 Gone: `{"error":"OFFER_EXPIRED"}`.
- **Automated Test:** `OfferExpirationSchedulerTest.testAcceptanceVsExpirationRace()`.

---

### 2.4 Scenario 4: Multiple Simultaneous Submissions (Double-Click / Network Retry)
- **Conflicting Operations:** User double-clicks "Submit Application" button, sending two identical HTTP requests at the same millisecond.
- **Invariant Preserved:** Exactly one application record must be created (INV-APP-001).
- **Enforcement Point:** `job_application_submission_ledger` unique constraint on `idempotency_key`.
- **Mechanism:** Request 1 inserts row with status `IN_PROGRESS`. Request 2 encounters unique constraint violation on `idempotency_key`, pauses, and returns the cached HTTP 201 payload once Request 1 commits.
- **API Response:** Both requests receive identical HTTP 201 Created responses with the same `applicationId`. Exactly one application row exists in `job_applications`.
- **Automated Test:** `JobApplicationIdempotencyTest.testDoubleSubmitYieldsSingleRecord()`.

---

### 2.5 Scenario 5: Requisition Headcount Exhaustion on Simultaneous Final Hires
- **Conflicting Operations:** Job requisition has exactly 1 remaining opening (`openings_count = 1`). Two candidates accept offers and both HR leads click "Confirm Hire" simultaneously.
- **Invariant Preserved:** Requisitions must not exceed authorized headcount (INV-HIR-003).
- **Enforcement Point:** Database atomic decrement:
  ```sql
  UPDATE job_postings 
  SET openings_count = openings_count - 1 
  WHERE id = :jobId AND openings_count > 0;
  ```
- **Outcome:** Candidate 1 transaction updates `openings_count = 0` (1 row affected) -> status transitions to `HIRED`. Candidate 2 transaction matches 0 rows affected -> rolls back hire transition and returns HTTP 409 Conflict: `{"error":"REQUISITION_EXHAUSTED"}`.
- **Automated Test:** `FinalHiringConfirmationTest.testHeadcountExhaustionBlocksExcessHire()`.

---

## 3. Concurrency Architecture Summary Table

| Concurrency Scenario | Invariant Protected | Conflict Mechanism | Authoritative Gate | HTTP Response Code |
| :--- | :--- | :--- | :--- | :---: |
| **Pipeline Drag-and-Drop** | Lost update prevention | Optimistic Locking (`@Version`) | Hibernate / PostgreSQL | **409 Conflict** |
| **Interview Scheduling** | No double-booking | Exclusion Constraint (GiST) | PostgreSQL Engine | **409 Conflict** |
| **Scorecard Submission** | Scorecard immutability | Entity Listener + Trigger | Database Trigger | **403 Forbidden** |
| **Application Submission**| Idempotency / No duplicates | Unique Idempotency Key | `submission_ledger` | **201 Cached** |
| **Offer Acceptance** | Time validity | Conditional Atomic Update | PostgreSQL Engine | **410 Gone** |
| **Requisition Decrement** | Headcount control | Atomic Decrement (`openings > 0`)| PostgreSQL Engine | **409 Conflict** |
