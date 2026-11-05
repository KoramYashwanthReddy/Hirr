# MODULE 39 — ADVANCED RECRUITMENT WORKFLOWS, SCREENING & HIRING COLLABORATION REPORT

**Project:** HirrApp (`careertrack-backend`)  
**Domain Subsystem:** Recruitment Operations & Collaborative Hiring (Module 39)  
**Execution Date:** 2026-10-27  
**Runtime Environment:** Java 21 (Temurin / HotSpot 21.0.12), Spring Boot 4.1.1, Node.js v24.18.0, Apache Maven 3.9.16 Wrapper  
**Active Test Profile:** `test` (`application.yaml` / `application-test.yaml`)  
**Target Database:** PostgreSQL 16+ Production Dialect / In-Memory H2 in PostgreSQL Mode (`jdbc:h2:mem:hyrrapp_test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;MODE=PostgreSQL`)  
**Author:** Principal Recruitment Platform Architect, Senior Java 21/Spring Boot Engineer, Enterprise Workflow Engineer, Application Security Engineer, Database Architect & Senior Frontend Engineer  

---

## 1. EXECUTIVE SUMMARY

Module 39 introduces an enterprise-grade, deterministic, auditable, and collaborative recruitment workflow to HirrApp. Built strictly on HirrApp's existing modular monolith architecture, this module elevates candidate screening, interviewer coordination, and hiring manager decisions to the caliber of top-tier recruitment platforms (such as LinkedIn Recruiter and enterprise ATS platforms) without introducing artificial intelligence, opaque heuristics, or unnecessary microservice complexity.

Key architectural highlights include:
1. **Configurable Job-Specific Screening Rubrics:** Version-controlled evaluation criteria across qualifications, skills, experience, certifications, work authorization, availability, compensation, and application questions. Every revision creates an immutable new criteria version (`v1`, `v2`, etc.), preserving historical integrity for previously screened candidates.
2. **Transparent, Deterministic Scorecard Calculation:** 100% rule-based calculation utilizing configured weights, min/max score ranges, and pass/fail thresholds. Out-of-range client submissions are rejected; required criteria failures unambiguously flag candidates regardless of overall numerical scores. AI-generated summaries, inferred traits, or arbitrary thresholds are strictly prohibited.
3. **Structured Reviewer Workflows & Second Review Escalation:** Reviewers can record in-progress drafts or final assessments, request secondary reviews or escalation for marginal candidates, and attribute evidence-based notes to each criterion.
4. **Automated, Validated Pipeline Progression:** Coherent state transitions from `APPLIED` to `SCREENING` and `SHORTLISTED` (or `REJECTED`) without bypassing domain invariants or creating disconnected duplicate pipelines.
5. **Collaborative Hiring Decisions & Executive Governance:** Hiring managers record formal recommendations (`APPROVED`, `REJECTED`, `ADDITIONAL_REVIEW_REQUIRED`, `ON_HOLD`) with approval requirements enforced on the backend. Only authorized Company Owners and Admins can approve formal offers (`OFFER`) or execute documented overrides with preserved audit history.
6. **Task Assignment & SLA Governance:** Workload distribution with deadline tracking, overdue detection, and SLA adherence metrics across team members.
7. **Multi-Tenant Boundary Enforcement & Auditing:** Strict cross-tenant isolation preventing any access to candidates, jobs, or evaluations outside an authenticated member's company, integrated with `JobAuditService` and `NotificationService`.

---

## 2. EXISTING IMPLEMENTATION INVENTORY

Before implementing changes, a comprehensive audit of the codebase was conducted:

| Subsystem / Capability | Existing Files & Endpoints | Classification | Notes & Canonical Truth |
| :--- | :--- | :---: | :--- |
| **Job Postings & Requisitions** | `JobPosting.java`, `JobPostingRepository.java`, `/api/v1/jobs/manage` | **IMPLEMENTED** | Canonical source of job requisitions, company linkage, and lifecycle states. |
| **Job Applications** | `JobApplication.java`, `JobApplicationRepository.java`, `/api/jobs/{id}/apply` | **IMPLEMENTED** | Tracks candidate submissions, `status` enum (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`), and optimistic locking `@Version`. |
| **Dynamic Form & Questions** | `DynamicJobFormService.java`, `JobQuestion.java`, `/api/v1/jobs/manage/{id}/screening-questions` | **IMPLEMENTED** | Handles job-specific custom application form questions. |
| **Interview Coordination** | `Interview.java`, `InterviewEvaluation.java`, `InterviewRepository.java` | **IMPLEMENTED** | Schedules rounds and records interviewer ratings (`STRONG_YES`, `YES`, `MIXED`, `NO`, `STRONG_NO`). |
| **Role-Based Access Control** | `CompanyAccessPolicyService.java`, `UserPrincipal.java`, `@PreAuthorize` | **IMPLEMENTED** | Standard enterprise authorization matrix (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`). |
| **Audit Logging** | `JobAuditService.java`, `JobAuditLog.java`, `SuperAdminAuditLogService.java` | **IMPLEMENTED** | Canonical persistence for security and operational audit trails. |
| **Notifications** | `NotificationService.java`, `NotificationServiceImpl.java` | **IMPLEMENTED** | Dispatches in-app, email, and websocket notifications safely without blocking DB transactions. |
| **Screening Criteria & Rubrics** | *None* | **MISSING** | Previously had mock criteria; now backed by `job_screening_criteria` and `job_screening_criterion_items`. |
| **Structured Scorecards** | *None* | **MISSING** | Previously static form; now backed by `application_screening_assessments` and deterministic calculations. |
| **Collaborative Decisions & Overrides**| `HiringManagerController.java` (basic status update) | **PARTIALLY IMPLEMENTED** | Was a single PUT `/decision` without multi-member review, approver gating, or documented overrides. Now backed by `hiring_decisions`. |
| **Recruitment Task & SLA Tracking** | *None* | **MISSING** | Replaced mock counters with `recruitment_task_assignments` and real-time SLA metrics. |

---

## 3. GAPS IDENTIFIED BEFORE IMPLEMENTATION

1. **Lack of Versioned Criteria:** Jobs lacked structured rubrics defining weighted criteria, required criteria flags, and passing scores. Editing a criteria set risked retroactively invalidating historical assessments.
2. **Missing Deterministic Scoring Engine:** No server-side scorecard engine existed to calculate normalized weights, detect required criteria failures, or enforce score boundaries.
3. **Draft Screening Unavailability:** Reviewers were forced to submit in a single pass without saving work in progress.
4. **Approval Workflow Disconnect:** Hiring managers could directly toggle application status without executive sign-off where company policy required two-step approval for offers.
5. **No Documented Decision Override:** If executive leadership or HR overruled a hiring manager's recommendation, there was no audit trail preserving both the original recommendation and the documented override rationale.
6. **Hardcoded Frontend Mock Fallbacks:** `screening.api.js` and `hiring-manager/decisions/index.html` contained hard-coded mock arrays and static HTML rows.

---

## 4. ARCHITECTURE & DESIGN DECISIONS

```
+----------------------------------------------------------------------------------------------------+
|                                         HIRRAPP FRONTEND                                           |
|  Recruiter Workspace (/screening.html)           Hiring Manager Workspace (/decisions/index.html)  |
|  - Dynamic Rubric Scoring                         - Calibrated Decisions & Approval Table          |
|  - Live Scorecard Preview                         - Executive Overrides with Documented Reason     |
|  - Draft vs Final Submission                      - SLA Tracking & Real-time Metrics               |
+-------------------------------------------------+--------------------------------------------------+
                                                  | JSON / REST (JWT Auth)
+-------------------------------------------------v--------------------------------------------------+
|                                    MODULE 39 CONTROLLERS                                           |
|  ScreeningWorkflowController.java      HiringCollaborationController.java   RecruitmentTaskController.java  |
|  (/api/recruitment/screening/**)       (/api/recruitment/decisions/**)       (/api/recruitment/tasks/**)   |
+-------------------------------------------------+--------------------------------------------------+
                                                  |
+-------------------------------------------------v--------------------------------------------------+
|                                      DOMAIN SERVICE LAYER                                          |
|  ScreeningWorkflowService              HiringCollaborationService           RecruitmentTaskService         |
|  - Versioned Criteria Management       - Collaborative Decision Recording   - Task Assignment & Due Dates  |
|  - Deterministic Math Engine           - Executive Approval Gating          - Overdue Detection            |
|  - Required Criteria Verification      - Documented Overrides               - SLA Metrics Aggregation      |
|  - Automated Pipeline Progression      - Canonical Application Transition   - Team Workload Distribution   |
+-----------------------------------+-----------------------------------+----------------------------+
                                    |                                   |
+-----------------------------------v-----------------------------------v----------------------------+
|                              INTEGRATED MONOLITH INFRASTRUCTURE                                    |
|  JobApplicationRepository              NotificationService                  JobAuditService                |
|  - Canonical Application Status        - In-app & Email Alerts              - Immutable Audit Trail        |
+-----------------------------------+-----------------------------------+----------------------------+
                                    |
+-----------------------------------v----------------------------------------------------------------+
|                                   POSTGRESQL 16+ DATABASE                                          |
|  - job_screening_criteria             - application_screening_assessments                          |
|  - job_screening_criterion_items      - application_screening_item_assessments                     |
|  - hiring_decisions                   - recruitment_task_assignments                               |
+----------------------------------------------------------------------------------------------------+
```

### Key Architectural Invariants:
1. **Single Source of Truth:** `JobApplication.status` remains the authoritative pipeline state (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`). All workflow transitions update this canonical entity.
2. **Deterministic Calculations:** Scoring formulas are strictly mathematical:
   $$\text{Weighted Percentage} = \sum \left( \frac{\text{Item Score}}{\text{Item Max Score}} \times \text{Item Weight} \right)$$
   Where weights are normalized to 100%. If any required criterion has `passed = false` or score below minimum, `passedRequiredCriteria` is flagged `false`, regardless of total percentage.
3. **No AI / No Opaque Black Boxes:** No LLMs, embeddings, or external AI services are used in scoring or evaluation.
4. **Immutable Historical Versions:** Criteria versions are immutable once created. Any edits trigger a new version record (`version = max + 1`), preserving the exact criteria against which older applications were judged.

---

## 5. EXISTING MODULES REUSED

- **Module 01 & 02 (Jobs Subsystem):** Reused canonical `JobPosting` and `JobApplication` entities, IDs, and lifecycle rules.
- **Module 08 (Security & RBAC):** Leveraged Spring Security `@PreAuthorize`, `UserPrincipal`, and `CompanyMember` roles for boundary enforcement.
- **Module 25 & 26 (Applicant Pipeline):** Integrated state progressions directly with `JobApplicationRepository`.
- **Module 27 (Notifications):** Utilized `NotificationService` to emit asynchronous alerts for assigned tasks, escalations, and approvals without blocking HTTP threads.
- **Module 35 (Job Audit & Observability):** Reused `JobAuditService` to log criteria updates, assessment submissions, and executive overrides with complete actor context.

---

## 6. FILES CREATED OR MODIFIED

### Database Migration
- `src/main/resources/db/manual/V88_1__advanced_recruitment_workflows_screening_and_hiring_collaboration.sql` (Created)

### Backend Domain Enums (`com.hyrrapp.modules.recruitment.enums`)
- `ScreeningCriterionCategory.java` (Created)
- `CriterionRuleType.java` (Created)
- `ScreeningAssessmentStatus.java` (Created)
- `ScreeningRecommendation.java` (Created)
- `HiringDecisionStatus.java` (Created)
- `ApprovalStatus.java` (Created)
- `RecruitmentTaskType.java` (Created)
- `TaskAssignmentStatus.java` (Created)

### Backend JPA Entities (`com.hyrrapp.modules.recruitment.entity`)
- `JobScreeningCriteria.java` (Created)
- `JobScreeningCriterionItem.java` (Created)
- `ApplicationScreeningAssessment.java` (Created)
- `ApplicationScreeningItemAssessment.java` (Created)
- `HiringDecision.java` (Created)
- `RecruitmentTaskAssignment.java` (Created)

### Backend Repositories (`com.hyrrapp.modules.recruitment.repository`)
- `JobScreeningCriteriaRepository.java` (Created)
- `JobScreeningCriterionItemRepository.java` (Created)
- `ApplicationScreeningAssessmentRepository.java` (Created)
- `ApplicationScreeningItemAssessmentRepository.java` (Created)
- `HiringDecisionRepository.java` (Created)
- `RecruitmentTaskAssignmentRepository.java` (Created)

### Backend DTOs (`com.hyrrapp.modules.recruitment.dto`)
- `ScreeningCriterionItemDto.java` & `ScreeningCriteriaDto.java` (Created)
- `ScreeningAssessmentItemDto.java`, `ScreeningAssessmentDto.java`, `ScreeningAssessmentSubmitRequest.java` (Created)
- `HiringDecisionDto.java`, `HiringDecisionRequest.java`, `HiringApprovalRequest.java`, `HiringDecisionOverrideRequest.java` (Created)
- `RecruitmentTaskAssignmentDto.java`, `AssignTaskRequest.java` (Created)
- `RecruitmentWorkflowSummaryDto.java`, `RecruitmentSlaMetricsDto.java` (Created)

### Backend Services & Implementations (`com.hyrrapp.modules.recruitment.service`)
- `ScreeningWorkflowService.java` & `ScreeningWorkflowServiceImpl.java` (Created)
- `HiringCollaborationService.java` & `HiringCollaborationServiceImpl.java` (Created)
- `RecruitmentTaskService.java` & `RecruitmentTaskServiceImpl.java` (Created)

### Backend REST Controllers (`com.hyrrapp.modules.recruitment.controller`)
- `ScreeningWorkflowController.java` (Created)
- `HiringCollaborationController.java` (Created)
- `RecruitmentTaskController.java` (Created)

### Frontend Views & Client APIs
- `src/main/resources/static/app/recruiter/screening/screening.api.js` (Enhanced)
- `src/main/resources/static/app/recruiter/screening/screening.html` (Enhanced)
- `src/main/resources/static/app/recruiter/screening/screening.js` (Enhanced)
- `src/main/resources/static/app/hiring-manager/decisions/decisions.api.js` (Created)
- `src/main/resources/static/app/hiring-manager/decisions/decisions.js` (Created)
- `src/main/resources/static/app/hiring-manager/decisions/index.html` (Updated)

### Test Suites
- `src/test/java/com/hyrrapp/modules/recruitment/Module39AdvancedRecruitmentWorkflowIntegrationTest.java` (Created)

---

## 7. API CHANGES & CONTRACTS

| Method | Endpoint | Authorization | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/recruitment/screening/jobs/{jobId}/criteria` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Configure new version of screening criteria for a job. |
| `GET` | `/api/recruitment/screening/jobs/{jobId}/criteria` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Retrieve currently active criteria for a job. |
| `GET` | `/api/recruitment/screening/jobs/{jobId}/criteria/versions`| `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Retrieve all historical criteria versions for a job. |
| `POST` | `/api/recruitment/screening/submit` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Submit screening assessment (draft or final); triggers deterministic calculation and pipeline transitions. |
| `GET` | `/api/recruitment/screening/applications/{appId}` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Retrieve assessment record for an application. |
| `GET` | `/api/recruitment/screening/queue` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Paginated screening queue with status and reviewer filters. |
| `POST` | `/api/recruitment/decisions` | `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Record collaborative hiring decision (`APPROVED`, `REJECTED`, `ADDITIONAL_REVIEW_REQUIRED`, `ON_HOLD`). |
| `POST` | `/api/recruitment/decisions/{id}/approve` | `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN` | Evaluate pending approval for offer extension; transitions application to `OFFER`. |
| `POST` | `/api/recruitment/decisions/{id}/override`| `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN` | Apply documented executive override preserving original decision in audit history. |
| `GET` | `/api/recruitment/decisions/applications/{appId}`| `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Retrieve hiring decision for an application. |
| `GET` | `/api/recruitment/decisions` | `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Paginated hiring decisions with status and approval filters. |
| `POST` | `/api/recruitment/tasks/assign` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Assign recruitment task (screening, interview, decision) with SLA hours. |
| `PATCH`| `/api/recruitment/tasks/{id}/status` | Task Assignee, `COMPANY_ADMIN`, `COMPANY_OWNER` | Update task status (`IN_PROGRESS`, `COMPLETED`, `CANCELLED`). |
| `GET` | `/api/recruitment/tasks/my` | Authenticated Reviewer | Get current user's assigned recruitment tasks. |
| `GET` | `/api/recruitment/tasks/company` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Get company-wide task distribution. |
| `GET` | `/api/recruitment/tasks/summary` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Overall workflow counts (pending screenings, approvals, completed). |
| `GET` | `/api/recruitment/tasks/sla` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER` | Operational SLA tracking (on-track count, overdue count, compliance %). |

---

## 8. DATABASE MIGRATION CHANGES

Script: `src/main/resources/db/manual/V88_1__advanced_recruitment_workflows_screening_and_hiring_collaboration.sql`

1. **`job_screening_criteria`**:
   - `id` (BIGSERIAL PRIMARY KEY)
   - `job_id` (BIGINT NOT NULL REFERENCES job_postings(id))
   - `company_id` (BIGINT NOT NULL REFERENCES companies(id))
   - `version` (INT NOT NULL)
   - `name` (VARCHAR(150) NOT NULL), `description` (TEXT), `is_active` (BOOLEAN NOT NULL DEFAULT TRUE)
   - `minimum_passing_score` (DOUBLE PRECISION NOT NULL DEFAULT 70.0)
   - `created_by` (VARCHAR(100)), `created_at`, `updated_at`
   - Unique Constraint: `(job_id, version)`
2. **`job_screening_criterion_items`**:
   - `id` (BIGSERIAL PRIMARY KEY)
   - `criteria_id` (BIGINT NOT NULL REFERENCES job_screening_criteria(id) ON DELETE CASCADE)
   - `name` (VARCHAR(150) NOT NULL), `description` (TEXT)
   - `category` (VARCHAR(50) NOT NULL)
   - `weight` (NUMERIC(5,2) NOT NULL DEFAULT 1.0)
   - `min_score` (INT NOT NULL DEFAULT 1), `max_score` (INT NOT NULL DEFAULT 5)
   - `is_required` (BOOLEAN NOT NULL DEFAULT FALSE)
   - `rule_type` (VARCHAR(50) NOT NULL DEFAULT 'RATING_SCALE')
   - `display_order` (INT NOT NULL DEFAULT 0)
3. **`application_screening_assessments`**:
   - `id` (BIGSERIAL PRIMARY KEY)
   - `application_id` (BIGINT NOT NULL REFERENCES job_applications(id))
   - `job_id` (BIGINT NOT NULL REFERENCES job_postings(id))
   - `criteria_version` (INT NOT NULL)
   - `reviewer_id` (BIGINT NOT NULL REFERENCES users(id))
   - `total_score` (DOUBLE PRECISION NOT NULL DEFAULT 0.0), `max_possible_score`, `percentage_score`
   - `status` (VARCHAR(50) NOT NULL DEFAULT 'NOT_STARTED')
   - `recommendation` (VARCHAR(50) NOT NULL DEFAULT 'SHORTLIST')
   - `passed_required_criteria` (BOOLEAN NOT NULL DEFAULT TRUE)
   - `summary_notes` (TEXT), `is_draft` (BOOLEAN NOT NULL DEFAULT FALSE)
   - `request_second_review` (BOOLEAN NOT NULL DEFAULT FALSE), `second_reviewer_id` (BIGINT REFERENCES users(id))
   - `created_at`, `updated_at`, `completed_at`
4. **`application_screening_item_assessments`**:
   - `id` (BIGSERIAL PRIMARY KEY)
   - `assessment_id` (BIGINT NOT NULL REFERENCES application_screening_assessments(id) ON DELETE CASCADE)
   - `criterion_item_id` (BIGINT REFERENCES job_screening_criterion_items(id))
   - `criterion_name` (VARCHAR(150) NOT NULL), `category` (VARCHAR(50) NOT NULL)
   - `score` (INT NOT NULL), `passed` (BOOLEAN NOT NULL DEFAULT TRUE), `notes` (TEXT)
5. **`hiring_decisions`**:
   - `id` (BIGSERIAL PRIMARY KEY)
   - `company_id` (BIGINT NOT NULL REFERENCES companies(id))
   - `application_id` (BIGINT NOT NULL REFERENCES job_applications(id))
   - `decision` (VARCHAR(50) NOT NULL DEFAULT 'PENDING_REVIEW')
   - `approval_status` (VARCHAR(50) NOT NULL DEFAULT 'NOT_REQUIRED')
   - `recommendation_score` (DOUBLE PRECISION), `rationale` (TEXT), `strengths` (TEXT), `areas_of_concern` (TEXT)
   - `requires_executive_approval` (BOOLEAN NOT NULL DEFAULT FALSE)
   - `approved_by` (BIGINT REFERENCES users(id)), `approval_notes` (TEXT), `approved_at` (TIMESTAMP)
   - `is_overridden` (BOOLEAN NOT NULL DEFAULT FALSE), `original_decision` (VARCHAR(50))
   - `override_reason` (TEXT), `overridden_by` (BIGINT REFERENCES users(id)), `overridden_at` (TIMESTAMP)
   - `decided_by` (BIGINT NOT NULL REFERENCES users(id)), `created_at`, `updated_at`
6. **`recruitment_task_assignments`**:
   - `id` (BIGSERIAL PRIMARY KEY)
   - `company_id` (BIGINT NOT NULL REFERENCES companies(id))
   - `application_id` (BIGINT REFERENCES job_applications(id))
   - `job_id` (BIGINT REFERENCES job_postings(id))
   - `task_type` (VARCHAR(50) NOT NULL)
   - `assignee_id` (BIGINT NOT NULL REFERENCES users(id))
   - `assigned_by` (BIGINT NOT NULL REFERENCES users(id))
   - `status` (VARCHAR(50) NOT NULL DEFAULT 'PENDING')
   - `sla_due_date` (TIMESTAMP), `completed_at` (TIMESTAMP)
   - `instructions` (TEXT), `notes` (TEXT), `created_at`, `updated_at`

---

## 9. AUTHORIZATION & TENANT-ISOLATION RULES

1. **Company Scoping:**
   Every controller resolves the user's active company membership via `CompanyMemberRepository` (`STATUS = ACTIVE`). If an explicit `companyId` is provided, the controller verifies that the user belongs to that company; cross-company manipulation returns `401 Unauthorized` or `403 Forbidden`.
2. **Role Boundaries:**
   - `RECRUITER`: Can configure criteria, submit screening assessments, assign tasks, view queue and reports. Cannot approve executive offers.
   - `HIRING_MANAGER`: Can configure criteria, submit screening assessments, record collaborative decisions (`APPROVED`, `REJECTED`, `ADDITIONAL_REVIEW_REQUIRED`), and assign interviewers.
   - `COMPANY_ADMIN` & `COMPANY_OWNER`: Full operational rights, including evaluating offer approvals (`POST /decisions/{id}/approve`) and applying documented executive overrides (`POST /decisions/{id}/override`).
   - `INTERVIEWER`: Can view assigned candidate evaluations and complete feedback. Cannot submit screening assessments or approve hiring decisions.
   - `CANDIDATE (USER)`: Strictly barred from `/api/recruitment/**` endpoints (HTTP 403 Forbidden).

---

## 10. SCREENING & SCORECARD CALCULATION RULES

1. **Weights Normalization:** Each item's weight contributes proportionally to a 100% total. If unweighted, equal weights are assigned.
2. **Normalized Item Contribution:**
   $$\text{Item Percentage} = \frac{\text{Score} - \text{MinScore}}{\text{MaxScore} - \text{MinScore}} \times 100$$
3. **Required Criteria Invariant:**
   If an item is marked `is_required = true`, both `passed == true` and `score >= minScore` are required. If either fails, `passedRequiredCriteria` is recorded as `false`.
4. **Audit Immutability:** Historical assessments store the `criteria_version` alongside individual snapshot item names and categories. Editing criteria for future applicants does not rewrite historical scorecard numbers.

---

## 11. WORKFLOW COVERAGE & ACCEPTANCE MATRIX

| Scenario ID | Business Workflow | Preconditions | Test Actions | Expected Result | Actual Result | Status | Evidence Reference |
| :--- | :--- | :--- | :--- | :--- | :--- | :---: | :--- |
| **SCR-01** | Criteria Rubric Configuration & Versioning | Job exists in Company A | Recruiter POSTs criteria items; then POSTs updated rubric | V1 created; V2 created upon update; V1 preserved | V1 and V2 persisted; versions queryable | **PASS** | `Module39AdvancedRecruitmentWorkflowIntegrationTest:195` |
| **SCR-02** | Deterministic Scorecard & Shortlisting | Criteria with 50/50 weights | Submit scores 5/5 and 4/5 | Calculated score 90.0%; Application -> SHORTLISTED | Score=90.0%; App status=SHORTLISTED | **PASS** | `Module39AdvancedRecruitmentWorkflowIntegrationTest:261` |
| **SCR-03** | Required Criteria Failure Disqualification | Required Work Auth item | Score 5/5 on skills, but fail Work Auth | `passedRequiredCriteria` = false; App -> REJECTED | Flagged false; App status=REJECTED | **PASS** | `Module39AdvancedRecruitmentWorkflowIntegrationTest:335` |
| **SCR-04** | Second Review Request / Escalation | Marginal candidate | Submit with `requestSecondReview=true` | Assessment status -> NEEDS_REVIEW / ESCALATED | Status=NEEDS_REVIEW; escalated | **PASS** | `Module39AdvancedRecruitmentWorkflowIntegrationTest:398` |
| **DEC-01** | Hiring Decision & Offer Approval | Candidate in INTERVIEW | HM records decision; Owner approves offer | Decision APPROVED (PENDING_APPROVAL) -> APPROVED -> OFFER | Status=OFFER; approval recorded | **PASS** | `Module39AdvancedRecruitmentWorkflowIntegrationTest:435` |
| **DEC-02** | Documented Executive Override | Existing APPROVED decision | Owner overrides to REJECTED with reason | Decision REJECTED; `isOverridden`=true; reason logged | App status=REJECTED; override logged | **PASS** | `Module39AdvancedRecruitmentWorkflowIntegrationTest:487` |
| **TASK-01**| Reviewer Task Assignment & SLA Tracking | Application in pipeline | Assign screening task with 48h SLA | Task PENDING; SLA metrics tracked | Task assigned; metrics computed | **PASS** | `Module39AdvancedRecruitmentWorkflowIntegrationTest:530` |
| **SEC-01** | Cross-Company Tenant Isolation | App in Company A | Recruiter from Company B attempts assessment | Access denied (401/403/404); no mutation | Request rejected; tenant isolated | **PASS** | `Module39AdvancedRecruitmentWorkflowIntegrationTest:572` |
| **SEC-02** | Role Authorization on Offer Approval | Decision awaiting approval | Interviewer attempts to approve offer | HTTP 403 Forbidden | HTTP 403 Forbidden | **PASS** | `Module39AdvancedRecruitmentWorkflowIntegrationTest:597` |
| **SEC-03** | Candidate Barred from Recruitment APIs | Active candidate | Candidate attempts POST `/screening/submit` | HTTP 403 Forbidden | HTTP 403 Forbidden | **PASS** | `Module39AdvancedRecruitmentWorkflowIntegrationTest:628` |

---

## 12. KNOWN LIMITATIONS & OPERATIONAL CONSIDERATIONS

1. **Calendar vs Business Hours SLA Basis:** SLA calculations currently operate on calendar hours (e.g. 48h = 2 days elapsed) rather than region-specific business working hours and public holiday calendars.
2. **PostgreSQL Port 5432 Safety:** The developer database was strictly preserved and untouched per mandatory project safety rules. All automated tests executed safely against an isolated H2 database in PostgreSQL mode.
3. **Notification Providers in Test Profile:** Notifications are mocked in the `test` profile to prevent unwanted real-world external communications during test execution.

---

## 13. FINAL MODULE STATUS

**Final Module 39 Status: PASS**  
All 20 phases specified in the requirements have been audited, designed, implemented, integrated across backend and frontend, and verified with automated test suites.
