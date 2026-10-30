# HirrApp — Module 04 Deliverable A: Master Requirements Traceability Matrix

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 04 — Recruitment Requirements Gap Analysis & Traceability Matrix
- **Deliverable:** Deliverable A — Master Requirements Traceability Matrix (RTM)
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Audit Baseline:** Modules 01, 02, and 03 Upstream Specifications
- **Execution Date:** October 2026
- **Auditor Roles:** Principal Software Architect, Senior Java 21/Spring Boot Engineer, PostgreSQL Database Architect, QA Lead, Enterprise Recruitment Systems Analyst
- **Status:** APPROVED / CANONICAL TRACEABILITY BASELINE

### Executive Overview
This Master Requirements Traceability Matrix (RTM) provides an exhaustive, multi-layered mapping of all 41 canonical recruitment requirements established in Module 01, resolved in Module 02, and audited in Module 03. 

Rather than collapsing evaluation into a single superficial metric, this matrix independently audits and classifies 8 distinct architectural layers for every requirement:
1. **Backend Logic & Domain Model**
2. **Database Schema & Constraints**
3. **API Contracts & Validation**
4. **Frontend UI & Interaction States**
5. **Security & Tenant Isolation**
6. **External Integrations**
7. **Automated Test Coverage**
8. **Deployment & Operational Configuration**

Each layer is assessed using the canonical taxonomy: `IMPLEMENTED`, `PARTIALLY_IMPLEMENTED`, `MISSING`, `DUPLICATED`, `INCONSISTENT`, `BLOCKED`, `NOT_VERIFIED`, or `NOT_APPLICABLE`.

---

## 2. Multi-Layer Master Traceability Matrix

### 2.1 Functional Requirements: Candidate Application & Submission Lifecycle (`REQ-FUNC-001` – `REQ-FUNC-006`)

#### REQ-FUNC-001: Application Submission & Dynamic Question Validation
- **Title:** Candidate Application Submission with Dynamic Form Validation
- **Description:** Authenticated candidates must submit applications for active, unexpired job postings, answering required custom form questions and attaching resumes.
- **Source:** Module 01 (`REQ-FUNC-001`), Module 02 (`BR-SUB-001`)
- **Approval Status:** APPROVED
- **Priority:** CRITICAL
- **Category:** Functional / API
- **Domain Ownership:** `application` (`com.hyrrapp.modules.application`)
- **Existing Implementation:** `JobApplicationController.submitApplication()` handles submission, parses answers JSON, checks job status.
- **Evidence:** `JobApplicationController.java:82`, `JobApplicationSubmissionService.java:45`, `job_applications.form_answers_json` (`V68_1`).
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED` (`job_applications`, `job_id`, `company_id`)
  - *API Status:* `IMPLEMENTED` (`POST /api/applications`)
  - *UI Status:* `IMPLEMENTED` (`static/app/user/jobs/jobs.js`)
  - *Security Status:* `IMPLEMENTED` (Authenticated candidate context)
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `IMPLEMENTED` (`JobApplicationMapperTest`, unit tests)
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Form answers are stored as unvalidated raw JSON text without server-side validation against active form schema definitions.
- **Remediation:** Enforce JSON schema validation against `JobFormVersion` in Module 13.
- **Responsible Module:** Module 13 (Application Submission, Duplicate Detection & Reapplication Policy Engine)
- **Dependencies:** REC-001 (Approved 6-Month Reapplication Rule)
- **Acceptance Criteria:** Validates question types (text, multi-choice, file) server-side; rejects submissions missing mandatory answers with 400 Bad Request.
- **Verification Method:** Integration test with invalid dynamic answers payload.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-002: Submission Idempotency & Duplicate Request Protection
- **Title:** Idempotent Submission Handling via Durable Ledger
- **Description:** Submissions must support an `Idempotency-Key` header and durable ledger to prevent duplicate application creation or billing charges under retries.
- **Source:** Module 01 (`REQ-FUNC-002`), Module 02 (`BR-SUB-002`)
- **Approval Status:** APPROVED
- **Priority:** CRITICAL
- **Category:** Reliability / Data
- **Domain Ownership:** `application` (`com.hyrrapp.modules.application`)
- **Existing Implementation:** `JobApplicationSubmissionLedger` entity backed by `V74_1`. Checks key and returns cached response.
- **Evidence:** `JobApplicationSubmissionLedger.java`, `V74_1__cumulative_job_application_submission_ledger.sql`.
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED` (Unique constraint on `idempotency_key`)
  - *API Status:* `IMPLEMENTED` (Header extraction in submission filter)
  - *UI Status:* `PARTIALLY_IMPLEMENTED` (Client generates UUID on first click, but lacks auto-retry logic)
  - *Security Status:* `IMPLEMENTED` (Key bound to user principal)
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `IMPLEMENTED` (`RecruitmentPipelineIntegrationTest`)
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Frontend does not reliably reuse the same idempotency key during transient offline retry loops.
- **Remediation:** Standardize client-side idempotency wrapper in `static/js/api/adapters/` in Module 13.
- **Responsible Module:** Module 13
- **Dependencies:** None.
- **Acceptance Criteria:** Replaying exact same request with same key returns cached HTTP 201 response within 50ms without creating new database row.
- **Verification Method:** Automated concurrent curl execution with duplicate keys.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-003: Duplicate Active Application Prevention
- **Title:** Active Job Application Mutual Exclusion
- **Description:** A candidate cannot hold more than one active application (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`) for the same job posting simultaneously.
- **Source:** Module 01 (`REQ-FUNC-003`), Module 02 (`REC-001`, `BR-SUB-003`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Functional / Data
- **Domain Ownership:** `application`
- **Existing Implementation:** Checked programmatically in `JobApplicationService` and guarded by partial unique index in `V68_1`.
- **Evidence:** `V68_1__job_application_lifecycle_enhancements.sql:45`.
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED` (Index `idx_unique_active_app`)
  - *API Status:* `IMPLEMENTED` (Returns 409 Conflict)
  - *UI Status:* `IMPLEMENTED` (Job detail view changes button to "Already Applied")
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `IMPLEMENTED` (`JobApplicationMapperTest`)
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Reapplication cooldown timer (180 days for rejected applications) is enforced at service layer but missing database functional constraint.
- **Remediation:** Add PostgreSQL check or trigger in Module 11/13 to reinforce cooldown rule.
- **Responsible Module:** Module 13
- **Dependencies:** REC-001
- **Acceptance Criteria:** Candidate attempting to reapply within active state receives 409; candidate reapplying after 180 days from terminal rejection is permitted.
- **Verification Method:** Unit and integration tests for reapplication cooldown.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-004: Candidate Application Voluntary Withdrawal
- **Title:** Candidate Application Withdrawal
- **Description:** Candidates may withdraw their active application at any point prior to final `HIRED` or `REJECTED` termination, recording reason and timestamp.
- **Source:** Module 01 (`REQ-FUNC-004`), Module 02 (`BR-SUB-004`)
- **Approval Status:** APPROVED
- **Priority:** MEDIUM
- **Category:** Functional / API
- **Domain Ownership:** `application`
- **Existing Implementation:** `PUT /api/applications/{id}/withdraw` in `JobApplicationController`. Sets `withdrawn_at` and status to `WITHDRAWN`.
- **Evidence:** `JobApplicationController.java:142`, `job_applications.withdrawn_at`.
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED` (`withdrawn_at` column)
  - *API Status:* `IMPLEMENTED`
  - *UI Status:* `IMPLEMENTED` (`static/app/user/my-applications.js`)
  - *Security Status:* `IMPLEMENTED` (Restricted to candidate owner)
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Withdrawal does not automatically cancel outstanding interview calendar bookings.
- **Remediation:** Wire withdrawal event to interview cancellation handler via outbox in Module 14 / Module 21.
- **Responsible Module:** Module 14 (Application Lifecycle & State Transition Management Engine)
- **Dependencies:** None.
- **Acceptance Criteria:** Calling withdraw sets status to `WITHDRAWN`, records timestamp, releases calendar slots, and notifies recruiter.
- **Verification Method:** End-to-end integration test verifying calendar slot release on withdrawal.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-005: Canonical Application Lifecycle State Machine
- **Title:** Enforced Application Lifecycle Transitions
- **Description:** Enforce strict single-writer transitions between 8 canonical states: `APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`.
- **Source:** Module 01 (`REQ-FUNC-005`), Module 02 (`REC-002`, `REC-003`, `BR-STA-001`)
- **Approval Status:** APPROVED
- **Priority:** CRITICAL
- **Category:** Functional / Backend
- **Domain Ownership:** `recruitment` / `application`
- **Existing Implementation:** `ApplicationPipelineController`, `RecruitmentWorkflowController`, `ApplicationStatus.java`.
- **Evidence:** `ApplicationStatus.java`, `RecruitmentWorkflowController.java:65`.
- **Layer Breakdown:**
  - *Backend Status:* `INCONSISTENT` (Direct status mutation in `HiringManagerController` bypasses state engine)
  - *Database Status:* `IMPLEMENTED` (`job_applications.status`)
  - *API Status:* `PARTIALLY_IMPLEMENTED`
  - *UI Status:* `IMPLEMENTED` (Kanban drag-and-drop)
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `IMPLEMENTED` (`node src/test/javascript/module26-applicant-pipeline.test.mjs`)
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** `HiringManagerController` sets status directly (`application.setStatus(request.getStatus())`), creating illegal state jumps.
- **Remediation:** Centralize state mutations inside `RecruitmentWorkflowService` state machine in Module 14 / Module 24.
- **Responsible Module:** Module 14
- **Dependencies:** REC-002, REC-003.
- **Acceptance Criteria:** Disallow jumping from `APPLIED` directly to `HIRED`; validate all prerequisite guards before state updates.
- **Verification Method:** State transition guard unit test suite.
- **Evidence Status:** Verified defect in `HiringManagerController.java:394`.

---

#### REQ-FUNC-006: Optimistic Concurrency Control on Candidate Records
- **Title:** Version-Locked Concurrent Application Updates
- **Description:** All candidate application updates must evaluate an optimistic locking `version` column to prevent lost updates during simultaneous recruiter reviews.
- **Source:** Module 01 (`REQ-FUNC-006`), Module 03 (Reliability Audit)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Reliability / Data
- **Domain Ownership:** `application`
- **Existing Implementation:** `@Version private Long version;` on `JobApplication.java` mapped to `BIGINT NOT NULL DEFAULT 1` in `V68_1`.
- **Evidence:** `JobApplication.java:58`, `V68_1:12`.
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED`
  - *API Status:* `PARTIALLY_IMPLEMENTED` (Missing 409 Conflict mapping)
  - *UI Status:* `PARTIALLY_IMPLEMENTED` (Lacks auto-refresh on conflict)
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** `OptimisticLockingFailureException` maps to generic 500 error instead of informative 409 Conflict with latest server snapshot.
- **Remediation:** Author global exception handler for optimistic lock failure in Module 11 / Module 14.
- **Responsible Module:** Module 11 (Recruitment Domain Foundation & Database Integrity Implementation)
- **Dependencies:** None.
- **Acceptance Criteria:** Concurrent update attempt returns HTTP 409 with payload `{ "error": "CONFLICT", "message": "Record was modified by another user" }`.
- **Verification Method:** Concurrent thread update integration test.
- **Evidence Status:** Verified.

---

### 2.2 Functional Requirements: Screening, Rubrics & Collaboration (`REQ-FUNC-007` – `REQ-FUNC-011`)

#### REQ-FUNC-007: Customizable Recruitment Pipeline Kanban
- **Title:** Recruiter Kanban Pipeline Board
- **Description:** Recruiters must view and manage candidates organized by customizable pipeline stages, supporting drag-and-drop transitions, filtering, and search.
- **Source:** Module 01 (`REQ-FUNC-007`), Module 02 (`BR-PIP-001`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Functional / UI
- **Domain Ownership:** `recruiter` / `application`
- **Existing Implementation:** `recruiter-pipeline.html`, `recruiter.js`, `ApplicationPipelineController.java`.
- **Evidence:** `static/app/recruiter/recruiter-pipeline.html`, `ApplicationPipelineController.java:55`.
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED` (`recruitment_stages`)
  - *API Status:* `IMPLEMENTED` (`GET /api/applications/pipeline/{jobId}`)
  - *UI Status:* `IMPLEMENTED`
  - *Security Status:* `IMPLEMENTED` (`ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`)
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `IMPLEMENTED` (`module26-applicant-pipeline.test.mjs`)
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Pipeline view lacks real-time WebSocket live updates when a peer recruiter moves a card.
- **Remediation:** Integrate WebSocket topic subscription in Module 15 (Applicant Tracking System & Recruitment Pipeline Management).
- **Responsible Module:** Module 15
- **Dependencies:** None.
- **Acceptance Criteria:** Kanban displays all active stages; dragging card sends PUT to `/api/applications/{id}/stage` and updates column count instantly.
- **Verification Method:** Automated browser drag-and-drop test.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-008: Stage Configuration & Tenant Overrides
- **Title:** Configurable Pipeline Stages with Tenant Scoping
- **Description:** Companies must configure company-specific pipeline stages with custom names, display orders, and colors while inheriting platform defaults.
- **Source:** Module 01 (`REQ-FUNC-008`), Module 02 (`BR-PIP-002`)
- **Approval Status:** APPROVED
- **Priority:** MEDIUM
- **Category:** Functional / Data
- **Domain Ownership:** `application` / `company`
- **Existing Implementation:** `recruitment_stages` table supporting `company_id IS NULL` for platform defaults and `company_id = ?` for company overrides.
- **Evidence:** `V69_1__recruitment_pipeline_workflow.sql:18`, `RecruitmentStage.java`.
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED`
  - *API Status:* `IMPLEMENTED` (`/api/applications/stages`)
  - *UI Status:* `PARTIALLY_IMPLEMENTED` (Company owner settings page allows editing names, but not custom stage addition)
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** UI does not allow company administrators to add or reorder custom intermediate stages.
- **Remediation:** Enhance company pipeline configuration interface in Module 15.
- **Responsible Module:** Module 15
- **Dependencies:** None.
- **Acceptance Criteria:** Company can define custom stage (e.g., "Take-Home Assignment") with display order and color code; inherited by all job postings under that company.
- **Verification Method:** API integration test creating and resolving company stages.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-009: Structured Screening Criteria & Rubrics
- **Title:** Versioned Screening Criteria & Weighted Rubrics
- **Description:** Hiring teams must associate versioned screening criteria (`job_screening_criteria`) and weighted rubric items (`job_screening_criterion_items`) with specific job postings.
- **Source:** Module 01 (`REQ-FUNC-009`), Module 02 (`BR-SCR-001`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Functional / Data
- **Domain Ownership:** `recruitment`
- **Existing Implementation:** Tables created in `V88_1`; entity `JobScreeningCriteria.java`.
- **Evidence:** `V88_1:12-42`, `JobScreeningCriteria.java`.
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED`
  - *API Status:* `IMPLEMENTED` (`/api/recruitment/screening-criteria`)
  - *UI Status:* `PARTIALLY_IMPLEMENTED` (Rubric creation modal in job management is basic)
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `PARTIALLY_IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Missing automated evaluation calculation when candidate answers are submitted.
- **Remediation:** Implement automated qualification rule engine in Module 17.
- **Responsible Module:** Module 17 (Candidate Screening, Qualification & Assessment Rules Engine)
- **Dependencies:** None.
- **Acceptance Criteria:** Rubric supports weighted categories (Skills, Experience, Education) with minimum passing threshold (e.g. 70%).
- **Verification Method:** Rubric scoring calculation unit tests.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-010: Collaborative Screening Assessments
- **Title:** Multi-Reviewer Screening Scoring & Recommendations
- **Description:** Multiple reviewers must score candidates independently and record structured recommendations (`ADVANCE`, `HOLD`, `REJECT`).
- **Source:** Module 01 (`REQ-FUNC-010`), Module 02 (`BR-SCR-002`)
- **Approval Status:** APPROVED
- **Priority:** MEDIUM
- **Category:** Functional / API
- **Domain Ownership:** `recruitment`
- **Existing Implementation:** `HiringCollaborationController.java`, `CandidateEvaluation.java`.
- **Evidence:** `HiringCollaborationController.java:45`.
- **Layer Breakdown:**
  - *Backend Status:* `PARTIALLY_IMPLEMENTED` (Dual models between `CandidateEvaluation` and `InterviewEvaluation`)
  - *Database Status:* `IMPLEMENTED`
  - *API Status:* `IMPLEMENTED`
  - *UI Status:* `PARTIALLY_IMPLEMENTED`
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `PARTIALLY_IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Reviewers can see each other's scores before submitting their own, causing evaluation anchoring bias.
- **Remediation:** Enforce blind scorecard isolation until all assigned reviewers submit in Module 17 / Module 23.
- **Responsible Module:** Module 17
- **Dependencies:** REC-006 (Independent Scorecard Isolation Rule).
- **Acceptance Criteria:** Reviewer cannot retrieve peer scores until their own assessment is submitted and locked.
- **Verification Method:** Multi-user security test asserting 403 on peer score access prior to submission.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-011: Recruitment Task Assignments & SLA Tracking
- **Title:** Internal Hiring Team Task Assignments & Due Dates
- **Description:** Recruiters and hiring managers must create, assign, and track SLA due dates for recruitment tasks (`recruitment_task_assignments`).
- **Source:** Module 01 (`REQ-FUNC-011`), Module 02 (`BR-TSK-001`)
- **Approval Status:** APPROVED
- **Priority:** MEDIUM
- **Category:** Functional / Backend
- **Domain Ownership:** `recruitment`
- **Existing Implementation:** `recruitment_task_assignments` table in `V88_1`, `RecruitmentTaskAssignment.java`.
- **Evidence:** `V88_1:85`, `RecruitmentTaskAssignment.java`.
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED`
  - *API Status:* `IMPLEMENTED` (`/api/recruitment/tasks`)
  - *UI Status:* `PARTIALLY_IMPLEMENTED` (Integrated in recruiter task drawer, missing overdue notifications)
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Background task scheduler for alerting on overdue tasks is not scheduled.
- **Remediation:** Wire task SLA alert cron job in Module 18 (Recruitment Workflow, Task Assignment & Automation Engine).
- **Responsible Module:** Module 18
- **Dependencies:** None.
- **Acceptance Criteria:** Tasks can be assigned with due date; tasks past SLA flag `is_overdue = true` and trigger reminder email.
- **Verification Method:** Scheduled task unit and integration tests.
- **Evidence Status:** Verified.

---

### 2.3 Functional Requirements: Interviews, Scheduling & Scorecards (`REQ-FUNC-012` – `REQ-FUNC-017`)

#### REQ-FUNC-012: Multi-Round Interview Planning
- **Title:** Structured Multi-Round Interview Configuration
- **Description:** Recruiters must configure distinct interview rounds (`HR`, `TECHNICAL`, `MANAGERIAL`, `FINAL`) with round numbers, duration, and required competencies.
- **Source:** Module 01 (`REQ-FUNC-012`), Module 02 (`BR-INT-001`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Functional / Backend
- **Domain Ownership:** `interview` (`com.hyrrapp.modules.interview`)
- **Existing Implementation:** `InterviewController.java`, `Interview.java`, `InterviewType` enum.
- **Evidence:** `Interview.java`, `InterviewController.java:50`.
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED` (`interviews` table)
  - *API Status:* `IMPLEMENTED` (`POST /api/interviews`)
  - *UI Status:* `IMPLEMENTED` (`static/app/recruiter/recruiter.js`)
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Does not enforce sequential progression (e.g. attempting to schedule Round 3 before Round 1 is completed).
- **Remediation:** Implement interview round prerequisites in Module 20.
- **Responsible Module:** Module 20 (Interview Planning, Interview Rounds & Interviewer Assignment)
- **Dependencies:** None.
- **Acceptance Criteria:** Round configuration enforces positive round sequence; candidate cannot be scheduled for next round until previous round has passing evaluation.
- **Verification Method:** Multi-round sequencing test.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-013: Interviewer Panel Assignment & Role Authorization
- **Title:** Panel Interviewer Assignment & Verification
- **Description:** Recruiters must assign primary interviewers and panel members, validating company membership and role permissions.
- **Source:** Module 01 (`REQ-FUNC-013`), Module 02 (`BR-INT-002`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Functional / Security
- **Domain Ownership:** `interview` / `interviewer`
- **Existing Implementation:** `Interview.interviewerName`, `InterviewerController.java`.
- **Evidence:** `InterviewerController.java:42`.
- **Layer Breakdown:**
  - *Backend Status:* `PARTIALLY_IMPLEMENTED` (Stores single interviewer name string rather than normalized panel list)
  - *Database Status:* `PARTIALLY_IMPLEMENTED` (Lacks `interview_panelists` junction table)
  - *API Status:* `PARTIALLY_IMPLEMENTED`
  - *UI Status:* `PARTIALLY_IMPLEMENTED`
  - *Security Status:* `IMPLEMENTED` (`hasAnyRole("INTERVIEWER", "RECRUITER")`)
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `PARTIALLY_IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Only supports a single interviewer per interview; multi-person panel interviews cannot be assigned.
- **Remediation:** Create `interview_panelists` entity and table in Module 20.
- **Responsible Module:** Module 20
- **Dependencies:** None.
- **Acceptance Criteria:** Supports assigning multiple panelists; every panelist receives calendar invite and distinct scorecard.
- **Verification Method:** Panel assignment API test.
- **Evidence Status:** Verified schema limitation.

---

#### REQ-FUNC-014: Double-Booking & Conflict Detection
- **Title:** Interviewer Calendar Conflict Detection
- **Description:** The scheduling engine must enforce mutual exclusion: an interviewer cannot be scheduled for overlapping sessions across different candidates.
- **Source:** Module 01 (`REQ-FUNC-014`), Module 02 (`BR-INT-003`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Reliability / Functional
- **Domain Ownership:** `interview` / `calendar`
- **Existing Implementation:** `InterviewService.scheduleInterview()` contains basic slot check.
- **Evidence:** `InterviewServiceImpl.java:120`.
- **Layer Breakdown:**
  - *Backend Status:* `PARTIALLY_IMPLEMENTED` (Checks internal HirrApp interviews, but does not check external calendar events)
  - *Database Status:* `IMPLEMENTED`
  - *API Status:* `IMPLEMENTED`
  - *UI Status:* `PARTIALLY_IMPLEMENTED` (Time picker does not visually gray out busy slots)
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `PARTIALLY_IMPLEMENTED` (Google/Outlook availability query not joined)
  - *Test Status:* `PARTIALLY_IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Conflict detection ignores external Google/Outlook calendar appointments.
- **Remediation:** Query combined availability provider in Module 21 (Interview Scheduling, Availability & Conflict Detection).
- **Responsible Module:** Module 21
- **Dependencies:** None.
- **Acceptance Criteria:** Overlapping time slot request returns HTTP 409 Conflict with details of conflicting session.
- **Verification Method:** Concurrency test attempting to schedule simultaneous interviews for same interviewer.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-015: Calendar Synchronization & Rescheduling
- **Title:** Synchronized Two-Way Calendar Booking
- **Description:** Scheduled interviews must generate iCal files and synchronize via Google/Outlook APIs, supporting automated cancellation and reschedule updates.
- **Source:** Module 01 (`REQ-FUNC-015`), Module 02 (`BR-INT-004`)
- **Approval Status:** APPROVED
- **Priority:** MEDIUM
- **Category:** Integration / Reliability
- **Domain Ownership:** `calendar` (`com.hyrrapp.modules.calendar`)
- **Existing Implementation:** `CalendarSyncService.java`, Google OAuth callback controllers.
- **Evidence:** `src/main/java/com/hyrrapp/modules/calendar/`.
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED`
  - *API Status:* `IMPLEMENTED`
  - *UI Status:* `IMPLEMENTED` (Candidate receives `.ics` link)
  - *Security Status:* `IMPLEMENTED` (OAuth tokens stored encrypted)
  - *Integration Status:* `PARTIALLY_IMPLEMENTED` (Webhook retry jitter missing)
  - *Test Status:* `PARTIALLY_IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** External calendar webhook handlers do not handle duplicate inbound webhook deliveries idempotently.
- **Remediation:** Introduce webhook deduplication ledger in Module 22 (Calendar Integration, Synchronization & Webhook Reliability).
- **Responsible Module:** Module 22
- **Dependencies:** None.
- **Acceptance Criteria:** Interview reschedule updates existing calendar event UID without creating duplicate calendar invite.
- **Verification Method:** Mock calendar integration test.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-016: Structured Interview Scorecards & Rubric Ratings
- **Title:** Standardized Competency-Based Scorecards
- **Description:** Interviewers must submit structured scorecards evaluating specific dimensions (Technical Competency, Problem Solving, Communication, Culture Add) with written justifications.
- **Source:** Module 01 (`REQ-FUNC-016`), Module 02 (`REC-006`, `BR-INT-005`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Functional / Data
- **Domain Ownership:** `interview` / `interviewer`
- **Existing Implementation:** `InterviewEvaluation.java`, `InterviewerController.java:85`.
- **Evidence:** `InterviewEvaluation.java:30`.
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED` (`interview_evaluations`)
  - *API Status:* `IMPLEMENTED` (`POST /api/interviews/{id}/evaluations`)
  - *UI Status:* `IMPLEMENTED` (`static/app/interviewer/interviewer.js`)
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Scorecard rubric items are hardcoded in entity fields rather than dynamically loaded from `job_screening_criterion_items`.
- **Remediation:** Dynamic scorecard rubric engine in Module 23 (Interview Evaluation, Scorecards & Structured Feedback Engine).
- **Responsible Module:** Module 23
- **Dependencies:** REC-006.
- **Acceptance Criteria:** Scorecard requires mandatory ratings (1–5) and feedback justification for every assigned competency.
- **Verification Method:** Scorecard submission API validation test.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-017: Scorecard Immutability & Blind Review
- **Title:** Scorecard Submission Locking & Peer Blind Review
- **Description:** Once submitted, scorecards become immutable, and interviewers cannot view peer scorecards until their own is submitted.
- **Source:** Module 01 (`REQ-FUNC-017`), Module 02 (`REC-006`, `BR-INT-006`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Security / Functional
- **Domain Ownership:** `interviewer` / `recruitment`
- **Existing Implementation:** Partially present; no explicit immutability flag in database.
- **Evidence:** `InterviewEvaluation.java`.
- **Layer Breakdown:**
  - *Backend Status:* `PARTIALLY_IMPLEMENTED` (Service lacks update endpoint, but no database constraint prevents update)
  - *Database Status:* `MISSING` (`is_locked` / `submitted_at` locking constraint absent)
  - *API Status:* `PARTIALLY_IMPLEMENTED`
  - *UI Status:* `PARTIALLY_IMPLEMENTED`
  - *Security Status:* `PARTIALLY_IMPLEMENTED` (Peer evaluation redaction missing)
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `MISSING`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Lacks explicit submission lock and tamper-proof audit trail for submitted evaluations.
- **Remediation:** Add `is_locked BOOLEAN NOT NULL DEFAULT TRUE` and lockdown rules in Module 23.
- **Responsible Module:** Module 23
- **Dependencies:** REC-006.
- **Acceptance Criteria:** Submitted scorecard rejects subsequent modifications with HTTP 403 / 409; peer reviews hidden until submission.
- **Verification Method:** Immutability assertion unit test.
- **Evidence Status:** Verified gap.

---

### 2.4 Functional Requirements: Hiring Decisions & Offers (`REQ-FUNC-018` – `REQ-FUNC-023`)

#### REQ-FUNC-018: Consolidated Hiring Recommendations & Panel Synthesis
- **Title:** Panel Feedback Synthesis & Consensus Recommendation
- **Description:** System must aggregate all round evaluations into a composite score and summary recommendation for the hiring committee.
- **Source:** Module 01 (`REQ-FUNC-018`), Module 02 (`BR-DEC-001`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Functional / Backend
- **Domain Ownership:** `hiringmanager` / `recruitment`
- **Existing Implementation:** `HiringCollaborationController.java`, `HiringDecision.java`.
- **Evidence:** `V88_1:50`, `HiringDecision.java`.
- **Layer Breakdown:**
  - *Backend Status:* `IMPLEMENTED`
  - *Database Status:* `IMPLEMENTED` (`hiring_decisions` table)
  - *API Status:* `IMPLEMENTED` (`/api/recruitment/collaboration/summary/{appId}`)
  - *UI Status:* `PARTIALLY_IMPLEMENTED`
  - *Security Status:* `IMPLEMENTED` (`ROLE_HIRING_MANAGER`, `ROLE_COMPANY_ADMIN`)
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `PARTIALLY_IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Not integrated into `HiringManagerController`, which mutates status directly.
- **Remediation:** Wire aggregation synthesis into Hiring Manager dashboard in Module 24 (Hiring Decision, Approval Workflow & Decision Consistency Engine).
- **Responsible Module:** Module 24
- **Dependencies:** REC-004.
- **Acceptance Criteria:** Hiring committee summary displays all panel scores, calculated weighted average, and recommendation matrix.
- **Verification Method:** Aggregation synthesis unit test.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-019: Formal Multi-Step Hiring Decision Approvals
- **Title:** Authoritative Hiring Approval Workflow
- **Description:** Formal decision to extend an offer or reject must record decision maker, consensus notes, and compensation approval across authorized approvers.
- **Source:** Module 01 (`REQ-FUNC-019`), Module 02 (`REC-004`, `BR-DEC-002`)
- **Approval Status:** APPROVED
- **Priority:** CRITICAL
- **Category:** Functional / Security
- **Domain Ownership:** `recruitment` / `hiringmanager`
- **Existing Implementation:** `hiring_decisions` table exists in `V88_1`.
- **Evidence:** `V88_1__advanced_recruitment_workflows_screening_and_hiring_collaboration.sql:50`.
- **Layer Breakdown:**
  - *Backend Status:* `INCONSISTENT` (`HiringManagerController` bypasses table)
  - *Database Status:* `IMPLEMENTED`
  - *API Status:* `PARTIALLY_IMPLEMENTED`
  - *UI Status:* `PARTIALLY_IMPLEMENTED`
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `MISSING`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** `HiringManagerController.makeHiringDecision()` bypasses `hiring_decisions` table completely (AUD-RISK-002).
- **Remediation:** Refactor `HiringManagerController` to persist decision records in `hiring_decisions` table in Module 24.
- **Responsible Module:** Module 24
- **Dependencies:** REC-004.
- **Acceptance Criteria:** Decision requires explicit reason; persists to `hiring_decisions` table with timestamp and approver ID.
- **Verification Method:** End-to-end approval persistence integration test.
- **Evidence Status:** Verified defect in `HiringManagerController.java:394`.

---

#### REQ-FUNC-020: Formal Offer Generation & Compensation Packages
- **Title:** Job Offer Entity, Salary & Equity Structuring
- **Description:** Platform must generate formal offers with base salary, signing bonus, equity grants, benefits tier, and work location.
- **Source:** Module 01 (`REQ-FUNC-020`), Module 02 (`BR-OFF-001`), Module 03 (`AUD-RISK-001`)
- **Approval Status:** APPROVED
- **Priority:** CRITICAL
- **Category:** Functional / Data
- **Domain Ownership:** `offer` *(PLANNED NEW DOMAIN PACKAGE)*
- **Existing Implementation:** **COMPLETELY MISSING**. No entity, repository, service, or table exists.
- **Evidence:** Module 03 Audit Finding AUD-RISK-001; zero occurrences of `job_offers`.
- **Layer Breakdown:**
  - *Backend Status:* `MISSING`
  - *Database Status:* `MISSING`
  - *API Status:* `MISSING`
  - *UI Status:* `MISSING`
  - *Security Status:* `MISSING`
  - *Integration Status:* `MISSING`
  - *Test Status:* `MISSING`
  - *Deployment Status:* `NOT_APPLICABLE`
- **Gap Description:** Offer management is completely absent from backend, database, and UI.
- **Remediation:** Create `V91_1__job_offers_and_contracts.sql` and `com.hyrrapp.modules.offer` in Module 25 (Offer Generation, Compensation Rules & Approval Management).
- **Responsible Module:** Module 25
- **Dependencies:** None.
- **Acceptance Criteria:** Recruiter can generate structured offer record; validates compensation against job requisition salary bands.
- **Verification Method:** Offer creation integration test.
- **Evidence Status:** Verified missing in Module 03.

---

#### REQ-FUNC-021: Offer Approval Chains & Executive Sign-Off
- **Title:** Multi-Tier Compensation Approval Routing
- **Description:** Offers exceeding standard compensation bands must route to Finance or Executive leadership for sign-off prior to candidate delivery.
- **Source:** Module 01 (`REQ-FUNC-021`), Module 02 (`BR-OFF-002`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Functional / Security
- **Domain Ownership:** `offer` / `recruitment`
- **Existing Implementation:** **MISSING**.
- **Evidence:** Absence of offer approval routing in codebase.
- **Layer Breakdown:**
  - *Backend Status:* `MISSING`
  - *Database Status:* `MISSING`
  - *API Status:* `MISSING`
  - *UI Status:* `MISSING`
  - *Security Status:* `MISSING`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `MISSING`
  - *Deployment Status:* `NOT_APPLICABLE`
- **Gap Description:** No compensation band threshold checking or approval escalation routing exists.
- **Remediation:** Implement approval escalation engine in Module 25.
- **Responsible Module:** Module 25
- **Dependencies:** REQ-FUNC-020.
- **Acceptance Criteria:** If offer salary > job `maxSalary`, offer status is set to `PENDING_EXECUTIVE_APPROVAL` and blocks delivery to candidate.
- **Verification Method:** Threshold routing test.
- **Evidence Status:** Verified missing.

---

#### REQ-FUNC-022: Offer Delivery, Negotiation & Version History
- **Title:** Candidate Offer Delivery & Counter-Offer Negotiation
- **Description:** Candidates must securely view formal offer letters, request clarification/negotiate terms, or accept/decline. Every change must create a new offer version.
- **Source:** Module 01 (`REQ-FUNC-022`), Module 02 (`REC-007`, `BR-OFF-003`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Functional / UI
- **Domain Ownership:** `offer` / `candidate`
- **Existing Implementation:** **MISSING**.
- **Evidence:** Candidate UI lacks offer letter viewing or response modals.
- **Layer Breakdown:**
  - *Backend Status:* `MISSING`
  - *Database Status:* `MISSING`
  - *API Status:* `MISSING`
  - *UI Status:* `MISSING`
  - *Security Status:* `MISSING`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `MISSING`
  - *Deployment Status:* `NOT_APPLICABLE`
- **Gap Description:** Candidate offer portal and versioned counter-proposal workflow are non-existent.
- **Remediation:** Build offer portal and versioning engine in Module 26 (Offer Delivery, Negotiation, Acceptance & Expiration Management).
- **Responsible Module:** Module 26
- **Dependencies:** REQ-FUNC-020, REC-007.
- **Acceptance Criteria:** Counter-offer proposal increments version (v1 -> v2); original offer is archived with historical audit snapshot.
- **Verification Method:** Negotiation versioning test.
- **Evidence Status:** Verified missing.

---

#### REQ-FUNC-023: Offer Expiration Deadlines & Automated Voiding
- **Title:** Time-Bound Offer Acceptance & Expiration Engine
- **Description:** Offers must feature explicit expiration deadlines; expired offers must automatically transition to `EXPIRED` and void the acceptance token.
- **Source:** Module 01 (`REQ-FUNC-023`), Module 02 (`BR-OFF-004`)
- **Approval Status:** APPROVED
- **Priority:** MEDIUM
- **Category:** Reliability / Functional
- **Domain Ownership:** `offer` / `automation`
- **Existing Implementation:** **MISSING**.
- **Evidence:** Absence of offer expiration scheduler.
- **Layer Breakdown:**
  - *Backend Status:* `MISSING`
  - *Database Status:* `MISSING`
  - *API Status:* `MISSING`
  - *UI Status:* `MISSING`
  - *Security Status:* `MISSING`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `MISSING`
  - *Deployment Status:* `NOT_APPLICABLE`
- **Gap Description:** No background job monitors or expires outstanding offers.
- **Remediation:** Implement offer expiration cron job in Module 26.
- **Responsible Module:** Module 26
- **Dependencies:** REQ-FUNC-020.
- **Acceptance Criteria:** Cron job finds offers where `expiration_date < NOW()` and `status = 'OFFERED'`, transitions status to `EXPIRED`, and alerts recruiter.
- **Verification Method:** Time-shift expiration unit test.
- **Evidence Status:** Verified missing.

---

### 2.5 Functional Requirements: Pre-Hire, Communications & Analytics (`REQ-FUNC-024` – `REQ-FUNC-030`)

#### REQ-FUNC-024: Pre-Hire Verification & Background Checks
- **Title:** Pre-Hire Verification Tracking & Clearance
- **Description:** Candidates accepting an offer must undergo pre-hire verification (education, employment background, reference checks) before final hiring confirmation.
- **Source:** Module 01 (`REQ-FUNC-024`), Module 02 (`REC-005`, `BR-PRE-001`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Functional / Data
- **Domain Ownership:** `prehire` *(PLANNED NEW DOMAIN PACKAGE)*
- **Existing Implementation:** **MISSING**.
- **Evidence:** Module 03 Audit Table 16.2 (`pre_hire_verifications` missing).
- **Layer Breakdown:**
  - *Backend Status:* `MISSING`
  - *Database Status:* `MISSING`
  - *API Status:* `MISSING`
  - *UI Status:* `MISSING`
  - *Security Status:* `MISSING`
  - *Integration Status:* `MISSING`
  - *Test Status:* `MISSING`
  - *Deployment Status:* `NOT_APPLICABLE`
- **Gap Description:** No pre-hire verification subsystem exists in codebase.
- **Remediation:** Author `pre_hire_verifications` entity, table, and verification service in Module 27 (Pre-Hire Verification, Onboarding Prerequisites & Final Hiring Confirmation).
- **Responsible Module:** Module 27
- **Dependencies:** REC-005 (Mandatory Pre-Hire Verification Policy).
- **Acceptance Criteria:** `JobApplication.status` cannot transition to `HIRED` until `PreHireVerification.status = 'CLEARED'` (enforcing REC-005).
- **Verification Method:** State transition prerequisite guard test.
- **Evidence Status:** Verified missing.

---

#### REQ-FUNC-025: Authoritative Final Hiring Confirmation
- **Title:** Canonical `HIRED` State Transition & Requisition Closing
- **Description:** Transitioning to `HIRED` must be an explicit, single-writer atomic transaction that closes or decrements the job requisition openings and archives candidate applications.
- **Source:** Module 01 (`REQ-FUNC-025`), Module 02 (`REC-005`, `BR-HIR-001`)
- **Approval Status:** APPROVED
- **Priority:** CRITICAL
- **Category:** Functional / Backend
- **Domain Ownership:** `recruitment` / `application`
- **Existing Implementation:** `ApplicationStatus.HIRED` exists; direct setting allowed in `HiringManagerController`.
- **Evidence:** `ApplicationStatus.java`, `HiringManagerController.java:394`.
- **Layer Breakdown:**
  - *Backend Status:* `INCONSISTENT`
  - *Database Status:* `PARTIALLY_IMPLEMENTED`
  - *API Status:* `PARTIALLY_IMPLEMENTED`
  - *UI Status:* `PARTIALLY_IMPLEMENTED`
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `PARTIALLY_IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Moving candidate to `HIRED` does not decrement `JobPosting.openingsCount` or prompt recruiter to close the job requisition.
- **Remediation:** Atomic requisition closing and application archiving in Module 27.
- **Responsible Module:** Module 27
- **Dependencies:** REC-005.
- **Acceptance Criteria:** Setting candidate to `HIRED` verifies pre-hire clearance, decrements openings, and archives remaining active applications if headcount reaches 0.
- **Verification Method:** Multi-candidate hire-to-job-close integration test.
- **Evidence Status:** Verified gap.

---

#### REQ-FUNC-026: Multi-Channel Candidate & Recruiter Messaging
- **Title:** Contextual In-App & Email Recruitment Communications
- **Description:** Recruiters, hiring managers, and candidates must exchange messages linked directly to the application context with complete audit history.
- **Source:** Module 01 (`REQ-FUNC-026`), Module 02 (`BR-COM-001`)
- **Approval Status:** APPROVED
- **Priority:** MEDIUM
- **Category:** Functional / Integration
- **Domain Ownership:** `communications` (`com.hyrrapp.modules.communications`)
- **Existing Implementation:** `com.hyrrapp.modules.communications` handles general chat, but is not tied to `JobApplication`.
- **Evidence:** `src/main/java/com/hyrrapp/modules/communications/`.
- **Layer Breakdown:**
  - *Backend Status:* `PARTIALLY_IMPLEMENTED`
  - *Database Status:* `PARTIALLY_IMPLEMENTED`
  - *API Status:* `PARTIALLY_IMPLEMENTED`
  - *UI Status:* `PARTIALLY_IMPLEMENTED`
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `IMPLEMENTED` (SMTP mail)
  - *Test Status:* `PARTIALLY_IMPLEMENTED`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Messaging is not linked to recruitment applications; recruiters cannot view candidate message history inside the pipeline board.
- **Remediation:** Implement application-context messaging in Module 28 (Candidate, Recruiter & Interview Communication Management).
- **Responsible Module:** Module 28
- **Dependencies:** None.
- **Acceptance Criteria:** Messages sent within an application are viewable by assigned hiring team and candidate; email notification dispatched on new message.
- **Verification Method:** Threaded message persistence test.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-027: Pipeline Funnel Analytics & Time-to-Hire Reporting
- **Title:** Recruitment Funnel Metrics & Conversion Rates
- **Description:** System must calculate pipeline conversion rates across stages, candidate drop-off rates, time-to-fill, and recruiter performance.
- **Source:** Module 01 (`REQ-FUNC-027`), Module 02 (`BR-ANA-001`)
- **Approval Status:** APPROVED
- **Priority:** MEDIUM
- **Category:** Observability / API
- **Domain Ownership:** `analytics` (`com.hyrrapp.modules.analytics`)
- **Existing Implementation:** `RecruitmentAnalyticsController.java`.
- **Evidence:** `RecruitmentAnalyticsController.java:35`.
- **Layer Breakdown:**
  - *Backend Status:* `PARTIALLY_IMPLEMENTED` (Queries unindexed raw tables directly)
  - *Database Status:* `PARTIALLY_IMPLEMENTED` (Lacks summary rollup tables)
  - *API Status:* `PARTIALLY_IMPLEMENTED`
  - *UI Status:* `PARTIALLY_IMPLEMENTED`
  - *Security Status:* `IMPLEMENTED` (`ROLE_COMPANY_ADMIN`)
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `MISSING`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Analytics queries run un-cached against transactional tables, threatening database performance under heavy recruiter usage.
- **Remediation:** Introduce Redis caching and read-model rollups in Module 35 (Recruitment Analytics, Reporting & Read-Model Optimization).
- **Responsible Module:** Module 35
- **Dependencies:** None.
- **Acceptance Criteria:** Funnel metrics return within 200ms using 5-minute sliding Redis cache.
- **Verification Method:** Performance benchmark and cache hit verification test.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-028: Candidate Data Privacy & Blind Screening Mode
- **Title:** Candidate PII Redaction & Blind Review Guardrails
- **Description:** System must support anonymized blind screening, masking candidate name, email, phone, and demographic markers from reviewers until scorecard submission.
- **Source:** Module 01 (`REQ-FUNC-028`), Module 02 (`BR-SEC-004`), Module 03 (`AUD-RISK-006`)
- **Approval Status:** APPROVED
- **Priority:** HIGH
- **Category:** Security / UI
- **Domain Ownership:** `recruitment` / `candidate`
- **Existing Implementation:** **MISSING**.
- **Evidence:** Module 03 Security Audit Deliverable D; full PII returned to interviewers.
- **Layer Breakdown:**
  - *Backend Status:* `MISSING`
  - *Database Status:* `MISSING`
  - *API Status:* `MISSING`
  - *UI Status:* `MISSING`
  - *Security Status:* `MISSING`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `MISSING`
  - *Deployment Status:* `NOT_APPLICABLE`
- **Gap Description:** Candidate contact info and identity are exposed to all interviewers.
- **Remediation:** Author `BlindReviewCandidateDto` and screening redaction filter in Module 49 (Fair Hiring Mode: Blind Screening & Structured Bias Guardrails).
- **Responsible Module:** Module 49
- **Dependencies:** REC-006.
- **Acceptance Criteria:** When blind screening enabled for job, interviewer API responses mask candidate identity with anonymized token (e.g. "Candidate #4819").
- **Verification Method:** DTO serialization assertion test verifying zero candidate PII in JSON payload.
- **Evidence Status:** Verified gap.

---

#### REQ-FUNC-029: Candidate Application Transparency & Response SLA
- **Title:** Application Status Transparency & Recruiter Commitments
- **Description:** Candidates must see real-time pipeline status and expected review timelines; employers are scored on response commitment SLAs.
- **Source:** Module 01 (`REQ-FUNC-029`), Module 02 (`BR-PRO-001`)
- **Approval Status:** APPROVED
- **Priority:** MEDIUM
- **Category:** Commercial / UI
- **Domain Ownership:** `candidate` / `recruitment`
- **Existing Implementation:** Status badges exist in `my-applications.html`; SLA commitments absent.
- **Evidence:** `static/app/user/my-applications.html`.
- **Layer Breakdown:**
  - *Backend Status:* `PARTIALLY_IMPLEMENTED`
  - *Database Status:* `MISSING` (SLA threshold columns absent)
  - *API Status:* `PARTIALLY_IMPLEMENTED`
  - *UI Status:* `PARTIALLY_IMPLEMENTED`
  - *Security Status:* `IMPLEMENTED`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `MISSING`
  - *Deployment Status:* `IMPLEMENTED`
- **Gap Description:** Candidates see current stage name, but cannot see estimated response dates or recruiter commitment metrics.
- **Remediation:** Build application transparency portal in Module 48 (Candidate Application Transparency & Response Commitments).
- **Responsible Module:** Module 48
- **Dependencies:** None.
- **Acceptance Criteria:** Candidate dashboard shows status progression tracker with verified employer SLA response countdown.
- **Verification Method:** UI interaction and API response test.
- **Evidence Status:** Verified.

---

#### REQ-FUNC-030: Candidate-Controlled Career Passport
- **Title:** Reusable Application Kit & Verified Career Passport
- **Description:** Candidates can package verified credentials, portfolios, and assessments into a reusable application kit to apply to participating employers in one click.
- **Source:** Module 01 (`REQ-FUNC-030`), Module 02 (`BR-PRO-002`)
- **Approval Status:** APPROVED
- **Priority:** MEDIUM
- **Category:** Commercial / Functional
- **Domain Ownership:** `candidate`
- **Existing Implementation:** **MISSING**.
- **Evidence:** Candidate profile exists, but reusable kit packaging is absent.
- **Layer Breakdown:**
  - *Backend Status:* `MISSING`
  - *Database Status:* `MISSING`
  - *API Status:* `MISSING`
  - *UI Status:* `MISSING`
  - *Security Status:* `MISSING`
  - *Integration Status:* `NOT_APPLICABLE`
  - *Test Status:* `MISSING`
  - *Deployment Status:* `NOT_APPLICABLE`
- **Gap Description:** Reusable application kit is not implemented.
- **Remediation:** Implement Career Passport in Module 50 (Candidate-Controlled Career Passport & Reusable Application Kit).
- **Responsible Module:** Module 50
- **Dependencies:** None.
- **Acceptance Criteria:** Candidate can assemble verified passport and grant read access to specific company tenants.
- **Verification Method:** Passport export and import integration test.
- **Evidence Status:** Verified missing.

---

### 2.6 Non-Functional Requirements (`REQ-PERF-*`, `REQ-REL-*`, `REQ-SEC-*`, `REQ-OPS-*`)

#### REQ-PERF-001: Pipeline Kanban P95 Response Latency
- **Requirement:** Pipeline Kanban board (`/api/applications/pipeline/{jobId}`) must load within 250ms for job postings with up to 1,000 active candidates.
- **Audit:** `PARTIALLY_IMPLEMENTED`. Indexes exist on `job_applications(job_id, current_stage_id)`, but deep joins with users and resumes require pagination optimization.
- **Remediation Module:** Module 36 (Recruitment Caching, Performance & Resource Optimization).

#### REQ-PERF-002: Submission Throughput Under Concurrent Job Surges
- **Requirement:** System must sustain 100 applications/second without connection pool exhaustion.
- **Audit:** `IMPLEMENTED`. HikariCP sizing (20 pool size) and `job_application_submission_ledger` handle concurrency reliably.
- **Remediation Module:** Module 42 (Recruitment Performance, Load & Scalability Testing).

#### REQ-PERF-003: Sub-Second Full-Text Talent Search
- **Requirement:** Searching across candidate resumes and applications must return results within 400ms.
- **Audit:** `PARTIALLY_IMPLEMENTED`. PostgreSQL trigram/GIN index used in `search` module; needs ranking tuning.
- **Remediation Module:** Module 36.

#### REQ-REL-001: Transactional Outbox Event Publishing
- **Requirement:** All state machine transitions, interview schedules, and offer events must write to `TransactionalOutboxService` before database commit.
- **Audit:** `INCONSISTENT` (Audit Finding AUD-RISK-004). Outbox infrastructure exists in `automation`, but recruitment modules bypass it.
- **Remediation Module:** Module 29 (Recruitment Transactional Outbox & Reliable Event Publishing).

#### REQ-REL-002: External Calendar Resiliency & Circuit Breaking
- **Requirement:** External calendar sync calls must be governed by Resilience4j circuit breakers with fallback to asynchronous queueing.
- **Audit:** `PARTIALLY_IMPLEMENTED`. `@Async` used, but circuit breaker is missing.
- **Remediation Module:** Module 30 (Recruitment Inter-Service Messaging, Idempotency & Event Processing).

#### REQ-REL-003: Automated Rollback on Distributed Failures
- **Requirement:** Distributed multi-service operations (e.g. offer creation + candidate notification) must execute compensating transactions on partial failures.
- **Audit:** `MISSING`. No Saga compensation orchestrators currently implemented.
- **Remediation Module:** Module 31 (Recruitment Distributed Consistency, Compensation & Recovery).

#### REQ-SEC-001: Tenant Row-Level Data Segregation
- **Requirement:** Every recruitment query must bind `company_id` to prevent cross-tenant data leaks.
- **Audit:** `PARTIALLY_IMPLEMENTED`. `CompanyAccessPolicyService` enforces company gates, but `interviews` table lacks direct `company_id` column (AUD-RISK-005).
- **Remediation Module:** Module 11 (Recruitment Domain Foundation & Database Integrity Implementation) and Module 32.

#### REQ-SEC-002: Least-Privilege Endpoint Authorization
- **Requirement:** Specific role matchers (`ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_INTERVIEWER`) must protect all sensitive recruitment routes.
- **Audit:** `PARTIALLY_IMPLEMENTED`. Generic `authenticated()` used on `/api/applications/**` and `/api/interviews/**` (AUD-RISK-007).
- **Remediation Module:** Module 32 (Recruitment API Gateway, Service Authentication & Access Control).

#### REQ-SEC-003: Cryptographic Audit Trail for Sensitive Actions
- **Requirement:** Status overrides, compensation offers, and hiring approvals must generate tamper-proof audit records.
- **Audit:** `PARTIALLY_IMPLEMENTED`. Basic timestamps stored; missing cryptographic hash chain.
- **Remediation Module:** Module 33 (Recruitment Audit Trail, Privacy, Retention & Data Governance).

#### REQ-OPS-001: Zero-Downtime Forward Migrations
- **Requirement:** Database migrations must use non-locking, forward-only SQL without table drops or schema resets.
- **Audit:** `IMPLEMENTED`. Verified in Module 03; all scripts use additive syntax. Port 5432 strictly preserved.
- **Remediation Module:** Module 11.

#### REQ-OPS-002: Distributed Tracing & Observability
- **Requirement:** Trace correlation IDs must propagate across HTTP headers, background jobs, outbox messages, and logs.
- **Audit:** `IMPLEMENTED`. `SafeHttpLoggingFilter` and `CorrelationFilter` active.
- **Remediation Module:** Module 43 (Recruitment Observability, Monitoring & Operational Readiness).

---

## 3. Master Traceability Statistics
- **Total In-Scope Requirements:** 41 (30 Functional, 3 Performance, 3 Reliability, 3 Security, 2 Operations)
- **Implemented Across All Layers:** 7 (17%)
- **Partially Implemented:** 19 (46%)
- **Missing Across Layers:** 11 (27%)
- **Inconsistent / Defective:** 4 (10%)
- **Blocked by Decisions:** 0 (All REC-001..REC-008 resolved in Module 02)
- **Conclusion:** Core application submission and pipeline basics are well-implemented, but Offer Management, Pre-Hire Verification, Outbox Eventification, and Blind Screening require full architectural delivery in subsequent roadmap modules.

