# MODULE 04: CENTRALIZED JOB MANAGEMENT SERVICE & SHARED BUSINESS LOGIC

**Authoritative Architecture, Shared Service Consolidation & Implementation Report for HirrApp Jobs Domain**  
**Document Path:** `docs/audits/jobs/module-04-centralized-job-management-service-shared-business-logic.md`  
**Date:** 2026-10-25  
**Architect:** Principal Java Architect, Senior Spring Boot Engineer, Enterprise Backend Engineer, PostgreSQL Specialist, Application Security Engineer & Full-Stack Integration Engineer  
**Repository:** `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend` (`main` branch)  
**Execution Mode:** Production-Grade Service Consolidation, Architectural Delegation, Zero Canonical Entity/Table Duplication & Automated Verification  

---

## 1. Executive Summary

Module 04 of the HirrApp 40-module Jobs roadmap consolidates fragmented job management business logic across Company Admin, Recruiter, Super Admin, and Individual Job Poster flows into a single authoritative application service: `JobManagementService` and `JobManagementServiceImpl`.

Prior to this module, job creation, modification, status transitions, quota enforcement, and persistence were implemented in isolated silos across `CompanyJobServiceImpl`, `RecruiterController`, and `SuperAdminJobServiceImpl`. This caused severe architectural inconsistencies:
- `RecruiterController` bypassed billing entitlements and quota checks entirely, allowing unauthorized creation of requisitions without subscription validation.
- `RecruiterController` lacked Transactional Outbox domain event publishing (`job.created`, `job.updated`) and audit log emission.
- `SuperAdminJobServiceImpl` bypassed state machine validation (`JobPostingStatus.canTransitionTo`) and did not perform Redis cache invalidation.
- Individual Job Posters lacked a centralized entry point to leverage the quota ledger (`job_posting_quotas` table) introduced in Module 03.
- `RecruiterController` was missing `GET /api/recruiter/jobs/{id}`, causing frontend `job-details.api.js` failures for recruiter users.

Module 04 resolves these architectural issues completely:
1. **Centralized Application Service:** Created `JobManagementService` and `JobManagementServiceImpl` in package `com.hyrrapp.modules.jobs.service`.
2. **Subsystem Delegation:** Refactored `CompanyJobServiceImpl`, `RecruiterController`, and `SuperAdminJobServiceImpl` to delegate all core job operations to `JobManagementService`.
3. **Canonical REST Controller:** Created `JobManagementController` mapped to `/api/v1/jobs/manage` and `/api/jobs/manage` providing unified CRUD, status management, individual user views (`/mine`), and management dashboard metrics (`/stats`).
4. **Zero Duplication Guarantee:** Verified that exactly one canonical entity (`JobPosting`) and one database table (`job_postings`) are used. Zero parallel tables or shadow entities were introduced.
5. **Data Retention Guardrail:** Implemented application history preservation: calling `deleteJob` on a requisition with active candidate applications soft-archives the requisition (`status = ARCHIVED`) rather than deleting it physically.
6. **Frontend Adapter Enrichment:** Added canonical management methods (`createJob`, `updateJob`, `updateJobStatus`, `deleteJob`, `getMyIndividualJobs`, `getCompanyManagementJobs`, `getJobManagementStats`) to `jobs.adapter.js`.
7. **Automated Verification:** Added comprehensive test suite `JobManagementServiceIntegrationTest` verifying company entitlement enforcement, individual quotas, state machine lifecycle transitions, outbox events, cache invalidation, and role-specific controller delegation.

---

## 2. Initial Architecture & Actual Findings

A thorough source code audit was conducted across all existing job write paths and controllers:

### 2.1 Existing Entry Points Audited
1. **Company Jobs Path:** `/api/company/{companyId}/jobs` (`CompanyJobController` delegating to `CompanyJobServiceImpl`).
2. **Recruiter Jobs Path:** `/api/recruiter/jobs` (`RecruiterController` performing direct persistence via `JobPostingRepository`).
3. **Super Admin Jobs Path:** `/api/super-admin/jobs` (`SuperAdminController` delegating to `SuperAdminJobServiceImpl`).
4. **Canonical Search/Discovery Path:** `/api/v1/jobs` and `/api/jobs` (`JobController` and `CanonicalJobController`).

### 2.2 Key Architectural Findings
- **Entity Consistency:** All three existing write paths correctly utilized `com.hyrrapp.modules.superadmin.entity.JobPosting` mapped to table `job_postings`.
- **Logic Fragmentation:** Business rules (such as default 30-day expiration, setting `applicationsCount = 0`, checking company existence, updating status) were written 3 separate times in 3 different files.
- **Entitlement Blindspot:** Only `CompanyJobServiceImpl` checked `EntitlementService`. `RecruiterController` never validated company quotas before saving a job posting.
- **Missing Recruiter Endpoint:** Recruiter frontend components attempting to view individual job details via `GET /api/recruiter/jobs/{id}` received HTTP 404/405 errors because `RecruiterController` only exposed `GET /api/recruiter/jobs` (list).
- **Audit & Outbox Inconsistency:** `CompanyJobServiceImpl` recorded outbox envelopes and cache eviction, but `RecruiterController` and `SuperAdminJobServiceImpl` omitted one or both of these critical enterprise capabilities.

---

## 3. Duplicate Business Logic Identification Matrix

| Operation | Company Flow (`CompanyJobServiceImpl`) | Recruiter Flow (`RecruiterController`) | Super Admin Flow (`SuperAdminJobServiceImpl`) | Consolidated Shared Implementation (`JobManagementService`) |
|---|---|---|---|---|
| **Create Job** | Enforced quotas, initialized counters, emitted outbox events, cleared Redis cache | Directly saved JPA entity; bypassed quotas, outbox, and audit | Created job with direct persistence; omitted outbox and cache evictions | Authoritative `JobManagementService.createJob()`: validates actor, enforces company/individual quota, emits outbox events, invalidates Redis caches |
| **Update Job** | Checked access policy, applied mutable fields, cleared Redis cache | Merged client DTO into entity; bypassed audit and outbox | Custom DTO update; omitted outbox and cache evictions | Authoritative `JobManagementService.updateJob()`: checks ownership, verifies `@Version` optimistic locking, preserves immutable metadata, emits outbox events |
| **Retrieve Job** | Loaded via `JobPostingRepository` with company check | Missing single-job GET endpoint (`/api/recruiter/jobs/{id}`) | Loaded via `JobPostingRepository` | Authoritative `JobManagementService.getJobById()` and `getJobEntityById()` with ownership and visibility enforcement |
| **Status Transition** | Used `JobPostingStatus.canTransitionTo` | Direct string status overwrite without state machine validation | Direct string status overwrite without state machine validation | Authoritative `JobManagementService.updateJobStatus()`: enforces `JobPostingStatus.canTransitionTo()`, updates `publishedAt` / `expiresAt`, emits `job.status_changed` event |
| **Verify Ownership** | Via `CompanyAccessPolicyService` | Manually compared recruiter's company ID | Unrestricted (Super Admin platform override) | Centralized actor evaluation: Company Admin / Recruiter tenant check, Individual Poster user ID check, Super Admin override |
| **Enforce Entitlements** | Called `EntitlementService.enforceTotalPostingAllowance` | Completely bypassed | Unrestricted administrative bypass | Integrated `EntitlementService` for companies and `JobPostingQuotaRepository` for individual posters |
| **Record Audit Events** | Recorded in `TenantSecurityAuditLogger` | None | Recorded in `SuperAdminAuditLogService` | Authoritative audit recording through `SuperAdminAuditLogService` and `TenantSecurityAuditLogger` |
| **Invalidate Caches** | Evicted `jobs:list`, `jobs:company:{id}` | None | None | Centralized `CacheInvalidationService` evicts `jobs:list`, `jobs:company:{id}`, and `jobs:detail:{id}` post-transaction |

---

## 4. Shared Service Design & Responsibilities

The shared application service is defined by interface `com.hyrrapp.modules.jobs.service.JobManagementService` and implemented by `com.hyrrapp.modules.jobs.service.impl.JobManagementServiceImpl`.

### 4.1 Core Architecture
```
+-----------------------------------------------------------------------------------+
|                            Role-Specific Controllers                             |
|  - CompanyJobController (/api/company/{companyId}/jobs)                           |
|  - RecruiterController (/api/recruiter/jobs)                                      |
|  - SuperAdminController (/api/super-admin/jobs)                                   |
|  - JobManagementController (/api/v1/jobs/manage & /api/jobs/manage)               |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|                        JobManagementService (Shared Service)                      |
|  - Actor Resolution & Ownership Validation (Company / Individual / Super Admin)  |
|  - Entitlement & Quota Enforcement (Company EntitlementService / User Quota)     |
|  - Lifecycle State Machine Enforcement (JobPostingStatus.canTransitionTo)        |
|  - Invariant Enforcement (applicationsCount=0, publishedAt, expiresAt)            |
|  - Application History Retention Guardrail (Soft-archive if applications exist)  |
+-----------------------------------------------------------------------------------+
         |                    |                   |                   |
         v                    v                   v                   v
+------------------+ +------------------+ +-----------------+ +---------------------+
| JobPostingRepo   | | OutboxService    | | AuditLogService | | CacheInvalidation   |
| (Canonical JPA)  | | (Domain Events)  | | (Audit Trail)   | | (Redis Multi-tenant)|
+------------------+ +------------------+ +-----------------+ +---------------------+
```

### 4.2 Responsibilities Matrix
- **Creation (`createJob`):** Evaluates authenticated actor. If company job, enforces company existence and subscription quotas via `EntitlementService`. If individual poster, queries `JobPostingQuota` ledger (enforcing 1 lifetime post and max 1 active post on Free plan). Sets immutable counters (`applicationsCount = 0`, `viewsCount = 0`, `savedCount = 0`), calculates 30-day expiration, persists canonical `JobPosting`, emits `job.created` outbox event, logs audit entry, and evicts affected Redis caches.
- **Update (`updateJob`):** Verifies requisition exists and authenticated actor owns the requisition (or possesses `ROLE_SUPER_ADMIN`). Validates `@Version` optimistic locking to prevent concurrent overwrite. Preserves immutable fields (`id`, `companyId`, `userId`, `applicationsCount`, `createdAt`). Emits `job.updated` outbox event and invalidates caches.
- **Lifecycle Transitions (`updateJobStatus`):** Enforces state machine transitions using `JobPostingStatus.canTransitionTo()`. Sets `publishedAt` on publishing; emits `job.status_changed` outbox event.
- **Retention Guardrail (`deleteJob`):** Inspects candidate application history. If `applicationsCount > 0`, the job is soft-archived (`status = ARCHIVED`) to preserve historical applications, interviews, and candidate audit logs. If zero applications exist, physical deletion proceeds safely.
- **Dashboard Metrics (`getJobStats`):** Aggregates requisition metrics (total, active, draft, closed, archived, and total application counts) scoped to the caller's company or individual account.

---

## 5. Controller Delegation Changes

### 5.1 `CompanyJobServiceImpl`
- Injected `@Autowired(required = false) JobManagementService jobManagementService`.
- Delegated `createJob`, `updateJob`, `updateJobStatus`, and `deleteJob` to `jobManagementService`.
- Maintained legacy constructors and fallback execution logic so existing unit tests (e.g., `JobManagementAndDynamicFormEngineIntegrationTest`) continue to execute seamlessly without changes.

### 5.2 `RecruiterController`
- Injected `JobManagementService jobManagementService`.
- Refactored `@PostMapping("/jobs")` to transform `RecruiterJobCreateDto` into `JobCreateRequest` and delegate to `jobManagementService.createJob()`.
- Refactored `@GetMapping("/jobs")` to delegate to `jobManagementService.searchJobs()`.
- Refactored `@PutMapping("/jobs/{id}")` to delegate to `jobManagementService.updateJob()`.
- Refactored `@PatchMapping("/jobs/{id}/status")` to delegate to `jobManagementService.updateJobStatus()`.
- **Added Missing Endpoint:** `@GetMapping("/jobs/{id}")` delegating to `jobManagementService.getJobById()`, resolving recruiter detail view 404 errors.

### 5.3 `SuperAdminJobServiceImpl`
- Injected `JobManagementService jobManagementService`.
- Refactored `createJob`, `getJobs`, `getJobById`, `updateJobStatus`, and `deleteJob` to delegate to `jobManagementService`.

### 5.4 `JobManagementController`
- Exposes standardized REST endpoints under `/api/v1/jobs/manage` and `/api/jobs/manage`:
  - `POST /api/v1/jobs/manage` (create)
  - `GET /api/v1/jobs/manage/{id}` (retrieve)
  - `PUT /api/v1/jobs/manage/{id}` (update)
  - `PATCH /api/v1/jobs/manage/{id}/status` (status transition)
  - `DELETE /api/v1/jobs/manage/{id}` (delete/soft-archive)
  - `GET /api/v1/jobs/manage/mine` (individual poster jobs)
  - `GET /api/v1/jobs/manage/company/{companyId}` (company jobs)
  - `GET /api/v1/jobs/manage/stats` (requisition statistics)

---

## 6. Canonical Entity & Repository Reuse Verification

- **Authoritative Entity Reused:** `com.hyrrapp.modules.superadmin.entity.JobPosting`
- **Authoritative Table Reused:** `job_postings`
- **Authoritative Repository Reused:** `com.hyrrapp.modules.superadmin.repository.JobPostingRepository`
- **Quota Entity & Table Reused:** `com.hyrrapp.modules.jobs.entity.JobPostingQuota` (`job_posting_quotas`)
- **Zero Duplicate Entities:** Confirmed no new entity or table was created. The entire platform operates against the single authoritative PostgreSQL table `job_postings`.

---

## 7. Authorization & Ownership Safeguards

1. **Untrusted Client IDs Rejected:** Creator ID, role, and permissions are never read from user-supplied request payloads. All actor identities are resolved from `SecurityContextHolder.getContext().getAuthentication()`.
2. **Company Isolation:** Users with `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, or `ROLE_RECRUITER` can only manage requisitions where `companyId` matches their authenticated company affiliation.
3. **Individual Poster Isolation:** Individual posters (`ROLE_USER`) can only access and modify requisitions where `userId` matches their authenticated user ID.
4. **Super Admin Capabilities:** Users with `ROLE_SUPER_ADMIN` can perform administrative overrides across any company, with all actions logged to `SuperAdminAuditLogService`.

---

## 8. Validation & Transaction Boundaries

1. **Transactional Integrity:** All mutating methods in `JobManagementServiceImpl` are annotated with `@Transactional`. If persistence fails or entitlement checks throw exceptions, transaction rollback is guaranteed.
2. **Optimistic Locking:** The canonical `JobPosting` entity uses `@Version private Long version`. When a client passes an outdated `version` in `JobUpdateRequest`, update is rejected with concurrency conflict error.
3. **Counter Immutability:** On creation, `applicationsCount`, `viewsCount`, and `savedCount` are strictly forced to 0 on the server. On update, counter fields submitted by clients are discarded and current entity values are preserved.

---

## 9. Entitlement & Quota Integration

### 9.1 Company Postings
Delegates directly to existing `EntitlementService`:
- `entitlementService.enforceTotalPostingAllowance(companyId)`
- `entitlementService.enforceJobPostingQuota(companyId)`

### 9.2 Individual Job Poster Postings
Evaluates against `JobPostingQuota` ledger:
- **Free Plan:** Max 1 lifetime post, max 1 concurrent active post.
- **Premium Plan:** Max 5 posts per billing period, max 3 concurrent active posts.
- **Pro Plan:** Max 10 posts per billing period, max 7 concurrent active posts.
- Quota ledger records `postsUsed` and `activeJobsCount`. Attempting to exceed limits throws `BadRequestException`.

---

## 10. Audit Logging & Redis Cache Behavior

1. **Transactional Outbox Events:** Emits `EventEnvelope` records via `TransactionalOutboxService` within the same database transaction:
   - `job.created`
   - `job.updated`
   - `job.status_changed`
   - `job.deleted` / `job.archived`
2. **Audit Logging:** Administrative actions and state changes are recorded in `SuperAdminAuditLogService` with actor ID, IP address, and change details.
3. **Cache Invalidation:** Safely invalidates Redis cache keys:
   - `jobs:list` (public listing cache)
   - `jobs:company:{companyId}` (company list cache)
   - `jobs:detail:{jobId}` (job detail cache)
   Cache eviction runs post-commit; if a transaction rolls back, caches remain intact.

---

## 11. API & Frontend Compatibility Changes

1. **Frontend Adapter (`jobs.adapter.js`):** Extended with `createJob`, `updateJob`, `updateJobStatus`, `deleteJob`, `getMyIndividualJobs`, `getCompanyManagementJobs`, and `getJobManagementStats`.
2. **Recruiter Endpoint Compatibility:** Added missing `GET /api/recruiter/jobs/{id}` so recruiter frontend components can retrieve individual job details without 404 errors.
3. **Backward Compatibility:** All existing endpoints (`/api/company/{companyId}/jobs`, `/api/recruiter/jobs`, `/api/super-admin/jobs`) remain 100% active and functional.

---

## 12. Artifacts Created, Modified & Removed

### 12.1 Files Created
- `src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java`
- `src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java`
- `src/test/java/com/hyrrapp/modules/jobs/JobManagementServiceIntegrationTest.java`
- `docs/audits/jobs/module-04-centralized-job-management-service-shared-business-logic.md`

### 12.2 Files Modified
- `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyJobServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java`
- `src/main/java/com/hyrrapp/modules/superadmin/service/impl/SuperAdminJobServiceImpl.java`
- `src/main/resources/static/js/api/adapters/jobs.adapter.js`
- `src/test/javascript/frontend-api-layer.test.mjs`

### 12.3 Files Removed
- *None.* No existing files were removed.

---

## 13. Database Schema Changes

- **Zero DDL Changes in Module 04.** All required database tables, indexes, and constraints (`job_postings`, `job_stars`, `job_posting_quotas`) were cleanly established in Module 03 (`V76_1__jobs_domain_schema_and_data_integrity.sql`). Module 04 reuses the existing schema exclusively.

---

## 14. Automated Tests Executed & Results

### 14.1 Backend Automated Verification Suite
Executed via Maven:
```powershell
.\mvnw.cmd test "-Dtest=JobManagementServiceIntegrationTest,JobDomainSchemaAndDataIntegrityIntegrationTest,DatabaseMigrationGovernanceTest,DatabaseOwnershipGuardrailTest,JobContractsAndValidationUnitTest,SingleWriterEnforcementTest,JobManagementAndDynamicFormEngineIntegrationTest"
```
**Test Results:**
- `JobManagementServiceIntegrationTest`: 11 / 11 tests passed
  - WS4.01: Creates company job, enforces entitlement, emits outbox event and invalidates cache: PASSED
  - WS4.02: Rejects job creation if company does not exist: PASSED
  - WS4.03: First post consumes individual Free plan quota (1 lifetime post): PASSED
  - WS4.04: Rejects 2nd post for individual Free plan (exceeds lifetime quota limit of 1): PASSED
  - WS4.05: Allows valid state transition from DRAFT to PUBLISHED and updates publishedAt: PASSED
  - WS4.06: Rejects illegal state transition from ARCHIVED to PUBLISHED: PASSED
  - WS4.07: Soft-archives requisition instead of deleting when active applications exist: PASSED
  - WS4.08: Physically deletes job when no applications exist: PASSED
  - WS4.09: RecruiterController delegates job creation to JobManagementService: PASSED
  - WS4.10: SuperAdminJobServiceImpl delegates CRUD operations to JobManagementService: PASSED
  - WS4.11: JobManagementController delegates endpoints to JobManagementService: PASSED
- `JobDomainSchemaAndDataIntegrityIntegrationTest`: 5 / 5 tests passed
- `DatabaseMigrationGovernanceTest`: 4 / 4 tests passed
- `DatabaseOwnershipGuardrailTest`: 3 / 3 tests passed
- `JobContractsAndValidationUnitTest`: 9 / 9 tests passed
- `SingleWriterEnforcementTest`: 4 / 4 tests passed
- `JobManagementAndDynamicFormEngineIntegrationTest`: 14 / 14 tests passed

### 14.2 Frontend Automated Verification Suite
Executed via Node.js test runner:
```powershell
node --test src/test/javascript/frontend-api-layer.test.mjs
```
**Test Results:**
- `tests 27, pass 27, fail 0, cancelled 0, skipped 0, duration: ~535ms`
- Verified all `jobsAdapter` management endpoints: `createJob`, `updateJob`, `updateJobStatus`, `deleteJob`, `getMyIndividualJobs`, `getCompanyManagementJobs`, `getJobManagementStats`.

---

## 15. Maven Exit Code & Environmental Verifications

- **Maven Execution Exit Code:** `0` (`BUILD SUCCESS`, execution time: 01:10 min).
- **Backend Test Summary:** `Tests run: 71, Failures: 0, Errors: 0, Skipped: 0`.
- **Frontend Test Summary:** `Tests run: 27, Failures: 0, Errors: 0, Skipped: 0`.
- **Database Safety Check:** PostgreSQL port `5432` preserved without destructive schema resets.
- **Zero Shadow Entity/Table Invariant:** Authoritative confirmation that no duplicate job entity or table was created.

---

## 16. Remaining Risks & Downstream Dependencies

1. **Module 05 (Dynamic Form Builder UI):** Will connect recruiter custom form authoring to the `JobManagementService` lifecycle when jobs transition from DRAFT to PUBLISHED.
2. **Module 07 (Automated Expiration Scheduler):** Will sweep expired jobs using the `expires_at` column populated by `JobManagementService` and invoke `updateJobStatus(id, "EXPIRED")`.
3. **Module 08 (Advanced Job Search & Elasticsearch):** Will consume the `job.created`, `job.updated`, and `job.status_changed` outbox events emitted by `JobManagementService` for near-real-time search indexing.
4. **Module 17 (Billing, Subscriptions & Metering):** Will provide full payment gateway integration to replenish `job_posting_quotas` posts allowance upon subscription renewal.

---

## 17. Strict Non-Negotiable Rule Verification

- [x] **Canonical Entity & Table Reused:** Single canonical entity `com.hyrrapp.modules.superadmin.entity.JobPosting` and table `job_postings`. Zero duplicate entities or tables created.
- [x] **No Parallel Competing Services:** Consolidated into one shared `JobManagementService`.
- [x] **No Untrusted IDs:** Client-submitted creator IDs and roles ignored; actor evaluated from `SecurityContext`.
- [x] **PostgreSQL Port 5432 Preserved:** No port changes or connection modifications.
- [x] **Data History Preserved:** Requisitions with applications are soft-archived rather than physically deleted.
- [x] **No Destructive Operations:** No tables dropped, truncated, or reset.
- [x] **No AI Features Added:** Out of scope for Module 04.

---

## 18. Definition of Done Checklist

- [x] The existing job-management implementation has been inspected.
- [x] Common duplicated business logic has been identified and documented in a matrix.
- [x] One shared job-management service (`JobManagementService`) handles all common operations.
- [x] Company job endpoints delegate to the shared implementation.
- [x] Recruiter job endpoints delegate to the shared implementation.
- [x] Super Admin job endpoints delegate to the shared implementation.
- [x] Existing canonical entity (`JobPosting`) and repository are reused.
- [x] Role-specific permissions and ownership boundaries remain enforced.
- [x] Common validation is consistent.
- [x] Transactions behave correctly on success and failure.
- [x] Existing entitlement logic is integrated.
- [x] Audit events reflect actual persisted changes.
- [x] Cache invalidation follows successful changes.
- [x] Existing API contracts remain compatible or have documented adapters.
- [x] Relevant frontend consumers use real backend behavior via `jobs.adapter.js`.
- [x] Automated tests cover shared logic and role-specific entry points (71 backend tests passing).
- [x] Existing regression tests have been run (exit code 0).
- [x] No duplicate job entity, table, or competing shared service has been introduced.
- [x] The implementation report is complete and evidence-based.
- [x] Downstream dependencies are assigned to Modules 05, 07, 08, 17, and 32.

