# HirrApp — Module 07 Deliverable 2: Application Lifecycle & Transition Matrix

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 07 — Recruitment State Machines, Lifecycle & Transition Architecture
- **Deliverable:** Deliverable 2 — Application Lifecycle & Transition Matrix
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Principal Software Architect, Senior Java/Spring Boot Domain Expert
- **Status:** APPROVED / CANONICAL APPLICATION LIFECYCLE SPECIFICATION

### Executive Overview
This document specifies the authoritative state machine governing the candidate application lifecycle in HirrApp. Grounded in the 8 canonical states defined in `ApplicationStatus.java` and governed by the business decisions finalized in Module 02 (**REC-001**, **REC-002**, **REC-003**, **REC-005**), this specification provides the complete transition matrix for every permitted, guarded, and forbidden state shift.

---

## 2. Canonical Application State Flow Diagram

```mermaid
stateDiagram-v2
    [*] --> APPLIED : Submit Application (Candidate)
    
    APPLIED --> SCREENING : Advance to Screening (Recruiter)
    APPLIED --> REJECTED : Initial Rejection (Recruiter)
    APPLIED --> WITHDRAWN : Voluntary Withdrawal (Candidate)
    
    SCREENING --> SHORTLISTED : Pass Screening Rubric (Score >= 70%)
    SCREENING --> REJECTED : Screening Rejection (Recruiter)
    SCREENING --> WITHDRAWN : Voluntary Withdrawal (Candidate)
    
    SHORTLISTED --> INTERVIEW : Schedule Round 1 (Recruiter)
    SHORTLISTED --> REJECTED : Rejection (Recruiter)
    SHORTLISTED --> WITHDRAWN : Voluntary Withdrawal (Candidate)
    
    INTERVIEW --> OFFER : Issue Formal Offer (Hiring Committee)
    INTERVIEW --> SHORTLISTED : Re-evaluate / Additional Round
    INTERVIEW --> REJECTED : Interview Failure (Recruiter)
    INTERVIEW --> WITHDRAWN : Voluntary Withdrawal (Candidate)
    
    OFFER --> HIRED : Accept Offer & Clear Pre-Hire (REC-005)
    OFFER --> SHORTLISTED : Offer Declined / Re-enter Pipeline
    OFFER --> REJECTED : Offer Rescinded / Pre-Hire Failed
    OFFER --> WITHDRAWN : Candidate Declines & Withdraws
    
    HIRED --> [*] : TERMINAL (Immutable)
    REJECTED --> [*] : TERMINAL (180-Day Cooldown REC-001)
    WITHDRAWN --> [*] : TERMINAL (Reapplication Permitted)
```

---

## 3. Exhaustive Application State Transition Matrix

| Current State | Requested Action | Target State | Initiating Role | Permissions Required | Preconditions & Guards | Validation Rules | Atomic Database Mutations | Event Published | Notification Dispatched | Audit Record | Failure Response | Concurrency & Retry Behavior | Test Case |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`[*]`** | `SUBMIT` | `APPLIED` | `ROLE_USER` (Candidate) | `CAN_SUBMIT_APPLICATION` | Job is `ACTIVE`, approved, `deadline > NOW()`; no active app for job | Form answers validate against schema; resume attached | `INSERT job_applications`, `INSERT submission_ledger` | `ApplicationSubmitted` | Candidate submission email | `action = SUBMIT`, `actor = candidateId` | 422 (Closed job), 409 (Already applied) | Idempotent via `Idempotency-Key` header | `testSubmitApplicationSuccess()` |
| **`APPLIED`** | `START_SCREENING`| `SCREENING` | `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN` | `CAN_MANAGE_PIPELINE` | Application in `APPLIED`; company matches caller tenant | None | `UPDATE job_applications SET status = 'SCREENING', version = version + 1` | `ApplicationStageChanged` | None | `action = ADVANCE`, `from = APPLIED`, `to = SCREENING` | 403 (Wrong tenant), 409 (Optimistic lock clash) | Retry with latest version | `testAdvanceAppliedToScreening()` |
| **`APPLIED`** | `REJECT` | `REJECTED` | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`| `CAN_REJECT_CANDIDATE` | Application in `APPLIED`; rejection reason text provided | `rejection_reason` length >= 10 chars | `UPDATE job_applications SET status = 'REJECTED', rejection_reason = ?` | `ApplicationRejected` | Candidate polite rejection email | `action = REJECT`, `reason = text` | 400 (Missing reason text) | Idempotent | `testRejectFromApplied()` |
| **`APPLIED`** | `WITHDRAW` | `WITHDRAWN` | `ROLE_USER` (Candidate) | `CAN_WITHDRAW_OWN_APP` | `application.userId == principal.id`; status not terminal | Withdrawal reason provided | `UPDATE job_applications SET status = 'WITHDRAWN', withdrawn_at = NOW()` | `ApplicationWithdrawn` | Recruiter withdrawal alert | `action = WITHDRAW`, `actor = candidateId` | 403 (Not owner), 409 (Already terminal) | Idempotent | `testCandidateWithdrawsFromApplied()` |
| **`SCREENING`** | `SHORTLIST` | `SHORTLISTED`| `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`| `CAN_MANAGE_PIPELINE` | Screening rubric score >= 70% OR authorized override text | Override reason mandatory if score < 70% | `UPDATE job_applications SET status = 'SHORTLISTED', version = version + 1` | `ApplicationStageChanged` | Recruiter task alert | `action = SHORTLIST`, `override = boolean` | 422 (Failing score without override) | Version locked | `testAdvanceScreeningToShortlist()` |
| **`SCREENING`** | `REJECT` | `REJECTED` | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`| `CAN_REJECT_CANDIDATE` | Rubric completed with FAIL recommendation | Rejection reason text mandatory | `UPDATE job_applications SET status = 'REJECTED'` | `ApplicationRejected` | Candidate rejection email | `action = REJECT`, `score = numeric` | 400 (Missing reason) | Idempotent | `testRejectFromScreening()` |
| **`SCREENING`** | `WITHDRAW` | `WITHDRAWN` | `ROLE_USER` (Candidate) | `CAN_WITHDRAW_OWN_APP` | Candidate ownership; non-terminal | Reason provided | `UPDATE job_applications SET status = 'WITHDRAWN'` | `ApplicationWithdrawn` | Recruiter alert | `action = WITHDRAW` | 403 (Not owner) | Idempotent | `testWithdrawFromScreening()` |
| **`SHORTLISTED`**| `SCHEDULE_INTERVIEW`| `INTERVIEW` | `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN` | `CAN_SCHEDULE_INTERVIEW` | Shortlisted status; interviewer slot available | No double-booking conflict | `UPDATE job_applications SET status = 'INTERVIEW'`, `INSERT interviews` | `InterviewScheduled` | Interview invite (.ics) to candidate/panel | `action = SCHEDULE`, `round = 1` | 409 (Interviewer double-booked) | Pessimistic slot lock | `testAdvanceShortlistToInterview()` |
| **`SHORTLISTED`**| `REJECT` | `REJECTED` | `ROLE_RECRUITER` | `CAN_REJECT_CANDIDATE` | Reason provided | Valid reason text | `UPDATE job_applications SET status = 'REJECTED'` | `ApplicationRejected` | Candidate rejection email | `action = REJECT` | 400 (Missing reason) | Idempotent | `testRejectFromShortlist()` |
| **`INTERVIEW`** | `EXTEND_OFFER` | `OFFER` | `ROLE_COMPANY_OWNER`, `ROLE_HIRING_MANAGER`| `CAN_APPROVE_HIRE` | Passing scorecard consensus across all rounds; comp approved | Formal hiring decision recorded in `hiring_decisions` | `UPDATE job_applications SET status = 'OFFER'`, `INSERT job_offers` | `OfferIssued` | Candidate offer letter email | `action = EXTEND_OFFER`, `decisionId = ?` | 412 (Missing completed scorecards) | Optimistic lock | `testAdvanceInterviewToOffer()` |
| **`INTERVIEW`** | `RE_EVALUATE` | `SHORTLISTED`| `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`| `CAN_MANAGE_PIPELINE` | Panel requests additional review or alternate requisition | Mandatory re-evaluation notes | `UPDATE job_applications SET status = 'SHORTLISTED'` | `ApplicationStageChanged` | Team review task | `action = RE_EVALUATE` | 400 (Missing notes) | Version locked | `testInterviewReturnToShortlist()` |
| **`INTERVIEW`** | `REJECT` | `REJECTED` | `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`| `CAN_REJECT_CANDIDATE` | Negative panel scorecard consensus | Rejection reason text | `UPDATE job_applications SET status = 'REJECTED'` | `ApplicationRejected` | Candidate rejection email | `action = REJECT`, `consensus = NO_HIRE` | 400 (Missing reason) | Idempotent | `testRejectFromInterview()` |
| **`INTERVIEW`** | `WITHDRAW` | `WITHDRAWN` | `ROLE_USER` (Candidate) | `CAN_WITHDRAW_OWN_APP` | Candidate ownership | Cancel future interview slots | `UPDATE job_applications SET status = 'WITHDRAWN'`, `UPDATE interviews SET status = 'CANCELLED'` | `ApplicationWithdrawn` | Cancel calendar invites | `action = WITHDRAW` | 403 (Not owner) | Void slot locks | `testWithdrawDuringInterview()` |
| **`OFFER`** | `CONFIRM_HIRE` | `HIRED` | `ROLE_COMPANY_OWNER`, `ROLE_COMPANY_ADMIN` | `CAN_CONFIRM_HIRE` | **REC-005:** Offer accepted (`job_offers.status = 'ACCEPTED'`) AND pre-hire cleared (`prehire.status = 'CLEARED'`) | Openings remaining on job requisition > 0 | `UPDATE job_applications SET status = 'HIRED'`, `UPDATE job_postings SET openings = openings - 1` | `CandidateHired` | Welcome onboard notification | `action = CONFIRM_HIRE`, `hiredAt = NOW()` | 412 (Pre-hire not cleared), 409 (Zero openings) | Saga rollback if opening decrement fails | `testConfirmHireSuccess()` |
| **`OFFER`** | `OFFER_DECLINED`| `SHORTLISTED`| `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`| `CAN_MANAGE_PIPELINE` | Candidate declined offer terms; company seeks re-negotiation | Negotiation notes logged | `UPDATE job_applications SET status = 'SHORTLISTED'` | `ApplicationStageChanged` | Recruiter task alert | `action = OFFER_DECLINED_RETRY` | 400 (Missing notes) | Version locked | `testOfferDeclinedReturnToShortlist()` |
| **`OFFER`** | `RESCIND_OFFER`| `REJECTED` | `ROLE_COMPANY_OWNER`, `ROLE_ADMIN` | `CAN_RESCIND_OFFER` | Formal decision to withdraw offer; executive authorization | Rescission justification text mandatory | `UPDATE job_applications SET status = 'REJECTED'`, `UPDATE job_offers SET status = 'REVOKED'` | `OfferRevoked`, `ApplicationRejected` | Formal revocation notice | `action = RESCIND_OFFER`, `approver = ?` | 403 (Unauthorized) | Idempotent | `testRescindOffer()` |

---

## 4. Forbidden Application Transitions Matrix

The following table explicitly specifies transitions that must be **REJECTED BY THE BACKEND ENGINE**, along with the exact HTTP error code and structured error response:

| Source State | Requested Target | Rejection Rationale | HTTP Status | Error Code | Error Response Contract |
| :--- | :--- | :--- | :---: | :--- | :--- |
| **`APPLIED`** | `HIRED` | Bypasses all screening, interview evaluations, decisions, and pre-hire verifications. | **422** | `ILLEGAL_TRANSITION_SKIP` | `{"status": 422, "error": "UNPROCESSABLE_ENTITY", "message": "Cannot jump from APPLIED directly to HIRED. Mandatory lifecycle steps required."}` |
| **`APPLIED`** | `OFFER` | An offer cannot be formulated without completed interview evaluations and committee approval. | **422** | `ILLEGAL_TRANSITION_SKIP` | `{"status": 422, "error": "UNPROCESSABLE_ENTITY", "message": "Candidate must complete interview rounds before receiving an offer."}` |
| **`SCREENING`** | `HIRED` | Skipping interviews and offers violates statutory hiring policy. | **422** | `ILLEGAL_TRANSITION_SKIP` | `{"status": 422, "error": "UNPROCESSABLE_ENTITY", "message": "Screening cannot transition directly to HIRED."}` |
| **`REJECTED`** | `APPLIED` | Rejected applications cannot be reopened in-place (REC-001, REC-002). Must submit new application post-cooldown. | **409** | `TERMINAL_STATE_IMMUTABLE` | `{"status": 409, "error": "CONFLICT", "message": "Terminal applications cannot be modified. Candidate must reapply after 180-day cooldown."}` |
| **`REJECTED`** | `INTERVIEW` | Rejection is permanently terminal. Cannot schedule interviews for rejected candidates. | **409** | `TERMINAL_STATE_IMMUTABLE` | `{"status": 409, "error": "CONFLICT", "message": "Cannot schedule interviews for an application in REJECTED status."}` |
| **`WITHDRAWN`** | `SHORTLISTED` | Candidate voluntarily terminated application. Reinstating without candidate consent is forbidden. | **409** | `TERMINAL_STATE_IMMUTABLE` | `{"status": 409, "error": "CONFLICT", "message": "Withdrawn applications cannot be reactivated."}` |
| **`HIRED`** | `APPLIED` | Canonical hire is permanently immutable (REC-002). | **409** | `TERMINAL_STATE_IMMUTABLE` | `{"status": 409, "error": "CONFLICT", "message": "HIRED status is permanent and immutable."}` |
| **`HIRED`** | `WITHDRAWN` | Candidates cannot withdraw after confirmed hiring has finalized. Requires formal employment termination. | **409** | `TERMINAL_STATE_IMMUTABLE` | `{"status": 409, "error": "CONFLICT", "message": "Confirmed hires cannot be withdrawn via applicant tracking system."}` |
| **`OFFER`** | `HIRED` *(Pre-Hire Incomplete)* | Transitioning to `HIRED` while pre-hire background checks are pending or failed violates REC-005. | **412** | `PRECONDITION_FAILED` | `{"status": 412, "error": "PRECONDITION_FAILED", "message": "Pre-hire verification is not cleared. Candidate cannot be marked HIRED."}` |

---

## 5. Terminal State & Reopening Governance

1. **Strict Immutability Invariant (REC-002):** Once an application enters `HIRED`, `REJECTED`, or `WITHDRAWN`, its `status` column can **NEVER** be updated. All subsequent update requests receive HTTP 409 Conflict.
2. **Prohibition of In-Place Reopening:** If an administrative error occurred (e.g. candidate was rejected by mistake), the platform does **NOT** mutate the historical record. Instead, the recruiter uses the audited "Administrative Reapplication Waiver" feature to permit the candidate to submit a clean, new application linked to the prior record for audit traceability.
3. **Reapplication Cooldown (REC-001):**
   - Candidates whose application reached `REJECTED` are blocked from reapplying to the same job for **180 days**.
   - Candidates who voluntarily `WITHDRAWN` may reapply immediately if the job posting remains open and active.
