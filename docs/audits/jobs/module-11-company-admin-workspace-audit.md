# HIRRAPP MODULE 11 — COMPANY ADMIN JOB MANAGEMENT WORKSPACE AUDIT
## Comprehensive Codebase, Architecture, Frontend, RBAC & API Security Audit

---

### 1. EXECUTIVE SUMMARY

* **Audit Target:** Existing backend, frontend, database, entitlement, and authorization flows for the Company Admin Job Management Workspace.
* **Architecture Style:** Modular monolith adhering to enterprise recruitment standards (competing with LinkedIn Recruiter and Naukri Employer Portal).
* **Canonical Entity & Table:** Reusing canonical [`JobPosting.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java) and PostgreSQL table `job_postings`. Zero competing entities or tables introduced.
* **Core Audit Findings:**
  1. **Frontend Mock States & Hardcoded Values:** In `src/main/resources/static/app/company-admin/jobs/index.html` and `jobs.js`:
     * The 6 KPI summary cards in `index.html` display hardcoded HTML counts (`42`, `28`, `6`, `3`, `5`, `1,284`).
     * In `jobs.js`, `jobsApi.getJobsMetrics()` was never called during page initialization, leaving the KPI cards completely disconnected from real backend data.
     * The sub-navigation tabs (All, Active, Drafts, Pending Approval, Closed, Archived) have static badge counts (`42`, `28`, `6`, `3`, `5`, `0`).
     * `showingCount.textContent` was hardcoded to `${jobs.length} of 42`.
     * `JobFormEngine` was instantiated with a hardcoded `companyId: 10` rather than the active company context.
  2. **Incomplete Action Dispatching & Card Controls:**
     * The card action menu button (`.ca-action-menu-btn`) had no event listener or popover action menu.
     * The bottom pagination controls (page buttons `1, 2, 3, 4, 5` and rows per page) were static HTML with no dynamic pagination query execution.
     * Export button (`#ca-btn-export-jobs`) had no click listener or CSV download generator.
     * Job duplication into draft was completely missing from the Company Admin interface.
     * Recruiter and Hiring Manager team assignment was absent from the UI.
     * In the details modal, `rejectJob` passed a hardcoded optimistic lock version `10` (`jobsAdapter.rejectJob(job.id, reason, 10)`).
  3. **Role & Permission Boundary Alignment (Company Owner vs Company Admin):**
     * HirrApp RBAC establishes clear boundaries: A Company Admin is an administrative member of the company (`CompanyMember.role == COMPANY_ADMIN`), authorized to manage job requisitions, drafts, approvals, assignments, and lifecycles within their company.
     * Company Admins must **not** have authority to transfer company ownership, alter company billing or subscription plans, or bypass platform-level moderation.
     * On the backend, [JobAuthorizationServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/security/JobAuthorizationServiceImpl.java) and [CompanyJobController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java) already grant `COMPANY_ADMIN` access to recruitment endpoints while isolating tenant data.
  4. **Backend API Parity & Consolidation:**
     * `CompanyJobController` provides `/api/company/{companyId}/jobs/*` endpoints for listing, details, creation, update, publication, pause, close, archive, delete, duplicate, recruiter assignment, hiring manager assignment, dashboard summary, and activity history.
     * However, lifecycle endpoints for `submit-approval`, `approve`, `reject`, `reopen`, and `resume` were only available on `/api/v1/jobs/manage/*`. Adding unified aliases directly under `/api/company/{companyId}/jobs/{jobId}/*` delegating to `JobManagementService` ensures a cohesive REST API for company workspaces.

---

### 2. EXISTING ARCHITECTURE AND DATA FLOW

The Company Admin recruitment workspace data flow consists of:
1. **Authentication & Tenant Principal Resolution:**
   * Incoming requests carry a JWT bearer token parsed by `JwtAuthenticationFilter`, populating `UserPrincipal` into Spring Security's `SecurityContext`.
   * Company context is resolved via `/api/company/my-memberships` or `/api/company/active-context`.
   * Client-supplied `companyId` is strictly verified against `companyMemberRepository.findByCompanyIdAndUserId(...)` to prevent IDOR / cross-tenant spoofing.
2. **Company Admin Permission Enforcement:**
   * Server-side authorization is verified using:
     * Method-level `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', ...)")`
     * `CompanyAccessPolicyService.enforceCompanyMembership(companyId, ...)`
     * `CompanyAccessPolicyService.enforceRecruitmentAccess(companyId)`
     * `JobAuthorizationService.checkCanEditJob / checkCanApproveOrRejectJob / checkCanManageLifecycle`
   * Ensures company is verified (`APPROVED`) before allowing public postings.
3. **Canonical Job Persistence & Consistency:**
   * Persists changes to canonical PostgreSQL table `job_postings` via `JobPostingRepository`.
   * Enforces optimistic locking (`version`) to prevent concurrent overwrite.
   * Emits transactional outbox events (`job.created`, `job.updated`, `job.published`, `job.paused`, `job.closed`, `job.duplicated`).
   * Invalidates tenant-scoped Redis cache entries.

---

### 3. RELEVANT FILES AND RESPONSIBILITIES

| File Path | Component | Responsibility |
| :--- | :--- | :--- |
| [`JobPosting.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java) | JPA Entity | Canonical job requisition entity with recruiter/HM team assignments and optimistic lock version. |
| [`JobPostingRepository.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java) | Spring Data JPA | Authoritative repository with pagination, specifications, and aggregations. |
| [`CompanyJobController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java) | REST Controller | Unified company-scoped endpoints (`/api/company/{companyId}/jobs`). |
| [`CompanyJobService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/CompanyJobService.java) | Service Interface | Contract for company job management, stats, lifecycle, assignments, and summary. |
| [`CompanyJobServiceImpl.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/impl/CompanyJobServiceImpl.java) | Service Implementation | Implementation integrating `JobManagementService`, outbox, and Redis invalidation. |
| [`JobManagementService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java) | Canonical Service | Authoritative lifecycle state machine, approval, drafting, and version protection. |
| [`JobAuthorizationService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/security/JobAuthorizationService.java) | Authorization Service | Single source of truth for Jobs-domain authorization, RBAC, and tenant isolation. |
| [`CompanyAccessPolicyService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/CompanyAccessPolicyService.java) | Security Policy | Company verification status, membership verification, and recruitment gating. |
| [`EntitlementService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/service/EntitlementService.java) | Entitlements | Company subscription posting quotas and active job caps. |
| [`index.html`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/company-admin/jobs/index.html) | Frontend Template | Company Admin Workspace HTML layout, KPI grid, filter drawer, details modal. |
| [`jobs.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/company-admin/jobs/jobs.js) | Frontend Controller | Workspace interaction, filtering, real API data binding, lifecycle and action triggers. |
| [`jobs.api.js`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/company-admin/jobs/jobs.api.js) | Frontend API Client | HTTP communication with backend company job routes. |

---

### 4. CURRENT API CONTRACTS & COMPATIBILITY

Existing endpoints in [`CompanyJobController.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java):
* `GET /api/company/{companyId}/jobs`: Paginated search with filters (`search`, `status`, `department`, `location`, `sort`, `page`, `size`).
* `GET /api/company/{companyId}/jobs/stats`: Summary counts (`totalJobs`, `activeJobs`, `pausedJobs`, `closedJobs`, `draftJobs`, `totalApplications`, `quotaUsed`, `quotaLimit`).
* `GET /api/company/{companyId}/jobs/dashboard-summary`: Complete recruitment overview (KPIs, active jobs, pipeline funnel, upcoming expirations, company quota).
* `GET /api/company/{companyId}/jobs/{jobId}`: Requisition details.
* `POST /api/company/{companyId}/jobs`: Create job (draft or active).
* `PUT /api/company/{companyId}/jobs/{jobId}`: Update job fields.
* `PATCH /api/company/{companyId}/jobs/{jobId}/status`: Update lifecycle status.
* `POST /api/company/{companyId}/jobs/{jobId}/publish`: Publish requisition.
* `POST /api/company/{companyId}/jobs/{jobId}/pause`: Pause requisition.
* `POST /api/company/{companyId}/jobs/{jobId}/close`: Close requisition.
* `POST /api/company/{companyId}/jobs/{jobId}/archive`: Archive requisition.
* `DELETE /api/company/{companyId}/jobs/{jobId}`: Delete requisition.
* `POST /api/company/{companyId}/jobs/{jobId}/duplicate`: Duplicate requisition into clean draft.
* `POST /api/company/{companyId}/jobs/{jobId}/assign-recruiter`: Assign recruiter to job.
* `POST /api/company/{companyId}/jobs/{jobId}/assign-hiring-manager`: Assign hiring manager to job.
* `GET /api/company/{companyId}/jobs/{jobId}/activity`: Retrieve job activity history.

Required endpoint additions for complete lifecycle coverage:
* `POST /api/company/{companyId}/jobs/{jobId}/submit-approval`: Submit draft for review.
* `POST /api/company/{companyId}/jobs/{jobId}/approve`: Approve pending requisition.
* `POST /api/company/{companyId}/jobs/{jobId}/reject`: Reject pending requisition with reason.
* `POST /api/company/{companyId}/jobs/{jobId}/resume`: Resume paused requisition.
* `POST /api/company/{companyId}/jobs/{jobId}/reopen`: Reopen closed/expired requisition.

---

### 5. MISSING AND BROKEN FUNCTIONALITY IDENTIFIED

1. **KPI Metric Card Disconnection:**
   * Stat cards in `company-admin/jobs/index.html` were static. `jobs.js` did not call `getJobsMetrics()` or `getDashboardSummary()`.
2. **Sub-navigation Tab Counts Hardcoded:**
   * Tab counts were hardcoded HTML badges (`42`, `28`, `6`, `3`, `5`, `0`).
3. **Hardcoded Form Engine Company Context:**
   * `JobFormEngine` was hardcoded to `companyId: 10` in `jobs.js`.
4. **Pagination Controls Unwired:**
   * The pagination bar was static HTML; clicking page buttons or changing page size did not re-fetch data with `page` and `size` parameters.
5. **Missing Job Duplication & Team Assignment in UI:**
   * The UI lacked buttons or modal triggers to clone a job into a new draft or assign a recruiter / hiring manager.
6. **Hardcoded Optimistic Lock Version on Rejection:**
   * Line 304 of `jobs.js` called `jobsAdapter.rejectJob(job.id, reason, 10)` with hardcoded version `10` instead of `job.version`.
7. **Export Button Unhandled:**
   * `#ca-btn-export-jobs` had no event listener.

---

### 6. SECURITY AND TENANT-ISOLATION RISKS

1. **Company ID Spoofing Prevention:**
   * Every endpoint taking `{companyId}` must verify that the caller is an active member with role `COMPANY_ADMIN`, `COMPANY_OWNER`, or platform admin.
2. **Permission Boundary: Company Admin vs Company Owner:**
   * Company Admins must be barred from performing ownership transfers, modifying billing accounts, or accessing other companies' data.
3. **Interviewer Restriction:**
   * Interviewers must remain read-only; mutation endpoints must reject attempts by interviewers with HTTP 403.
4. **Safe Error Handling:**
   * When an unauthorized tenant requests a job from another company, the API must return 404 (or 403) without leaking existence of internal requisition data.

---

### 7. PLANNED CHANGES

1. **Backend Service & Controller Layer:**
   * Add `submitForApproval`, `approveJob`, `rejectJob`, `resumeJob`, and `reopenJob` methods to `CompanyJobService` and `CompanyJobServiceImpl`, delegating to `JobManagementService`.
   * Expose these actions in `CompanyJobController` under `/api/company/{companyId}/jobs/{jobId}/*`.
2. **Frontend Jobs API Client (`jobs.api.js`):**
   * Add client methods for `getDashboardSummary`, `duplicateJob`, `publishJob`, `pauseJob`, `resumeJob`, `closeJob`, `reopenJob`, `submitForApproval`, `approveJob`, `rejectJob`, `assignRecruiter`, `assignHiringManager`, and `getJobActivity`.
3. **Frontend UI & Controller (`index.html` & `jobs.js`):**
   * Add semantic IDs to stat cards and tab badges in `index.html`.
   * Bind `getDashboardSummary()` on load to populate real metric values and tab badges.
   * Dynamically resolve active company context for `JobFormEngine`.
   * Implement real server-side pagination, search, and multi-dimensional filter handling.
   * Wire card action menu with Duplication, Team Assignment, and Lifecycle triggers.
   * Add CSV export handler to `#ca-btn-export-jobs`.
4. **Automated Testing Suite:**
   * Create backend integration test suite `CompanyAdminJobWorkspaceIntegrationTest.java` verifying dashboard calculations, state transitions, approvals, assignments, and tenant isolation.
   * Create frontend unit test suite `company-admin-job-workspace.test.mjs` validating UI KPI logic, filtering, duplication, and assignment rules.
