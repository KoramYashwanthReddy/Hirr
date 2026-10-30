# MODULE 02 — RECRUITMENT STATE AND TRANSITION MATRIX

**Platform:** HirrApp Enterprise Talent & Recruitment Platform  
**Document Code:** RECRUIT-STATE-MATRIX-02  
**Module:** Module 02 of 50 — Recruitment Decision Register & Business Rules Finalization  
**Phase:** Phase 1 — Recruitment Architecture, Requirements & Domain Foundation  
**Version:** 1.0.0-PROD-SPEC  
**Status:** ARCHITECTURE APPROVED & BUSINESS RULES FINALIZED  
**Author:** Principal Software Architect, Senior Spring Boot Engineer, PostgreSQL Database Architect, QA Automation Lead  

---

## 1. Master Application Lifecycle State & Transition Matrix

This matrix specifies every valid and invalid transition across the 8 canonical application states, defining transition guards, permitted actors, database effects, audit events, and failure handling.

| Current State | Target State | Permitted? | Transition Guards & Validation Logic | Permitted Actors | Database Side Effects | Dispatched Outbox Events | Failure Behavior |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `[*]` | `APPLIED` | **YES** | Job listing is `ACTIVE`/`PUBLISHED`; unexpired; deadline not passed; dynamic form valid; primary resume attached; no active application for candidate; cooldown passed if previously rejected. | Candidate (`ROLE_USER`), System | Insert `job_applications`; insert `job_application_submission_ledger`; insert `application_status_history`. | `APPLICATION_CREATED` | Abort transaction; rollback; record failed idempotency if error. |
| `APPLIED` | `SCREENING` | **YES** | Actor belongs to company; application version matches; target stage is active. | Recruiter (`ROLE_RECRUITER`), Hiring Manager, Admin | Update `job_applications.status = 'SCREENING'`; increment `version`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED` | HTTP 409 Conflict if version mismatch. |
| `APPLIED` | `SHORTLISTED` | **YES** | Direct shortlisting permitted for high-relevance candidates; version matches. | Recruiter, Hiring Manager, Admin | Update `job_applications.status = 'SHORTLISTED'`; increment `version`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED` | HTTP 409 Conflict on concurrent update. |
| `APPLIED` | `INTERVIEW` | **NO** | Direct jump to interview without screening or shortlisting violates funnel invariants. | None | None | None | HTTP 400 Bad Request: "Direct transition from APPLIED to INTERVIEW is prohibited." |
| `APPLIED` | `OFFER` | **NO** | Extending an offer directly from applied without evaluation is prohibited. | None | None | None | HTTP 400 Bad Request: "Cannot extend offer from APPLIED state." |
| `APPLIED` | `HIRED` | **NO** | Direct hire bypasses offer, pre-hire checks, and approvals. | None | None | None | HTTP 400 Bad Request: "Direct hire from APPLIED is strictly prohibited." |
| `APPLIED` | `REJECTED` | **YES** | Mandatory rejection category provided; version matches. | Recruiter, Hiring Manager, Admin | Update `status = 'REJECTED'`; set `rejection_reason`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED`, `APPLICATION_REJECTED` | HTTP 400 if rejection reason missing. |
| `APPLIED` | `WITHDRAWN` | **YES** | Requesting actor is the applicant user or authorized recruiter with candidate consent. | Candidate, Recruiter | Update `status = 'WITHDRAWN'`; set `withdrawn_at = NOW()`; insert `application_status_history`. | `APPLICATION_WITHDRAWN` | HTTP 403 if non-owner attempts withdrawal. |
| `SCREENING` | `SHORTLISTED` | **YES** | Candidate meets criteria; screening score $\ge$ threshold (or manual override reason provided). | Recruiter, Hiring Manager, Admin | Update `status = 'SHORTLISTED'`; increment `version`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED` | HTTP 422 if failing score without override. |
| `SCREENING` | `APPLIED` | **YES** | Rollback permitted for re-routing to another recruiter. | Recruiter, Admin | Update `status = 'APPLIED'`; increment `version`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED` | HTTP 409 Conflict on version mismatch. |
| `SCREENING` | `INTERVIEW` | **YES** | Fast-track interview scheduling permitted if screening passed. | Recruiter, Hiring Manager, Admin | Update `status = 'INTERVIEW'`; increment `version`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED` | Rollback if scheduling validation fails. |
| `SCREENING` | `OFFER` | **NO** | Offer requires interview completion (unless waived by executive override). | None | None | None | HTTP 400 Bad Request: "Interview required prior to offer." |
| `SCREENING` | `HIRED` | **NO** | Direct hire without offer and verification prohibited. | None | None | None | HTTP 400 Bad Request: "Direct hire from SCREENING is prohibited." |
| `SCREENING` | `REJECTED` | **YES** | Screening failed or candidate disqualified; reason required. | Recruiter, Hiring Manager, Admin | Update `status = 'REJECTED'`; set `rejection_reason`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED`, `APPLICATION_REJECTED` | HTTP 400 if reason missing. |
| `SCREENING` | `WITHDRAWN` | **YES** | Candidate requests voluntary withdrawal. | Candidate, Recruiter | Update `status = 'WITHDRAWN'`; set `withdrawn_at = NOW()`; insert `application_status_history`. | `APPLICATION_WITHDRAWN` | HTTP 403 if non-owner. |
| `SHORTLISTED` | `INTERVIEW` | **YES** | At least one interview session planned or scheduled; version matches. | Recruiter, Hiring Manager, Admin | Update `status = 'INTERVIEW'`; increment `version`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED`, `INTERVIEW_SCHEDULED` | HTTP 409 Conflict on version mismatch. |
| `SHORTLISTED` | `SCREENING` | **YES** | Demotion / re-screening permitted if candidate profile was flagged. | Recruiter, Admin | Update `status = 'SCREENING'`; increment `version`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED` | HTTP 409 Conflict on version mismatch. |
| `SHORTLISTED` | `OFFER` | **YES** | Direct offer permitted ONLY if requisition is tagged `EXEMPT_FROM_INTERVIEWS` by Company Owner. | Company Owner, Admin | Update `status = 'OFFER'`; create `job_offers`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED`, `OFFER_EXTENDED` | HTTP 403 if standard recruiter attempts direct offer. |
| `SHORTLISTED` | `HIRED` | **NO** | Must pass through OFFER and pre-hire checks. | None | None | None | HTTP 400 Bad Request: "Direct hire from SHORTLISTED is prohibited." |
| `SHORTLISTED` | `REJECTED` | **YES** | Candidate not selected for interview pool; reason required. | Recruiter, Hiring Manager, Admin | Update `status = 'REJECTED'`; set `rejection_reason`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED`, `APPLICATION_REJECTED` | HTTP 400 if reason missing. |
| `SHORTLISTED` | `WITHDRAWN` | **YES** | Candidate voluntary withdrawal. | Candidate, Recruiter | Update `status = 'WITHDRAWN'`; set `withdrawn_at = NOW()`; insert `application_status_history`. | `APPLICATION_WITHDRAWN` | HTTP 403 if non-owner. |
| `INTERVIEW` | `OFFER` | **YES** | Final interview concluded; `hiring_decisions` record approved by executive; formal offer drafted. | Recruiter, Hiring Manager, Company Owner | Update `status = 'OFFER'`; link `hiring_decision_id`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED`, `OFFER_EXTENDED` | HTTP 422 if hiring decision is not `APPROVED`. |
| `INTERVIEW` | `SHORTLISTED` | **YES** | Candidate held for other upcoming requisitions. | Recruiter, Hiring Manager | Update `status = 'SHORTLISTED'`; increment `version`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED` | HTTP 409 Conflict on version mismatch. |
| `INTERVIEW` | `HIRED` | **NO** | Direct hire without offer acceptance and pre-hire check prohibited. | None | None | None | HTTP 400 Bad Request: "Must extend and accept offer prior to hire." |
| `INTERVIEW` | `REJECTED` | **YES** | Post-interview rejection; interviewer scorecards finalized; reason required. | Recruiter, Hiring Manager, Admin | Update `status = 'REJECTED'`; set `rejection_reason`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED`, `APPLICATION_REJECTED` | HTTP 400 if reason missing. |
| `INTERVIEW` | `WITHDRAWN` | **YES** | Candidate voluntary withdrawal; upcoming interviews automatically cancelled. | Candidate, Recruiter | Update `status = 'WITHDRAWN'`; cancel pending interviews; insert `application_status_history`. | `APPLICATION_WITHDRAWN`, `INTERVIEW_CANCELLED` | Release interview calendar slots. |
| `OFFER` | `HIRED` | **YES** | **Strict Pre-Hire Gate**: Associated `job_offers.status == 'ACCEPTED'`; all mandatory `recruitment_task_assignments` are `COMPLETED`; `filled_positions < total_positions`. | Company Owner, Admin, Lead Recruiter | Update `status = 'HIRED'`; increment `job_postings.filled_positions`; insert `application_status_history`. | `APPLICATION_STATUS_CHANGED`, `CANDIDATE_HIRED` | HTTP 422 if offer not accepted or pre-hire tasks incomplete. |
| `OFFER` | `REJECTED` | **YES** | Offer rescinded by company OR declined by candidate without negotiation. | Company Owner, Admin, Recruiter | Update `status = 'REJECTED'`; set `rejection_reason = 'Offer Rescinded/Declined'`; insert history. | `APPLICATION_STATUS_CHANGED` | HTTP 403 if standard recruiter rescinds without approval. |
| `OFFER` | `WITHDRAWN` | **YES** | Candidate formally declines and withdraws candidacy. | Candidate | Update `status = 'WITHDRAWN'`; mark `job_offers.status = 'DECLINED'`; insert history. | `APPLICATION_WITHDRAWN`, `OFFER_DECLINED` | Release reserved vacancy slot. |
| `HIRED` | `[*]` | **NO** | Terminal state. *Legacy code allowing HIRED -> REJECTED is disabled.* Reversal requires compliance workflow `cancel-hire`. | Company Owner only (via audit reversal) | Mark `is_reversed = TRUE`; dispatch `HIRE_REVERSED`. | `HIRE_REVERSED` | HTTP 400 Bad Request: "HIRED is a terminal state. Reversal requires compliance workflow." |
| `REJECTED` | `APPLIED` | **CONDITIONAL** | Allowed ONLY via explicit administrative "Reopen Application" action by Company Admin. | Company Admin, Owner | Update `status = 'APPLIED'`; reset rejection reason; insert `application_status_history`. | `APPLICATION_REOPENED` | HTTP 403 if standard recruiter attempts unapproved reopen. |
| `WITHDRAWN` | `APPLIED` | **CONDITIONAL** | Candidate re-applies after 24-hour cooling window IF job remains active. | Candidate | Creates NEW application record; original withdrawn record remains archived. | `APPLICATION_CREATED` | HTTP 422 if job closed or cooling window active. |

---

## 2. Interview Status Sub-State Machine

```mermaid
stateDiagram-v2
    [*] --> SCHEDULED : Slot Booked & Confirmed
    SCHEDULED --> RESCHEDULED : Reschedule Requested & Time Changed
    RESCHEDULED --> SCHEDULED : New Slot Confirmed
    SCHEDULED --> COMPLETED : Interview Conducted & Ended
    SCHEDULED --> CANCELLED : Cancelled by Organizer / Candidate
    SCHEDULED --> NO_SHOW : Candidate or Interviewer Absent
    COMPLETED --> [*]
    CANCELLED --> [*]
    NO_SHOW --> [*]
```

* **Transition Guards:**
  * `SCHEDULED -> COMPLETED`: Permitted only after `scheduled_at` timestamp has passed.
  * `SCHEDULED -> CANCELLED`: Releases interviewer calendar slot and external Google/Outlook event.
  * `SCHEDULED -> NO_SHOW`: Requires actor notes specifying whether candidate or interviewer failed to attend; triggers notification to recruiter.

---

## 3. Collaborative Hiring Decision State Machine

```mermaid
stateDiagram-v2
    [*] --> PENDING_REVIEW : Initial Assessment & Scorecard Collection
    PENDING_REVIEW --> PENDING_APPROVAL : Decision Recorded by Recruiter/HM (Approval Required)
    PENDING_REVIEW --> APPROVED : Decision Recorded by Company Owner/Admin (Direct Authority)
    PENDING_REVIEW --> REJECTED : Decision Recorded as NO_HIRE
    PENDING_REVIEW --> ON_HOLD : Position Paused / Headcount Review
    PENDING_APPROVAL --> APPROVED : Executive Sign-Off Executed
    PENDING_APPROVAL --> REJECTED : Executive Disapproves Decision
    APPROVED --> [*] : Triggers Formal Offer Creation
    REJECTED --> [*] : Triggers Application Rejection Workflow
```

* **Transition Guards:**
  * `PENDING_APPROVAL -> APPROVED`: Actor must hold `ROLE_COMPANY_OWNER` or `ROLE_COMPANY_ADMIN` in the target company.
  * Override Guard: Any change reversing an earlier decision requires `is_override = TRUE` and mandatory `override_reason`.

---

## 4. Formal Offer Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> DRAFT : Recruiter Drafts Compensation Package
    DRAFT --> PENDING_APPROVAL : Submitted for Executive / Finance Sign-Off
    PENDING_APPROVAL --> APPROVED : Executive Approved
    PENDING_APPROVAL --> DRAFT : Changes Requested by Approver
    APPROVED --> EXTENDED : Presented to Candidate
    EXTENDED --> UNDER_NEGOTIATION : Candidate Submits Counter-Offer
    UNDER_NEGOTIATION --> EXTENDED : Recruiter Issues Revised Offer Version
    EXTENDED --> ACCEPTED : Candidate Electronically Signs
    EXTENDED --> DECLINED : Candidate Rejects Offer
    EXTENDED --> EXPIRED : Validity Deadline Exceeded
    EXTENDED --> RESCINDED : Company Revokes Offer
    ACCEPTED --> [*] : Cleared for Pre-Hire & HIRED Finalization
```

* **Transition Guards:**
  * `EXTENDED -> ACCEPTED`: Requires valid electronic signature token; cannot accept after `expires_at`.
  * `EXTENDED -> UNDER_NEGOTIATION`: Candidate must provide counter-terms; freezes candidate acceptance until recruiter responds.
  * `UNDER_NEGOTIATION -> EXTENDED`: Increments offer `version`, archives previous terms, requires executive re-approval if compensation exceeds band.

---

## 5. Pre-Hire Task Verification State Machine

```mermaid
stateDiagram-v2
    [*] --> PENDING : Pre-Hire Task Generated (e.g. Background Check)
    PENDING --> IN_PROGRESS : Verification Initiated / Vendor Contacted
    IN_PROGRESS --> COMPLETED : Clearance Verified & Document Uploaded
    IN_PROGRESS --> FAILED : Background Check Failed / Ineligible
    PENDING --> WAIVED : Waived by Company Owner with Justification
    COMPLETED --> [*] : Unlocks Final HIRED Gate
    FAILED --> [*] : Blocks HIRED Gate; Prompts Offer Rescission
    WAIVED --> [*] : Unlocks Final HIRED Gate
```

---
*State and Transition Matrix Finalized for Implementation Verification.*

