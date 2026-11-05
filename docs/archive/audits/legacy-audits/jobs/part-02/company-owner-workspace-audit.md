# HIRRAPP MODULE 10 — COMPANY OWNER JOB MANAGEMENT WORKSPACE AUDIT
## Comprehensive Codebase, Architecture, Frontend & API Security Audit

---

### 1. EXECUTIVE SUMMARY

* **Audit Target:** Existing backend, frontend, database, entitlement, and authorization flows for the Company Owner Job Management Workspace.
* **Architecture Style:** Modular monolith adhering to enterprise recruitment standards (competing with LinkedIn Recruiter and Naukri Employer Portal).
* **Canonical Entity & Table:** Reusing canonical [JobPosting.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java) and PostgreSQL table `job_postings`. Zero competing entities or tables introduced.
* **Core Audit Findings:**
  1. **Frontend Disconnection:** The Company Owner recruitment interface in `src/main/resources/static/app/company-owner/recruitment/jobs/jobs.html` is richly designed with KPI cards, filters, and list views, but `jobs.js` called an undefined function `loadJobsData()` at startup. No live API integration was wired from `jobs.api.js` into the UI DOM, leaving the workspace displaying static or mock records.
  2. **Controller & Route Alignment:** [CompanyJobController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java) provides `/api/company/{companyId}/jobs` endpoints with membership and role checks, delegating to [JobManagementService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java). However, it lacks dedicated endpoints for recruiter/hiring manager team assignment, job duplication into draft, and activity history retrieval.
  3. **Role & Team Assignment Boundaries:** `JobPosting` entity tracks `postedBy`, `companyId`, and `userId`, but lacks explicit fields for `assignedRecruiterId`, `assignedRecruiterName`, `assignedHiringManagerId`, and `assignedHiringManagerName` to support team delegation.
  4. **Quota & Subscription Model Separation:** Company posting limits are managed by `EntitlementService` (`getMaxConcurrentActiveJobs`, `enforceJobPostingQuota`), which are completely distinct from individual poster quotas (Free: 1 lifetime post; Premium: 5/mo; Pro: 10/mo). This boundary is respected and must be exposed clearly in the dashboard summary.
  5. **Hiring Funnel & Pipeline Alignment:** `jobApplicationRepository` contains real candidate counts and statuses (`SUBMITTED`, `UNDER_REVIEW`, `INTERVIEW`, `OFFER`, `REJECTED`, `WITHDRAWN`), but the dashboard stats currently expose basic counters without structured funnel breakdown or expiration alerts.

---

### 2. EXISTING ARCHITECTURE AND DATA FLOW

The data flow for company recruitment operations involves:
1. **Authentication & Identity Resolution:**
   * Incoming HTTP requests carry a JWT bearer token parsed by `JwtAuthenticationFilter`, populating `UserPrincipal` into Spring Security's `SecurityContext`.
   * The actor's global role (`ROLE_COMPANY_OWNER`) and company-specific memberships are resolved.
2. **Company Context Resolution:**
   * `/api/company/active-context` (or `/api/company/my-memberships`) resolves the caller's active company membership (`companyId`, `role`, `companyName`, `permissions`).
   * Client-supplied `companyId` is strictly validated against `companyMemberRepository.findByCompanyIdAndUserId(...)` to prevent tenant spoofing.
3. **Job Management Processing:**
   * Requests route to `CompanyJobController` or `JobManagementController`.
   * Enforces `CompanyAccessPolicyService.enforceCompanyMembership(...)` and `enforceRecruitmentAccess(...)`.
   * Ensures the target company is verified (`APPROVED`) before allowing public operations (`ACTIVE`, `SCHEDULED`).
   * Validates company subscription entitlement via `EntitlementService.canPostJob(...)` and `enforceJobPostingQuota(...)`.
   * Persists changes to canonical table `job_postings`.
   * Emits transactional outbox events (`job.created`, `job.published`, `job.updated`, `job.paused`, `job.closed`, `job.archived`).
   * Invalidates Redis caches via `CacheInvalidationService`.

---

### 3. RELEVANT FILES AND RESPONSIBILITIES

| File Path | Component | Responsibility |
| :--- | :--- | :--- |
| `src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java` | JPA Entity | Canonical job requisition entity mapped to `job_postings`. |
| `src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java` | Spring Data JPA | Authoritative repository with pagination, specifications, and analytics. |
| `src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java` | REST Controller | Company-scoped endpoints (`/api/company/{companyId}/jobs`). |
| `src/main/java/com/hyrrapp/modules/company/service/CompanyJobService.java` | Service Interface | Contract for company job management, stats, lifecycle, and sharing. |
| `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyJobServiceImpl.java` | Service Implementation | Business logic integrating `JobManagementService`, outbox, and Redis invalidation. |
| `src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java` | Shared Service | Unified canonical job lifecycle, drafting, approval, and versioning. |
| `src/main/java/com/hyrrapp/modules/company/service/CompanyAccessPolicyService.java` | Security Policy | Tenant isolation, membership validation, and role permissions. |
| `src/main/java/com/hyrrapp/modules/billing/service/EntitlementService.java` | Entitlements | Evaluates company plan limits, active job caps, and quota enforcement. |
| `src/main/resources/static/app/company-owner/recruitment/jobs/jobs.html` | Frontend Template | Company Owner Workspace HTML layout, modal wizards, KPI grid. |
| `src/main/resources/static/app/company-owner/recruitment/jobs/jobs.js` | Frontend Controller | Workspace logic, filter handling, table rendering, action dispatching. |
| `src/main/resources/static/app/company-owner/recruitment/jobs/jobs.api.js` | Frontend API Client | HTTP communication with backend company job routes. |

---

### 4. CURRENT API ENDPOINTS & CONTRACTS

Existing endpoints in [CompanyJobController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java):
* `GET /api/company/{companyId}/jobs`: Paginated search with filters (`search`, `status`, `department`, `location`, `sort`, `page`, `size`).
* `GET /api/company/{companyId}/jobs/stats`: Summary counts (`totalJobs`, `activeJobs`, `pausedJobs`, `closedJobs`, `draftJobs`, `totalApplicants`, `activePipeline`, `totalHires`).
* `GET /api/company/{companyId}/jobs/{jobId}`: Requisition details.
* `POST /api/company/{companyId}/jobs`: Create job (draft or active).
* `PUT /api/company/{companyId}/jobs/{jobId}`: Update job fields.
* `PATCH /api/company/{companyId}/jobs/{jobId}/status`: Update lifecycle status.
* `POST /api/company/{companyId}/jobs/{jobId}/publish`: Publish requisition.
* `POST /api/company/{companyId}/jobs/{jobId}/pause`: Pause requisition.
* `POST /api/company/{companyId}/jobs/{jobId}/close`: Close requisition.
* `POST /api/company/{companyId}/jobs/{jobId}/archive`: Archive requisition.
* `DELETE /api/company/{companyId}/jobs/{jobId}`: Delete requisition.
* `POST /api/company/{companyId}/jobs/{jobId}/share`: Generate trackable share link.
* `GET /api/company/{companyId}/jobs/{jobId}/form`: Application form configuration.

---

### 5. MISSING AND BROKEN FUNCTIONALITY

1. **Frontend Execution Halt:**
   * In `jobs.js`, line 34 invoked `await loadJobsData()`, but `loadJobsData` was completely missing. The script halted on uncaught `ReferenceError`, preventing subsequent handlers from executing.
2. **Missing Real Data Binding:**
   * Table rows and cards were statically rendered in `jobs.html`. No data from `jobsApi.getJobs()` or `jobsApi.getJobStats()` was populated into the DOM.
3. **Job Duplication Missing:**
   * No backend endpoint existed for cloning an existing requisition into a clean `DRAFT` state without copying applications, views, or historical identifiers.
4. **Team Assignment Missing:**
   * No backend endpoint existed for assigning or reassigning a recruiter or hiring manager to a job, nor validating that the assignee is an active member of the company.
5. **Dashboard Analytics Gaps:**
   * Summary stats lacked pending approval count, jobs expiring within 7 days, company quota usage vs. limit, and structured hiring funnel breakdown.
6. **Activity History / Audit Trail:**
   * No endpoint existed to retrieve job-specific activity/audit history for display in the management workspace.

---

### 6. SECURITY AND TENANT-ISOLATION RISKS

1. **Client-Supplied Company ID Vulnerability:**
   * Any endpoint accepting `{companyId}` in the URL path must rigorously verify that `UserPrincipal` holds an active `COMPANY_OWNER` or permitted role in that exact `companyId`.
2. **Cross-Tenant Team Assignment:**
   * When assigning a recruiter or hiring manager to a job, the server must verify that the target user ID belongs to the same `companyId` with an appropriate role.
3. **Interviewer Mutation Prevention:**
   * Interviewers participating in hiring workflows must have strictly read-only access and be forbidden from creating, drafting, modifying, or publishing jobs.
4. **Unverified Company Guard:**
   * If a company's verification status is `PENDING`, `REJECTED`, or `SUSPENDED`, publication and public scheduling must be blocked, while internal drafts remain accessible.

---

### 7. REUSABLE ASSETS & PLANNED ENHANCEMENTS

1. **Backend:**
   * Enhance `CompanyJobService` and `CompanyJobController` with:
     * `duplicateJob(companyId, jobId, actor)`
     * `assignRecruiter(companyId, jobId, recruiterUserId, actor)`
     * `assignHiringManager(companyId, jobId, hiringManagerUserId, actor)`
     * `getJobActivity(companyId, jobId)`
     * `getDashboardSummary(companyId)` providing full KPI breakdown, funnel overview, upcoming expirations, and quota details.
   * Add team assignment fields to `JobPosting.java` (`assignedRecruiterId`, `assignedRecruiterName`, `assignedHiringManagerId`, `assignedHiringManagerName`).
   * Add database migration `V79_1__company_owner_job_assignments_and_workspace.sql` and update `DatabaseOwnershipRegistry`.
2. **Frontend:**
   * Refactor `jobs.js`:
     * Implement `loadJobsData()` and dynamic company context resolution via `/api/company/active-context`.
     * Render live table rows and grid cards with accurate status badges, application counts, and action menus.
     * Populate real KPI summary cards and progress bars from backend stats.
     * Wire search input with debouncing, status filter tabs, department/location dropdowns, and pagination.
     * Wire action buttons: Post New Job, Publish, Pause, Close, Duplicate, Delete, View Applicants, and Share.
     * Provide graceful loading, empty, and error feedback states.

---

### 8. AUDIT CONCLUSION & NEXT STEPS

The existing foundation in `CompanyJobServiceImpl` and `JobManagementServiceImpl` is robust and mature. By adding team assignment fields, duplication and activity history endpoints, and connecting the rich `jobs.html` frontend to live APIs, the Company Owner Job Management Workspace will achieve complete production parity with leading enterprise recruitment platforms.
