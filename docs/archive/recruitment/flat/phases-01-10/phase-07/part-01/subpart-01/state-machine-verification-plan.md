# HirrApp — Module 07 Deliverable 9: State Machine Verification & Testing Plan

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 07 — Recruitment State Machines, Lifecycle & Transition Architecture
- **Deliverable:** Deliverable 9 — State Machine Verification & Testing Plan
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Quality Assurance Architect, Senior Automation Test Lead
- **Status:** APPROVED / CANONICAL TEST VERIFICATION SPECIFICATION

### Executive Overview
This document specifies the comprehensive verification strategy for all recruitment state machines in HirrApp. In accordance with strict QA standards, **test coverage is evaluated based on transition and invariant completeness**, ensuring that every permitted transition, forbidden transition, race condition, and business invariant has an automated verification test.

---

## 2. Test Layer Hierarchy

```mermaid
graph TD
    subgraph Test Execution Layers
        L1[Layer 1: Pure Domain Unit Tests - POJO State Machines]
        L2[Layer 2: Repository & Constraint Tests - H2/PostgreSQL Invariants]
        L3[Layer 3: Service & Concurrency Tests - Multi-Threaded Races]
        L4[Layer 4: Web API & Security Tests - MockMvc Role/Tenant Guards]
        L5[Layer 5: End-to-End Lifecycle Tests - Candidate to Hired Saga]
    end

    L1 --> L2
    L2 --> L3
    L3 --> L4
    L4 --> L5
```

---

## 3. Transition Test Matrix & Automated Test Specifications

### 3.1 Positive Transition Test Suite (`ApplicationStatePositiveTransitionTest`)
Every valid transition must assert:
1. Valid preconditions and caller authorization.
2. Exact target state mutation.
3. Accurate optimistic lock increment (`version = version + 1`).
4. Append-only transition history record in `job_application_status_history`.
5. Atomic insertion into `outbox_events`.

| Test ID | Starting State | Action | Expected State | Assertions |
| :--- | :--- | :--- | :--- | :--- |
| **TC-POS-01** | `APPLIED` | `START_SCREENING` | `SCREENING` | Status = `SCREENING`, outbox event = `ApplicationStageChanged` |
| **TC-POS-02** | `SCREENING` | `SHORTLIST` | `SHORTLISTED` | Status = `SHORTLISTED`, score >= 70% |
| **TC-POS-03** | `SHORTLISTED` | `SCHEDULE_INTERVIEW`| `INTERVIEW` | Status = `INTERVIEW`, interview row created in `SCHEDULED` |
| **TC-POS-04** | `INTERVIEW` | `EXTEND_OFFER` | `OFFER` | Status = `OFFER`, offer row created in `DRAFT` |
| **TC-POS-05** | `OFFER` | `CONFIRM_HIRE` | `HIRED` | Status = `HIRED`, `openings_count` decremented by 1, pre-hire checked |
| **TC-POS-06** | `APPLIED` | `WITHDRAW` | `WITHDRAWN` | Status = `WITHDRAWN`, `withdrawn_at` populated |
| **TC-POS-07** | `SCREENING` | `REJECT` | `REJECTED` | Status = `REJECTED`, `rejection_reason` populated |

---

### 3.2 Negative / Forbidden Transition Test Suite (`ApplicationStateNegativeTransitionTest`)
Every forbidden transition must assert that the database state remains completely unchanged and that a structured error code is returned:

| Test ID | Starting State | Requested Action | Forbidden State | Expected Status Code | Expected Error Code |
| :--- | :--- | :--- | :--- | :---: | :--- |
| **TC-NEG-01** | `APPLIED` | `FORCE_HIRE` | `HIRED` | **422** | `ILLEGAL_STATE_TRANSITION` |
| **TC-NEG-02** | `APPLIED` | `DIRECT_OFFER`| `OFFER` | **422** | `ILLEGAL_STATE_TRANSITION` |
| **TC-NEG-03** | `REJECTED` | `REOPEN` | `APPLIED` | **409** | `TERMINAL_STATE_IMMUTABLE` |
| **TC-NEG-04** | `REJECTED` | `SCHEDULE` | `INTERVIEW` | **409** | `TERMINAL_STATE_IMMUTABLE` |
| **TC-NEG-05** | `WITHDRAWN` | `REACTIVATE`| `SHORTLISTED`| **409** | `TERMINAL_STATE_IMMUTABLE` |
| **TC-NEG-06** | `HIRED` | `WITHDRAW` | `WITHDRAWN` | **409** | `TERMINAL_STATE_IMMUTABLE` |
| **TC-NEG-07** | `OFFER` | `CONFIRM_HIRE`| `HIRED` | **412** | `PRECONDITION_FAILED` *(Pre-hire incomplete)* |

---

### 3.3 Concurrency & High-Load Race Condition Test Suite

#### TC-CONC-01: Simultaneous Kanban State Shifts (Optimistic Lock Test)
- **Setup:** Launch 10 concurrent threads attempting to update the status of Application #501 from `APPLIED` to different target states.
- **Assertion:** Exactly 1 thread succeeds (HTTP 200); exactly 9 threads fail with `OptimisticLockingFailureException` mapped to HTTP 409 Conflict. The final database entity has `version = 2`.

#### TC-CONC-02: Simultaneous Interview Slot Booking (Exclusion Lock Test)
- **Setup:** Launch 2 concurrent threads attempting to schedule Interviewer #10 for overlapping slots (2:00 PM–3:00 PM vs 2:30 PM–3:30 PM).
- **Assertion:** Exactly 1 thread commits the interview; the 2nd thread receives HTTP 409 Conflict with error code `DOUBLE_BOOKING`.

#### TC-CONC-03: Offer Acceptance vs Expiration Race
- **Setup:** Thread 1 calls `/api/offers/12/accept`; Thread 2 simultaneously executes the expiration scheduler voiding offer 12.
- **Assertion:** Either acceptance commits or expiration commits. If acceptance commits, candidate is signed and status cannot be expired; if expiration commits, candidate receives HTTP 410 Gone.

---

### 3.4 Invariant & Tenant Isolation Assertions

#### TC-SEC-01: Anti-IDOR Cross-Tenant Transition Protection
- **Setup:** Authenticated recruiter from Company A sends `PUT /api/applications/999/stage` where Application #999 belongs to Company B.
- **Assertion:** Response must be HTTP 404 Not Found (or HTTP 403 Forbidden). Zero database rows in Company B are modified.

#### TC-SEC-02: Blind Review Scorecard Masking (REC-006)
- **Setup:** Evaluator A queries `/api/interviews/200/evaluations` before submitting their own scorecard.
- **Assertion:** JSON payload contains Evaluator A's draft; Evaluator B's completed ratings are completely masked/empty in the returned collection.
