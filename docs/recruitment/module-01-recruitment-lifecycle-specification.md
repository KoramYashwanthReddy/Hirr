# MODULE 01 — RECRUITMENT LIFECYCLE & WORKFLOW SPECIFICATION

**Platform:** HirrApp Enterprise Talent & Recruitment Platform  
**Document Code:** RECRUIT-LIFECYCLE-01  
**Module:** Module 01 of 50 — Complete Recruitment Requirements & Specification Analysis  
**Phase:** Phase 1 — Recruitment Architecture, Requirements & Domain Foundation  
**Version:** 1.0.0-PROD-SPEC  
**Status:** ARCHITECTURE APPROVED  
**Author:** Principal Software Architect, Senior Spring Boot Engineer, Recruitment Workflow Specialist  

---

## 1. Recruitment Lifecycle Architecture Overview

The recruitment lifecycle in HirrApp consists of distinct but tightly orchestrated state engines across multiple domains:
1. **Application Lifecycle Engine:** Governs the formal progression of a candidate's candidacy for a specific job requisition.
2. **Screening & Assessment Workflow:** Evaluates initial qualification against structured rubrics.
3. **Interview Lifecycle Engine:** Manages individual interview rounds, schedules, calendar synchronization, and status changes.
4. **Evaluation & Scorecard Engine:** Captures structured interviewer ratings and recommendation drafts.
5. **Collaborative Hiring Decision Engine:** Manages multi-stakeholder consensus, executive approvals, and overrides.
6. **Offer & Pre-Hire Workflow:** Governs formal offer generation, compensation approval, candidate electronic review, counter-proposals, and pre-hire credential verifications.

```mermaid
stateDiagram-v2
    [*] --> APPLIED : Candidate Submits Application
    
    APPLIED --> SCREENING : Recruiter / Reviewer Begins Screening
    APPLIED --> REJECTED : Initial Rejection (Unqualified)
    APPLIED --> WITHDRAWN : Candidate Withdraws
    
    SCREENING --> SHORTLISTED : Screening Passed (Meets Criteria)
    SCREENING --> APPLIED : Rollback / Re-evaluation
    SCREENING --> REJECTED : Screening Failed
    SCREENING --> WITHDRAWN : Candidate Withdraws
    
    SHORTLISTED --> INTERVIEW : First Interview Scheduled
    SHORTLISTED --> SCREENING : Return to Screening
    SHORTLISTED --> REJECTED : Not Selected for Interviews
    SHORTLISTED --> WITHDRAWN : Candidate Withdraws
    
    INTERVIEW --> INTERVIEW : Additional Interview Rounds
    INTERVIEW --> OFFER : Hiring Decision Approved
    INTERVIEW --> REJECTED : Post-Interview Rejection
    INTERVIEW --> WITHDRAWN : Candidate Withdraws
    
    OFFER --> HIRED : Offer Accepted & Pre-Hire Verified
    OFFER --> REJECTED : Offer Rescinded / Declined
    OFFER --> WITHDRAWN : Candidate Withdraws
    
    HIRED --> [*] : Candidate Onboarded
    REJECTED --> [*] : Application Terminated
    WITHDRAWN --> [*] : Application Terminated
```

---

## 2. Canonical Application State Machine Specifications

Every application state is governed by rigorous invariants to prevent invalid transitions, unauthorized access, or inconsistent database records.

### 2.1 State: `APPLIED`
* **Semantic Meaning:** Initial ingestion state. The candidate has submitted an application; preliminary validation passed; awaiting recruiter review.
* **Authorized Actors:** Candidate (via `POST /api/applications/jobs/{jobId}/apply`), System (via API ingestion).
* **Entry Conditions:** Job listing must be `ACTIVE` or `PUBLISHED`, unexpired, not deleted, not suspended, deadline not passed, and no existing active application from candidate.
* **Permitted Next States:** `SCREENING`, `SHORTLISTED`, `REJECTED`, `WITHDRAWN`.
* **Forbidden Transitions:** `INTERVIEW`, `OFFER`, `HIRED`.
* **Required Validation:** Dynamic form answers match required fields; primary resume attached; valid `Idempotency-Key` checked against ledger.
* **Database Effects:** Insert into `job_applications` (`status = 'APPLIED'`); insert into `application_status_history`; record in `job_application_submission_ledger`.
* **Audit Events:** `APPLICATION_CREATED`, category `APPLICATION_LIFECYCLE`.
* **Notifications:** Email confirmation to candidate; in-app notification to candidate; alert to assigned company recruiters.
* **Candidate-Visible Status:** "Applied" / "Application Received".
* **Failure Handling:** Database rollback; idempotency record marked failed if unhandled exception occurs.

### 2.2 State: `SCREENING`
* **Semantic Meaning:** Recruiter or hiring team is actively reviewing resume, screening answers, and portfolio against job requirements.
* **Authorized Actors:** Recruiter (`ROLE_RECRUITER`), Hiring Manager (`ROLE_HIRING_MANAGER`), Company Admin/Owner.
* **Entry Conditions:** Application in `APPLIED` state; actor belongs to target company with `UPDATE_JOB` recruitment permission.
* **Permitted Next States:** `SHORTLISTED`, `APPLIED` (rollback), `REJECTED`, `WITHDRAWN`.
* **Forbidden Transitions:** `OFFER`, `HIRED`.
* **Required Validation:** Optimistic version matches database; reviewer identity authenticated.
* **Database Effects:** Update `job_applications.status = 'SCREENING'`; update `job_applications.version`; insert into `application_status_history`.
* **Audit Events:** `APPLICATION_STATUS_CHANGED` (`APPLIED` -> `SCREENING`).
* **Notifications:** Optional candidate milestone update (if enabled by company settings).
* **Candidate-Visible Status:** "In Review" / "Under Initial Review".
* **Failure Handling:** Optimistic lock exception returns HTTP 409 Conflict with latest version snapshot.

### 2.3 State: `SHORTLISTED`
* **Semantic Meaning:** Candidate successfully met initial screening qualifications and is queued for interview scheduling.
* **Authorized Actors:** Recruiter, Hiring Manager, Company Admin/Owner.
* **Entry Conditions:** Application in `SCREENING` or `APPLIED` state; screening assessment score above passing threshold (if criteria configured).
* **Permitted Next States:** `INTERVIEW`, `SCREENING` (demotion), `OFFER` (direct offer without formal interview, rare), `REJECTED`, `WITHDRAWN`.
* **Forbidden Transitions:** `HIRED`.
* **Required Validation:** Company membership verified; target application belongs to company.
* **Database Effects:** Update `job_applications.status = 'SHORTLISTED'`; record in `application_status_history`.
* **Audit Events:** `APPLICATION_STATUS_CHANGED` (`SCREENING` -> `SHORTLISTED`).
* **Notifications:** Candidate notification: "You have been shortlisted for [Job Title]"; team alert: candidate ready for interview scheduling.
* **Candidate-Visible Status:** "Shortlisted".
* **Failure Handling:** Transaction aborts if concurrent update detected.

### 2.4 State: `INTERVIEW`
* **Semantic Meaning:** Candidate is actively engaged in one or more interview rounds (HR, Technical, Managerial, Panel).
* **Authorized Actors:** Recruiter, Hiring Manager, Company Admin/Owner.
* **Entry Conditions:** Application in `SHORTLISTED` or `SCREENING` state; at least one interview session scheduled or ready to schedule.
* **Permitted Next States:** `OFFER`, `SHORTLISTED` (re-evaluation), `REJECTED`, `WITHDRAWN`.
* **Forbidden Transitions:** `APPLIED`, `HIRED` (direct transition to `HIRED` without offer is strictly prohibited).
* **Required Validation:** Optimistic locking verified.
* **Database Effects:** Update `job_applications.status = 'INTERVIEW'`; create record in `interviews` table; record in `application_status_history`.
* **Audit Events:** `APPLICATION_STATUS_CHANGED`, `INTERVIEW_SCHEDULED`.
* **Notifications:** Detailed interview invitation email with calendar invite (.ics), video meeting link, and preparation notes.
* **Candidate-Visible Status:** "Interviewing" / "Interview Scheduled".
* **Failure Handling:** Calendar synchronization failure does not reverse application state change; calendar retry queued.

### 2.5 State: `OFFER`
* **Semantic Meaning:** The hiring team has concluded interviews, approved a hiring recommendation, and extended a formal offer package.
* **Authorized Actors:** Recruiter, Hiring Manager, Company Admin, Company Owner.
* **Entry Conditions:** Application in `INTERVIEW` or `SHORTLISTED` state; `HiringDecision` approved by authorized executive; formal offer letter drafted.
* **Permitted Next States:** `HIRED` (upon candidate acceptance and pre-hire clearance), `REJECTED` (offer rescinded or declined), `WITHDRAWN` (candidate declined/withdrew).
* **Forbidden Transitions:** `APPLIED`, `SCREENING`, `SHORTLISTED`.
* **Required Validation:** Approver possesses required company authorization (`COMPANY_OWNER` or `COMPANY_ADMIN` if compensation requires executive sign-off).
* **Database Effects:** Update `job_applications.status = 'OFFER'`; record in `application_status_history`; create formal `job_offers` record.
* **Audit Events:** `APPLICATION_STATUS_CHANGED`, `OFFER_EXTENDED`.
* **Notifications:** High-priority email and in-app alert to candidate: "Formal Offer Extended from [Company Name]".
* **Candidate-Visible Status:** "Offer Extended".
* **Failure Handling:** Offer creation must be atomic with status update; failure aborts transaction.

### 2.6 State: `HIRED` (Terminal Success)
* **Semantic Meaning:** The hiring process is successfully completed. The candidate accepted the formal offer, and all mandatory pre-hire verifications (background, references, credentials) are verified.
* **Authorized Actors:** Recruiter, Company Admin, Company Owner.
* **Entry Conditions:** Application in `OFFER` state; offer status is `ACCEPTED`; all mandatory pre-hire tasks marked `COMPLETED`.
* **Permitted Next States:** None (Terminal State). *Note: The existing codebase anomaly allowing recruiters to transition `HIRED -> REJECTED` is flagged for deprecation in Module 02.*
* **Forbidden Transitions:** `APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`.
* **Required Validation:** Verified acceptance token; pre-hire clearance certificates recorded.
* **Database Effects:** Update `job_applications.status = 'HIRED'`; insert into `application_status_history`; close active requisition vacancy count.
* **Audit Events:** `APPLICATION_STATUS_CHANGED` (`OFFER` -> `HIRED`), `CANDIDATE_HIRED`.
* **Notifications:** Welcome email to candidate with onboarding links; team announcement broadcast; notification to HR administration.
* **Candidate-Visible Status:** "Hired" / "Offer Accepted".
* **Failure Handling:** Final hiring transaction must update job requisition filled count atomically; failure rolls back.

### 2.7 State: `REJECTED` (Terminal Disposition)
* **Semantic Meaning:** Candidate was not selected for the position at their current stage.
* **Authorized Actors:** Recruiter, Hiring Manager, Company Admin, Company Owner.
* **Entry Conditions:** Application in any non-terminal state (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`).
* **Permitted Next States:** `APPLIED` (only via explicit administrative reopen, if allowed by company policy).
* **Forbidden Transitions:** `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`.
* **Required Validation:** Mandatory internal rejection category/reason specified; rejection communication template selected.
* **Database Effects:** Update `job_applications.status = 'REJECTED'`; set `rejection_reason`; insert into `application_status_history`.
* **Audit Events:** `APPLICATION_STATUS_CHANGED` (* -> `REJECTED`).
* **Notifications:** Polite, professional rejection email dispatched according to company delay settings (e.g. 24h delay to prevent immediate negative candidate experience).
* **Candidate-Visible Status:** "Application Not Selected" / "Closed". Internal rejection reason is NEVER exposed to candidate.
* **Failure Handling:** Optimistic conflict forces reviewer to re-verify candidate's current state before rejecting.

### 2.8 State: `WITHDRAWN` (Terminal Candidate Disposition)
* **Semantic Meaning:** Candidate voluntarily withdrew their application from consideration.
* **Authorized Actors:** Candidate (`ROLE_USER`), Recruiter on behalf of candidate with written confirmation.
* **Entry Conditions:** Application in any non-terminal state prior to `HIRED`.
* **Permitted Next States:** None (Terminal State).
* **Forbidden Transitions:** `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`.
* **Required Validation:** Authenticated candidate ownership verified; reason captured (optional).
* **Database Effects:** Update `job_applications.status = 'WITHDRAWN'`; set `withdrawn_at = CURRENT_TIMESTAMP`; record in `application_status_history`.
* **Audit Events:** `APPLICATION_WITHDRAWN`.
* **Notifications:** Confirmation email to candidate; alert to assigned recruiter; cancellation of any upcoming scheduled interviews.
* **Candidate-Visible Status:** "Withdrawn".
* **Failure Handling:** Active interview slots must be released immediately upon withdrawal.

---

## 3. Subsystem Lifecycle Workflows

### 3.1 Interview Scheduling Lifecycle
```mermaid
stateDiagram-v2
    [*] --> SCHEDULED : Interview Created & Time Confirmed
    SCHEDULED --> RESCHEDULED : Candidate / Recruiter Requests New Slot
    RESCHEDULED --> SCHEDULED : New Time Slot Confirmed
    SCHEDULED --> COMPLETED : Interview Conducted
    SCHEDULED --> CANCELLED : Cancelled by Recruiter / Candidate
    SCHEDULED --> NO_SHOW : Candidate / Interviewer Failed to Attend
    COMPLETED --> [*]
    CANCELLED --> [*]
    NO_SHOW --> [*]
```
* **Conflict Detection Invariant:** No interviewer may be scheduled for two concurrent interviews across any company candidate.
* **Draft Evaluation Persistence:** As soon as an interview enters `SCHEDULED` or `COMPLETED`, interviewers can persist autosaved drafts (`interview_evaluation_drafts`) prior to final submission.

### 3.2 Collaborative Hiring Decision & Approval Workflow
```mermaid
stateDiagram-v2
    [*] --> PENDING_REVIEW : Reviewers Submit Scorecards
    PENDING_REVIEW --> PENDING_APPROVAL : Decision Recorded (Requires Approval)
    PENDING_REVIEW --> APPROVED : Decision Recorded (Direct Approver Authority)
    PENDING_APPROVAL --> APPROVED : Executive / Owner Signs Off
    PENDING_APPROVAL --> REJECTED : Executive / Owner Disapproves
    APPROVED --> [*] : Triggers Offer Creation
```
* **Approval Authority Rule:** If the decision maker is a standard Recruiter or Hiring Manager, the decision defaults to `PENDING_APPROVAL`. Only a `COMPANY_OWNER`, `COMPANY_ADMIN`, or delegated executive can execute an `APPROVED` sign-off.
* **Override Auditing:** An executive override requires `is_override = true`, recording the previous recommendation and mandatory business justification.

### 3.3 Offer & Negotiation Workflow
```mermaid
stateDiagram-v2
    [*] --> DRAFT : Recruiter Drafts Offer Package
    DRAFT --> PENDING_INTERNAL_APPROVAL : Submitted for Finance / Executive Approval
    PENDING_INTERNAL_APPROVAL --> APPROVED : Approved by Executive
    APPROVED --> EXTENDED : Presented to Candidate
    EXTENDED --> UNDER_NEGOTIATION : Candidate Requests Counter-Offer
    UNDER_NEGOTIATION --> EXTENDED : Revised Offer Presented
    EXTENDED --> ACCEPTED : Candidate Electrically Signs
    EXTENDED --> DECLINED : Candidate Rejects Offer
    EXTENDED --> EXPIRED : Offer Validity Deadline Passed
    EXTENDED --> RESCINDED : Company Revokes Offer
    ACCEPTED --> [*] : Cleared for HIRED Finalization
```

---

## 4. Unresolved Lifecycle Policies for Formal Resolution in Module 02

The following lifecycle policies represent critical architectural and product trade-offs identified during codebase analysis. They must NOT be guessed in Module 01, but are documented here for formal resolution in **Module 02 — Recruitment Decision Register & Business Rules Finalization**:
1. **REC-001 (Candidate Reapplication Cooldown):**
   * *Existing Codebase Behavior:* If a candidate is `REJECTED`, they can immediately re-apply for the exact same job listing on the same day (`existsByJobIdAndUserIdAndStatusNotIn` excludes `REJECTED`).
   * *Policy Options for Module 02:* (A) Configurable company cooldown (e.g., 90 or 180 days); (B) Strict per-job rejection finality; (C) Unlimited reapplication with revised application kit.
2. **REC-005 (Authoritative HIRED Semantics & Prerequisite Gates):**
   * *Existing Codebase Behavior:* Recruiter can directly move an application to `HIRED` without proof of an accepted offer or completed background check.
   * *Policy Options for Module 02:* (A) Strict automated gate requiring accepted offer document + passed pre-hire task; (B) Manual recruiter confirmation checkbox; (C) Multi-role sign-off handshake.
3. **REC-006 (Interview Scorecard Visibility & Blind Review Governance):**
   * *Existing Codebase Behavior:* Candidate role is blocked, but interviewers can see peer reviews if they query the endpoint directly.
   * *Policy Options for Module 02:* (A) Strict blind evaluation (peer reviews hidden until interviewer submits own scorecard); (B) Open collaboration (interviewers can read peer notes at any time); (C) Role-based tiered visibility.

---
*Recruitment Lifecycle Specification Finalized for Module 01 Deliverable Baseline.*

