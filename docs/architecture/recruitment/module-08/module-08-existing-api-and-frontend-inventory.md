# HirrApp Module 08 — Existing API & Frontend Integration Inventory

**Document Reference:** `docs/architecture/recruitment/module-08/module-08-existing-api-and-frontend-inventory.md`  
**Module ID:** Module 08  
**Module Name:** Recruitment API Contracts, Event Schemas & Frontend Integration Architecture  
**Status:** COMPLETE / VERIFIED  
**Date:** October 2026  
**Auditor:** Principal API Architect & Systems Integration Lead  

---

## 1. Executive Summary & Audit Methodology

This inventory provides an exhaustive, evidence-based catalog of all existing recruitment-related backend REST APIs, frontend integration clients, error representations, and verified interface discrepancies in the HirrApp repository.

Every statement in this document is classified under three rigorous statuses:
- `VERIFIED`: Directly inspected in the repository codebase with exact file paths and source lines.
- `NOT FOUND`: Verified as missing or unimplemented in the repository.
- `TARGET CONTRACT`: The specified design required to achieve enterprise-grade reliability and architectural readiness.

---

## 2. Backend Controller & Endpoint Inventory

### 2.1 Job Application Endpoints (`JobApplicationController.java`)
**Source File:** `src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java`  
**Base Path:** `/api/applications`  
**Security Context:** `UserPrincipal` via Spring Security JWT; authenticated user.

| HTTP Method | Route | Handler Method & Line | Request DTO | Response DTO | Audit Status | Observations & Issues |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/applications` | `createApplication` (Line 43) | `JobApplicationCreateRequest` | `ApiResponse<JobApplicationResponse>` | `VERIFIED` | Uses `idempotencyService`. Wraps in standard `ApiResponse`. |
| `POST` | `/jobs/{jobId}/apply`, `/v1/jobs/{jobId}/apply`, `/jobs/{jobId}/applications`, `/v1/jobs/{jobId}/applications` | `applyForJob` (Line 53) | `JobApplicationCreateRequest` | `ApiResponse<JobApplicationResponse>` | `VERIFIED` | Aliased across four URL patterns. Accepts `Idempotency-Key` header. |
| `POST` | `/api/applications/{id}/withdraw` | `withdrawApplication` (Line 105) | None (URL path ID) | `ApiResponse<JobApplicationResponse>` | `VERIFIED` | Candidate-initiated withdrawal. Does not accept withdrawal reason payload. |
| `GET` | `/api/applications`, `/api/applications/me` | `getMyApplications` (Line 114) | Query: `page`, `size`, `sort` | `ApiResponse<PageResponse<JobApplicationResponse>>` | `VERIFIED` | Candidate application listing. Paginated. |
| `GET` | `/api/applications/{id}` | `getMyApplicationById` (Line 128) | URL path ID | `ApiResponse<JobApplicationResponse>` | `VERIFIED` | Candidate self-application lookup. |
| `POST` | `/api/applications/{id}/notes` | `addNote` (Line 154) | `Map<String, String>` | `ApiResponse<ApplicationFullDetailsResponse>` | `VERIFIED` | Recruiter/admin note creation. |
| `PUT` | `/api/applications/{id}` | `updateMyApplication` (Line 168) | `JobApplicationUpdateRequest` | `ApiResponse<JobApplicationResponse>` | `VERIFIED` | Candidate profile update on active application. |
| `DELETE` | `/api/applications/{id}` | `deleteMyApplication` (Line 177) | URL path ID | `ResponseEntity<Void>` | `VERIFIED` | Hard delete endpoint. Violates audit retention rules (REC-001/002). Must be deprecated in favor of soft archive. |

---

### 2.2 Pipeline & Kanban Endpoints (`ApplicationPipelineController.java` & `RecruitmentPipelineController.java`)
**Source Files:**
- `src/main/java/com/hyrrapp/modules/application/controller/ApplicationPipelineController.java` (`/api/applications`)
- `src/main/java/com/hyrrapp/modules/application/controller/RecruitmentPipelineController.java` (`/api/recruiter/pipeline`, `/api/v1/recruiter/pipeline`)

| HTTP Method | Route | Handler Method & Line | Request DTO | Response DTO | Audit Status | Observations & Issues |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `PATCH` | `/api/applications/{id}/status` | `updateStatus` (Line 34) | `StatusUpdateRequest` | `ApiResponse<JobApplicationResponse>` | `VERIFIED` | Legacy status updater. Lacks optimistic concurrency checking. |
| `PATCH` | `/api/applications/{id}/stage`, `/{id}/phase` | `updateStage` (Line 43) | `StageUpdateRequest` | `ApiResponse<JobApplicationResponse>` | `VERIFIED` | Generic stage updater. |
| `POST` | `/api/applications/{id}/assign` | `assignRecruiter` (Line 57) | `AssignRecruiterRequest` | `ApiResponse<JobApplicationResponse>` | `VERIFIED` | Assigns application to recruiter. |
| `POST` | `/api/applications/{id}/reopen` | `reopenApplication` (Line 71) | None | `ApiResponse<JobApplicationResponse>` | `VERIFIED` | Transitions terminal application back to ACTIVE. |
| `GET` | `/api/applications/{id}/history` | `getStatusHistory` (Line 79) | URL path ID | `ApiResponse<List<ApplicationStatusHistoryResponse>>` | `VERIFIED` | Audit log of stage and status transitions. |
| `GET` | `/api/applications/pipeline` | `getPipeline` (Line 91) | Query: `jobId` | `ApiResponse<ApplicationPipelineResponse>` | `VERIFIED` | Aggregated stage counts for pipeline. |
| `GET` | `/api/recruiter/pipeline/board` | `getPipelineBoard` (Line 29) | Query: `jobId`, `search` | `ApiResponse<PipelineBoardResponse>` | `VERIFIED` | Primary Kanban board feed consumed by recruiter UI. |
| `POST` | `/api/recruiter/pipeline/move` | `moveStage` (Line 61) | `MoveStageRequest` | `ApiResponse<JobApplicationResponse>` | `VERIFIED` | Supports `expectedVersion` for optimistic locking. |
| `POST` | `/api/recruiter/pipeline/applications/{id}/assign` | `assignRecruiter` (Line 71) | `AssignRecruiterRequest` | `ApiResponse<JobApplicationResponse>` | `VERIFIED` | Recruiter-namespaced assign endpoint. |
| `POST` | `/api/recruiter/pipeline/applications/{id}/evaluations` | `addEvaluation` (Line 91) | `CandidateEvaluationRequest` | `ApiResponse<CandidateEvaluationResponse>` | `VERIFIED` | Recruiter-level evaluation entry. |

---

### 2.3 Interview & Scheduling Endpoints (`InterviewController.java` & `InterviewerController.java`)
**Source Files:**
- `src/main/java/com/hyrrapp/modules/interview/controller/InterviewController.java` (`/api/interviews`)
- `src/main/java/com/hyrrapp/modules/interviewer/controller/InterviewerController.java` (`/api/interviewer`)

| HTTP Method | Route | Handler Method & Line | Request DTO | Response DTO | Audit Status | Observations & Issues |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/interviews` | `searchInterviews` (Line 40) | Query: `page`, `size`, `status` | `ApiResponse<PageResponse<InterviewResponse>>` | `VERIFIED` | Recruiter filter bug: queries `application.user.id == recruiter.getId()`. |
| `GET` | `/api/interviews/summary` | `getInterviewSummaryMetrics` (Line 48) | Query params | `ApiResponse<InterviewSummaryResponse>` | `VERIFIED` | Metric counts for upcoming, completed, and cancelled rounds. |
| `POST` | `/api/interviews` | `scheduleInterview` (Line 69) | `InterviewCreateRequest` | `ApiResponse<InterviewResponse>` | `VERIFIED` | Schedules an interview round. |
| `POST` | `/api/interviews/{id}/reschedule` | `rescheduleInterview` (Line 115) | `InterviewRescheduleRequest` | `ApiResponse<InterviewResponse>` | `VERIFIED` | Reschedules an existing round. |
| `POST` | `/api/interviews/{id}/cancel` | `cancelInterview` (Line 124) | `InterviewCancelRequest` | `ApiResponse<InterviewResponse>` | `VERIFIED` | Cancels interview round with reason. |
| `POST` | `/api/interviews/{id}/evaluations` | `submitEvaluation` (Line 156) | `InterviewEvaluationRequest` | `ApiResponse<InterviewEvaluationResponse>` | `VERIFIED` | Scorecard submission endpoint. |
| `GET` | `/api/interviewer/interviews` | `getMyInterviews` (Line 38) | Query: `page`, `size`, `filter` | `ApiResponse<PageResponse<InterviewResponse>>` | `VERIFIED` | Interviewer workspace round list. |
| `GET` | `/api/interviewer/evaluations/{interviewId}/draft` | `getDraftEvaluation` (Line 84) | URL path ID | `ApiResponse<EvaluationDraftDto>` | `VERIFIED` | Draft auto-save retrieval. |

---

### 2.4 Hiring Collaboration & Decision Endpoints (`HiringManagerController.java` & `HiringCollaborationController.java`)
**Source Files:**
- `src/main/java/com/hyrrapp/modules/hiringmanager/controller/HiringManagerController.java` (`/api/hiring-manager`)
- `src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java` (`/api/recruitment/decisions`, `/api/v1/recruitment/decisions`)

| HTTP Method | Route | Handler Method & Line | Request DTO | Response DTO | Audit Status | Observations & Issues |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/hiring-manager/applications` | `getApplicationsForReview` (Line 354) | Query: `page`, `size`, `status` | `ApiResponse<PageResponse<JobApplicationResponse>>` | `VERIFIED` | Hiring manager application review list. |
| `PUT` | `/api/hiring-manager/applications/{id}/decision` | `makeHiringDecision` (Line 382) | `HiringDecisionRequest` | `ApiResponse<JobApplicationResponse>` | `VERIFIED` | CRITICAL DEFECT: Mutates `application.setStatus()` directly; bypasses state machine and outbox. |
| `POST` | `/api/recruitment/decisions` | `recordDecision` (Line 78) | `HiringDecisionRequest` | `ApiResponse<HiringDecisionDto>` | `VERIFIED` | Canonical decision entity recording. |
| `POST` | `/api/recruitment/decisions/{id}/approve` | `approveDecision` (Line 90) | `HiringApprovalRequest` | `ApiResponse<HiringDecisionDto>` | `VERIFIED` | Two-person approval step for hiring decision. |
| `POST` | `/api/recruitment/decisions/{id}/override` | `overrideDecision` (Line 104) | `HiringDecisionOverrideRequest` | `ApiResponse<HiringDecisionDto>` | `VERIFIED` | Executive/super-admin override. |

---

### 2.5 Screening & Task Endpoints (`ScreeningWorkflowController.java` & `RecruitmentTaskController.java`)
**Source Files:**
- `src/main/java/com/hyrrapp/modules/recruitment/controller/ScreeningWorkflowController.java` (`/api/recruitment/screening`)
- `src/main/java/com/hyrrapp/modules/recruitment/controller/RecruitmentTaskController.java` (`/api/recruitment/tasks`)

| HTTP Method | Route | Handler Method & Line | Request DTO | Response DTO | Audit Status | Observations & Issues |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/recruitment/screening/jobs/{jobId}/criteria` | `configureCriteria` (Line 80) | `ScreeningCriteriaDto` | `ApiResponse<ScreeningCriteriaDto>` | `VERIFIED` | Saves job screening rubrics. |
| `GET` | `/api/recruitment/screening/queue` | `getScreeningQueue` (Line 138) | Query: `page`, `size` | `ApiResponse<PageResponse<ScreeningAssessmentDto>>` | `VERIFIED` | Screening assessment queue. |
| `POST` | `/api/recruitment/tasks/assign` | `assignTask` (Line 77) | `RecruitmentTaskAssignmentDto` | `ApiResponse<RecruitmentTaskAssignmentDto>` | `VERIFIED` | Action item dispatch for recruiters/interviewers. |
| `PATCH` | `/api/recruitment/tasks/{id}/status` | `updateTaskStatus` (Line 89) | Status param | `ApiResponse<RecruitmentTaskAssignmentDto>` | `VERIFIED` | Task completion tracking. |

---

### 2.6 Missing Subsystem Controllers (`NOT FOUND`)
The following critical recruitment domains have zero backend controller implementation:
1. **Job Offers Subsystem:** `/api/offers` or `/api/v1/offers` — `NOT FOUND`.
2. **Pre-Hire Verification Subsystem:** `/api/prehire` or `/api/v1/prehire` — `NOT FOUND`.
3. **Dedicated Candidate Recruitment Portal:** `/api/v1/candidate/applications` — `NOT FOUND` (candidates currently query general `/api/applications` with mixed internal fields).

---

## 3. Frontend Integration Inventory & Client Analysis

### 3.1 Recruiter Workspace (`src/main/resources/static/app/recruiter/`)
- **Pipeline Kanban (`pipeline/pipeline.api.js`):**
  - Calls: `GET /api/recruiter/pipeline/board`, `POST /api/recruiter/pipeline/move`, `POST /api/recruiter/pipeline/applications/{id}/assign`.
  - Concurrency handling: Extracts and passes `expectedVersion` in `moveCandidateStage`.
- **Screening Queue (`screening/screening.api.js`):**
  - Calls: `GET /api/recruitment/screening/queue`.
  - Silent Fallback: Catches network errors and returns a hardcoded array of mock candidates (Rahul Kumar, Sneha Reddy). Hides backend outages from users.
- **Offers Management (`offers/offers.api.js`):**
  - Calls: `GET /api/recruiter/offers`.
  - Missing Backend: Because `/api/recruiter/offers` returns 404, the frontend catch block returns 3 static mocked offers (`off-101`, `off-102`, `off-103`).

### 3.2 Interviewer Workspace (`src/main/resources/static/app/interviewer/`)
- **Interviews List (`interviews/interviews.api.js`):**
  - Calls: `GET /api/interviewer/interviews?filter=...`.
  - Returns paginated card views of scheduled technical and behavioral rounds.
- **Evaluation Form (`evaluation-form/evaluation-form.api.js`):**
  - Calls: `GET /api/interviewer/interviews/{id}`, `GET /api/interviewer/evaluations/{id}/draft`, `POST /api/interviews/{id}/evaluations`.
  - Supports local draft recovery before final submission.

### 3.3 Hiring Manager Workspace (`src/main/resources/static/app/hiring-manager/`)
- **Applications Review (`api.js`):**
  - Calls: `GET /api/hiring-manager/applications`.
  - Calls: `PUT /api/hiring-manager/applications/{id}/decision`.
  - Discrepancy: Calls the flawed endpoint that mutates application state directly without outbox events.

### 3.4 Candidate Portal (`src/main/resources/static/app/user/`)
- **Application Tracking (`my-applications.js`):**
  - Calls: `GET /api/applications/me`, `POST /api/applications/{id}/withdraw`.
  - Leaks internal pipeline stages (e.g., reveals internal reviewer notes and detailed rejection categories) because `JobApplicationResponse` lacks candidate-sanitized projection.

---

## 4. Contract Mismatches & Technical Debt Summary

1. **URL Inconsistency & Lack of Strict Versioning:**
   - Some endpoints use `/api/recruiter/...`, others `/api/applications/...`, others `/api/recruitment/...`.
   - Inconsistent `/v1/` prefix support across controllers.
2. **Silent Failure & Mock Fallbacks:**
   - Frontend `offers.api.js` and `screening.api.js` mask 404 and 500 errors by returning static mock objects, leading to false impressions of feature completeness.
3. **Optimistic Locking Gaps:**
   - While `RecruitmentPipelineController.moveStage` accepts `expectedVersion`, legacy `ApplicationPipelineController.updateStatus` does not, leaving the system vulnerable to lost updates during simultaneous recruiter edits.
4. **Candidate Data Leakage (Over-fetching):**
   - Candidate endpoints return internal recruiter metadata, interviewer notes, and raw review scores due to shared DTO usage.
5. **State Machine Bypasses:**
   - `HiringManagerController.makeHiringDecision` updates database status directly rather than delegating to `ApplicationStateEngineService`.

---

**Next Artifact:** `module-08-canonical-recruitment-api-catalog.md`

