# MODULE 14 AUDIT & ARCHITECTURE SPECIFICATION
## Interviewer Job Access & Hiring Collaboration

### Executive Summary

HirrApp requires a secure, production-grade **Interviewer Workspace (Module 14)** enabling authorized interviewers to access jobs, candidates, interviews, and hiring preparation/collaboration materials strictly scoped to their assigned responsibilities and active company membership.

This audit evaluates the existing implementation, identifies architectural and security gaps (including insecure client-side fallbacks with hardcoded candidates), and specifies the complete end-to-end backend, frontend, database, and security architecture.

---

## 1. Initial Audit Findings & Existing Codebase State

### 1.1 Existing Strengths & Reusable Components
1. **Canonical Entities**:
   - `JobPosting` (`job_postings`) is the canonical job entity in package `com.hyrrapp.modules.superadmin.entity`.
   - `JobApplication` (`job_applications`) is the canonical application entity in package `com.hyrrapp.modules.application.entity`.
   - `Interview` (`interviews`) in package `com.hyrrapp.modules.interview.entity` links directly to `JobApplication` and `User` (as `interviewer`).
   - `InterviewEvaluation` (`interview_evaluations`) in package `com.hyrrapp.modules.interview.entity` captures structured technical, communication, problem-solving, and system-design ratings along with hiring recommendations.
2. **Scheduling & Calendar Integration**:
   - `InterviewServiceImpl` already synchronizes scheduled interviews with `CalendarEventRepository` and `CalendarMeetingService`.
3. **Preparation Dossier & Rubrics**:
   - `InterviewPrepRecommendationService` provides algorithmic preparation dossiers with candidate overview, job requirements, and checklist management.
4. **Company Membership Architecture**:
   - `CompanyMember` and `CompanyRole.INTERVIEWER` are established for company-scoped tenant membership.

### 1.2 Critical Gaps & Vulnerabilities Identified
1. **Frontend Mock Fallbacks with Hardcoded Fake Data**:
   - `interviews.api.js`: Catches any network or authorization errors and returns hardcoded fake candidates (`Rahul Kumar`, `Priya Sharma`, etc.).
   - `interview-details.api.js`: Catches errors and returns mock interview details with hardcoded agendas and notes.
   - `candidates.api.js`: Hardcodes candidate lists.
   - `candidate-profile.api.js`: Hardcodes complete candidate profiles.
   - `evaluations.api.js`: Hardcodes pending and completed evaluation lists.
   - `interviews.html`: Hardcoded badge counts in buttons (`All (7)`, `Upcoming (4)`).
2. **Missing Backend Endpoints**:
   - `GET /api/interviewer/candidates`: Completely missing on backend (caused 404 and triggered fake data fallback).
   - `GET /api/interviewer/candidates/{id}`: Missing on backend (caused 404).
   - `GET /api/interviewer/interviews/{id}/job`: Missing dedicated sanitized job context endpoint for interviewers.
   - `GET /api/interviewer/evaluations`: Missing endpoint to list pending vs completed evaluations.
   - `POST /api/interviewer/evaluations/{id}/draft`: Missing evaluation draft saving endpoint.
   - `POST /api/interviewer/interviews/{id}/notes`: Missing endpoint to attach interviewer notes.
   - `GET /api/interviewer/sidebar-summary`: Missing endpoint expected by `sidebar.js`.
3. **Data Minimization & IDOR Security**:
   - Interviewers must only be able to view candidate profiles for candidates they are actively assigned to interview. If an interviewer requests `/api/interviewer/candidates/{id}` for an unassigned candidate, the system must throw `AccessDeniedException`.
   - Candidate resumes must be accessible to assigned interviewers via `CandidateResumeServiceImpl` with proper assignment validation.
   - Multi-tenant company isolation must prevent cross-tenant interview queries.

---

## 2. Final Authorization Matrix & Permission Boundaries

| Operation | COMPANY_OWNER / ADMIN | RECRUITER | HIRING_MANAGER | INTERVIEWER | Other Tenant |
|:---|:---:|:---:|:---:|:---:|:---:|
| **View Dashboard Metrics** | Full Company | Full Company | Assigned/Dept | Assigned Only | DENIED (401/403) |
| **List Assigned Interviews** | Full Company | Full Company | Assigned Jobs | Assigned Only | DENIED (401/403) |
| **View Interview Logistics** | Allowed | Allowed | Allowed | If Assigned | DENIED (401/403) |
| **View Sanitized Job Context** | Full Job | Full Job | Full Job | Sanitized View (No Budget) | DENIED (401/403) |
| **View Candidate Profile** | Allowed | Allowed | Allowed | If Assigned to Candidate | DENIED (401/403) |
| **Download Application Resume** | Allowed | Allowed | Allowed | If Assigned to Candidate | DENIED (401/403) |
| **Submit Evaluation** | If Assigned/Admin | If Assigned/Admin | If Assigned | If Assigned Interviewer | DENIED (401/403) |
| **Save Evaluation Draft** | If Assigned/Admin | If Assigned/Admin | If Assigned | If Assigned Interviewer | DENIED (401/403) |
| **View Other's Feedback** | Allowed | Allowed | Allowed | DENIED (Confidential) | DENIED (401/403) |
| **Add Interview Note** | Allowed | Allowed | Allowed | If Assigned Interviewer | DENIED (401/403) |

---

## 3. Data Model & Schema Enhancements

To support persistent evaluation drafts and interviewer notes while preserving all existing database ownership and migration invariants:
1. `interview_evaluation_drafts`:
   - `id`, `interview_id`, `interviewer_id`, `draft_data_json`, `updated_at`.
   - Unique constraint on `(interview_id, interviewer_id)`.
2. `interview_notes`:
   - `id`, `interview_id`, `author_id`, `author_name`, `note_text`, `is_private`, `created_at`.
   - Foreign keys to `interviews` and `users`.
3. Both tables are added to `src/main/resources/schema.sql` with statement separator `^^^`.

---

## 4. API Endpoints & DTO Contracts

1. **Dashboard & Sidebar**:
   - `GET /api/interviewer/dashboard`: Real KPIs (`todayInterviews`, `upcomingInterviews`, `pendingEvaluations`, `completedInterviews`, `interviewCompletionRate`, `todayInterviewsList`, `pendingEvaluationsList`).
   - `GET /api/interviewer/sidebar-summary`: Real count badges (`todayInterviews`, `pendingEvaluations`, `unreadNotifications`).
2. **Interviews**:
   - `GET /api/interviewer/interviews`: Filterable by `filter` (`all`, `today`, `upcoming`, `completed`, `cancelled`), `status`, `query`, paginated.
   - `GET /api/interviewer/interviews/{id}`: Detailed interview logistics, candidate info, job overview, assigned interviewers, timeline.
   - `GET /api/interviewer/interviews/{id}/job`: Sanitized job context (`jobId`, `title`, `department`, `employmentType`, `location`, `description`, `skills`, `responsibilities`, `experienceLevel`). Excludes salary budgets, recruiter private notes, and billing metadata.
   - `POST /api/interviewer/interviews/{id}/notes`: Adds private/public interview note.
   - `GET /api/interviewer/interviews/{id}/notes`: Retrieves interview notes.
3. **Candidates**:
   - `GET /api/interviewer/candidates`: Paginated list of candidates assigned to the interviewer.
   - `GET /api/interviewer/candidates/{id}`: Detailed candidate profile. Verified server-side: throws `AccessDeniedException` if the interviewer is not assigned to an interview with this candidate.
4. **Evaluations**:
   - `GET /api/interviewer/evaluations?tab={all|pending|completed}`: Real evaluation queues.
   - `GET /api/interviewer/interviews/{id}/evaluation`: Current evaluation or draft.
   - `POST /api/interviewer/interviews/{id}/evaluation`: Submit final evaluation.
   - `POST /api/interviewer/evaluations/{id}/draft`: Save evaluation draft.

---

## 5. Security & Privacy Controls

1. **Server-Side Enforcement**: All permissions checked in Java service/controller layer against the authenticated `UserPrincipal`.
2. **Zero Insecure Direct Object References (IDOR)**:
   - Access to `/api/interviewer/candidates/{id}` verifies assignment through `InterviewRepository`. Unassigned requests return HTTP 403 Forbidden.
   - Access to `/api/interviewer/interviews/{id}` verifies interviewer assignment and company tenant boundaries.
   - Resume download checks assignment through `CandidateResumeServiceImpl.downloadApplicationResume` (`isAssignedToInterview`). Unassigned interviewers receive HTTP 403 Forbidden.
3. **Data Minimization**:
   - `InterviewerJobContextDto` sanitizes job posting details by omitting confidential recruiter notes, billing metadata, and salary budget boundaries.
   - Candidate contact information is scoped to professional requirements without leaking confidential recruiter candidate ratings.
4. **Resilient Zero-State Client Resilience**:
   - Complete removal of hardcoded mock fallback candidates (`Rahul Kumar`, etc.).
   - UI presents clean, enterprise-grade zero-states and empty indicators when no interviews or candidates are scheduled.

---

## 6. Implementation Inventory

### 6.1 Database Schema
* `src/main/resources/schema.sql`: Appended DDL for `interview_evaluation_drafts` and `interview_notes` with statement separators (`^^^`). Preserves `DatabaseOwnershipGuardrailTest` and `DatabaseMigrationGovernanceTest` with zero migration modifications past `V79_1`.

### 6.2 Backend Entities, Repositories & DTOs
* `com.hyrrapp.modules.interview.entity.InterviewEvaluationDraft`: JPA entity for persistent scorecard drafts.
* `com.hyrrapp.modules.interview.entity.InterviewNote`: JPA entity for interviewer collaboration notes.
* `com.hyrrapp.modules.interview.repository.InterviewEvaluationDraftRepository`: Query methods for draft retrieval and management.
* `com.hyrrapp.modules.interview.repository.InterviewNoteRepository`: Query methods for chronological interview notes.
* `com.hyrrapp.modules.interviewer.dto.InterviewerJobContextDto`: Data-minimized job context representation.
* `com.hyrrapp.modules.interviewer.dto.InterviewerCandidateDto`: Sanitized candidate summary DTO.
* `com.hyrrapp.modules.interviewer.dto.InterviewerCandidateDetailDto`: Candidate profile with assignment scoping.
* `com.hyrrapp.modules.interviewer.dto.InterviewNoteRequest`: DTO for creating collaboration notes.
* `com.hyrrapp.modules.interviewer.dto.InterviewNoteResponse`: Response payload for collaboration notes.
* `com.hyrrapp.modules.interviewer.dto.SidebarSummaryResponse`: Real-time sidebar count badges.

### 6.3 Service Layer
* `com.hyrrapp.modules.interviewer.service.InterviewerService`: Interface defining Module 14 operations.
* `com.hyrrapp.modules.interviewer.service.impl.InterviewerServiceImpl`: Implementation handling candidate resolution, job context sanitization, notes persistence, draft scorecards, and IDOR validation.
* `com.hyrrapp.modules.candidate.service.impl.CandidateResumeServiceImpl`: Updated application resume authorization logic to permit assigned interviewers while strictly blocking unassigned interviewers.

### 6.4 Controller Layer
* `com.hyrrapp.modules.interviewer.controller.InterviewerController`: Added endpoints for `/sidebar-summary`, `/interviews/{id}/job`, `/candidates`, `/candidates/{id}`, `/evaluations`, `/evaluations/{id}/draft` (GET and POST), and `/interviews/{id}/notes` (GET and POST).

### 6.5 Frontend Workspace
* `src/main/resources/static/app/interviewer/api.js`: Complete set of API client methods.
* `src/main/resources/static/app/interviewer/interviews/interviews.api.js`: Purged fake mock candidate fallbacks; real API integration.
* `src/main/resources/static/app/interviewer/interviews/interviews.js`: Dynamic tab counts and real filter queries.
* `src/main/resources/static/app/interviewer/interviews/interviews.html`: Replaced hardcoded badge counts with dynamic DOM elements.
* `src/main/resources/static/app/interviewer/interview-details/interview-details.api.js`: Real API calls for interview details, job context, notes, and actions.
* `src/main/resources/static/app/interviewer/interview-details/interview-details.js`: Clean error handling and notes rendering.
* `src/main/resources/static/app/interviewer/candidates/candidates.api.js`: Purged fake candidates; connects to `/api/interviewer/candidates`.
* `src/main/resources/static/app/interviewer/candidates/candidates.js`: Assigned candidates view with search, filter, and zero-state.
* `src/main/resources/static/app/interviewer/candidate-profile/candidate-profile.api.js`: Connects to real candidate endpoint.
* `src/main/resources/static/app/interviewer/candidate-profile/candidate-profile.js`: Shows real candidate details, experience, skills, and past interview feedback.
* `src/main/resources/static/app/interviewer/evaluations/evaluations.api.js`: Connects to real `/api/interviewer/evaluations`.
* `src/main/resources/static/app/interviewer/evaluations/evaluations.js`: Tabbed pending vs completed evaluation queues.
* `src/main/resources/static/app/interviewer/evaluation-form/evaluation-form.api.js`: Connects to real draft and submit endpoints.
* `src/main/resources/static/app/interviewer/evaluation-form/evaluation-form.js`: Auto-loads saved draft, handles draft saving and scorecard submission.

---

## 7. Verification & Test Evidence

### 7.1 Frontend Test Suite
* **File**: `src/test/javascript/interviewer-workspace.test.mjs`
* **Command**: `node --test src/test/javascript/interviewer-workspace.test.mjs`
* **Result**: **13 of 13 tests passed (0 failures, 100% pass rate)**
  - Dashboard Summary & Interview KPI Derivations: 3 passed
  - Interview Filter Mapping & Dynamic Badging: 2 passed
  - Candidate Data Minimization & Privacy Protection: 2 passed
  - Scorecard Validation & Draft Persistence Serialization: 3 passed
  - Interview Collaboration & Notes Formatting: 2 passed
  - Zero-State & Resilient Fallback Handling: 1 passed

### 7.2 Backend Integration Test Suite
* **File**: `src/test/java/com/hyrrapp/modules/interviewer/InterviewerWorkspaceIntegrationTest.java`
* **Command**: `.\mvnw.cmd test "-Dtest=InterviewerWorkspaceIntegrationTest"`
* **Result**: **12 of 12 tests passed (0 failures, 100% pass rate)**
  - `testInterviewerDashboardCalculatesRealKpis`: Passed
  - `testSidebarSummaryRealCounts`: Passed
  - `testGetMyInterviewsFiltered`: Passed
  - `testGetJobContextSanitized`: Passed (validates data minimization)
  - `testCandidateProfileAccessPermittedForAssignedInterviewer`: Passed
  - `testCandidateProfileAccessForbiddenForUnassignedInterviewer`: Passed (validates IDOR prevention)
  - `testAssignedInterviewerCanAccessCandidateResume`: Passed (validates assigned interviewer download)
  - `testUnassignedInterviewerForbiddenFromCandidateResume`: Passed (validates 403 Forbidden for unassigned)
  - `testEvaluationDraftPersistence`: Passed (validates draft save and retrieval)
  - `testEvaluationSubmissionAndDuplicateRejection`: Passed (validates submission and duplicate 409 rejection)
  - `testInterviewNotesCollaboration`: Passed (validates private collaboration notes)
  - `testUnauthenticatedAccessRejected`: Passed (validates 401 Unauthorized)

### 7.3 Backend Controller Unit Test Suite
* **File**: `src/test/java/com/hyrrapp/modules/interviewer/controller/InterviewerControllerTest.java`
* **Command**: `.\mvnw.cmd test "-Dtest=InterviewerControllerTest"`
* **Result**: **6 of 6 tests passed (0 failures, 100% pass rate)**

### 7.4 Governance, Migration & Security Regression Test Suite
* **Command**: `.\mvnw.cmd test "-Dtest=InterviewerControllerTest,InterviewEvaluationSecurityTest,DatabaseMigrationGovernanceTest,DatabaseOwnershipGuardrailTest"`
* **Result**: **28 of 28 tests passed (0 failures, 100% pass rate)**
  - Verified that database migration immutability rules are preserved.
  - Verified that database ownership boundaries and table descriptors are respected.

### 7.5 Cross-Role Workspace Regression Test Suite
* **Command**: `.\mvnw.cmd test "-Dtest=HiringManagerRequisitionWorkspaceIntegrationTest,RecruiterJobWorkspaceIntegrationTest,CompanyAdminJobWorkspaceIntegrationTest,CompanyOwnerJobWorkspaceIntegrationTest"`
* **Result**: **62 of 62 tests passed (0 failures, 100% pass rate)**
  - Module 13 (Hiring Manager Requisitions & Approvals): 19 passed
  - Module 11 (Company Admin Jobs): 14 passed
  - Module 10 (Company Owner Jobs): 14 passed
  - Module 12 (Recruiter Jobs): 15 passed

---

## 8. Definition of Done Checklist

| Requirement | Status | Evidence |
|:---|:---:|:---|
| **Interviewer Identity & Tenant Isolation** | COMPLETED | Multi-tenant company checks in `InterviewerServiceImpl`; verified by integration tests |
| **Data Minimization on Job Details** | COMPLETED | `InterviewerJobContextDto` sanitizes sensitive salary and recruiter budget data |
| **Zero IDOR Vulnerabilities on Candidate Access** | COMPLETED | Server verifies candidate assignment in `InterviewRepository`; 403 returned on unassigned access |
| **Secure Application Resume Access** | COMPLETED | `CandidateResumeServiceImpl` allows assigned interviewers; unassigned interviewers blocked with 403 |
| **Evaluation Draft Persistence** | COMPLETED | `interview_evaluation_drafts` table, JPA repository, and endpoints operational |
| **Interviewer Collaboration Notes** | COMPLETED | `interview_notes` table, JPA repository, and note endpoints operational |
| **Zero Mock/Fake Candidate Fallbacks in Frontend** | COMPLETED | Removed all "Rahul Kumar" and hardcoded mock data from JS files; real zero-states rendered |
| **Database Migration Integrity Preserved** | COMPLETED | `schema.sql` enhanced with `^^^` separators; `DatabaseMigrationGovernanceTest` and `DatabaseOwnershipGuardrailTest` pass |
| **Comprehensive Automated Test Coverage** | COMPLETED | 12 integration tests + 6 unit tests + 13 JS tests + 90 regression tests all passing |
