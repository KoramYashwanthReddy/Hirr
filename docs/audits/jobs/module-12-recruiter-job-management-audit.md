# Module 12 — Recruiter Job Management, Assignment & Authorization Audit Report

**Audit Date:** 2026-10-26  
**Auditor:** Principal Java Backend Engineer, Senior Full-Stack Engineer, Application Security Engineer  
**Scope:** Recruiter Job Management Workspace, Backend Endpoints, Assignment Model, Role & Permission Boundaries, Pipeline Integration, and Frontend Interface.

---

## 1. Executive Summary

HirrApp features an active modular architecture for recruiting operations. However, while Company Owners (Module 10) and Company Admins (Module 11) have comprehensive job-management workspaces, the **Recruiter Workspace** (`/api/recruiter/*` and `/app/recruiter/*`) exhibits architectural fragmentation, incomplete lifecycle operations, and client-side mock fallbacks:
1. **Frontend Mock Fallbacks & Incomplete Data:** The recruiter job details view (`/app/recruiter/job-details/job-details.api.js`) contains hardcoded catch blocks returning static mock job objects with fictitious metrics (e.g., 42 applications, hardcoded names), while the recruiter jobs list (`/app/recruiter/jobs/jobs.js`) relies on client-side array filtering rather than server-side pagination, search, and status queries.
2. **Missing Lifecycle Operations:** `RecruiterController` contains standard CRUD operations (`createJob`, `getJobById`, `updateJob`, `updateJobStatus`), but lacks dedicated endpoints for submitting requisitions for approval (`submitForApproval`), pausing, resuming, closing, reopening, clean duplication, and activity audit retrieval.
3. **Recruiter-to-Job Assignment Model:** `JobPosting` persists `assigned_recruiter_id` and `assigned_recruiter_name`, but `JobPostingRepository` lacks dedicated query methods to filter and count jobs by `assignedRecruiterId`. Consequently, recruiters are served all company jobs indiscriminately instead of having a dedicated "My Assigned Jobs" workspace filter.
4. **DTO Information Gaps:** The standardized `JobResponse` DTO omits `assignedRecruiterId`, `assignedRecruiterName`, `assignedHiringManagerId`, and `assignedHiringManagerName`. While `JobPosting` entity holds these values, `JobDtoMapper` does not map them to `JobResponse`, causing frontend consumers to lose assignment visibility.
5. **Authorization & Role Boundaries:** Recruiters must be strictly scoped to their verified company membership and assigned jobs. Recruiters must not be able to bypass approval workflows, approve their own requisitions when independent approval is required, reassign jobs to unverified users, access candidates outside their company, or tamper with company subscriptions.

---

## 2. Relevant Files & Current Responsibilities

| File Path | Role / Domain | Responsibilities & Status |
| :--- | :--- | :--- |
| `RecruiterController.java` | Backend Controller (`/api/recruiter`) | Provides recruiter endpoints for dashboard, jobs, applications, pipeline, and interviews. Needs lifecycle operations, assigned-job filtering, and audit history. |
| `JobPosting.java` | Canonical Entity | Authoritative JPA entity representing `job_postings`. Contains `companyId`, `assignedRecruiterId`, `assignedHiringManagerId`, and lifecycle fields. |
| `JobPostingRepository.java` | Spring Data JPA Repository | Queries `job_postings`. Lacks queries parameterized by `assignedRecruiterId`. |
| `JobManagementService.java` | Application Service | Centralized authoritative job management service. Encapsulates creation, validation, lifecycle transitions, outbox events, and cache invalidation. |
| `JobResponse.java` | Shared DTO | Response DTO returned across all workspaces. Currently missing team assignment fields. |
| `JobDtoMapper.java` | DTO Mapper | Maps `JobPosting` to `JobResponse`. Needs mapping for team assignments. |
| `CompanyMember.java` | Company Domain Entity | Maps user-to-company membership with roles (`RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `HIRING_MANAGER`). |
| `CompanyAccessPolicyService.java` | Security Policy Service | Enforces verified company membership and recruitment capability checks. |
| `ApplicationRecruiterAuthorization.java` | Security Component | Authorizes candidate applications and interviews against recruiter company boundaries. |
| `app/recruiter/jobs/jobs.html` | Frontend Template | Recruiter job management table, search input, status tabs, and create job modal. |
| `app/recruiter/jobs/jobs.api.js` | Frontend API Client | Client communicating with `/api/recruiter/jobs`. Needs expansion for pagination, lifecycle actions, and team visibility. |
| `app/recruiter/jobs/jobs.js` | Frontend Script | Renders recruiter jobs table. Needs debounce search, tab filtering, pagination, and action popovers. |
| `app/recruiter/job-details/` | Frontend Details View | Displays job details, stats, and hiring team. Currently contains hardcoded mock fallbacks in `.api.js`. |
| `app/recruiter/dashboard/` | Frontend Dashboard | Recruiter dashboard with KPI metric cards, action recommendations, and pipeline funnel. |

---

## 3. Existing API Contracts & Gaps

### Active Endpoints in `RecruiterController`
- `GET /api/recruiter/dashboard`: Returns aggregate counts (`totalJobs`, `activeJobs`, `totalApplications`, `scheduledInterviews`). Lacks recruiter-specific assigned counts (assigned jobs, pending approval, paused, closed).
- `GET /api/recruiter/jobs`: Returns paginated jobs for the company. Does not filter by `assignedRecruiterId` or provide an `assignedOnly` parameter.
- `POST /api/recruiter/jobs`: Creates job using `JobCreateRequest`.
- `GET /api/recruiter/jobs/{id}`: Retrieves job detail by ID.
- `PUT /api/recruiter/jobs/{id}`: Updates job using `JobUpdateRequest`.
- `PATCH /api/recruiter/jobs/{id}/status`: Updates job status.
- `GET /api/recruiter/applications`: Returns candidate applications.
- `GET /api/recruiter/pipeline`: Returns pipeline summary.
- `GET /api/recruiter/interviews`: Returns scheduled interviews.
- `POST /api/recruiter/interviews/schedule`: Schedules an interview.

### Missing Recruiter Endpoints
1. `POST /api/recruiter/jobs/{id}/submit-approval`: Formal transition from DRAFT to PENDING_APPROVAL.
2. `POST /api/recruiter/jobs/{id}/pause`: Pauses active job.
3. `POST /api/recruiter/jobs/{id}/resume`: Resumes paused job back to ACTIVE.
4. `POST /api/recruiter/jobs/{id}/close`: Closes job with optional reason.
5. `POST /api/recruiter/jobs/{id}/reopen`: Reopens closed job.
6. `POST /api/recruiter/jobs/{id}/duplicate`: Cleanly duplicates an existing job into a fresh DRAFT.
7. `GET /api/recruiter/jobs/{id}/activity`: Retrieves persisted audit history for the job.
8. `GET /api/recruiter/team`: Retrieves active company team members for collaboration.

---

## 4. Recruiter Authorization & Multi-Tenant Model

1. **Company Membership:** Every recruiter request resolves the company from `companyMemberRepository.findByUserId(actorId)`. Stale or inactive memberships confer zero access.
2. **Tenant Isolation:** Cross-company access is blocked at the service boundary. A recruiter in Company A can never view, update, or assign jobs in Company B.
3. **Assigned Scope vs. Company Scope:**
   - Recruiters should be able to view all authorized jobs in their company or filter specifically to **"Assigned to Me"**.
   - For mutations on active requisitions, the recruiter must be assigned to the job or hold `COMPANY_ADMIN` / `COMPANY_OWNER` privileges.
4. **Approval Boundary:** Standard recruiters (`RECRUITER` role) CANNOT approve their own job requisitions. Only Company Owners, Company Admins, or platform Super Admins can execute approval transitions.
5. **Subscription & Quota Protection:** Recruiters cannot alter company billing or subscription tiers. New job creations are subjected to the existing company posting quota via `JobManagementService`.

---

## 5. Security & Data Integrity Risks Identified

1. **Information Leakage via Unmapped Errors:** `job-details.api.js` caught any backend error and rendered fake data instead of displaying an honest error notification.
2. **Missing Optimistic Locking in Status Updates:** `PATCH /jobs/{id}/status` does not pass version parameters, leaving room for concurrent overwrite races.
3. **No Recruiter Assignment Filtering in Search:** Recruiters in large enterprises with hundreds of jobs must not be forced to sift through unrelated company requisitions without an `assignedOnly` filter.
4. **Direct Field Manipulation Prevention:** Client requests must never be allowed to overwrite `companyId` or claim arbitrary creator privileges.

---

## 6. Required Implementation Changes

1. **`JobResponse.java` & `JobDtoMapper.java`:**
   - Add `assignedRecruiterId`, `assignedRecruiterName`, `assignedHiringManagerId`, `assignedHiringManagerName` to `JobResponse`.
   - Update `JobDtoMapper.toResponse(JobPosting entity)` to map these fields.
2. **`JobPostingRepository.java`:**
   - Add query method: `Page<JobPosting> searchCompanyJobs(Long companyId, Long assignedRecruiterId, String query, String status, String department, String location, Pageable pageable)`.
   - Add count methods: `long countByCompanyIdAndAssignedRecruiterId(...)`, `long countByCompanyIdAndAssignedRecruiterIdAndStatusIgnoreCase(...)`.
3. **`JobManagementService.java` & `JobManagementServiceImpl.java`:**
   - Overload `searchJobs` to accept `Long assignedRecruiterId`.
4. **`RecruiterController.java`:**
   - Enhance `/dashboard` to compute assigned metrics (assigned jobs, active assigned, draft, pending approval, paused, closed).
   - Enhance `/jobs` to support `assignedOnly` and `assignedRecruiterId` query parameters.
   - Implement missing endpoints: `submit-approval`, `pause`, `resume`, `close`, `reopen`, `duplicate`, `activity`, and `team`.
   - Enforce that standard recruiters cannot approve their own requisitions.
5. **Frontend Overhaul (`src/main/resources/static/app/recruiter/`):**
   - Update `jobs.api.js` with all lifecycle, duplication, search, and activity endpoints.
   - Update `jobs.js` to support real server-side pagination, search debounce, "My Assigned Jobs" filter toggle, and interactive action popovers.
   - Clean `job-details.api.js` and `job-details.js` to eliminate fake mock fallback objects and bind genuine job response data and team assignment chips.
6. **Automated Test Suites:**
   - Create `RecruiterJobWorkspaceIntegrationTest.java` (covering dashboard metrics, assigned-job filtering, lifecycle, draft, approvals restriction, tenant isolation, and audit events).
   - Create `recruiter-job-workspace.test.mjs` (verifying frontend logic, assignment filtering, empty states, and duplication contracts).
