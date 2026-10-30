# MODULE 02 — RECRUITMENT DECISION REGISTER

**Platform:** HirrApp Enterprise Talent & Recruitment Platform  
**Document Code:** RECRUIT-DECISION-REG-02  
**Module:** Module 02 of 50 — Recruitment Decision Register & Business Rules Finalization  
**Phase:** Phase 1 — Recruitment Architecture, Requirements & Domain Foundation  
**Version:** 1.0.0-PROD-SPEC  
**Status:** ARCHITECTURE APPROVED & BUSINESS RULES FINALIZED  
**Author:** Principal Software Architect, Senior Spring Boot Engineer, PostgreSQL Database Architect, Frontend Architect, Security Engineer, Recruitment Domain Specialist  

---

## 1. Executive Summary & Purpose

Module 02 establishes the formal decision baseline for the HirrApp 50-module recruitment lifecycle. In Module 01, empirical codebase investigation uncovered critical decision gaps, state machine inconsistencies, and duplicate execution pathways across candidate ingestion, screening, interview scheduling, scorecard visibility, hiring decisions, and offer governance.

This document serves as the authoritative, permanent **Recruitment Decision Register**. Every critical decision is documented with its current codebase behavior, problem statement, evaluated options, approved/recommended outcome, business rationale, affected roadmap modules, and technical impact across backend, database, API, UI, security, and test layers.

No downstream implementation module (Modules 03 through 50) may contradict or bypass the decisions recorded herein.

---

## 2. Formal Decision Register Master Table

| Decision ID | Decision Title | Current System Behavior | Problem Statement | Selected Decision / Rule | Approval Status | Impacted Modules |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **REC-001** | Candidate Reapplication Policy & Cooldown | Excludes `WITHDRAWN` & `REJECTED` from duplicate check; immediate reapplication allowed. | Rejected candidates can spam identical applications on the same day, distorting pipeline metrics. | **90-Day Configurable Cooldown Window** per job; immediate reapplication prohibited unless requisition is cloned or candidate is explicitly reopened by recruiter. | **APPROVED (Default: 90 Days)** | Module 05, 06, 13, 14, 39, 41 |
| **REC-002** | Concurrent Active Applications in Same Company | Duplicate check is strictly `(job_id, user_id)`; zero company-level concurrency check. | Candidate can hold 10+ active applications in one company, causing siloed interviews and conflicting offers. | **Cap of 3 Active Applications per Company** with unified cross-requisition recruiter visibility badge. | **APPROVED** | Module 05, 08, 09, 10, 15, 38 |
| **REC-003** | Pipeline Stage Customization vs Core State Machine | Custom `recruitment_stages` table allows custom codes; `JobApplication.status` has 8 fixed enums. | Custom stages cannot be mapped to canonical funnel metrics or legal audit states without parent mapping. | **Hierarchical Sub-Stage Architecture**: Every custom stage MUST declare a parent canonical `ApplicationStatus` enum. | **APPROVED** | Module 07, 10, 11, 14, 44 |
| **REC-004** | Point-in-Time Application Snapshot vs Live Profile Sync | `form_answers_json` is snapshot; resume and profile data are read dynamically from `UserProfile`. | EEOC/OFCCP audits require immutable snapshot of qualifications at the time of review. | **Hybrid Snapshot Model**: Contact details update live; qualifications, resume document ID, and form answers remain immutable snapshots. | **APPROVED** | Module 05, 09, 11, 33, 46 |
| **REC-005** | Canonical HIRED Definition & Pre-Hire Verification | Recruiters can toggle `OFFER -> HIRED` manually; `HiringManagerController` allows unapproved direct status jump. | Direct status mutation bypasses offer acceptance, background checks, headcount limits, and audit trails. | **Strict Pre-Hire Gated HIRED State**: Requires (1) Accepted Offer, (2) Completed Pre-Hire Background/Ref Tasks, and (3) Available Headcount. Direct controller jump deprecated. | **APPROVED** | Module 07, 14, 24, 27, 34, 41 |
| **REC-006** | Interview Scorecard Visibility & Blind Review Governance | Candidates are blocked by role; but all interviewers and recruiters can read all scorecards via GET. | Anchor bias occurs if interviewers read peer feedback before interviewing candidate; exposes sensitive deliberations. | **Three-Tier Blind Review Governance**: (1) Candidate Barrier, (2) Blind Review for Interviewers until own submission, (3) Hiring Team Consolidation. | **APPROVED** | Module 08, 09, 20, 23, 28, 38 |
| **REC-007** | Structured Offer Negotiation & Counter-Offer Workflows | No `JobOffer` entity exists; recruiters simply set string status to `OFFER`. | Offer terms, equity, bonuses, expirations, and negotiations are unpersisted and unauditable. | **Relational JobOffer Entity with Versioned Negotiation Engine**: Supports DRAFT -> APPROVAL -> EXTENDED -> UNDER_NEGOTIATION -> ACCEPTED/DECLINED. | **APPROVED** | Module 03, 11, 25, 26, 36, 39 |
| **REC-008** | External Calendar Failure & Outbox Reconciliation | `CalendarService` attempts synchronous sync; failure logged or fails HTTP request. | Network/OAuth timeouts leave interviews booked in HirrApp but missing in Google/Outlook calendar. | **Asynchronous Transactional Outbox Reconciliation**: Local interview booking is committed immediately; background worker retries sync with exponential backoff (max 5 retries). | **APPROVED** | Module 20, 21, 29, 30, 31, 40 |

---

## 3. Deep-Dive Decision Records

---

### DECISION RECORD: REC-001 — Candidate Reapplication Policy & Cooldown

#### 1. Context & Existing Codebase Evidence
In [`JobApplicationServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/service/impl/JobApplicationServiceImpl.java) (lines 665-670), duplicate checking is performed via:
```java
boolean alreadyApplied = jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(
        jobId, user.getId(), java.util.List.of(ApplicationStatus.WITHDRAWN, ApplicationStatus.REJECTED));
if (alreadyApplied) {
    throw new BadRequestException("You have already submitted an active application for this job (" + job.getTitle() + ")");
}
```
Because `WITHDRAWN` and `REJECTED` are excluded, any candidate rejected at 10:00 AM can submit a duplicate application for the exact same job listing at 10:05 AM. In addition, candidates who voluntarily withdrew cannot easily resume or re-apply without creating redundant data records.

#### 2. Evaluated Options
* **Option 1 (Status Quo — Immediate Reapplication):** Exclude `REJECTED` from duplicate check. Rejected candidates can re-apply immediately. *Rejected: Floods hiring teams with spammed applications, wastes screening resources, and ruins funnel analytics.*
* **Option 2 (Permanent Lifetime Ban per Job):** A rejected candidate can never apply to the same job posting ID again. *Rejected: Overly rigid. Jobs frequently remain open for 6+ months; candidates acquire skills, certifications, or updated resumes.*
* **Option 3 (Selected: 90-Day Configurable Cooldown Window):** Enforce an automated cooldown period calculated from the date of rejection (`rejection_date + cooldown_days`). Platform default is **90 days**, configurable by company administrators between 30, 90, 180, or 365 days.

#### 3. Selected Decision & Business Rule
1. **Active Duplicate Check:** While an application is in any active state (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`), reapplication is strictly prohibited (returns HTTP 400 Bad Request: "Active application already exists").
2. **Post-Rejection Cooldown:** If an application was `REJECTED`, the candidate cannot submit another application for the same job posting until the cooldown window expires.
   $$\text{Eligibility Date} = \text{Rejected At} + \text{Company Cooldown Days (Default: 90)}$$
   Attempts to apply prior to this date return HTTP 422 Unprocessable Entity:
   ```json
   {
     "success": false,
     "message": "You previously applied for this position. This role enforces a 90-day reapplication policy. You may reapply after October 25, 2026.",
     "data": {
       "cooldownExpiresAt": "2026-10-25T14:30:00Z",
       "daysRemaining": 42
     }
   }
   ```
3. **Withdrawn Applications:** A candidate who withdrew (`WITHDRAWN`) may reapply after a minimal **24-hour cooling window** (preventing rapid accidental toggle loops) provided the job listing is still `ACTIVE` and open.
4. **Administrative Override:** Recruiters or Company Admins possess explicit authorization to "Invite Reapplication" or "Reopen Application", resetting the cooldown for targeted talent.

#### 4. Technical Impact
* **Backend:** Add `cooldown_days` check in `JobApplicationServiceImpl.applyForJob`.
* **Database:** Read `cooldown_days` from `companies.reapplication_cooldown_days` (default 90) or `job_postings.custom_cooldown_days`. Index `job_applications(job_id, user_id, status, updated_at)`.
* **API:** Add `cooldownExpiresAt` in job detail candidate status response.
* **UI:** Candidate apply button is disabled with tooltip: "Reapplication eligible in X days".
* **Roadmap Modules:** Module 05, Module 06, Module 13.

---

### DECISION RECORD: REC-005 — Canonical HIRED Definition & Pre-Hire Verification

#### 1. Context & Existing Codebase Evidence
In the current codebase:
* [`JobApplication.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/entity/JobApplication.java) has enum value `ApplicationStatus.HIRED`.
* In [`RecruitmentPipelineServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/service/impl/RecruitmentPipelineServiceImpl.java), `ALLOWED_RECRUITER_TRANSITIONS` allows moving `OFFER -> HIRED`.
* In [`HiringCollaborationServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recruitment/service/impl/HiringCollaborationServiceImpl.java), when a hiring decision is `APPROVED`, it only moves status to `OFFER`.
* In [`HiringManagerController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java), a hiring manager can directly call `PUT /api/hiring-manager/applications/{id}/decision` and set status to `HIRED` with zero approvals, zero offers, and zero background checks!
* In `ALLOWED_RECRUITER_TRANSITIONS`, an application marked `HIRED` can even be moved to `REJECTED` by a recruiter!

#### 2. Evaluated Options
* **Option 1 (Manual Recruiter Drag-and-Drop):** Any recruiter can drag a candidate card into the "Hired" column on the Kanban board at any time. *Rejected: Creates severe compliance risks, corrupts headcount reporting, and triggers erroneous payroll/onboarding webhooks.*
* **Option 2 (Offer Acceptance Only):** Application automatically transitions to `HIRED` the moment a candidate clicks "Accept Offer". *Rejected: Premature. Enterprise hires require background checks, drug screenings, reference verifications, and right-to-work certifications before an employee is legally hired.*
* **Option 3 (Selected: Strict Multi-Prerequisite Gated Handshake):** Canonical `HIRED` state is reached ONLY upon meeting three mandatory gates:
  1. Formal Offer status is `ACCEPTED`.
  2. All mandatory pre-hire verification tasks (`RecruitmentTaskAssignment`) are `COMPLETED`.
  3. Requisition vacancy count is available (`filled_positions < total_positions`).

#### 3. Selected Decision & Business Rule
1. **Canonical Meaning of `HIRED`:** The legal and operational finalization of employment. The candidate has signed the offer, cleared all required compliance verifications, and the requisition headcount is officially decremented.
2. **Authorized Transition Action:** Initiated via `POST /api/recruitment/hiring/confirm-hire` by `ROLE_COMPANY_OWNER`, `ROLE_COMPANY_ADMIN`, or an authorized Lead Recruiter.
3. **Mandatory Preconditions (Automated Enforcement):**
   * Precondition A: `JobApplication.status == ApplicationStatus.OFFER`.
   * Precondition B: Associated `JobOffer.status == OfferStatus.ACCEPTED`.
   * Precondition C: Zero incomplete mandatory verification tasks:
     ```sql
     SELECT COUNT(*) FROM recruitment_task_assignments 
     WHERE application_id = :appId 
       AND is_mandatory_for_hire = TRUE 
       AND status != 'COMPLETED';
     -- Must equal 0
     ```
   * Precondition D: Requisition has remaining open slots: `job_postings.filled_positions < job_postings.total_positions`.
4. **Immutability of `HIRED`:** Once an application enters `HIRED`, it CANNOT be moved back to `REJECTED` or `APPLIED`. A termination or rescission requires a formal `POST /api/recruitment/hiring/cancel-hire` compliance workflow that marks the hire as `HIRE_REVERSED`, requiring Company Owner authorization and audit justification.
5. **Direct Controller Bypass Deprecation:** The direct status update in `HiringManagerController.makeHiringDecision` is formally deprecated and removed from routing in Module 14.

#### 4. Technical Impact
* **Backend:** Create `ConfirmHireCommand` and validator in `RecruitmentHiringService`.
* **Database:** Add `is_mandatory_for_hire` to `recruitment_task_assignments`; lock job requisition row during hire confirmation to prevent concurrent over-hiring.
* **Audit:** Dispatch `CANDIDATE_HIRED` domain event to outbox.
* **UI:** The "Hired" Kanban column is read-only; candidates enter it only via the "Finalize Hire" modal once all checks turn green.
* **Roadmap Modules:** Module 07, Module 14, Module 24, Module 27, Module 41.

---

### DECISION RECORD: REC-006 — Interview Scorecard Visibility & Blind Review Governance

#### 1. Context & Existing Codebase Evidence
* [`CandidateEvaluation.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/entity/CandidateEvaluation.java) has `@Column(name = "is_confidential") private Boolean isConfidential = true;`.
* In [`RecruitmentPipelineServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/service/impl/RecruitmentPipelineServiceImpl.java) (lines 509-511):
  ```java
  if (user.getRole() == Role.USER) {
      throw new AccessDeniedException("Candidates cannot view confidential evaluation records");
  }
  ```
* However, between internal team members, `GET /api/recruitment/pipeline/applications/{id}/evaluations` returns all evaluations to any authenticated user with company recruitment access. There is zero blind review protection. An interviewer assigned to a technical round can read the previous interviewer's notes and ratings before conducting their own interview.

#### 2. Evaluated Options
* **Option 1 (Open Collaboration):** All interviewers can read all notes and ratings at all times. *Rejected: Generates severe anchor bias, groupthink, and degrades evaluation objectivity.*
* **Option 2 (Total Round Isolation):** Interviewers can never see any other interviewer's feedback, even after their interview is over. *Rejected: Prevents hiring committees and debrief sessions from reviewing consolidated candidate strengths/weaknesses.*
* **Option 3 (Selected: Three-Tier Blind Review Governance):**
  * *Tier 1 (Candidate Barrier):* Total exclusion of candidates from internal evaluations.
  * *Tier 2 (Blind Review for Interviewers):* Peer scorecards are hidden until the interviewer's own scorecard is submitted.
  * *Tier 3 (Hiring Committee Calibration):* Recruiters, Hiring Managers, and Admins can see all submitted scorecards to conduct debriefs.

#### 3. Selected Decision & Business Rule
1. **Tier 1 — Strict Candidate Confidentiality Barrier:**
   * Candidate users (`ROLE_USER`) are strictly blocked at the API gateway and service layer from accessing scorecards, rubrics, ratings, and interviewer notes.
   * Internal notes and evaluation responses MUST NEVER be serialized into candidate-facing DTOs.
2. **Tier 2 — Blind Review Enforcement for Interviewers:**
   * An interviewer (`ROLE_INTERVIEWER`) assigned to a candidate's interview session CANNOT view evaluations submitted by peer interviewers for that candidate until their own evaluation scorecard has been submitted (`status = 'SUBMITTED'`).
   * Prior to submission, any request by an interviewer for peer evaluations returns:
     ```json
     {
       "success": false,
       "message": "Blind Review Active: You must submit your interview evaluation scorecard before peer reviews can be unlocked.",
       "code": "BLIND_REVIEW_LOCKED"
     }
     ```
3. **Tier 3 — Hiring Team Aggregation & Calibration:**
   * `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, and `ROLE_COMPANY_ADMIN` assigned to the job requisition can view all submitted evaluations to coordinate debrief sessions and calibration meetings.
4. **Draft Immutability & Revisions:**
   * While in progress, an evaluation draft is visible ONLY to its author.
   * Once submitted, an evaluation is IMMUTABLE. If an interviewer must correct a factual error or score, they must submit an append-only revision record (`interview_evaluation_revisions`) recording the previous score, new score, and justification.
5. **Sanitized Candidate Constructive Feedback:**
   * If a company chooses to provide feedback to a rejected candidate, the Recruiter or Hiring Manager must author a distinct, sanitized "Candidate Feedback Summary" in the rejection modal. Raw interviewer notes or scorecards are NEVER forwarded.

#### 4. Technical Impact
* **Backend:** Add blind review security filter in `InterviewerServiceImpl` and `RecruitmentPipelineServiceImpl`.
* **Database:** Ensure `interview_evaluations` stores `submitted_at`, `status`, and create `interview_evaluation_revisions` table.
* **API:** Add `isBlindReviewLocked` flag in interviewer dossier response.
* **UI:** Evaluation cards show a lock icon: "Peer feedback locked until your scorecard is submitted".
* **Roadmap Modules:** Module 08, Module 09, Module 20, Module 23, Module 28, Module 38.

---

### DECISION RECORD: REC-002 — Concurrent Active Applications per Company

* **Problem:** Candidates submit 10+ applications across different departments in the same company simultaneously, creating duplicate recruiter pipelines and conflicting interview schedules.
* **Selected Decision:** Cap candidate at a maximum of **3 active applications per company** at any given time.
* **Rationale:** Balances candidate flexibility with employer pipeline hygiene.
* **Enforcement:** `POST /api/applications/jobs/{jobId}/apply` checks:
  ```sql
  SELECT COUNT(*) FROM job_applications 
  WHERE user_id = :userId 
    AND company_id = :companyId 
    AND status NOT IN ('WITHDRAWN', 'REJECTED', 'HIRED');
  ```
  If count $\ge 3$, reject with HTTP 422: "You have reached the maximum of 3 active applications with this company."
* **Recruiter Cross-Visibility:** Recruiters viewing a candidate profile see a "Concurrent Applications (2)" badge linking to the other open applications.
* **Roadmap Modules:** Module 05, Module 08, Module 09, Module 15.

---

### DECISION RECORD: REC-003 — Pipeline Stage Customization vs Core State Machine

* **Problem:** Companies require custom stages ("Coding Challenge", "Founder Chat"), but database reporting and legal compliance require stable lifecycle states.
* **Selected Decision:** **Hierarchical Sub-Stage Architecture**.
* **Rule:** Every record in `recruitment_stages` MUST declare a foreign key or mapping to a `canonical_status` enum (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`).
* **Example:**
  * Stage Name: "HackerRank Assessment" $\rightarrow$ Parent: `SCREENING`.
  * Stage Name: "System Architecture Panel" $\rightarrow$ Parent: `INTERVIEW`.
  * Stage Name: "Executive Reference Check" $\rightarrow$ Parent: `OFFER`.
* **State Updates:** Moving a candidate to a custom stage sets `job_applications.current_stage_id = :customStageId` AND updates `job_applications.status = :parentCanonicalStatus`.
* **Roadmap Modules:** Module 07, Module 10, Module 11, Module 14, Module 44.

---

### DECISION RECORD: REC-004 — Point-in-Time Application Snapshot vs Live Profile Sync

* **Problem:** If a candidate alters their resume or skills on their user profile after being rejected or shortlisted, historical hiring discrimination compliance audits (OFCCP/EEOC) fail because the original reviewed credentials were lost.
* **Selected Decision:** **Hybrid Immutable Snapshot Model**.
* **Rule:**
  * **Immutable at Submission:** Attached resume document (`resume_document_id`), custom questionnaire answers (`form_answers_json`), education, and work experience are frozen in an immutable application snapshot.
  * **Dynamic Synchronization:** Contact details (personal email, phone number, current city) synchronize dynamically with `UserProfile` to ensure recruiters can reach the candidate.
* **Roadmap Modules:** Module 05, Module 09, Module 11, Module 33, Module 46.

---

### DECISION RECORD: REC-007 — Structured Offer Negotiation & Counter-Offer Workflows

* **Problem:** No relational `job_offers` entity exists in the codebase. Offer details, compensation, equity, expiration dates, and candidate counter-proposals are completely untracked.
* **Selected Decision:** Implement a dedicated relational **JobOffer Domain Model** and state engine.
* **Offer Lifecycle States:**
  $$\text{DRAFT} \longrightarrow \text{PENDING\_APPROVAL} \longrightarrow \text{APPROVED} \longrightarrow \text{EXTENDED} \longrightarrow \left[ \begin{array}{l} \text{ACCEPTED} \\ \text{DECLINED} \\ \text{UNDER\_NEGOTIATION} \\ \text{EXPIRED} \\ \text{RESCINDED} \end{array} \right]$$
* **Counter-Proposal Rule:** Candidate can submit structured counter-terms (`requested_salary`, `requested_start_date`, `notes`). Submitting a counter-proposal transitions offer to `UNDER_NEGOTIATION`. The recruiter can accept or generate a new Offer Version (`version = 2`), which supersedes Version 1 and requires executive approval before re-extension.
* **Roadmap Modules:** Module 03, Module 11, Module 25, Module 26, Module 36, Module 39.

---

### DECISION RECORD: REC-008 — External Calendar Failure & Outbox Reconciliation

* **Problem:** Outages or token expiration with Google Calendar / Outlook API leave internal interview records desynchronized from interviewer calendars.
* **Selected Decision:** **Asynchronous Transactional Outbox Reconciliation**.
* **Rule:**
  1. Interview booking commits locally in PostgreSQL with `sync_status = 'PENDING'` within the user request.
  2. A transactional outbox event (`INTERVIEW_SCHEDULED`) is dispatched to Redis/background worker.
  3. External calendar provider call is executed by worker with exponential backoff (retries at 1m, 5m, 15m, 1h, 4h).
  4. If all 5 retries fail, mark `sync_status = 'SYNC_FAILED'` and trigger an in-app alert to the assigned recruiter with a "Manual Sync / Download .ICS" action. The internal interview booking is NEVER rolled back.
* **Roadmap Modules:** Module 20, Module 21, Module 29, Module 30, Module 31, Module 40.

---
*Decision Register Approved for Architecture Baseline Execution.*

