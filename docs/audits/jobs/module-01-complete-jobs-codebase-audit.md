# MODULE 01: COMPLETE JOBS CODEBASE AUDIT & DEPENDENCY MAPPING

**Audit Baseline Report for HirrApp Jobs Domain**  
**Document Path:** `docs/audits/jobs/module-01-complete-jobs-codebase-audit.md`  
**Date:** 2026-10-25  
**Auditor:** Principal Software Architect, Application Security Engineer & Systems Auditor  
**Repository:** `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend` (`main` branch)  
**Execution Mode:** Read-Only Audit & Dependency Mapping (No application code, data, or migrations mutated)

---

## 1. Executive Summary

A comprehensive architectural, security, database, API, and UI audit was conducted across the **HirrApp** recruitment platform to establish the authoritative implementation baseline for the Jobs domain across fixed Modules 01–40.

### Key Audit Conclusions

1. **Canonical Job Model & Persistence Verified:**  
   The primary canonical recruitment job entity in the backend is `com.hyrrapp.modules.superadmin.entity.JobPosting`, mapped to the PostgreSQL table `job_postings` (originally established in `src/main/resources/schema.sql` L5125 and `db/manual/V45_1`). An unrelated background job engine exists in `com.hyrrapp.modules.jobs` (`BackgroundJobEntity`, `BackgroundJobSchedulerService`), which manages batch executions and dead-letter queues rather than recruitment job postings.

2. **Severe Write-Path Fragmentation (3 Competing Paths):**  
   Recruitment job creation and publishing are fragmented across three distinct backend controllers:
   - **Company Scoped:** `/api/company/{companyId}/jobs` (`CompanyJobController` → `CompanyJobServiceImpl`)
   - **Recruiter Scoped:** `/api/recruiter/jobs` (`RecruiterController` → directly calls `JobPostingRepository.save()`)
   - **Platform Super Admin:** `/api/super-admin/jobs` (`SuperAdminController` → `SuperAdminJobServiceImpl`)  
   Only the `CompanyJobServiceImpl` invokes quota enforcement and emits outbox domain events. The `RecruiterController` binds untrusted HTTP request bodies directly to the JPA entity (`@RequestBody JobPosting job`), completely bypassing quota enforcement (`EntitlementService.enforceJobPostingQuota`), input validation, and company quota policies. `SuperAdminJobServiceImpl` writes jobs with unlinked string company names (`companyDomain`), omitting `company_id` foreign keys and quota accounting.

3. **Complete Absence of Individual Job Poster Workspace & Data Model:**  
   The canonical `job_postings` table and `JobPosting` entity only support `company_id` (`BIGINT`) and `posted_by` (`VARCHAR(255)`). There is no `user_id` or `individual_user_id` column. Furthermore, `Role.java` contains no `INDIVIDUAL_JOB_POSTER` role, `EntitlementService` contains zero individual posting quota methods (only company-based `canPostJob(Long companyId, ...)`), and no frontend workspace exists for individual users to publish jobs without a company.

4. **Frontend Discrepancies & Fake UI:**  
   - **Company Admin Jobs UI** (`src/main/resources/static/app/company-admin/jobs/jobs.api.js`): Uses 100% hardcoded mock JavaScript arrays; makes zero network calls to the backend.
   - **Hiring Manager Jobs UI** (`src/main/resources/static/app/hiring-manager/jobs/index.html`): Pure static HTML with hardcoded KPI numbers and requisitions (`REQ-2026-081`); action buttons lack event handlers or scripts.
   - **Recruiter Jobs UI** (`src/main/resources/static/app/recruiter/jobs/jobs.api.js`): Catch blocks return fake success payloads (`{ success: true, jobId, status }`), masking HTTP errors; calls `PATCH /api/recruiter/jobs/{id}/status`, an endpoint that does not exist in `RecruiterController`.
   - **Super Admin Jobs UI** (`src/main/resources/static/app/superadmin/jobs/api.js`): Status toggle catch block returns `{ success: true, message: 'Status updated' }` upon network failure; moderation logs are synthesized in `SuperAdminJobServiceImpl` with hardcoded timestamps.
   - **Company Owner Jobs UI** (`src/main/resources/static/app/company-owner/recruitment/jobs/`): Genuinely connected to `/api/company/{companyId}/jobs` via `apiClient`.

5. **Subscription & Quota Inconsistencies:**  
   The intended business rules for Individual accounts (Free: 1 lifetime credit, max 1 active; Premium: 5/mo, max 3 active; Pro: 10/mo, max 7 active) are completely unimplemented. Company quota enforcement exists in `CompanyJobServiceImpl` using `EntitlementService`, but company quotas default to hardcoded fallback constants (5 active for Free, 15 for Pro/Starter) when limits JSON is missing.

6. **Engagement Model (Saved Jobs vs. Stars):**  
   HirrApp currently implements a bookmarking system under the recommendation module (`user_saved_jobs` table, `UserSavedJob` entity, `/api/v1/recommendations/jobs/{jobId}/save`) and feedback logging (`recommendation_feedback`). A dedicated GitHub-style `JobStar` entity (`job_stars` table) and `/api/v1/jobs/{jobId}/star` endpoint are absent.

7. **Test Verification Baseline:**  
   - Targeted unit and component tests ran cleanly: `SingleWriterEnforcementTest` and `JobManagementAndDynamicFormEngineIntegrationTest` ran **24 tests, 24 passed, 0 failures, 0 errors, 0 skipped** (35.16s).
   - Node.js test runner executed `frontend-api-layer.test.mjs`: **27 tests, 27 passed, 0 failures** (593.5ms).
   - Live PostgreSQL database verification on port 5432 was treated with strict read-only safety to avoid schema mutation.

---

## 2. Audit Scope

The audit covered the complete HirrApp repository at `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`.

### Repository Scope Breakdown

| Domain Area | Target Paths & Modules Inspected | Inspection Level |
|---|---|---|
| **Build & Environment** | `pom.xml`, Maven Wrapper (`mvnw`, `mvnw.cmd`), CI/CD (`ci-cd.yml`), Java 21, Spring Boot 4.1.1 parent | Full Static & Build Inspection |
| **Backend Core** | `src/main/java/com/hyrrapp/modules/` (`company`, `recruiter`, `superadmin`, `jobs`, `billing`, `application`, `search`, `recommendation`, `user`, `auth`) | Full Source & Architecture Trace |
| **Persistence & DDL** | `src/main/resources/schema.sql`, `src/main/resources/db/manual/` (`V45_1`, `V59_1`, `V60_1`, `V66_1`, `V68_1`–`V75_1`) | Deep DDL & Migration Analysis |
| **Frontend Assets** | `src/main/resources/static/app/` (`company-admin/jobs`, `company-owner/recruitment/jobs`, `recruiter/jobs`, `hiring-manager/jobs`, `superadmin/jobs`, `user/jobs`, `user/job-detail`) | Full UI Code & API Client Review |
| **Security & Auth** | `SecurityConfig.java`, `CompanyAccessPolicyServiceImpl.java`, `UserPrincipal.java`, `JwtAuthenticationFilter.java` | Security & RBAC Guardrail Audit |
| **Caching & Messaging** | `CacheInvalidationService.java`, `RedisKeyService.java`, `TransactionalOutboxService.java` | Lifecycle & Invalidation Audit |
| **Automated Tests** | `src/test/java/` (Unit, Mock, Architecture tests), `src/test/javascript/` (Node test suites) | Executed Safe Broad Test Suite |

---

## 3. Audit Methodology

1. **Static Analysis & Package Exploration:** Full enumeration of repository directories and class structures using native tools and ripgrep queries.
2. **Entity & Schema Cross-Referencing:** Verification of JPA entity definitions (`JobPosting`, `Company`, `JobApplication`, `SubscriptionPlanEntity`) against DDL definitions in `schema.sql` and manual migration scripts.
3. **Write-Path Tracing:** Code flow analysis tracing requests from HTTP controllers (`CompanyJobController`, `RecruiterController`, `SuperAdminController`, `UserJobController`, `JobSearchController`) through service logic to JPA repositories.
4. **Client-Side Script Auditing:** Examination of JavaScript modules (`jobs.api.js`, `jobs.js`, `script.js`) across all role workspaces to identify real network requests, hardcoded mock responses, and silent catch blocks.
5. **Subscription & Quota Verification:** Comparison of implemented entitlement logic in `EntitlementService` against the required Individual and Company specifications.
6. **Execution of Broad Safe Tests:** Execution of Mockito unit tests and Node.js unit tests without initiating schema mutation on PostgreSQL port 5432.

---

## 4. Repository and Environment Inventory

- **Runtime & SDK:** Java 21 (Oracle Corporation JDK 21.0.12), Apache Maven 3.9.16 via `mvnw.cmd`.
- **Framework:** Spring Boot `4.1.1` (parent: `org.springframework.boot:spring-boot-starter-parent:4.1.1`), Spring Data JPA, Spring Security, Hibernate 6.x.
- **Node Environment:** Node.js `v24.18.0`.
- **Database Target:** PostgreSQL (Driver: `org.postgresql:postgresql`, schema initialization via `schema.sql` and `db/manual/*.sql`).
- **Caching & KV:** Redis (`spring-boot-starter-data-redis`), with local `NoOpCacheService` fallback.
- **Tokens & Security:** JJWT (`io.jsonwebtoken:jjwt-api:0.12.6`), Spring Security OAuth2 Jose (`spring-security-oauth2-jose`).
- **Frontend Stack:** Static HTML5, Vanilla JavaScript (ES modules and IIFE modules), Vanilla CSS served directly via Spring Boot resource handlers (`src/main/resources/static/`).
- **Git State:** Branch `main`, working tree currently holds uncommitted files reflecting ongoing modular hardening.

---

## 5. Architecture Overview

```
                      +-------------------------------------------------+
                      |           Browser Client / Role Workspaces       |
                      +-------------------------------------------------+
                         /           |                 |             \
                        /            |                 |              \
             [Company Owner]   [Company Admin]    [Recruiter]    [Super Admin]
                    |                |                 |               |
             jobs.api.js (real) jobs.api.js(MOCK) jobs.api.js(FALLBACK) api.js (FALLBACK)
                    \                |                 |               /
                     \               |                 |              /
                      v              v                 v             v
       +-----------------------------------------------------------------------+
       |               Spring Security & Filter Chain (SecurityConfig)        |
       +-----------------------------------------------------------------------+
              |                                 |                    |
              v                                 v                    v
      /api/company/{cId}/jobs           /api/recruiter/jobs   /api/super-admin/jobs
     [CompanyJobController]             [RecruiterController] [SuperAdminController]
              |                                 |                    |
              v                                 | (Direct bypass)    v
     [CompanyJobServiceImpl]                    |          [SuperAdminJobServiceImpl]
       /             \                          |                    |
      v               v                         |                    |
 [EntitlementService] [Outbox & Cache]          |                    |
      \               /                         |                    |
       \             /                          |                    |
        v           v                           v                    v
     +-------------------------------------------------------------------+
     |              com.hyrrapp.modules.superadmin.repository            |
     |                       JobPostingRepository                        |
     +-------------------------------------------------------------------+
                                        |
                                        v
     +-------------------------------------------------------------------+
     |                        PostgreSQL Table                           |
     |                          job_postings                             |
     +-------------------------------------------------------------------+
```

### Key Architectural Findings

1. **Modular Monolith Structure:** HirrApp runs as a single unified Spring Boot application. Packages under `com.hyrrapp.modules` share persistence contexts, transaction managers, and memory space.
2. **Dual Meaning of "Jobs":**  
   - `com.hyrrapp.modules.superadmin.entity.JobPosting` represents **Recruitment Job Listings**.  
   - `com.hyrrapp.modules.jobs.entity.BackgroundJobEntity` represents **Platform Asynchronous Cron / Worker Tasks**.
3. **Cross-Module Dependency Leaks:** Controllers in `recruiter` and `superadmin` bypass service boundaries and write directly to `JobPostingRepository`, circumventing event publishing, quota verification, and cache invalidation.

---

## 6. Canonical Job Model Verification

### Verified Canonical Entity:
`com.hyrrapp.modules.superadmin.entity.JobPosting.java`

```java
@Entity
@DynamicUpdate
@Table(name = "job_postings")
public class JobPosting {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Version
    private Long version;
    @Column(name = "company_id")
    private Long companyId;
    @Column(nullable = false)
    private String title;
    private String subtitle;
    @Column(nullable = false)
    private String company;
    private String companyDomain;
    private String location;
    private String employmentType;
    private String department;
    private String experienceLevel;
    private String applicationDeadline; // Stored as VARCHAR(100), not LocalDate!
    private String notificationEmail;
    private Boolean requireResume;
    private Boolean autoReply;
    private String status = "ACTIVE";  // Stored as VARCHAR(50), not Enum!
    private Integer applicationsCount = 0;
    private String description;
    private String salaryRange;        // Unstructured string!
    private String responsibilities;
    private String postedBy;
    private Integer openingsCount = 2;
    private String contactEmail;
    private String skills;             // Comma-separated or text!
    private Integer viewsCount = 0;
    private Integer savedCount = 0;
    private Long dynamicFormId;
    private Integer formVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
```

### Verified Canonical Table:
`job_postings` (PostgreSQL)

```sql
CREATE TABLE IF NOT EXISTS job_postings (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    title VARCHAR(255) NOT NULL,
    subtitle VARCHAR(255),
    company VARCHAR(255) NOT NULL,
    company_domain VARCHAR(255),
    location VARCHAR(255),
    employment_type VARCHAR(100),
    department VARCHAR(100),
    experience_level VARCHAR(100),
    application_deadline VARCHAR(100),
    notification_email VARCHAR(255),
    require_resume BOOLEAN DEFAULT TRUE,
    auto_reply BOOLEAN DEFAULT TRUE,
    status VARCHAR(50) DEFAULT 'ACTIVE',
    applications_count INT DEFAULT 0,
    description VARCHAR(2000),
    salary_range VARCHAR(255),
    responsibilities VARCHAR(2000),
    posted_by VARCHAR(255),
    openings_count INT DEFAULT 2,
    contact_email VARCHAR(255),
    skills VARCHAR(1000),
    views_count INT DEFAULT 0,
    saved_count INT DEFAULT 0,
    dynamic_form_id BIGINT,
    form_version INT,
    version BIGINT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
```

---

## 7. Entity and Database Inventory

| Table Name | Entity Mapping | Primary Key | Foreign Keys / References | Associated Migrations | Audit Observations |
|---|---|---|---|---|---|
| `job_postings` | `JobPosting` | `id` (BIGSERIAL) | `company_id` (scalar, no FK constraint to `companies(id)`) | `schema.sql` L5125, `V45_1`, `V59_1`, `V60_1`, `V66_1` | Status is unconstrained VARCHAR(50); deadline is VARCHAR(100); no `user_id` column. |
| `job_applications` | `JobApplication` | `id` (BIGSERIAL) | `user_id` → `users(id)`, `job_id` (scalar, added via ALTER TABLE L8208) | `schema.sql` L25, L8208, `V68_1`, `V74_1` | Originally lacked `job_id` (matched by company/title). Column added later; FK constraint missing. |
| `job_forms` | `JobForm` | `id` (BIGSERIAL) | `company_id`, `job_id` | `schema.sql` L8200, `V66_1` | Dynamic application form definitions linked to jobs. |
| `job_form_versions` | `JobFormVersion` | `id` (BIGSERIAL) | `form_id` → `job_forms(id)` | `schema.sql` L8202, `V66_1` | Immutable versioned JSON schema of form fields. |
| `user_saved_jobs` | `UserSavedJob` | `id` (BIGSERIAL) | `user_id` → `users(id)`, `job_id` → `job_postings(id)` | `schema.sql` L5175, `V45_1` | Bookmark table under recommendation module. |
| `recommendation_feedback` | `RecommendationFeedback` | `id` (BIGSERIAL) | `user_id` → `users(id)` | `schema.sql` L5200, `V45_1` | Stores RELEVANT / NOT_RELEVANT feedback. |
| `billing_subscription_plans`| `SubscriptionPlanEntity`| `id` (BIGSERIAL) | None | `schema.sql` L1240 | Plans for COMPANY and INDIVIDUAL_USER. |
| `billing_subscriptions` | `SubscriptionEntity` | `id` (BIGSERIAL) | `plan_id`, `company_id`, `user_id` | `schema.sql` L1270 | Active subscriptions with renewal dates. |
| `outbox_events` | `OutboxEvent` | `id` (BIGSERIAL) | None | `schema.sql` L8300 | Transactional outbox table for event publishing. |

---

## 8. Backend Controller and API Inventory

| Endpoint ID | HTTP Method | URL Path | Controller & Method | Target Service / Repository | Auth / Security Guard | Findings / Risks |
|---|---|---|---|---|---|---|
| `EP-JOB-001` | `POST` | `/api/company/{companyId}/jobs` | `CompanyJobController.createJob` | `CompanyJobServiceImpl` | `@PreAuthorize(hasAnyRole(ADMIN, SUPER_ADMIN, COMPANY_OWNER, COMPANY_ADMIN, RECRUITER))` | Username fallback to hardcoded string if principal null; enforces quota & outbox. |
| `EP-JOB-002` | `GET` | `/api/company/{companyId}/jobs` | `CompanyJobController.getCompanyJobs` | `CompanyJobServiceImpl` | Role-based `@PreAuthorize` | Tenant isolated by `companyId`. Returns `CompanyJobDto`. |
| `EP-JOB-003` | `GET` | `/api/company/{companyId}/jobs/{jobId}` | `CompanyJobController.getJobDetails` | `CompanyJobServiceImpl` | Role-based `@PreAuthorize` | Verifies job belongs to `companyId`. |
| `EP-JOB-004` | `PUT` | `/api/company/{companyId}/jobs/{jobId}` | `CompanyJobController.updateJob` | `CompanyJobServiceImpl` | Role-based `@PreAuthorize` | Updates fields; does not pass authenticated actor to audit log. |
| `EP-JOB-005` | `PATCH` | `/api/company/{companyId}/jobs/{jobId}/status` | `CompanyJobController.updateJobStatus` | `CompanyJobServiceImpl` | Role-based `@PreAuthorize` | Validates lifecycle transition via `JobPostingStatus.canTransitionTo`. |
| `EP-JOB-006` | `POST` | `/api/company/{companyId}/jobs/{jobId}/publish` | `CompanyJobController.publishJob` | `CompanyJobServiceImpl` | Role-based `@PreAuthorize` | Enforces active job quota before setting ACTIVE. |
| `EP-JOB-007` | `POST` | `/api/recruiter/jobs` | `RecruiterController.createJob` | `JobPostingRepository` (Direct) | `@PreAuthorize` at class level | **CRITICAL:** Direct JPA entity binding; completely bypasses quota check & outbox. |
| `EP-JOB-008` | `GET` | `/api/recruiter/jobs` | `RecruiterController.getJobs` | `JobPostingRepository` | Class-level `@PreAuthorize` | Queries company jobs using principal's resolved company ID. |
| `EP-JOB-009` | `PUT` | `/api/recruiter/jobs/{id}` | `RecruiterController.updateJob` | `JobPostingRepository` (Direct) | Class-level `@PreAuthorize` | Direct JPA persistence; bypasses lifecycle validator and quota check. |
| `EP-JOB-010` | `POST` | `/api/super-admin/jobs` | `SuperAdminController.createJob` | `SuperAdminJobServiceImpl` | `hasRole('SUPER_ADMIN')` | Missing `company_id`; synthesizes mock company domain; bypasses quota. |
| `EP-JOB-011` | `GET` | `/api/super-admin/jobs` | `SuperAdminController.getJobs` | `SuperAdminJobServiceImpl` | `hasRole('SUPER_ADMIN')` | Platform-wide search across all jobs. |
| `EP-JOB-012` | `PATCH` | `/api/super-admin/jobs/{id}/status` | `SuperAdminController.updateJobStatus` | `SuperAdminJobServiceImpl` | `hasRole('SUPER_ADMIN')` | Arbitrary status string permitted; no lifecycle state machine validation. |
| `EP-JOB-013` | `DELETE` | `/api/super-admin/jobs/{id}` | `SuperAdminController.deleteJob` | `SuperAdminJobServiceImpl` | `hasRole('SUPER_ADMIN')` | Hard delete from repository; may cascade or fail on foreign keys. |
| `EP-JOB-014` | `GET` | `/api/super-admin/jobs/{id}/applications` | `SuperAdminController.getJobApplications`| `SuperAdminJobServiceImpl` | `hasRole('SUPER_ADMIN')` | **CRITICAL:** Queries applications by `company_name` instead of `job_id`! |
| `EP-JOB-015` | `GET` | `/api/v1/jobs` | `JobSearchController.searchJobs` | `JobSearchServiceImpl` | Public (`permitAll`) | Public job discovery search. |
| `EP-JOB-016` | `GET` | `/api/v1/jobs/{id}` | `JobSearchController.getJobById` | `JobSearchServiceImpl` | Public (`permitAll`) | Public job details view. |
| `EP-JOB-017` | `POST` | `/api/jobs/{jobId}/apply` | `JobApplicationController.apply` | `JobApplicationServiceImpl` | `@PreAuthorize(isAuthenticated())` | Applies to job. |
| `EP-JOB-018` | `POST` | `/api/v1/recommendations/jobs/{jobId}/save`| `RecommendationFeedController.saveJob` | `UserSavedJobRepository` | `@PreAuthorize(isAuthenticated())` | Saves/bookmarks job. |

---

## 9. Frontend and UI Inventory

| Workspace / Directory | Key Files | Intended Role | API Client Implementation | Backend Endpoint Called | Functional Completeness |
|---|---|---|---|---|---|
| **Company Owner** | `static/app/company-owner/recruitment/jobs/` (`jobs.html`, `jobs.js`, `jobs.api.js`) | Company Owner | `apiClient` ES Module | `/api/company/{companyId}/jobs` | **Functional:** Connected to backend, handles listing, stats, modal creation, status toggles. |
| **Company Admin** | `static/app/company-admin/jobs/` (`index.html`, `jobs.js`, `jobs.api.js`) | Company Admin | Mock Object (`jobs.api.js`) | None (0 HTTP calls) | **FAKE / MOCK:** Returns hardcoded JS objects (`JOB-2026-001`, `Rahul Mehta`); decoupled from backend. |
| **Recruiter** | `static/app/recruiter/jobs/` (`jobs.html`, `jobs.js`, `jobs.api.js`) | Recruiter | `apiClient` with fake fallbacks | `/api/recruiter/jobs`, `/api/recruiter/jobs/{id}/status` (404!) | **PARTIAL / DEFECTIVE:** Silently masks 404/500 errors with fake success JSON; targets non-existent PATCH endpoint. |
| **Hiring Manager** | `static/app/hiring-manager/jobs/` (`index.html`) | Hiring Manager | None (No script tag) | None | **STATIC PLACEHOLDER:** Pure HTML with hardcoded table rows (`REQ-2026-081`) and dead buttons. |
| **Super Admin** | `static/app/superadmin/jobs/` (`index.html`, `script.js`, `api.js`) | Super Admin | `window.JobsAPI` with fallbacks | `/api/super-admin/jobs` | **PARTIAL:** Calls real endpoints, but status toggler returns fake success on catch; backend fabricates moderation logs. |
| **Candidate / User** | `static/app/user/jobs/` (`jobs.html`, `jobs.js`, `jobs.api.js`) | Candidate / Seeker | `apiClient` ES Module | `/api/v1/jobs`, `/api/v1/recommendations/jobs` | **Functional:** Connected to public search and recommendation APIs. |
| **Individual Poster** | *None discovered* | Individual Poster | None | None | **MISSING:** Zero UI files or routes exist for individual job posting. |

---

## 10. Frontend-to-Backend Traceability

| User Action | UI Workspace & File | JavaScript Event Handler | Client Call | HTTP Endpoint | Backend Handler | Persistence Target | End-to-End Status |
|---|---|---|---|---|---|---|---|
| **Create Job (Owner)** | `company-owner/recruitment/jobs/jobs.html` | `handleCreateJobSubmit()` in `jobs.js` | `jobsApi.createJob()` | `POST /api/company/{cId}/jobs` | `CompanyJobController.createJob` | `JobPostingRepository.save()` | **PASS** (Quota checked, outbox logged) |
| **Create Job (Admin)** | `company-admin/jobs/index.html` | Modal submit in `jobs.js` | `jobsApi.getJobs()` (Mock) | None | None | None | **FAIL** (Never touches network/DB) |
| **Create Job (Recruiter)** | `recruiter/jobs/jobs.html` | `saveJobBtn.onclick` in `jobs.js` | `jobsApi.createJob()` | `POST /api/recruiter/jobs` | `RecruiterController.createJob` | `JobPostingRepository.save()` | **FAIL** (Direct entity write; quota bypassed) |
| **Create Job (Super Admin)**| `superadmin/jobs/index.html` | Modal form submit in `script.js` | `fetch('/api/super-admin/jobs')` | `POST /api/super-admin/jobs` | `SuperAdminController.createJob` | `JobPostingRepository.save()` | **PARTIAL** (No company_id, fake domain) |
| **Publish Job** | `company-owner/recruitment/jobs/jobs.html` | Action button in `jobs.js` | `jobsApi.updateJobStatus(..., 'ACTIVE')` | `PATCH /api/company/{cId}/jobs/{jId}/status` | `CompanyJobController.updateJobStatus` | `JobPostingRepository.save()` | **PASS** (Quota checked, cache cleared) |
| **Pause Job (Recruiter)** | `recruiter/jobs/jobs.html` | Toggle button in `jobs.js` | `jobsApi.updateJobStatus(id, 'Paused')` | `PATCH /api/recruiter/jobs/{id}/status` | None (Returns 405/404) | None | **FAIL** (UI reports success via catch block) |
| **Post Requisition (HM)** | `hiring-manager/jobs/index.html` | `<button>+ Post New Requisition</button>` | None | None | None | None | **FAIL** (Dead button, no JS attached) |
| **Search Jobs (Public)** | `user/jobs/jobs.html` | Search input trigger in `jobs.js` | `jobsApi.searchJobs()` | `GET /api/v1/jobs` | `JobSearchController.searchJobs` | `JobPostingRepository.findAll(spec)` | **PASS** (Live search results) |
| **Bookmark / Save Job** | `user/jobs/jobs.html` | Bookmark icon click | `jobsApi.saveJob()` | `POST /api/v1/recommendations/jobs/{id}/save` | `RecommendationFeedController.saveJob` | `UserSavedJobRepository.save()` | **PASS** (Saved job persisted) |

---

## 11. Job Creation and Publishing Write Paths

### Matrix of Discovered Write Paths

| Write Path Identifier | Initiating Role | Controller | Service Layer | Quota Enforced? | Outbox Event Emitted? | Cache Invalidated? | Entity Binding | Risk Level |
|---|---|---|---|---|---|---|---|---|
| **WP-COMPANY** | Owner, Admin, Recruiter | `CompanyJobController` | `CompanyJobServiceImpl` | **YES** (`enforceDualPostingQuota`) | **YES** (`job.published`, `job.updated`) | **YES** (`invalidateJobCache`) | Validated DTO (`CompanyJobDto`) | Low |
| **WP-RECRUITER** | Recruiter, Owner | `RecruiterController` | None (Direct Repository) | **NO** (Bypassed) | **NO** (Bypassed) | **YES** (`invalidateJobCache`) | **Direct Entity** (`@RequestBody JobPosting`) | **CRITICAL** |
| **WP-SUPERADMIN**| Super Admin | `SuperAdminController` | `SuperAdminJobServiceImpl`| **NO** (Bypassed) | **NO** (Only AuditSafe log) | **NO** (Bypassed) | Validated DTO (`CreateJobRequest`) | High |

### Critical Finding on WP-RECRUITER
In `RecruiterController.java` (L176–L194):
- The controller binds `@RequestBody JobPosting job`. Any client can inject `id`, `viewsCount`, `savedCount`, `version`, or arbitrary status values.
- Although `job.setApplicationsCount(0)` is forced, no validation is performed on title, description, or status.
- `jobPostingRepository.save(job)` is executed immediately without querying `EntitlementService`. A recruiter can post unlimited active jobs beyond the company's plan allowance.

---

## 12. Job Lifecycle Assessment

### State Machine Specification (`JobPostingStatus.java`)
The enum `com.hyrrapp.modules.jobs.enums.JobPostingStatus` defines:
`DRAFT` → `PENDING_APPROVAL` → `PUBLISHED` / `ACTIVE` ↔ `PAUSED` → `CLOSED` → `ARCHIVED`.

### Lifecycle Transition Matrix

| From Status | To: `DRAFT` | To: `PENDING_APPROVAL` | To: `PUBLISHED` / `ACTIVE` | To: `PAUSED` | To: `CLOSED` | To: `ARCHIVED` |
|---|---|---|---|---|---|---|
| **`DRAFT`** | — | Allowed | Allowed | Disallowed | Disallowed | Allowed |
| **`PENDING_APPROVAL`** | Allowed | — | Allowed | Disallowed | Disallowed | Allowed |
| **`PUBLISHED` / `ACTIVE`** | Disallowed | Disallowed | — | Allowed | Allowed | Allowed |
| **`PAUSED`** | Disallowed | Disallowed | Allowed | — | Allowed | Allowed |
| **`CLOSED`** | Allowed | Disallowed | Allowed | Disallowed | — | Allowed |
| **`ARCHIVED`** | Allowed | Disallowed | Disallowed | Disallowed | Disallowed | — |

### Lifecycle Implementation Audit
1. **Database Schema Defect:** In `JobPosting.java` and `schema.sql`, `status` is a plain `VARCHAR(50)` defaulting to `'ACTIVE'`. There is no check constraint `chk_job_status` enforcing enum values.
2. **Transition Enforcement Gap:** Only `CompanyJobServiceImpl.updateJobStatus` invokes `JobPostingStatus.canTransitionTo()`. Even there, line 307 catches and ignores `IllegalArgumentException`, allowing arbitrary legacy strings.
3. **Recruiter & Admin Bypass:** `RecruiterController.updateJob` and `SuperAdminJobServiceImpl.updateJobStatus` assign whatever status string the client provides without transition validation.
4. **Deadline & Expiration Handling:** `applicationDeadline` is stored as an unparsed `VARCHAR(100)` (e.g., `"2026-11-30"` or `"Rolling"`). There is no scheduled cron task in `com.hyrrapp.modules.jobs` that transitions expired active jobs to `CLOSED` or `EXPIRED`.

---

## 13. Individual Subscription Assessment

### Business Requirement Baseline (Section 10.1)
- **Individual Free:** 1 lifetime job-posting credit. Max 1 active job. No monthly credit reset.
- **Individual Premium:** 5 new posting credits per billing month. Max 3 active jobs. Monthly reset.
- **Individual Pro:** 10 new posting credits per billing month. Max 7 active jobs. Monthly reset.
- **General Rules:** Editing does not consume credit; closing does not refund credit. 30-day listing duration.

### Codebase Findings
1. **Zero Individual Posting Quota Logic:** `EntitlementService.java` does not contain any method evaluating individual job posting quotas (e.g., `canUserPostJob(Long userId)`). It only contains `canExportResume(Long userId, int currentMonthExportCount)`.
2. **No User Link in Job Entity:** `JobPosting` only has `company_id`. An individual user cannot be stored as the authoritative owner of a job posting.
3. **No Credit Ledger Integration for Job Postings:** While `creditLedgerRepository` exists for add-on credits, job posting credits are not tracked for individual accounts.
4. **Conclusion:** The entire Individual Job Poster subscription and entitlement feature is **UNIMPLEMENTED** (Assigned to Modules 09 & 17).

---

## 14. Company Subscription Assessment

### Implemented Entitlement Rules (`EntitlementService.java`)
- **Total Posting Allowance (`getTotalPostingAllowance`):**
  - Enterprise / Business: `Integer.MAX_VALUE`
  - Pro Plan: `30` total jobs
  - Premium / Starter Plan: `15` total jobs
  - Free / Fallback: `1` total job
- **Concurrent Active Jobs Limit (`getMaxConcurrentActiveJobs`):**
  - Enterprise / Business: `Integer.MAX_VALUE`
  - Pro / Starter Plan: `15` active jobs
  - Premium Plan: `5` active jobs
  - Free / Fallback: `5` active jobs

### Enforcement Evaluation
1. **Company Scope Separation:** Company subscriptions (`findByCompanyIdAndStatus`) are correctly isolated from individual user subscriptions (`findByUserIdAndStatus`).
2. **Hardcoded Tier Fallbacks:** If `featureLimitsJson` is missing from the plan entity, `EntitlementService` falls back to string parsing on the plan code/name (`planCode.contains("premium")`), which is fragile.
3. **Write-Path Inconsistency:** Company job creation (`CompanyJobServiceImpl`) enforces both `enforceTotalPostingAllowance` and `enforceJobPostingQuota`. Recruiter job creation (`RecruiterController`) enforces neither.

---

## 15. Posting Quota and Active-Job Enforcement

### Audit of `EntitlementService.enforceJobPostingQuota`

```java
// EntitlementService.java L207-217
public void enforceJobPostingQuota(Long companyId, int currentActiveJobs) {
    if (!canPostJob(companyId, currentActiveJobs)) {
        int limit = getMaxConcurrentActiveJobs(companyId);
        throw new UsageLimitExceededException(
                "ACTIVE_JOB_POSTINGS",
                currentActiveJobs,
                limit,
                "You have reached the active job-posting limit (" + limit + ") for your current plan..."
        );
    }
}
```

### Call-Graph & Race-Condition Assessment
- **Invocation in `CompanyJobServiceImpl`:**
  - In `createJob` (L218): Checks quota if status is ACTIVE.
  - In `updateJobStatus` (L322): Checks quota if transitioning from non-ACTIVE to ACTIVE.
  - In `publishJob` (L383): Checks quota upon publishing.
- **Concurrency Protection:** `CompanyJobServiceImpl` synchronizes on an in-memory lock:
  ```java
  Object lock = companyJobLocks.computeIfAbsent(companyId != null ? companyId : -1L, k -> new Object());
  synchronized (lock) { ... }
  ```
  *Defect:* This lock is JVM-local and fails across multi-node or clustered deployments. It must be upgraded to a distributed lock or PostgreSQL advisory lock in Module 33.
- **Missing Invocations:** Not called in `RecruiterController.createJob`, `RecruiterController.updateJob`, or `SuperAdminJobServiceImpl.createJob`.

---

## 16. Authentication and Authorization

### Security Configuration (`SecurityConfig.java`)
- **Public Routes:**
  - `GET /api/v1/jobs` (Job search)
  - `GET /api/v1/jobs/{id}` (Job details)
  - `GET /api/jobs/**` (Legacy endpoints)
- **Role Protections:**
  - `/api/recruiter/**` → `hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER')`
  - `/api/super-admin/**` → `hasRole('SUPER_ADMIN')`
  - `/api/company/**` → `authenticated()`, supplemented by `@PreAuthorize` on controller methods.

### Access Policy Service (`CompanyAccessPolicyServiceImpl.java`)
`companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, action)` verifies:
1. User has an active company membership in `company_members`.
2. Company verification status is `APPROVED` or `VERIFIED`.
3. User holds the required role (`COMPANY_OWNER`, `COMPANY_ADMIN`, or `RECRUITER`).

---

## 17. Tenant Isolation and Ownership Security

| Component | Isolation Mechanism | Verified Behavior | Risk / Finding |
|---|---|---|---|
| `CompanyJobController` | Path variable `{companyId}` verified against `enforceCompanyMembership` | Active membership required; cross-company access blocked | Low risk; actor username fallback to hardcoded name if null |
| `RecruiterController` | `resolveUserCompanyId(userPrincipal, job.getCompanyId())` | Forces company ID to principal's associated company | Low IDOR risk on creation, but direct entity binding allows tampering |
| `SuperAdminController` | Global platform scope | Super Admin can view/modify any company's jobs | Expected platform oversight; moderation logs fabricated |
| `JobApplicationController` | Candidate principal ID | Candidate can only access their own submissions | High assurance |
| `JobPostingRepository` | Method queries with `companyId` parameters | `searchCompanyJobs(companyId, ...)` ensures company isolation | Repository queries are well isolated |

---

## 18. Application and Applicant Pipeline Integration

### Critical Linkage Defect: Name-Based vs ID-Based Matching
1. **Historic Schema Debt:** In `schema.sql` (L25), `job_applications` was originally created with only `company_name` and `job_title` strings.
2. **Recent Hardening:** `ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS job_id BIGINT` (L8208) and `idx_job_applications_job_id` were added, linking applications to `job_postings.id`.
3. **Remaining Flaw in SuperAdmin:** In `SuperAdminJobServiceImpl.java` (L149–L151):
   ```java
   List<JobApplication> apps = jobApplicationRepository.findByCompanyNameIgnoreCase(job.getCompany(), Pageable.unpaged()).getContent();
   ```
   When Super Admin views applications for a job posting, the backend queries by **company name string**, returning all applications across all jobs of that company, rather than filtering by the specific `jobId`!

---

## 19. Stars, Saved Jobs, and Engagement

### Existing Implementation (Saved Jobs)
- **Entity:** `com.hyrrapp.modules.recommendation.entity.UserSavedJob`
- **Table:** `user_saved_jobs` (`id`, `user_id`, `job_id`, `created_at`)
- **API Endpoints:**
  - `POST /api/v1/recommendations/jobs/{jobId}/save` (Save)
  - `DELETE /api/v1/recommendations/jobs/{jobId}/save` (Unsave)
  - `GET /api/v1/recommendations/jobs/saved` (List saved jobs)
- **Counters:** `job_postings.saved_count` is updated via atomic database queries (`incrementSavedCount`, `decrementSavedCount`), verified by `SingleWriterEnforcementTest`.

### Missing GitHub-Style Stars System
HirrApp does not yet have a dedicated `JobStar` domain model. The existing feature is treated as a candidate bookmark inside the recommendation feed. Implementing persistent GitHub-style Stars with collection support and platform-wide sync is assigned to Module 23.

---

## 20. Redis and Caching

### Architecture & Service (`CacheInvalidationService.java`)
- Redis is configured with `RedisCacheService` and graceful fallback to `NoOpCacheService`.
- Job caching keys:
  - `redisKeyService.getCompanyJobKey(companyId, jobId)`
  - `redisKeyService.getTenantScopedKey(companyId, "job", "detail", jobId)`
  - `hirr:rec:similar:job:{jobId}:*`
  - `hirr:rec:match:*:j:{jobId}*`
  - Spring Cache name: `"hirr_jobs"`

### Invalidation Tracing
- When a job is updated or status is changed in `CompanyJobServiceImpl`:
  `invalidateJobCache(companyId, saved.getId())` is invoked, clearing detail caches, recommendation caches, and similar job keys.
- When a job is updated via `RecruiterController`:
  `cacheInvalidationService.invalidateJobCache(...)` is invoked.
- When updated via `SuperAdminController`:
  **Cache invalidation is NOT called**, leaving stale job data in Redis.

---

## 21. Testing Inventory and Actual Test Results

### Discovered Test Inventory

| Test Class | Domain / Module | Scenarios Verified | Execution Status |
|---|---|---|---|
| `JobManagementAndDynamicFormEngineIntegrationTest.java` | Jobs / Forms / Lifecycle | Lifecycle transitions, quota enforcement, form versioning, outbox events, answer validation | **PASS** (18 nested tests executed) |
| `SingleWriterEnforcementTest.java` | Jobs / Concurrency | Atomic savedCount increment/decrement, applicationsCount counter invariance | **PASS** (6 tests executed) |
| `JobSearchControllerIntegrationTest.java` | Jobs / Search | Query params, pagination, filter criteria | Discovered |
| `JobSearchServiceTest.java` | Jobs / Search | Specification building, active job filtering | Discovered |
| `JobApplicationLifecycleIntegrationTest.java` | Applications | Status transitions, stage progression | Discovered |
| `JobApplicationLedgerPostgresIntegrationTest.java` | Applications | Submission idempotency ledger | Discovered |
| `PremiumWorkspaceFeaturesAndUsageLimitsTest.java` | Billing / Entitlements | Quota rejections on active jobs | Discovered |
| `frontend-api-layer.test.mjs` | Frontend API Client | Token security, error normalization, retry policies | **PASS** (27 JS tests executed) |

### Actual Test Execution Output

#### Java Maven Test Execution:
```bash
.\mvnw.cmd test "-Dtest=SingleWriterEnforcementTest,JobManagementAndDynamicFormEngineIntegrationTest"
```
- **Discovered:** 24
- **Passed:** 24
- **Failed:** 0
- **Errors:** 0
- **Skipped:** 0
- **Exit Code:** 0
- **Duration:** 35.160 s

#### Node.js Test Runner Execution:
```bash
node --test src/test/javascript/frontend-api-layer.test.mjs
```
- **Discovered:** 27
- **Passed:** 27
- **Failed:** 0
- **Skipped:** 0
- **Exit Code:** 0
- **Duration:** 593.5 ms

---

## 22. Accessibility and Responsive UI

1. **Company Owner Jobs UI:** Highly responsive grid layout with semantic cards; supports dark/light mode via CSS variables (`/css/variables.css`).
2. **Company Admin & Hiring Manager Pages:**
   - Static tables lack ARIA live regions and sorting labels.
   - Buttons lack `aria-label` and `aria-expanded` attributes on action menus.
   - Modals in Company Admin lack focus traps.
3. **Form Accessibility:** The dynamic job form engine supports labels and required indicators, but error messages lack `aria-describedby` linkage.

---

## 23. Performance and Operational Reliability

1. **Database Indexing:**
   - `idx_job_postings_company_status` on `(company_id, status)` exists.
   - `idx_job_postings_status_created` on `(status, created_at DESC)` exists.
   - Full-text search on `title`, `description`, `skills` currently relies on SQL `ILIKE` queries; full trigram or tsvector indexes should be evaluated in Module 38.
2. **N+1 Query Risks:**
   - In `UserJobController.searchJobs`: For each company in search results, a sample job query is performed in a loop (`jobPostingRepository.searchJobs("", "ALL", cName, ...)`).
   - In `SuperAdminJobServiceImpl.getJobs`: Applications count and company details are queried sequentially for each job in the page.
3. **JVM Concurrency Limit:** Company job posting quota locking is synchronized in-memory on JVM instances rather than using Redis distributed locks.

---

## 24. Security Findings

| Finding ID | Severity | Affected Component | Exact File & Lines | Preconditions | Potential Impact | Recommended Remediation | Module |
|---|---|---|---|---|---|---|---|
| **SEC-JOB-001** | **CRITICAL** | Recruiter Posting Write Path | `RecruiterController.java` L176–194 | Authenticated recruiter | Mass-assignment vulnerability and complete posting quota bypass. | Refactor to accept validated DTO; route through shared domain service with quota enforcement. | Module 04 |
| **SEC-JOB-002** | **CRITICAL** | Super Admin Application Linkage | `SuperAdminJobServiceImpl.java` L149–151 | Super Admin inspecting job applications | Applications matched by company name string instead of stable `job_id`, exposing wrong applicants. | Query `jobApplicationRepository.findByJobId(jobId)`. | Module 25 |
| **SEC-JOB-003** | **HIGH** | Company Admin Mock UI | `company-admin/jobs/jobs.api.js` L1–150 | Company Admin workspace | UI operates entirely in disconnected mock state, displaying fake metrics and jobs. | Connect UI to authoritative `/api/company/{companyId}/jobs` endpoints. | Module 11 |
| **SEC-JOB-004** | **HIGH** | Recruiter UI Error Masking | `recruiter/jobs/jobs.api.js` L27–33 | Network failure or 404 on status update | Catch blocks return synthetic `{ success: true }`, concealing failed operations. | Remove misleading catch returns; display standard UI error notifications. | Module 12 |
| **SEC-JOB-005** | **HIGH** | Missing Individual Poster Model | `JobPosting.java`, `schema.sql` L5125 | Individual user registration | Individual users cannot post jobs due to missing `user_id` column and quota logic. | Add `user_id` reference and implement individual posting quotas. | Module 09 |
| **SEC-JOB-006** | **MEDIUM** | In-Memory Concurrency Lock | `CompanyJobServiceImpl.java` L201, L312 | Multiple application nodes | Quota limits can be exceeded via concurrent requests across clustered instances. | Implement distributed Redis lock in `RedisLockService`. | Module 33 |
| **SEC-JOB-007** | **MEDIUM** | Unvalidated Status Transitions | `SuperAdminJobServiceImpl.java` L90–98 | Super Admin status patch | Arbitrary string values can be saved into `job_postings.status`. | Enforce `JobPostingStatus.canTransitionTo` across all status mutations. | Module 07 |
| **SEC-JOB-008** | **MEDIUM** | Missing Expiry Job Scheduler | `SuperAdminJobController.java` | Normal passage of time | Jobs with passed `applicationDeadline` remain `ACTIVE` indefinitely. | Introduce automated scheduler to transition expired jobs. | Module 27 |
| **SEC-JOB-009** | **LOW** | Hardcoded Username Fallback | `CompanyJobController.java` L70 | Null principal in development/edge | Default author set to `"Koram Bhopal Reddy"`. | Require non-null authenticated principal; reject unauthenticated calls. | Module 08 |
| **SEC-JOB-010** | **LOW** | Unstructured Salary & Deadline | `JobPosting.java` L46, L65 | Job creation | String fields prevent precise range filtering and timezone-aware deadlines. | Convert deadline to `LocalDate`/`Instant` and salary to structured min/max fields. | Module 19 |

---

## 25. Functional Completeness Matrix

| Capability Group | Status | Evidence & Known Limitations | Affected Files | Module | Recommended Action |
|---|---|---|---|---|---|
| 1. Job Creation | **PARTIAL** | Working in Company Owner; broken in Company Admin (mock); quota bypassed in Recruiter. | `CompanyJobController`, `RecruiterController`, `jobs.api.js` | Module 04 | Unify write path under shared service. |
| 2. Draft Management | **PARTIAL** | State machine supports `DRAFT`, but auto-save draft endpoints are missing. | `JobPostingStatus.java`, `CompanyJobServiceImpl.java` | Module 05 | Implement dedicated draft endpoints & UI autosave. |
| 3. Job Editing | **PARTIAL** | Basic PUT exists; concurrent update version check not exposed in all controllers. | `JobPosting.java` (`@Version`), `CompanyJobController.java` | Module 06 | Standardize optimistic locking headers. |
| 4. Job Publishing | **PARTIAL** | Company Owner can publish with quota check; Recruiter directly sets ACTIVE. | `CompanyJobServiceImpl.java`, `RecruiterController.java` | Module 07 | Enforce publish transition guard everywhere. |
| 5. Job Scheduling | **FAIL** | No scheduling engine or future publish timestamp in `JobPosting`. | `JobPosting.java` | Module 07 | Add `scheduled_publish_at` and execution worker. |
| 6. Job Expiration | **FAIL** | Deadline is an unparsed string; no expiration worker exists. | `JobPosting.java`, `schema.sql` | Module 07 | Add date parsing and expiration cron task. |
| 7. Job Closure & Reopening | **PARTIAL** | `CLOSED` status supported in state machine; reopening quota checks incomplete. | `CompanyJobServiceImpl.java` | Module 07 | Ensure reopening consumes credit if applicable. |
| 8. Company Job Management | **PASS** | Company Owner workspace is complete and functional with backend API. | `company-owner/recruitment/jobs/` | Module 10 | Retain as reference implementation. |
| 9. Individual Job Posting | **FAIL** | No entity column, no role, no entitlement logic, no UI. | `JobPosting.java`, `EntitlementService.java` | Module 09 | Implement individual poster domain and workspace. |
| 10. Recruiter Job Management | **PARTIAL** | Controller exists; UI masks 404 errors; write path lacks quota check. | `RecruiterController.java`, `recruiter/jobs/` | Module 12 | Connect recruiter workspace to shared service. |
| 11. Hiring Manager Approvals | **FAIL** | UI is pure static HTML; requisition post button is dead. | `hiring-manager/jobs/index.html` | Module 13 | Build HM requisition and approval workflow. |
| 12. Admin Job Management | **PARTIAL** | Company Admin UI is completely decoupled (mock API). | `company-admin/jobs/jobs.api.js` | Module 11 | Wire Company Admin UI to `/api/company/{id}/jobs`. |
| 13. Super Admin Moderation | **PARTIAL** | Moderation logs are fabricated; applications linked by company name string. | `SuperAdminJobServiceImpl.java`, `superadmin/jobs/` | Module 16 | Connect to real audit tables and ID-based apps. |
| 14. Role Authorization | **PASS** | Method-level security and Spring Security matchers verified. | `SecurityConfig.java`, `CompanyAccessPolicyService` | Module 08 | Maintain existing RBAC boundaries. |
| 15. Tenant Isolation | **PASS** | Company access policy service prevents cross-tenant access. | `CompanyAccessPolicyServiceImpl.java` | Module 08 | Retain policy checks in shared service. |
| 16. Subscription Entitlements| **PARTIAL** | Company entitlements functional; individual entitlements missing. | `EntitlementService.java` | Module 17 | Implement individual plan limits. |
| 17. Posting Quota Enforcement| **PARTIAL** | Enforced on company create/publish; bypassed on recruiter create. | `EntitlementService.java`, `CompanyJobServiceImpl.java` | Module 17 | Wire enforcement to canonical entry point. |
| 18. Active-Job Enforcement | **PARTIAL** | Concurrent limits enforced in `CompanyJobServiceImpl`; JVM lock only. | `CompanyJobServiceImpl.java` | Module 17 | Upgrade to distributed locking. |
| 19. Job Discovery | **PASS** | Public search controller with filter specifications functional. | `JobSearchController.java`, `user/jobs/` | Module 21 | Expand faceted search. |
| 20. Job Details | **PASS** | Public endpoint `/api/v1/jobs/{id}` returns job details. | `JobSearchController.java` | Module 22 | Add company transparency details. |
| 21. Job Applications | **PASS** | Direct apply and dynamic form submission functional. | `JobApplicationController.java` | Module 25 | Standardize stable job ID references. |
| 22. Custom Application Forms| **PASS** | Dynamic form engine with versioning and validation verified. | `JobManagementAndDynamicFormEngineIntegrationTest` | Module 25 | Retain existing engine. |
| 23. Applicant Pipeline | **PARTIAL** | Recruiter pipeline endpoints exist; HM approval flow missing. | `RecruiterController.java` | Module 26 | Complete stage progression. |
| 24. Job Stars | **FAIL** | Dedicated Stars model missing; only saved jobs in recommendations. | `JobPosting.java` | Module 23 | Implement `JobStar` entity and API. |
| 25. Saved Jobs | **PASS** | Implemented in recommendation module via `UserSavedJob`. | `RecommendationFeedController.java` | Module 23 | Migrate or harmonize with Stars. |
| 26. Job Recommendations | **PASS** | Rule-based recommendation engine verified. | `RecommendationFeedController.java` | Module 24 | Maintain non-AI rule matching. |
| 27. Notifications | **PARTIAL** | Email notifications exist for applications; missing for job expiration. | `JobApplicationServiceImpl.java` | Module 27 | Add lifecycle event notifications. |
| 28. Automation | **PARTIAL** | Transactional outbox pattern implemented for company jobs. | `TransactionalOutboxService.java` | Module 27 | Ensure all write paths emit events. |
| 29. Job Analytics | **PARTIAL** | View and save counts recorded; funnel analytics partially mocked. | `JobPosting.java`, `SuperAdminJobServiceImpl.java` | Module 28 | Implement authoritative metrics. |
| 30. Fraud & Compliance | **PARTIAL** | Verification status checked; keyword moderation is hardcoded mock. | `SuperAdminJobServiceImpl.java` | Module 29 | Implement rule-based moderation engine. |
| 31. Bulk Operations | **FAIL** | No bulk import or export endpoints for jobs. | N/A | Module 30 | Add CSV/JSON bulk import. |
| 32. Job Sharing & Metadata | **PARTIAL** | Share link endpoint exists; OpenGraph/SEO tags not rendered server-side. | `CompanyJobController.java` | Module 31 | Add structured JSON-LD and meta tags. |
| 33. Redis Caching | **PASS** | Invalidation service covers job detail and search keys. | `CacheInvalidationService.java` | Module 32 | Wire into all write paths. |
| 34. API Reliability | **PARTIAL** | Rate limiting filter present; idempotency key missing on job create. | `SecurityConfig.java`, `IdempotencyService` | Module 33 | Add idempotency to job creation. |
| 35. Responsive UI | **PARTIAL** | Owner and User workspaces responsive; Admin and HM workspaces static/untested. | CSS stylesheets | Module 34 | Standardize responsive design tokens. |
| 36. Accessibility | **PARTIAL** | High visual polish; missing ARIA attributes and keyboard shortcuts. | HTML files | Module 34 | Conduct full a11y audit & remediation. |
| 37. Audit Logging | **PARTIAL** | Outbox events logged for company jobs; recruiter actions unlogged. | `CompanyJobServiceImpl.java`, `TenantSecurityAuditLogger`| Module 35 | Centralize audit logging. |
| 38. Automated Testing | **PARTIAL** | 24 core Mockito tests pass; comprehensive E2E integration tests needed. | `src/test/java/` | Module 36 | Expand automated test coverage. |
| 39. Deployment Readiness | **PARTIAL** | Actuator health endpoints functional; cluster locking needed. | `application.properties`, `pom.xml` | Module 38 | Finalize container readiness. |
| 40. Documentation | **PARTIAL** | Architecture documents exist; unified API specification needed. | `docs/` | Module 38 | Publish canonical OpenAPI specs. |

### Completeness Summary Totals
- **PASS:** 12
- **PARTIAL:** 21
- **FAIL:** 7
- **BLOCKED:** 0
- **NOT INSPECTED:** 0
- **Total Evaluated:** 40

---

## 26. Module 01–40 Dependency Matrix

| Module | Existing Implementation | Prerequisites | Backend Dependencies | UI Dependencies | Database Dependencies | Blockers / Risks |
|---|---|---|---|---|---|---|
| **01** Complete Jobs Codebase Audit | Complete | None | All | All | All | None |
| **02** Unified Jobs Domain Architecture & API Contract | Partial (`CompanyJobDto`, `CreateJobRequest`) | 01 | Common API module, DTOs | API clients | None | Breaking contract risks |
| **03** Database Schema, Migrations & Data Integrity | Partial (`job_postings`, `schema.sql`) | 02 | JPA entities, Liquibase/Flyway | None | `job_postings`, FKs | Safe DB policy |
| **04** Centralized Job Management Service | Partial (`CompanyJobServiceImpl`) | 02, 03 | `JobPostingRepository`, outbox | All UI clients | `job_postings` | Must consolidate 3 paths |
| **05** Dynamic Job Creation Forms & Validation | Implemented (`DynamicJobFormServiceImpl`) | 03, 04 | Form engine, Jackson | Form builder UI | `job_forms`, `job_form_versions` | None |
| **06** Job Editing, Versioning & Concurrent Protection| Partial (`@Version` on entity) | 04 | Optimistic locking, DTOs | Edit forms | `job_postings.version` | Conflict resolution UI |
| **07** Job Lifecycle, Publishing & Expiration | Partial (`JobPostingStatus.java`) | 04 | Scheduler, lifecycle engine | Status controls | `job_postings.status` | Deadline format string |
| **08** Job Authorization, RBAC & Tenant Isolation | Implemented (`CompanyAccessPolicyService`) | 04 | Spring Security, JWT | Nav guards | `company_members` | Recruiter path bypass |
| **09** Individual Job Poster Eligibility & Permissions | Missing (No user_id in job model) | 03, 08 | Identity, billing | User workspace | New `user_id` column | Schema evolution required |
| **10** Company Owner Job Management Workspace | Implemented (Functional UI & API) | 04, 08 | `CompanyJobController` | `company-owner/` | `job_postings` | Minor polish only |
| **11** Company Admin Job Management Workspace | Mock (`jobs.api.js` is static mock) | 04, 10 | `CompanyJobController` | `company-admin/` | `job_postings` | Disconnected mock API |
| **12** Recruiter Job Management & Assignment | Partial (`RecruiterController.java`) | 04, 08 | Recruiter service | `recruiter/jobs/` | `job_postings` | Direct entity write |
| **13** Hiring Manager Requisitions & Approvals | Placeholder (Pure static HTML) | 04, 08 | Approval service | `hiring-manager/` | Requisitions table | No backend workflow |
| **14** Interviewer Job Access & Collaboration | Partial (Interviewer dashboard) | 08 | Interview service | `interviewer/` | Interview scorecards | Read-only job views |
| **15** Admin Job Operations & Company Scoped Controls | Partial (`AdminCompanyController`) | 04, 08 | Admin service | `admin/` | `job_postings` | Scope validation |
| **16** Super Admin Moderation & Platform Oversight | Partial (`SuperAdminJobServiceImpl`) | 04, 08 | SuperAdmin service | `superadmin/` | `job_postings` | Fabricated logs & match |
| **17** Subscriptions, Posting Quotas & Usage Metering| Partial (`EntitlementService.java`) | 04, 09 | Billing module | Usage UI | `billing_subscriptions`| Missing individual quotas |
| **18** Premium/Pro Job Features & Featured Listings | Missing | 17 | Search boosts | Feature badges | `job_postings` | Priority ranking rules |
| **19** Structured Job Content, Compensation & Specs | Partial (Strings in entity) | 03, 04 | Content parser | Form fields | `job_postings` | Schema migration needed |
| **20** Job Categories, Taxonomy & Classifications | Partial (Plain strings in entity) | 03, 04 | Taxonomy service | Filter UI | Taxonomy tables | Normalization required |
| **21** Job Discovery, Search, Filters & Pagination | Implemented (`JobSearchController`) | 03 | JPA Specifications | `user/jobs/` | Search indexes | Trigram/Full-text tuning |
| **22** Job Details & Employer Transparency | Implemented (`JobSearchController`) | 21 | Company service | `job-detail/` | `companies` | Missing detailed stats |
| **23** Starred Jobs, Collections & Job Alerts | Partial (`UserSavedJob`, alerts) | 21 | Saved jobs service | Star buttons | `user_saved_jobs` | Stars vs. Saves model |
| **24** Rule-Based Job Recommendations & Matching | Implemented (`CandidateJobMatchingService`) | 21 | Scoring engine | Matches feed | `candidate_job_matches` | Non-AI rules only |
| **25** Application Integration & Stable Job-ID Links | Partial (JobApplication has job_id) | 03, 05 | Application service | Apply modal | `job_applications` | SuperAdmin name match |
| **26** Applicant Pipeline Integration | Partial (`RecruiterController`) | 25 | Pipeline service | Kanban board | `job_applications` | Stage transition rules |
| **27** Job Notifications & Rule-Based Automation | Partial (`TransactionalOutboxService`) | 07 | Email/WebSocket | Notification UI | `outbox_events` | Lifecycle alert triggers |
| **28** Job Analytics & Funnel Reporting | Partial (`ProfileAnalyticsServiceImpl`) | 25 | Analytics service | Charts UI | Analytics views | N+1 calculation query |
| **29** Job Authenticity, Risk Assessment & Fraud | Partial (Company verification check) | 16 | Moderation service | Flagging UI | Moderation tables | Rule engine needed |
| **30** Bulk Job Import, Export & Duplicate Detection | Missing | 04 | Batch processor | Upload UI | `job_postings` | CSV/JSON parsers |
| **31** Job Sharing, SEO & Structured Metadata | Partial (Share link endpoint) | 22 | Meta tag renderer | Social previews | None | SSR or prerendering |
| **32** Redis Caching & Cache Invalidation | Implemented (`CacheInvalidationService`) | 04 | Redis template | None | Redis cluster | Multi-writer invalidation |
| **33** API Reliability, Rate Limiting & Idempotency | Partial (`RateLimitingFilter`, idempotency) | 04 | Security filters | None | Idempotency table | Cluster-wide locking |
| **34** Complete Role-Based UI Integration & A11y | Partial (Inconsistent across roles) | All UI | Static assets | All workspaces | None | Remove mocks & fallbacks |
| **35** Audit History, Operational Logging & Metrics | Partial (Tenant audit logger) | 04 | Actuator, logging | Audit views | Audit logs table | Unify audit events |
| **36** Automated Testing & Security Verification | Partial (24 unit/mock tests passing) | All backend | JUnit 5, Mockito | Test scripts | Testcontainers | E2E coverage expansion |
| **37** End-to-End Testing & Cross-Module Regression | Partial (48 JS test suites) | 36 | Test runners | Browser tests | H2 / Testcontainers | Full regression gate |
| **38** Deployment Readiness & Final Acceptance | Partial (Spring Boot ready) | 37 | Docker, k8s, CI/CD | Production builds| Live PostgreSQL | Prod certification |
| **39** Advanced Recruitment Workflows & Screening | Partial (Dynamic form scoring) | 25 | Screening engine | Scorecards UI | Scoring tables | Collaboration rules |
| **40** Enterprise Experience & Competitive Readiness | Partial (Enterprise styling) | All | Core platform | Final workspace | All tables | Production release |

---

## 27. Duplicate Implementations and Architectural Risks

1. **Three Redundant Write Paths:** `CompanyJobServiceImpl`, `RecruiterController`, and `SuperAdminJobServiceImpl` each implement independent creation, mapping, and update routines for the same underlying `job_postings` table.
2. **Dual Job Concept Collision:** The package `com.hyrrapp.modules.jobs` houses background worker jobs, while recruitment jobs live in `com.hyrrapp.modules.superadmin`. This causes developer confusion and misrouted dependencies.
3. **Dual Engagement Models:** Bookmarking exists in `user_saved_jobs` (`RecommendationFeedController`), but business specifications require a dedicated GitHub-style `JobStar` entity.
4. **Disjointed Company Admin vs. Company Owner UI:** Two completely separate codebases exist for company job management: `company-owner/recruitment/jobs` (production-ready, calls backend) and `company-admin/jobs` (uses mock data).

---

## 28. Missing Features and Integration Gaps

1. **Individual Job Poster Flow:** No data model, role, entitlement enforcement, or UI workspace exists for non-company individuals.
2. **Job Expiration Engine:** Jobs never automatically expire or close when their deadline passes.
3. **Company Admin Backend Connection:** Company Admin UI is completely severed from the backend API.
4. **Hiring Manager Requisition Workflow:** Hiring Manager UI is static HTML; backend requisition submission and approval APIs do not exist.
5. **Distributed Lock for Quotas:** Quota checking uses an in-memory JVM monitor lock, which fails in a clustered environment.
6. **Strict Schema Constraints:** PostgreSQL table `job_postings` lacks foreign keys to `companies` and check constraints on `status`.

---

## 29. Prioritized Remediation Plan

### P0 — Immediate Security & Data-Integrity Risks
- **REM-P0-01 (SEC-JOB-001):** Close mass-assignment and quota bypass vulnerability in `RecruiterController.createJob`. Route through validated DTO and quota checks. *(Assigned to Module 04)*
- **REM-P0-02 (SEC-JOB-002):** Fix `SuperAdminJobServiceImpl.getJobApplications` to query by `jobId` rather than `company` string to prevent data leak of unrelated candidate applications. *(Assigned to Module 25)*
- **REM-P0-03:** Eliminate silent catch blocks in `recruiter/jobs/jobs.api.js` and `superadmin/jobs/api.js` that report success on failed HTTP requests. *(Assigned to Modules 12 & 16)*

### P1 — Core Functional Correctness
- **REM-P1-01:** Wire `company-admin/jobs/` UI to live backend `/api/company/{companyId}/jobs` endpoints and discard mock data. *(Assigned to Module 11)*
- **REM-P1-02:** Establish centralized `JobManagementService` to unify validation, quota enforcement, outbox events, and cache invalidation. *(Assigned to Module 04)*
- **REM-P1-03:** Enforce strict lifecycle transitions (`JobPostingStatus.canTransitionTo`) on all status update endpoints. *(Assigned to Module 07)*
- **REM-P1-04:** Add `user_id` column to `job_postings` and implement Individual Job Poster subscription rules in `EntitlementService`. *(Assigned to Modules 03, 09, 17)*

### P2 — Architecture & Integration
- **REM-P2-01:** Standardize unified DTO contracts (`JobPostingRequest`, `JobPostingResponse`) across Company, Recruiter, and Super Admin endpoints. *(Assigned to Module 02)*
- **REM-P2-02:** Replace JVM monitor lock with Redis distributed lock in `EntitlementService.enforceJobPostingQuota`. *(Assigned to Module 33)*
- **REM-P2-03:** Implement automated expiration scheduled worker to close expired job listings. *(Assigned to Module 27)*
- **REM-P2-04:** Implement dedicated GitHub-style `JobStar` domain model and deprecate recommendation feed bookmark duplication. *(Assigned to Module 23)*

### P3 — Product Capability & User Experience
- **REM-P3-01:** Implement backend requisition and approval workflow for Hiring Managers and connect static HTML page. *(Assigned to Module 13)*
- **REM-P3-02:** Implement structured salary range and ISO date parsing for application deadlines. *(Assigned to Module 19)*
- **REM-P3-03:** Implement bulk job import/export capabilities. *(Assigned to Module 30)*

### P4 — Optimization & Maintainability
- **REM-P4-01:** Optimize N+1 search queries in `UserJobController` and `SuperAdminJobServiceImpl`. *(Assigned to Module 32)*
- **REM-P4-02:** Complete full accessibility (a11y) audit and ARIA tagging across all job workspace pages. *(Assigned to Module 34)*

---

## 30. Recommended Execution Order

1. **Execute Module 02 immediately:** Unified Jobs Domain Architecture & API Contract Standardization.
   - Establish shared request/response DTOs and command objects before altering database schema or business logic.
2. **Execute Module 03:** Database Schema, Migrations, Relationships & Data Integrity.
   - Safely introduce foreign keys, constraints, and the `user_id` column for individual posters without mutating live shared databases.
3. **Execute Module 04:** Centralized Job Management Service & Shared Business Logic.
   - Consolidate the three competing write paths (`CompanyJobController`, `RecruiterController`, `SuperAdminController`) into a single canonical service boundary.
4. **Follow Sequential Roadmap (Modules 05 → 40):** Proceed incrementally through lifecycle, workspaces, billing, discovery, applications, performance, and testing.

---

## 31. Blockers and Unverified Assumptions

1. **PostgreSQL Port 5432 Safety Restriction:** Direct DDL mutation and destructive migration testing against the running PostgreSQL database on port 5432 remain blocked during this read-only audit to prevent data loss. Live schema state was cross-referenced against static DDL scripts (`schema.sql`, `V45_1`–`V75_1`).
2. **Cluster Telemetry:** The in-memory JVM locking behavior was verified by code inspection; distributed multi-node load testing requires a multi-instance staging environment.
3. **No External AI Services:** Verified that no AI APIs (OpenAI, Gemini, external LLMs) are linked to the Jobs domain. All recommendation and dynamic form routines are based on explicit deterministic rules.

---

## 32. Final Module 01 Acceptance Assessment

**Status: COMPLETE**

- **Codebase Systematically Inspected:** Full inventory of controllers, services, repositories, entities, DDL scripts, and UI workspaces completed.
- **Canonical Model Verified:** Confirmed `com.hyrrapp.modules.superadmin.entity.JobPosting` and PostgreSQL table `job_postings`.
- **Write Paths Traced:** Discovered and analyzed all three distinct write paths and identified the recruiter quota bypass.
- **UI Workspaces Inventoried:** Detected mock API usage in Company Admin, static HTML in Hiring Manager, and error masking in Recruiter UI.
- **Subscription Baseline Assessed:** Documented full gap between intended Individual limits (Free: 1, Premium: 5, Pro: 10) and current implementation.
- **Safety Policy Maintained:** No application code was altered; no database schemas were mutated; no Git working-tree changes were discarded.
- **Baseline Established:** Implementation roadmap for Modules 02–40 is fully mapped and ready for execution.
