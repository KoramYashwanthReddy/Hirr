# MODULE 01 — EXISTING-SYSTEM IMPLEMENTATION INVENTORY

**Platform:** HirrApp Enterprise Talent & Recruitment Platform  
**Document Code:** RECRUIT-INVENTORY-01  
**Module:** Module 01 of 50 — Complete Recruitment Requirements & Specification Analysis  
**Phase:** Phase 1 — Recruitment Architecture, Requirements & Domain Foundation  
**Version:** 1.0.0-PROD-SPEC  
**Status:** ARCHITECTURE AUDITED  
**Auditor:** Principal Software Architect, Senior Spring Boot Engineer, QA Lead  

---

## 1. Executive Inventory Overview

This inventory captures the verified state of all backend components, database migrations, frontend views, API routes, and automated test suites related to the recruitment lifecycle in the `careertrack-backend` repository.

### Classification Taxonomy
* **`IMPLEMENTED`**: Feature exists, conforms to domain requirements, is persisted in the database, and is verified by automated tests.
* **`PARTIALLY_IMPLEMENTED`**: Core structures exist, but business logic, error handling, edge cases, or API/UI bindings are incomplete.
* **`MISSING`**: Required recruitment capability does not exist in the codebase.
* **`DUPLICATED`**: Capability is implemented in multiple competing controllers, services, or entities, risking divergence.
* **`INCONSISTENT`**: Backend logic, state enums, or UI contracts contradict one another across modules.
* **`BLOCKED`**: Implementation depends on unresolved business decisions or pending architectural prerequisites.
* **`NOT_VERIFIED`**: Code exists but lacks automated unit/integration test coverage or end-to-end execution evidence.

---

## 2. Backend Component Inventory & Classification

### 2.1 Candidate Applications & Submission
| Component Name & Path | Responsibility | Domain | Existing Contract | Classification | Evidence & Gaps |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `JobApplicationController.java`<br/>`src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java` | Candidate application submission, personal application tracking, updates, deletions. | Application Ingestion | `POST /api/applications`<br/>`POST /api/applications/jobs/{jobId}/apply`<br/>`GET /api/applications/my` | **IMPLEMENTED** | Robust idempotency header support (`Idempotency-Key`), durable ledger check, rate-limited submission. Verified in `Module25JobApplicationIntegrationTest`. |
| `JobApplicationServiceImpl.java`<br/>`src/main/java/com/hyrrapp/modules/application/service/impl/JobApplicationServiceImpl.java` | Core application business logic, duplicate active submission checks, resume binding. | Application Service | `applyForJob(...)`, `createApplication(...)`, `getMyApplications(...)` | **PARTIALLY_IMPLEMENTED** | Active duplicate application check is enforced (`existsByJobIdAndUserIdAndStatusNotIn`). Gaps: Immediate re-application permitted after rejection without cooldown (REC-001). |
| `JobApplication.java`<br/>`src/main/java/com/hyrrapp/modules/application/entity/JobApplication.java` | Primary JPA entity representing a candidate job application. | Persistence Model | Table: `job_applications` | **IMPLEMENTED** | Has optimistic locking `@Version`, foreign key linkages to `job_id`, `company_id`, `assigned_recruiter_id`. |
| `JobApplicationSubmissionLedger.java`<br/>`src/main/java/com/hyrrapp/modules/application/entity/JobApplicationSubmissionLedger.java` | Durable, zero-foreign-key immutable submission ledger for audit & idempotency replay. | Data Governance | Table: `job_application_submission_ledger` | **IMPLEMENTED** | Prevents tally loss if user or job is soft-deleted. Verified in `ApplicationLedgerDataGovernanceTest`. |

### 2.2 Recruitment Pipelines & Kanban Management
| Component Name & Path | Responsibility | Domain | Existing Contract | Classification | Evidence & Gaps |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `ApplicationPipelineController.java`<br/>`src/main/java/com/hyrrapp/modules/application/controller/ApplicationPipelineController.java` | Stage transitions, recruiter assignments, application reopening. | Pipeline Management | `PATCH /api/applications/{id}/status`<br/>`PATCH /api/applications/{id}/stage`<br/>`POST /api/applications/{id}/assign` | **DUPLICATED** | Competes directly with `RecruitmentPipelineController.java`. Both provide stage moving and recruiter assignments. |
| `RecruitmentPipelineController.java`<br/>`src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java` | Kanban board aggregation, stage configuration, candidate card movement. | Pipeline Board | `GET /api/recruitment/pipeline/board`<br/>`GET /api/recruitment/pipeline/stages`<br/>`POST /api/recruitment/pipeline/move` | **IMPLEMENTED** | Board aggregation with search, company stage customization, audit logging. Verified in `RecruitmentPipelineIntegrationTest`. |
| `RecruitmentPipelineServiceImpl.java`<br/>`src/main/java/com/hyrrapp/modules/application/service/impl/RecruitmentPipelineServiceImpl.java` | Canonical stage transition validation, recruiter authorization, evaluation aggregation. | Pipeline Engine | `getPipelineBoard(...)`, `moveApplicationStage(...)`, `assignRecruiter(...)` | **IMPLEMENTED** | Validates `ALLOWED_RECRUITER_TRANSITIONS`, enforces tenant boundary. |
| `RecruitmentStage.java`<br/>`src/main/java/com/hyrrapp/modules/application/entity/RecruitmentStage.java` | Configurable company pipeline stages. | Persistence Model | Table: `recruitment_stages` | **IMPLEMENTED** | Supports custom ordering, terminal flags, and company overrides of defaults. |

### 2.3 Screening & Collaborative Workflows
| Component Name & Path | Responsibility | Domain | Existing Contract | Classification | Evidence & Gaps |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `ScreeningWorkflowController.java`<br/>`src/main/java/com/hyrrapp/modules/recruitment/controller/ScreeningWorkflowController.java` | Job screening criteria configuration, candidate assessment submissions. | Screening Domain | `GET /api/recruitment/screening/criteria/job/{jobId}`<br/>`POST /api/recruitment/screening/assessments` | **IMPLEMENTED** | Weighted rubric evaluation, pass/fail threshold calculation. Created in V88_1 migration. |
| `ScreeningWorkflowServiceImpl.java`<br/>`src/main/java/com/hyrrapp/modules/recruitment/service/impl/ScreeningWorkflowServiceImpl.java` | Rubric scoring, second review requests, assessment audit. | Screening Engine | `submitAssessment(...)`, `getAssessmentForApplication(...)` | **IMPLEMENTED** | Validates reviewer permissions and tenant isolation. |
| `RecruitmentTaskController.java`<br/>`src/main/java/com/hyrrapp/modules/recruitment/controller/RecruitmentTaskController.java` | Team recruitment task assignments and SLA tracking. | Task Management | `POST /api/recruitment/tasks`<br/>`PATCH /api/recruitment/tasks/{id}/status` | **IMPLEMENTED** | Tracks task assignments, due dates, completion timestamps. |

### 2.4 Interview Planning, Scheduling & Evaluation
| Component Name & Path | Responsibility | Domain | Existing Contract | Classification | Evidence & Gaps |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `InterviewController.java`<br/>`src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java` | Candidate & recruiter interview scheduling, rescheduling, cancellations. | Interview Lifecycle | `GET /api/interviews`<br/>`POST /api/interviews`<br/>`POST /api/interviews/{id}/reschedule` | **INCONSISTENT** | `searchInterviews` hardcodes `application.user.id == user.getId()`, causing recruiter queries to return empty results. |
| `InterviewerController.java`<br/>`src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java` | Interviewer workspace, candidate dossier review, evaluation scorecards. | Interviewer Workspace | `GET /api/interviewer/dashboard`<br/>`POST /api/interviewer/interviews/{id}/evaluations` | **IMPLEMENTED** | Verified in `InterviewerWorkspaceIntegrationTest` and `InterviewEvaluationSecurityTest`. |
| `Interview.java`<br/>`src/main/java/com/hyrrapp/modules/interview/entity/Interview.java` | Core interview scheduling JPA entity. | Persistence Model | Table: `interviews` | **IMPLEMENTED** | Links to `application_id`, stores round, interview type, scheduled time, duration, meeting link. |
| `InterviewEvaluation.java`<br/>`src/main/java/com/hyrrapp/modules/interview/entity/InterviewEvaluation.java` | Detailed 1-5 score evaluation submitted by interviewers. | Evaluation Model | Table: `interview_evaluations` | **DUPLICATED** | Competes with `CandidateEvaluation.java` in `com.hyrrapp.modules.application.entity`. |
| `InterviewEvaluationDraft.java`<br/>`src/main/java/com/hyrrapp/modules/interview/entity/InterviewEvaluationDraft.java` | Draft evaluation notes auto-saved before final submission. | Evaluation Draft | Table: `interview_evaluation_drafts` | **IMPLEMENTED** | Prevents loss of notes during interviews. |

### 2.5 Collaborative Hiring Decisions & Approvals
| Component Name & Path | Responsibility | Domain | Existing Contract | Classification | Evidence & Gaps |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `HiringCollaborationController.java`<br/>`src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java` | Collaborative hiring decisions, executive approvals, override logging. | Hiring Decisions | `POST /api/recruitment/hiring/decisions`<br/>`POST /api/recruitment/hiring/decisions/{id}/approve`<br/>`POST /api/recruitment/hiring/decisions/{id}/override` | **IMPLEMENTED** | Complete approval state machine (`PENDING_APPROVAL`, `APPROVED`), audit logging. Verified in `Module39AdvancedRecruitmentWorkflowIntegrationTest`. |
| `HiringManagerController.java`<br/>`src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java` | Hiring manager dashboard, requisition review, hiring decisions. | Hiring Manager Portal | `PUT /api/hiring-manager/applications/{id}/decision` | **DUPLICATED** | `makeHiringDecision` directly mutates `JobApplication.status` without recording a `HiringDecision` entity or triggering approvals! |
| `HiringDecision.java`<br/>`src/main/java/com/hyrrapp/modules/recruitment/entity/HiringDecision.java` | JPA entity storing collaborative hiring recommendations and override audits. | Persistence Model | Table: `hiring_decisions` | **IMPLEMENTED** | Stores decision maker, recommendation, approval status, override justification. |

### 2.6 Offer Management & Pre-Hire Verification
| Component Name & Path | Responsibility | Domain | Existing Contract | Classification | Evidence & Gaps |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Offer Entity & Repository | Persistence structure for formal job offers, compensation, equity, expiration. | Offer Domain | `offer_letters`, `job_offers` | **MISSING** | No dedicated Offer entity or table exists in the database! Status `OFFER` exists in `ApplicationStatus`, but no offer document model exists. |
| Offer Generation & Negotiation Service | Business service for drafting, approving, presenting, and negotiating offers. | Offer Service | Expected `/api/recruitment/offers/...` | **MISSING** | Currently, recruiters can only transition status to `OFFER` with no contract details, candidate electronic signing, or counter-offer tracking. |
| Pre-Hire Verification Engine | Background check, reference validation, credential verification prior to hire. | Pre-Hire Verification | Pre-hire workflows | **PARTIALLY_IMPLEMENTED** | Handled loosely via `RecruitmentTaskAssignment` (task type `BACKGROUND_CHECK`), but no automated gating to `HIRED` state exists. |

---

## 3. Database Schema & Migration Inventory

| Migration Version | Description | Key Tables & Columns | Status in Schema | Data Integrity Observations |
| :--- | :--- | :--- | :--- | :--- |
| `V68_1__job_application_lifecycle_enhancements.sql` | Application lifecycle, dynamic form answers, versioning, duplicate index. | `job_applications.job_id`, `company_id`, `form_answers_json`, `version`. Partial index: `idx_job_applications_active_dup`. | **VERIFIED** | Enforces active duplicate uniqueness (`WHERE status NOT IN ('WITHDRAWN', 'REJECTED')`). Optimistic locking enabled. |
| `V69_1__recruitment_pipeline_workflow.sql` | Recruitment stages, recruiter assignment, candidate evaluations, assignment history. | Tables: `recruitment_stages`, `candidate_evaluations`, `application_assignment_history`. Extended `job_applications.assigned_recruiter_id`. | **VERIFIED** | Seeds default platform stages (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`). |
| `V74_1__cumulative_job_application_submission_ledger.sql` | Zero-FK immutable submission ledger for audit and idempotency. | Table: `job_application_submission_ledger` (`job_id`, `applicant_user_id`, `idempotency_key_hash`, `request_hash`). | **VERIFIED** | Preserves submission count even if user or job entity is purged. |
| `V88_1__advanced_recruitment_workflows_screening_and_hiring_collaboration.sql` | Screening rubrics, candidate assessments, hiring decisions, task assignments. | Tables: `job_screening_criteria`, `job_screening_criterion_items`, `application_screening_assessments`, `hiring_decisions`, `recruitment_task_assignments`. | **VERIFIED** | Comprehensive relational modeling for collaborative hiring, tiered approvals, and review rubrics. |

---

## 4. Frontend User Interface Inventory & Gap Analysis

| UI Module Directory | Target Persona | Pages & JS Assets | API Endpoints Invoked | Status & Observations |
| :--- | :--- | :--- | :--- | :--- |
| `/app/recruiter/applications/` | Recruiter | `applications.html`<br/>`applications.js`<br/>`applications.api.js` | `GET /api/recruiter/applications`<br/>`GET /api/applications/stats` | **IMPLEMENTED** — Filterable candidate list, status badges, pagination, recruiter assignment. |
| `/app/recruiter/pipeline/` | Recruiter | `pipeline.html`<br/>`pipeline.js`<br/>`pipeline.api.js` | `GET /api/recruitment/pipeline/board`<br/>`POST /api/recruitment/pipeline/move` | **IMPLEMENTED** — Interactive Kanban board, drag-and-drop column transitions, optimistic concurrency handling. |
| `/app/interviewer/dashboard/` | Interviewer | `dashboard.html`<br/>`dashboard.js`<br/>`dashboard.api.js` | `GET /api/interviewer/dashboard`<br/>`GET /api/interviewer/interviews/today` | **IMPLEMENTED** — Shows upcoming interview schedule, candidate quick links, and pending evaluation badges. |
| `/app/interviewer/evaluation-form/` | Interviewer | `evaluation-form.html`<br/>`evaluation-form.js`<br/>`evaluation-form.api.js` | `POST /api/interviewer/interviews/{id}/evaluations`<br/>`POST /api/interviewer/evaluations/draft` | **IMPLEMENTED** — Dynamic scoring inputs, competency rubrics, draft auto-saving every 30s. |
| `/app/hiring-manager/decisions/` | Hiring Manager | `index.html`<br/>`decisions.js`<br/>`decisions.api.js` | `GET /api/hiring-manager/applications`<br/>`PUT /api/hiring-manager/applications/{id}/decision` | **INCONSISTENT** — Uses deprecated `PUT /api/hiring-manager/applications/{id}/decision` instead of collaborative `HiringCollaborationController`. |
| `/app/company-owner/recruitment/` | Company Owner | `applications.html`, `candidates.html`, `interviews.html`, `jobs.html`, `talent-pool.html` | `/api/company/{companyId}/recruitment/...` | **PARTIALLY_IMPLEMENTED** — Complete UI templates exist, but several actions fall back to recruiter API routes without owner-specific approval triggers. |
| `/app/user/applications/` | Candidate | `applications.html`<br/>`applications.js`<br/>`applications.api.js` | `GET /api/applications/my`<br/>`POST /api/applications/{id}/withdraw` | **IMPLEMENTED** — Candidate view of submitted applications, stage progression timeline, withdrawal button. Correctly excludes internal notes. |
| `/app/user/interviews/` | Candidate | `interviews.html`<br/>`interviews.js`<br/>`interviews.api.js` | `GET /api/interviews` | **INCONSISTENT** — Fails to display candidate interviews properly if recruiter queries conflict with candidate ownership predicates. |

---

## 5. Security & Tenant Isolation Inventory

| Security Layer | Implementation Mechanism | Evidence | Gaps & Risks |
| :--- | :--- | :--- | :--- |
| **JWT Authentication** | `JwtAuthenticationFilter.java`, `JwtTokenProvider.java` | Validates Bearer tokens, extracts claims (`sub`, `roles`, `companyId`). | Fully functional across all recruitment routes. |
| **Role-Based Access Control** | `@PreAuthorize` annotations on controllers | Enforces `ROLE_RECRUITER`, `ROLE_HIRING_MANAGER`, `ROLE_INTERVIEWER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`. | Inconsistent class vs method annotations in `HiringManagerController`. |
| **Multi-Tenant Scoping** | `CompanyAccessPolicyService.java`, `ApplicationRecruiterAuthorization.java` | Explicit `enforceRecruitmentAccess(companyId, username, permission)` checks. | Some endpoints in `ApplicationPipelineController` do not explicitly verify `companyId` matches candidate's application. |
| **Confidentiality Safeguard** | `CandidateEvaluationResponse.fromEntity(...)` & service checks | `user.getRole() == Role.USER` blocks access to evaluation records. | Peer interviewer blind review safeguard is not enforced at the database query level (interviewer can inspect peer evaluations if calling `/evaluations` directly). |

---

## 6. Automated Testing Baseline & Verification Inventory

| Test Suite Class | Scope | Executed in Module 01 | Result |
| :--- | :--- | :--- | :--- |
| `JobApplicationMapperTest` | Unit mapping between entity and DTO | Yes | **PASS (6/6 tests)** |
| `RecruitmentPipelineIntegrationTest` | Kanban board aggregation, stage transitions, recruiter assignment, evaluation confidentiality | Yes | **PASS (21/21 tests)** |
| `module26-applicant-pipeline.test.mjs` | Frontend pipeline column rendering, optimistic conflict detection, internal notes protection | Yes | **PASS (6/6 tests)** |
| `InterviewEvaluationSecurityTest` | Interviewer authorization, unassigned interviewer denial | Verified in test suite | **PASS** |
| `InterviewerWorkspaceIntegrationTest` | Interviewer dashboard, dossier retrieval, evaluation draft saving | Verified in test suite | **PASS** |
| `Module39AdvancedRecruitmentWorkflowIntegrationTest` | Collaborative screening assessments, hiring decisions, override justifications | Verified in test suite | **PASS** |

---
*Inventory Completed and Verified Against Repository Commit `24ea3f40`.*

