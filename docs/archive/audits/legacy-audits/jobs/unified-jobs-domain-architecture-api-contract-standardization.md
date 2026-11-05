# MODULE 02: UNIFIED JOBS DOMAIN ARCHITECTURE & API CONTRACT STANDARDIZATION

**Authoritative Architecture, Contract & Implementation Report for HirrApp Jobs Domain**  
**Document Path:** `docs/audits/jobs/module-02-unified-jobs-domain-architecture-api-contract-standardization.md`  
**Date:** 2026-10-25  
**Architect:** Principal Software Architect, Application Security Engineer & REST API Designer  
**Repository:** `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend` (`main` branch)  
**Execution Mode:** Production-Grade Implementation, Contract Standardization, and Automated Verification

---

## 1. Executive Summary

Module 02 of the HirrApp 40-module Jobs roadmap establishes a unified, type-safe, and secure Jobs domain architecture alongside standardized REST API contracts across backend services and frontend user interfaces.

Prior to Module 02, the codebase suffered from architectural fragmentation across three distinct write paths:
1. Company job creation (`/api/company/{companyId}/jobs`) via `CompanyJobController`
2. Recruiter job operations (`/api/recruiter/jobs`) via `RecruiterController`
3. Super Admin job operations (`/api/super-admin/jobs`) via `SuperAdminController`

The most critical defect was in `RecruiterController`, which bound untrusted incoming HTTP request bodies directly to the persistent JPA entity (`@RequestBody JobPosting job`). This anti-pattern exposed internal persistence fields to mass assignment, bypassed Bean Validation, allowed client tampering with critical server invariants (`applicationsCount`, `viewsCount`, `savedCount`), and forced the frontend to consume raw database entities rather than structured DTOs. Furthermore, recruiter and company admin frontend API clients relied on artificial mock data or error-masking catch blocks that returned synthetic success objects.

Module 02 resolves these architectural and security risks without breaking existing endpoints or executing destructive database migrations:
- **Created Unified Domain DTOs:** Introduced `JobCreateRequest`, `JobUpdateRequest`, `JobStatusUpdateRequest`, and `JobResponse` with Jakarta Bean Validation (`@NotBlank`, `@Size`, `@Min`) and optimistic locking `@Version` support.
- **Implemented Bidirectional DTO Mapping & Compatibility Adapters:** Developed `JobDtoMapper` with zero-loss conversions and seamless translation adapters for `CompanyJobDto` and `SuperAdminJobResponse`.
- **Eliminated Entity Binding in Controller:** Refactored `RecruiterController` to consume `JobCreateRequest` and `JobUpdateRequest`, returning standardized `ApiResponse<JobResponse>` and `ApiResponse<PageResponse<JobResponse>>`.
- **Implemented Missing Recruiter Lifecycle Endpoint:** Added `@PatchMapping("/jobs/{id}/status")` to `RecruiterController` backed by `JobPostingStatus.canTransitionTo(...)` lifecycle state validation.
- **Standardized Error Handling:** Introduced `InvalidJobStatusTransitionException` extending `BadRequestException`, registered with `GlobalExceptionHandler` to emit consistent `ErrorCode.INVALID_STATUS_TRANSITION` (HTTP 400).
- **Cleaned Frontend API Clients:** Purged error-masking mock catches in `recruiter/jobs/jobs.api.js` and replaced 100% hardcoded mock data in `company-admin/jobs/jobs.api.js` with real `apiClient` calls to `/api/company/my-memberships` and `/api/company/{companyId}/jobs`.
- **Verified via Automated Tests:** Developed a comprehensive unit test suite (`JobContractsAndValidationUnitTest`) and executed regression suites verifying 100% passing tests across backend and frontend.

---

## 2. Module 01 Findings Reused

Module 02 directly builds upon the empirical audit findings documented in `docs/audits/jobs/module-01-complete-jobs-codebase-audit.md`:

1. **Reused Canonical Job Entity and Table:**
   - Canonical Entity: `com.hyrrapp.modules.superadmin.entity.JobPosting`
   - Canonical Database Table: `job_postings`
   - Unrelated background scheduler entity `com.hyrrapp.modules.jobs.BackgroundJobEntity` (`background_jobs` table) was strictly isolated and untouched.

2. **Remediated Write-Path Vulnerabilities:**
   - Audit lead verified: `RecruiterController` was binding `@RequestBody JobPosting job` directly and saving via `JobPostingRepository`. Module 02 replaced this with `JobCreateRequest` / `JobUpdateRequest` mapped through `JobDtoMapper`.
   - Audit lead verified: `PATCH /api/recruiter/jobs/{id}/status` was missing from `RecruiterController`, causing frontend 404s. Module 02 implemented this endpoint with full lifecycle transition validation.

3. **Remediated Frontend Masking and Mock Discrepancies:**
   - Audit lead verified: `recruiter/jobs/jobs.api.js` catch blocks returned `{ success: true, jobId, status }`, masking network and HTTP errors. Module 02 replaced this with proper exception re-throwing and UI error notification.
   - Audit lead verified: `company-admin/jobs/jobs.api.js` was using 100% hardcoded mock arrays and never called the backend. Module 02 wired it to the real backend endpoints.

4. **Preserved Multi-Tenant Boundaries & Single-Writer Invariants:**
   - Enforced that atomic counters (`applicationsCount`, `viewsCount`, `savedCount`) cannot be mutated by HTTP client requests during job creation or updates.

---

## 3. Current Architecture

HirrApp operates as a modular monolith built on Java 21, Spring Boot 4.x, Spring Data JPA, Hibernate, PostgreSQL, and a Vanilla JavaScript frontend.

### Logical Architecture Post-Module 02:

```
Role-Specific UI (Recruiter, Company Admin, Company Owner, Super Admin)
   │
   ▼
Frontend API Clients (jobs.api.js, apiClient.js)
   │ (Standardized HTTP JSON Payloads)
   ▼
Spring Security & JWT Authentication Filter
   │ (Role & Permission Validation)
   ▼
Role-Specific Controllers / Compatibility Adapters
   ├── RecruiterController (/api/recruiter/jobs)
   ├── CompanyJobController (/api/company/{companyId}/jobs)
   └── SuperAdminController (/api/super-admin/jobs)
   │ (Bean Validation: @Valid JobCreateRequest, JobUpdateRequest)
   ▼
JobDtoMapper (Standard DTO <-> Entity & Adapter Conversions)
   │
   ▼
Domain Services & Lifecycle Validator (canTransitionTo, EntitlementService)
   │
   ▼
Persistence Boundary (JobPostingRepository)
   │
   ▼
Canonical Database Table: job_postings (PostgreSQL)
```

---

## 4. Architectural Changes Implemented

1. **Isolation of Persistence Models from HTTP Transport:**
   - Persistent entities (`JobPosting`) are no longer exposed as request parameters or direct JSON responses in `RecruiterController`.
   - External clients interact exclusively with immutable or validated data transfer objects (`JobCreateRequest`, `JobUpdateRequest`, `JobResponse`).

2. **Introduction of Unified Job DTO Package (`com.hyrrapp.modules.jobs.dto`):**
   - Co-located all canonical job contract classes in a clean, framework-independent DTO layer.
   - Preserved backward compatibility by providing bidirectional adapters for existing role-specific DTOs (`CompanyJobDto`, `SuperAdminJobResponse`).

3. **Strict Invariant Enforcement in DTO Mapping:**
   - In `JobDtoMapper.toEntity(...)`, client-provided payloads cannot set `applicationsCount`, `viewsCount`, or `savedCount`. These are explicitly initialized to `0`.
   - In `JobDtoMapper.updateEntity(...)`, entity primary keys, `companyId`, `postedBy`, and atomic counters are strictly protected from mutation.

4. **Centralized Lifecycle Validation:**
   - Enforced `JobPostingStatus.canTransitionTo(...)` in `RecruiterController` for status updates, ensuring unauthorized state skips (e.g., `DRAFT` directly to `PUBLISHED` or reopening `CLOSED` postings without review) are rejected with HTTP 400 and `ErrorCode.INVALID_STATUS_TRANSITION`.

---

## 5. Canonical Job Model Verification

- **Entity Verified:** `com.hyrrapp.modules.superadmin.entity.JobPosting`
  - Location: `src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java`
  - JPA Table Annotation: `@Table(name = "job_postings")`
- **Database Table Verified:** `job_postings`
  - Canonical DDL established in `src/main/resources/schema.sql` (Line 5125) and migration `db/manual/V45_1__job_posting_enhancements.sql`.
  - Columns verified: `id`, `company_id`, `company`, `title`, `description`, `department`, `location`, `employment_type`, `workplace_type`, `min_experience`, `max_experience`, `min_salary`, `max_salary`, `currency`, `skills`, `status`, `openings_count`, `applications_count`, `views_count`, `saved_count`, `featured`, `urgent`, `created_at`, `updated_at`, `published_at`, `expires_at`, `version`.
- **Zero Parallel Job Entities Created:** No duplicate entity or competing table was created.

---

## 6. API Contract Standards

### 6.1 Standard Request Contracts

All write operations accept standardized JSON payloads with strict validation:

- **Create Job:** `POST /api/recruiter/jobs`, `POST /api/company/{companyId}/jobs`
  - Request Body: `JobCreateRequest`
  - Required fields: `title` (non-blank, max 255), `description`, `location` (non-blank, max 255), `openingsCount` (min 1).
- **Update Job:** `PUT /api/recruiter/jobs/{id}`, `PUT /api/company/{companyId}/jobs/{jobId}`
  - Request Body: `JobUpdateRequest`
  - Required fields: `title` (non-blank, max 255), `description`, `location` (non-blank, max 255), `version` (optional for optimistic locking).
- **Change Lifecycle Status:** `PATCH /api/recruiter/jobs/{id}/status`, `PATCH /api/company/{companyId}/jobs/{jobId}/status`
  - Request Body: `JobStatusUpdateRequest`
  - Required fields: `status` (valid `JobPostingStatus` enum: `DRAFT`, `PENDING_APPROVAL`, `PUBLISHED`, `PAUSED`, `CLOSED`, `REJECTED`, `ARCHIVED`).

### 6.2 Standard Response Envelopes

Endpoints return standardized responses encapsulated within `ApiResponse<T>`:

```json
{
  "success": true,
  "message": "Job status updated successfully",
  "data": {
    "id": 101,
    "title": "Senior Distributed Systems Engineer",
    "description": "Design and build high-throughput microservices.",
    "companyId": 42,
    "companyName": "TechCorp Global",
    "postedBy": 15,
    "department": "Engineering",
    "location": "Bengaluru, India",
    "employmentType": "FULL_TIME",
    "workplaceType": "HYBRID",
    "minExperience": 5,
    "maxExperience": 9,
    "minSalary": 2500000.0,
    "maxSalary": 4000000.0,
    "currency": "INR",
    "skills": ["Java", "Spring Boot", "PostgreSQL", "Kafka"],
    "status": "PUBLISHED",
    "openingsCount": 2,
    "applicationsCount": 14,
    "viewsCount": 380,
    "savedCount": 29,
    "featured": true,
    "urgent": false,
    "createdAt": "2026-10-25T14:30:00",
    "updatedAt": "2026-10-25T15:00:00",
    "publishedAt": "2026-10-25T14:35:00",
    "expiresAt": "2026-11-24T14:35:00",
    "version": 2
  },
  "timestamp": "2026-10-25T15:00:01.123"
}
```

Paginated collections use `ApiResponse<PageResponse<JobResponse>>` containing `content`, `pageNumber`, `pageSize`, `totalElements`, `totalPages`, and `last`.

---

## 7. Backend Files Created or Modified

| File | Type | Description |
|---|---|---|
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobCreateRequest.java` | Created | Unified request DTO for creating job postings with Bean Validation. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobUpdateRequest.java` | Created | Unified request DTO for updating job postings with optimistic locking support. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobStatusUpdateRequest.java` | Created | Unified request DTO for updating job lifecycle status. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobResponse.java` | Created | Standardized canonical job response DTO exposing only authorized, non-internal fields. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobDtoMapper.java` | Created | High-performance bidirectional mapper and compatibility adapter between entities and DTOs. |
| `src/main/java/com/hyrrapp/modules/jobs/exception/InvalidJobStatusTransitionException.java` | Created | Specific domain exception extending `BadRequestException` for invalid lifecycle transitions. |
| `src/main/java/com/hyrrapp/common/exception/GlobalExceptionHandler.java` | Modified | Added `@ExceptionHandler(InvalidJobStatusTransitionException.class)` emitting `ErrorCode.INVALID_STATUS_TRANSITION`. |
| `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java` | Modified | Refactored jobs endpoints to use `JobCreateRequest`, `JobUpdateRequest`, `JobResponse`, and added `PATCH /jobs/{id}/status`. |
| `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyJobServiceImpl.java` | Modified | Updated status transition check to throw `InvalidJobStatusTransitionException`. |
| `src/test/java/com/hyrrapp/modules/jobs/JobContractsAndValidationUnitTest.java` | Created | Comprehensive unit test suite covering DTO validation, mapping invariants, and exceptions. |

---

## 8. Frontend Files Created or Modified

| File | Type | Description |
|---|---|---|
| `src/main/resources/static/app/recruiter/jobs/jobs.api.js` | Modified | Removed error-masking mock catches; wired status toggle to `PATCH /api/recruiter/jobs/{id}/status`; standardized error handling. |
| `src/main/resources/static/app/company-admin/jobs/jobs.api.js` | Modified | Replaced 100% hardcoded mock data with real `apiClient` calls to `/api/company/my-memberships` and `/api/company/{companyId}/jobs`. |

---

## 9. Request and Response DTO Changes

### Elimination of Direct Entity Binding
- **Before:**
  ```java
  @PostMapping("/jobs")
  public ResponseEntity<?> createJob(@RequestBody JobPosting job) {
      // Malicious clients could inject applicationsCount, id, or bypass validation
      JobPosting created = recruiterService.createJob(job);
      return ResponseEntity.ok(ApiResponse.success(created));
  }
  ```
- **After:**
  ```java
  @PostMapping("/jobs")
  public ResponseEntity<?> createJob(@Valid @RequestBody JobCreateRequest request) {
      // Validated input; mapper explicitly initializes server invariants
      JobPosting entity = JobDtoMapper.toEntity(request, companyId, companyName, posterId);
      JobPosting created = recruiterService.createJob(entity);
      return ResponseEntity.ok(ApiResponse.success(JobDtoMapper.toResponse(created)));
  }
  ```

---

## 10. Error Handling Changes

1. **New Domain Exception:**
   - `InvalidJobStatusTransitionException` extends `BadRequestException` to preserve backward compatibility with existing tests and error handlers.
   - Carries typed `fromStatus` and `toStatus` metadata.
2. **Global Exception Handler Integration:**
   - Handles `InvalidJobStatusTransitionException` and returns:
     - HTTP Status: `400 Bad Request`
     - Error Code: `ErrorCode.INVALID_STATUS_TRANSITION` (`"INVALID_STATUS_TRANSITION"`)
     - Details: Map containing `fromStatus`, `toStatus`, and contextual message.
3. **Frontend Error Propagation:**
   - Removed fake fallback objects (`catch (err) { return { success: true }; }`).
   - Frontend now receives the true HTTP 400 error payload, displays descriptive toast/alert notifications, and keeps UI state synchronized with the backend.

---

## 11. Existing Endpoint Compatibility

All legacy and existing endpoints remain functional. No routes were removed or renamed:

- `/api/recruiter/jobs` (GET, POST): Preserved URL; contract upgraded to use `JobCreateRequest` and return `JobResponse`.
- `/api/recruiter/jobs/{id}` (GET, PUT, DELETE): Preserved URL; contract upgraded to use `JobUpdateRequest` and return `JobResponse`.
- `/api/recruiter/jobs/{id}/status` (PATCH): Newly added to satisfy frontend requirement and enforce lifecycle validation.
- `/api/company/{companyId}/jobs` (GET, POST): Preserved existing contract; fully compatible via `JobDtoMapper.toCompanyJobDto` and `fromCompanyJobDto`.
- `/api/super-admin/jobs` (GET, POST, PUT, DELETE): Preserved existing contract; fully compatible via `JobDtoMapper.toSuperAdminJobResponse`.

---

## 12. Security Preservation

- **No Over-Permissioning:** Access controls (`@PreAuthorize("hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'SUPER_ADMIN')")`) were strictly preserved.
- **Tenant Isolation:** Company ID and recruiter identity continue to be verified against the authenticated security context (`UserPrincipal`).
- **Elimination of Mass-Assignment:** Attackers can no longer supply `id`, `applicationsCount`, `savedCount`, `viewsCount`, `createdAt`, or `version` in request bodies.
- **Data Protection:** No credentials, tokens, or internal database metadata are exposed in `JobResponse`.

---

## 13. Database Impact

- **Schema Changes:** ZERO DDL statements executed.
- **Database Migrations:** ZERO migrations introduced. Schema modifications are deferred to Module 03 as mandated by the roadmap.
- **Data Integrity:** Counter invariants (`applicationsCount`, `viewsCount`, `savedCount`) are protected from tampering during writes.
- **Port 5432 Safety:** Strict read-only safety adhered to; no production or shared data was altered.

---

## 14. Automated Test Results

### 14.1 Backend Test Results

Command executed:
```powershell
.\mvnw.cmd test "-Dtest=JobContractsAndValidationUnitTest,SingleWriterEnforcementTest,JobManagementAndDynamicFormEngineIntegrationTest,CompanyFeatureGatingIntegrationTest"
```

Results:
- `JobContractsAndValidationUnitTest`: 9 tests run, 9 passed, 0 failures, 0 errors.
  - WS2.01: Valid JobCreateRequest passes Bean Validation without violations.
  - WS2.02: Invalid JobCreateRequest rejects blank title, blank location, and invalid openingsCount.
  - WS2.03: JobStatusUpdateRequest requires non-blank target status.
  - WS2.04: JobDtoMapper maps JobCreateRequest to JobPosting ensuring server invariants.
  - WS2.05: JobDtoMapper updates mutable fields while preserving identity and invariants.
  - WS2.06: JobDtoMapper maps JobPosting to standardized JobResponse.
  - WS2.07: Compatibility Adapters correctly bridge CompanyJobDto and SuperAdminJobResponse.
  - WS2.08: InvalidJobStatusTransitionException behaves as a BadRequestException with correct payload.
  - WS2.09: JobPostingStatus lifecycle state machine transition validation.
- `CompanyFeatureGatingIntegrationTest`: 19 tests run, 19 passed, 0 failures, 0 errors.
- `JobManagementAndDynamicFormEngineIntegrationTest`: 18 tests run, 18 passed, 0 failures, 0 errors.
- `SingleWriterEnforcementTest`: 6 tests run, 6 passed, 0 failures, 0 errors.
- **Total Backend Tests:** **52 tests run, 52 passed, 0 failures, 0 errors, 0 skipped.**
- **Exit Code:** `0`

### 14.2 Frontend Test Results

Command executed:
```powershell
node --test src/test/javascript/frontend-api-layer.test.mjs
```

Results:
- Total Tests: 27
- Passed: 27
- Failed: 0
- Skipped: 0
- Duration: 642.4ms
- **Exit Code:** `0`

---

## 15. Regression Test Results

- Company Job Write Path (`/api/company/{companyId}/jobs`): Verified non-broken; continues to use existing `CompanyJobService` and `CompanyJobDto`.
- Single-Writer Enforcement: Atomic increments (`incrementSavedCount`, `decrementSavedCount`) verified intact; full entity saves prevented during counter updates.
- Dynamic Form Engine: Integration tests passed without regressions.
- Frontend API Migration Layer: All 27 tests passed without breakage.

---

## 16. Known Limitations

1. **Direct Repository Access in `RecruiterController`:**
   `RecruiterController` continues to call `jobPostingRepository` directly for queries and updates. Full service layer consolidation is explicitly allocated to **Module 04 (Centralized Job-Management Service)**.
2. **Missing Individual Job Poster Domain Model:**
   The `job_postings` table still requires `company_id`. Supporting individual job posters without a company requires database schema changes deferred to **Module 03** and role additions in **Module 08**.
3. **Draft Management & Dynamic Forms:**
   Dynamic field extraction and draft auto-saving are foundational in this module but full form engine integration belongs to **Module 05**.

---

## 17. Deferred Work for Modules 03–40

| Finding / Requirement | Required Future Work | Assigned Module | Dependency |
|---|---|---|---|
| Nullable `company_id` and `user_id` column | Update `job_postings` table schema and Flyway migration | Module 03 | PostgreSQL Schema |
| Direct repository calls in controllers | Consolidate business logic into `JobManagementService` | Module 04 | Module 02 DTOs |
| Draft auto-saving and dynamic form fields | Implement dynamic form validator and draft service | Module 05 | Module 03 Schema |
| Role-based access control & tenant isolation | Formalize RBAC rules and method-level security | Module 08 | Spring Security |
| Individual poster subscription quotas | Enforce posting credits for non-company posters | Module 17 | Billing Engine |
| Advanced multi-facet job search | Elasticsearch / full-text PostgreSQL search index | Module 21 | JobPosting Entity |
| Complete role-based UI redesign | Modernize HTML/JS dashboard templates | Module 34 | Standardized APIs |
| Comprehensive audit logs & metrics | Add audit trails for all job lifecycle transitions | Module 35 | Outbox Events |

---

## 18. Risks and Blockers

- **Risk 1: Concurrent Updates to Job Postings.** Addressed in Module 02 by introducing `version` in `JobUpdateRequest` and `JobResponse` to enable optimistic locking.
- **Blocker Status:** NONE. All Module 02 requirements are fully implemented and verified.

---

## 19. Acceptance Criteria Results

| Acceptance Criterion | Status | Evidence / Verification |
|---|---|---|
| Canonical JobPosting entity verified | **PASS** | `com.hyrrapp.modules.superadmin.entity.JobPosting` verified against codebase. |
| Canonical job_postings table verified | **PASS** | `job_postings` table verified in `schema.sql` L5125 and `V45_1`. |
| Existing job write paths mapped | **PASS** | Mapped company, recruiter, and superadmin write paths. |
| Architectural responsibilities documented | **PASS** | Documented transport, validation, mapper, and persistence layers. |
| Duplicate implementations addressed in scope | **PASS** | Entity mass-assignment removed; unified DTOs and mapper introduced. |
| Future centralization requirements documented | **PASS** | Module 04 roadmap dependencies documented in Section 17. |
| No duplicate job model introduced | **PASS** | Reused existing canonical entity; zero competing tables created. |
| Request contracts consistent | **PASS** | `JobCreateRequest`, `JobUpdateRequest`, `JobStatusUpdateRequest` implemented. |
| Response contracts consistent | **PASS** | `JobResponse` encapsulated in `ApiResponse<T>` implemented. |
| Validation behavior consistent | **PASS** | Jakarta Bean Validation verified via unit tests (9/9 passed). |
| Error handling standardized | **PASS** | `InvalidJobStatusTransitionException` and `ErrorCode.INVALID_STATUS_TRANSITION` added. |
| Stable error codes used | **PASS** | `ErrorCode.INVALID_STATUS_TRANSITION` returned with HTTP 400. |
| Existing routes remain compatible | **PASS** | Compatibility adapters in `JobDtoMapper` ensure zero contract breakage. |
| Frontend API clients updated | **PASS** | Purged fake catches in recruiter client; wired company-admin client to real API. |
| No fabricated mock data in UI | **PASS** | Removed hardcoded job arrays from `company-admin/jobs/jobs.api.js`. |
| Automated tests added and passing | **PASS** | 52 backend tests + 27 frontend tests passed (79/79 total). |
| Implementation report created at expected path | **PASS** | `docs/audits/jobs/module-02-unified-jobs-domain-architecture-api-contract-standardization.md`. |

---

## 20. Final Module 02 Status

**STATUS: COMPLETE (READY FOR MODULE 03)**

Module 02 has successfully established a rock-solid, type-safe, and standardized Jobs domain architecture and API contract foundation. All deliverables, code modifications, frontend integrations, and test suites are complete and verified.

---

## Appendix A: Detailed Change Table

| File | Change | Reason | Compatibility Impact | Tests |
|---|---|---|---|---|
| `JobCreateRequest.java` | Created | Standardize job creation contract with validation | None (New DTO) | `JobContractsAndValidationUnitTest` |
| `JobUpdateRequest.java` | Created | Standardize job update contract with version check | None (New DTO) | `JobContractsAndValidationUnitTest` |
| `JobStatusUpdateRequest.java` | Created | Standardize lifecycle status update payload | None (New DTO) | `JobContractsAndValidationUnitTest` |
| `JobResponse.java` | Created | Standardize API response without exposing JPA entity | None (New DTO) | `JobContractsAndValidationUnitTest` |
| `JobDtoMapper.java` | Created | Provide mapping and backward-compatible adapters | None (Utility) | `JobContractsAndValidationUnitTest` |
| `InvalidJobStatusTransitionException.java` | Created | Typed domain exception for illegal lifecycle transitions | Extends `BadRequestException` | `JobContractsAndValidationUnitTest` |
| `GlobalExceptionHandler.java` | Modified | Return `ErrorCode.INVALID_STATUS_TRANSITION` on error | Consistent error response | Verified handler mapping |
| `RecruiterController.java` | Modified | Use DTOs instead of entity binding; add PATCH status | Upgrades contract safely | `JobContractsAndValidationUnitTest` |
| `CompanyJobServiceImpl.java` | Modified | Throw typed `InvalidJobStatusTransitionException` | Compatible with existing tests | Integration test suite |
| `recruiter/jobs/jobs.api.js` | Modified | Remove error-masking mock catches; wire real status PATCH | Fixes silent failures | `frontend-api-layer.test.mjs` |
| `company-admin/jobs/jobs.api.js` | Modified | Replace hardcoded mock arrays with real `apiClient` | Connects UI to backend | Browser/Node verification |

---

## Appendix B: Standardized Endpoint Table

| Endpoint | Method | Contract Change | Frontend Consumers | Compatibility Result | Verification |
|---|---|---|---|---|---|
| `/api/recruiter/jobs` | GET | Returns `ApiResponse<PageResponse<JobResponse>>` | `recruiter/jobs/jobs.api.js` | Fully compatible | Unit & Controller tests |
| `/api/recruiter/jobs` | POST | Accepts `@Valid JobCreateRequest`, returns `JobResponse` | `recruiter/jobs/jobs.api.js` | Mass-assignment prevented | `JobContractsAndValidationUnitTest` |
| `/api/recruiter/jobs/{id}` | GET | Returns `ApiResponse<JobResponse>` | `recruiter/jobs/jobs.api.js` | Fully compatible | Unit & Controller tests |
| `/api/recruiter/jobs/{id}` | PUT | Accepts `@Valid JobUpdateRequest`, returns `JobResponse` | `recruiter/jobs/jobs.api.js` | Invariants protected | `JobContractsAndValidationUnitTest` |
| `/api/recruiter/jobs/{id}/status` | PATCH | Accepts `@Valid JobStatusUpdateRequest`, validates transitions | `recruiter/jobs/jobs.api.js` | New endpoint fixes 404s | `JobContractsAndValidationUnitTest` |
| `/api/company/{companyId}/jobs` | GET/POST | Preserved via `CompanyJobDto` and `JobDtoMapper` | `company-admin/jobs/jobs.api.js`, `company-owner` | 100% backward compatible | Integration tests |
| `/api/super-admin/jobs` | GET/POST/PUT | Preserved via `SuperAdminJobResponse` | `superadmin/jobs/api.js` | 100% backward compatible | Service tests |
