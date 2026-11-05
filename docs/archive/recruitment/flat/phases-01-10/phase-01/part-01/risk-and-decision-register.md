# MODULE 01 — INITIAL RISK & DECISION REGISTER

**Platform:** HirrApp Enterprise Talent & Recruitment Platform  
**Document Code:** RECRUIT-RISK-DECISION-01  
**Module:** Module 01 of 50 — Complete Recruitment Requirements & Specification Analysis  
**Phase:** Phase 1 — Recruitment Architecture, Requirements & Domain Foundation  
**Version:** 1.0.0-PROD-SPEC  
**Status:** ARCHITECTURE AUDITED  
**Author:** Principal Software Architect, Enterprise Risk Lead, Security Engineer, Product Analyst  

---

## 1. Unresolved Business Decision Register

These decisions are uncovered by empirical analysis of the existing repository. In accordance with Module 01 execution rules, they are formally registered here with complete technical impact analysis for resolution and sign-off in **Module 02 — Recruitment Decision Register & Business Rules Finalization**.

---

### Decision ID: REC-001
* **Business Question:** What is the platform policy governing candidate reapplication for the same job posting after a previous rejection or withdrawal?
* **Why the Decision Matters:** Permitting immediate reapplication floods recruiters with duplicate submissions from rejected candidates and distorts analytics. Conversely, an overly rigid lifetime block prevents candidates who have acquired new qualifications from reapplying when a position is re-opened.
* **Existing Behavior & Evidence:** 
  * In `JobApplicationServiceImpl.java` (lines 665-670), duplicate checking is performed via:
    ```java
    boolean alreadyApplied = jobApplicationRepository.existsByJobIdAndUserIdAndStatusNotIn(
        jobId, user.getId(), List.of(ApplicationStatus.WITHDRAWN, ApplicationStatus.REJECTED));
    ```
  * Because `WITHDRAWN` and `REJECTED` are excluded, a candidate who is rejected at 10:00 AM can submit a brand-new application for the exact same job listing at 10:05 AM.
* **Affected User Roles:** Candidate (`ROLE_USER`), Recruiter (`ROLE_RECRUITER`), Company Admin.
* **Affected Backend Components:** `JobApplicationServiceImpl.java`, `JobApplicationRepository.java`.
* **Affected Database Structures:** Index `idx_job_applications_active_dup`, table `job_applications`.
* **Affected Frontend Pages:** Candidate Job Detail Apply modal (`/app/user/job-detail/`), Recruiter Applications view (`/app/recruiter/applications/`).
* **Security & Privacy Implications:** Spammed reapplications consume database storage, trigger repeated notification fan-out, and bypass fair-hiring review queues.
* **Dependent Modules:** Module 05 (Application Ingestion), Module 06 (Reapplication Governance), Module 10 (Pipeline Board).
* **Options Requiring Product-Owner Consideration:**
  * **Option A (Configurable Company Cooldown):** Impose a configurable cooldown window (e.g., 90, 180, or 365 days) from the date of rejection before a new application is accepted for the same job.
  * **Option B (Requisition-Level Finality):** Permanent rejection per job listing; reapplication allowed only if a new requisition ID is published.
  * **Option C (Multi-Version Application Kit):** Allow reapplication only if the candidate submits an updated resume or revised questionnaire answers.
* **Risks of Proceeding Without a Decision:** Recruiter fatigue, corrupted pipeline metrics, and broken duplicate-detection SLAs under high-volume public postings.

---

### Decision ID: REC-002
* **Business Question:** Can a candidate hold multiple active applications across different job postings within the same company simultaneously?
* **Why the Decision Matters:** Candidates frequently apply for multiple overlapping roles (e.g. Senior Backend Engineer and Lead Java Architect). If companies interview the candidate concurrently in two silos without cross-requisition visibility, interviewer capacity is wasted, and conflicting offers may be extended.
* **Existing Behavior & Evidence:** The active duplicate check in `JobApplicationServiceImpl` filters strictly on `(job_id, user_id)`. There is zero company-level concurrency check. A candidate can have 10 concurrent active applications within the same company.
* **Affected User Roles:** Candidate, Recruiter, Hiring Manager.
* **Affected Backend Components:** `JobApplicationServiceImpl.java`, `RecruitmentPipelineServiceImpl.java`.
* **Affected Database Structures:** `job_applications` (company-level indexing).
* **Affected Frontend Pages:** Recruiter Candidate Profile (`/app/recruiter/candidate-profile/`), Candidate Applications Dashboard (`/app/user/applications/`).
* **Security & Privacy Implications:** Recruiter cross-requisition visibility must respect internal department confidentiality rules.
* **Dependent Modules:** Module 05, Module 09 (Candidate Registry), Module 10 (Pipeline Management).
* **Options Requiring Product-Owner Consideration:**
  * **Option A (Unlimited Concurrent Applications with Recruiter Cross-Visibility):** Candidate can apply to multiple jobs; recruiters see a badge: "Active in 2 other requisitions".
  * **Option B (Quota-Based Active Applications):** Cap candidate at N active applications per company (e.g., maximum 3).
  * **Option C (Unified Candidate Dossier):** Merge multiple applications into a single company talent record with primary and secondary requisition links.
* **Risks of Proceeding Without a Decision:** Team coordination overhead, contradictory candidate evaluations, and fragmented recruiter communications.

---

### Decision ID: REC-003
* **Business Question:** How do custom company pipeline stages relate to the canonical 8-state application lifecycle?
* **Why the Decision Matters:** If companies create custom stages like "Take-Home Coding Test" or "Executive Dinner", how are these mapped to canonical analytics funnels and external ATS integrations?
* **Existing Behavior & Evidence:** In `V69_1 migration` and `RecruitmentPipelineServiceImpl.java`, `recruitment_stages` allows custom `stage_code` and `stage_name`. However, `JobApplication.status` only stores the 8-value enum `ApplicationStatus`. Moving a candidate to a custom stage currently requires mapping it back to a base `ApplicationStatus` or storing custom stages as unvalidated metadata.
* **Affected User Roles:** Company Admin, Recruiter, Analytics Consumer.
* **Affected Backend Components:** `RecruitmentPipelineServiceImpl.java`, `RecruitmentStageRepository.java`, `JobApplication.java`.
* **Affected Database Structures:** `recruitment_stages`, `job_applications`.
* **Affected Frontend Pages:** Kanban Board (`/app/recruiter/pipeline/`), Stage Settings (`/app/company-admin/pipeline/`).
* **Security & Privacy Implications:** Custom stages must not bypass terminal state locks (`HIRED`, `REJECTED`).
* **Dependent Modules:** Module 07 (Lifecycle Engine), Module 10 (Stage Configuration), Module 44 (Recruitment Analytics).
* **Options Requiring Product-Owner Consideration:**
  * **Option A (Sub-Stage Mapping):** Every custom stage MUST map to one parent canonical enum state (e.g., "Take-Home Test" is a sub-stage of `SCREENING` or `INTERVIEW`).
  * **Option B (Independent Stage Code String):** Decouple pipeline display entirely from `ApplicationStatus`, storing `pipeline_stage_id` alongside `lifecycle_status`.
* **Risks of Proceeding Without a Decision:** Stage desynchronization, broken Kanban board rendering, and distorted conversion metrics.

---

### Decision ID: REC-004
* **Business Question:** What is the exact data ownership and synchronization contract between the candidate's personal profile (`user_profiles`) and their submitted application snapshot?
* **Why the Decision Matters:** If a candidate updates their resume, skills, or phone number on their profile after applying, should their submitted application update dynamically, or must it remain an immutable point-in-time legal snapshot?
* **Existing Behavior & Evidence:** `JobApplication` stores `resume_document_id` and denormalized `form_answers_json`. However, candidate profile information is read dynamically from `UserProfile` during review.
* **Affected User Roles:** Candidate, Recruiter, Compliance Auditor.
* **Affected Backend Components:** `JobApplicationServiceImpl.java`, `CandidateProfileServiceImpl.java`.
* **Affected Database Structures:** `job_applications`, `user_profiles`, `user_documents`.
* **Affected Frontend Pages:** Recruiter Application Details (`/app/recruiter/application-details/`).
* **Security & Privacy Implications:** Point-in-time legal audit requirements (EEOC/OFCCP) demand that the exact qualifications reviewed at the time of evaluation remain immutable.
* **Dependent Modules:** Module 05 (Application Ingestion), Module 09 (Candidate Registry), Module 46 (Privacy & Compliance).
* **Options Requiring Product-Owner Consideration:**
  * **Option A (Immutable Application Snapshot):** Freeze resume, contact details, and qualifications as a JSON snapshot at the instant of submission.
  * **Option B (Hybrid Model):** Profile contact details (email, phone) update live; qualifications and resume document remain immutable snapshots.
* **Risks of Proceeding Without a Decision:** Legal non-compliance during hiring discrimination audits if candidate credentials change retroactively.

---

### Decision ID: REC-005
* **Business Question:** What is the authoritative business definition, entry prerequisite, and state transition rule for the `HIRED` state?
* **Why the Decision Matters:** Currently, `ApplicationStatus.HIRED` exists in the enum, but there is no unified business rule enforcing what constitutes a valid "Hire". If a recruiter can simply drag a card into `HIRED` without an accepted offer, background check, or requisition headcount verification, data integrity is compromised.
* **Existing Behavior & Evidence:**
  * In `RecruitmentPipelineServiceImpl.java`, recruiters can transition `OFFER -> HIRED`.
  * In `HiringCollaborationServiceImpl.java`, when a hiring decision is `APPROVED`, it only moves status to `OFFER`.
  * In `HiringManagerController.java`, a hiring manager can directly execute `makeHiringDecision` and set status to `HIRED` without approvals!
  * In `ALLOWED_RECRUITER_TRANSITIONS`, an application marked `HIRED` can even be moved to `REJECTED` by a recruiter!
* **Affected User Roles:** Recruiter, Hiring Manager, Company Owner, Company Admin, Candidate.
* **Affected Backend Components:** `RecruitmentPipelineServiceImpl.java`, `HiringCollaborationServiceImpl.java`, `HiringManagerController.java`.
* **Affected Database Structures:** `job_applications`, `hiring_decisions`, `job_postings.filled_positions`.
* **Affected Frontend Pages:** Recruiter Pipeline (`/app/recruiter/pipeline/`), Hiring Manager Decisions (`/app/hiring-manager/decisions/`).
* **Security & Privacy Implications:** False `HIRED` records trigger employee account creation, payroll webhooks, and ATS sync errors.
* **Dependent Modules:** Module 07 (Lifecycle Engine), Module 34 (Approvals), Module 41 (Final Hiring State).
* **Options Requiring Product-Owner Consideration:**
  * **Option A (Strict Automated Pre-Hire Gate):** `HIRED` can ONLY be reached when: (1) An Offer document exists in `ACCEPTED` status, AND (2) Mandatory pre-hire tasks (`BACKGROUND_CHECK`) are marked `COMPLETED`.
  * **Option B (Recruiter Attestation Handshake):** Recruiter clicks "Confirm Hire" with mandatory checkboxes confirming signed offer and background clearance.
  * **Option C (Two-Key Authorization):** Recruiter initiates hire; Company Admin or HR Director must co-sign to commit `HIRED`.
* **Risks of Proceeding Without a Decision:** Inconsistent headcount tracking, erroneous onboarding triggers, and unapproved hiring commitments.

---

### Decision ID: REC-006
* **Business Question:** What are the visibility, blind review, and sharing rules for interview scorecards, ratings, and qualitative feedback?
* **Why the Decision Matters:** Anchor bias occurs when an interviewer reads colleagues' feedback before conducting their own interview. Furthermore, leaking internal interviewer deliberations to candidates exposes companies to legal liability.
* **Existing Behavior & Evidence:**
  * Candidates (`ROLE_USER`) are strictly blocked in `RecruitmentPipelineServiceImpl` with `AccessDeniedException`.
  * However, between team members, any user with recruitment access to the company can fetch all candidate evaluations via `GET /api/recruitment/pipeline/applications/{id}/evaluations`.
  * There is NO blind review filter checking whether the requesting interviewer has already submitted their own scorecard!
* **Affected User Roles:** Interviewer (`ROLE_INTERVIEWER`), Recruiter, Hiring Manager, Candidate.
* **Affected Backend Components:** `InterviewerController.java`, `RecruitmentPipelineServiceImpl.java`, `InterviewEvaluationRepository.java`.
* **Affected Database Structures:** `interview_evaluations`, `candidate_evaluations`.
* **Affected Frontend Pages:** Interviewer Evaluation Form (`/app/interviewer/evaluation-form/`), Recruiter Feedback View (`/app/recruiter/feedback/`).
* **Security & Privacy Implications:** Interviewer confidentiality must be protected while allowing consolidated hiring manager decision making.
* **Dependent Modules:** Module 25 (Evaluation Templates), Module 28 (Blind Review Safeguards), Module 31 (Candidate Feedback Synthesis).
* **Options Requiring Product-Owner Consideration:**
  * **Option A (Strict Blind Review):** Peer evaluations for an interview round remain hidden from an interviewer until that interviewer submits a finalized scorecard.
  * **Option B (Role-Tiered Visibility):** Recruiters and Hiring Managers have immediate visibility across all evaluations; peer interviewers are blind until round completion.
  * **Option C (Constructive Candidate Feedback Tier):** Provide a distinct "Candidate-Facing Feedback Summary" field that recruiters can optionally share upon rejection, while keeping internal notes confidential.
* **Risks of Proceeding Without a Decision:** Severe evaluation bias, compromised interviewer candor, and potential exposure of sensitive feedback.

---

### Decision ID: REC-007
* **Business Question:** How should offer negotiation, counter-proposals, and compensation revisions be represented and governed?
* **Why the Decision Matters:** Top candidates frequently negotiate base salary, signing bonuses, or start dates. If negotiation occurs entirely over offline email with only a binary "Extend/Accept" button in the app, the platform loses visibility and auditability.
* **Existing Behavior & Evidence:** Currently, NO offer entity exists in the codebase (`job_offers` is MISSING). Recruiters simply toggle status to `OFFER`.
* **Affected User Roles:** Candidate, Recruiter, Hiring Manager, Company Owner.
* **Affected Backend Components:** New Offer Service & Repository (to be designed in Module 03).
* **Affected Database Structures:** Needs `job_offers`, `offer_negotiations`, `offer_terms`.
* **Affected Frontend Pages:** Candidate Offer Portal, Recruiter Offer Workspace.
* **Security & Privacy Implications:** Compensation terms are highly confidential and must be encrypted at rest and restricted to authorized compensation approvers.
* **Dependent Modules:** Module 36 (Offer Structuring), Module 38 (Candidate Presentation), Module 39 (Offer Negotiation).
* **Options Requiring Product-Owner Consideration:**
  * **Option A (Structured In-App Counter-Offers):** Candidate submits structured counter-proposals (e.g. requested salary, reason); recruiter can accept or submit revised offer version.
  * **Option B (Recruiter-Managed Revisions Only):** Offline negotiation; recruiter issues Offer Version 2, 3, etc., which supersedes previous versions upon executive approval.
* **Risks of Proceeding Without a Decision:** Inability to track offer acceptance drop-offs, lost negotiation audit trails, and security leaks of executive compensation data.

---

### Decision ID: REC-008
* **Business Question:** What is the fallback, reconciliation, and consistency model when external calendar providers (Google Calendar, Microsoft Outlook) fail during interview scheduling?
* **Why the Decision Matters:** Network timeouts, expired OAuth tokens, or Google/Microsoft API outages must not leave an interview booked in HirrApp but missing on the interviewer's real-world calendar (or vice versa).
* **Existing Behavior & Evidence:** `CalendarInterviewController.java` and `CalendarService` attempt synchronization, but external failures are either logged or fail the API call. No asynchronous reconciliation cron or sync queue is currently bound to `InterviewServiceImpl`.
* **Affected User Roles:** Recruiter, Interviewer, Candidate.
* **Affected Backend Components:** `InterviewServiceImpl.java`, `CalendarSyncService.java`, `TransactionalOutboxService.java`.
* **Affected Database Structures:** `interviews.sync_status`, `calendar_events`.
* **Affected Frontend Pages:** Recruiter Interview Scheduling (`/app/recruiter/interview-scheduling/`).
* **Security & Privacy Implications:** Calendar events contain PII (candidate email, interviewer email, meeting room credentials).
* **Dependent Modules:** Module 20 (Booking Engine), Module 21 (External Calendar Sync), Module 24 (Double-Booking Verification).
* **Options Requiring Product-Owner Consideration:**
  * **Option A (Atomic Outbox Reconciliation):** Internal interview is scheduled immediately with `sync_status = PENDING`; background worker retries calendar sync with exponential backoff and alerts recruiter if sync fails after 5 retries.
  * **Option B (Synchronous Hard Fail):** Scheduling fails immediately if the external calendar rejects the event, forcing the user to re-try.
* **Risks of Proceeding Without a Decision:** Ghost interviews, missed candidate appointments, and double-booked executive interviewers.

---

## 2. Technical, Security & Architectural Risk Register

| Risk ID | Category | Risk Description & Code Evidence | Likelihood | Impact | Severity | Mitigation Strategy & Owning Module |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **RSK-ARCH-001** | Architecture / Concurrency | **Duplicate Decision Pathways:** `HiringManagerController` allows direct status mutation to `JobApplication`, bypassing `HiringCollaborationController` approvals and audit logs. | High | High | **CRITICAL** | Deprecate and route `HiringManagerController.makeHiringDecision` to `HiringCollaborationService`. Owning: **Module 04**, **Module 33**. |
| **RSK-DATA-001** | Data Integrity | **Missing Offer Entity:** Application status `OFFER` exists, but there is no relational database structure to persist compensation, equity, offer letters, or acceptance signatures. | High | High | **CRITICAL** | Design and implement relational `job_offers` and `offer_terms` schema in **Module 03** & **Module 36**. |
| **RSK-SEC-001** | Security / Authorization | **Recruiter Interview Search Bug:** `InterviewServiceImpl.searchInterviews` hardcodes `application.user.id == user.getId()`, causing recruiter queries to return empty and encouraging unauthenticated workarounds. | High | Medium | **HIGH** | Refactor query specification to branch between candidate ownership and recruiter company membership. Owning: **Module 08**, **Module 17**. |
| **RSK-PERF-001** | Performance | **Pipeline Board N+1 Query Risk:** Aggregating pipeline board cards across large candidate pools can trigger multiple SQL queries per stage column if lazy relationships are loaded naively. | Medium | High | **HIGH** | Introduce `@EntityGraph` and projection DTOs for pipeline board aggregation in **Module 10** & **Module 48**. |
| **RSK-REL-001** | Reliability | **Synchronous Notification Coupling:** If notification service or email SMTP server hangs, the parent recruitment transaction could time out. | Medium | High | **HIGH** | Decouple all recruitment notifications via `TransactionalOutboxService` in **Module 42** & **Module 43**. |
| **RSK-PRIV-001** | Privacy / Compliance | **Incomplete GDPR Anonymization:** Deleting a user must anonymize candidate references in `interviews`, `candidate_evaluations`, and `application_assignment_history` while preserving ledger tallies. | Medium | High | **HIGH** | Implement automated data scrubbing and redaction pipeline in **Module 46**. |

---
*Risk & Decision Register Established for Module 02 Review.*

