# HirrApp Module 06 — Job Editing, Versioning & Concurrent Update Protection Implementation Report

## 1. Executive Summary

Module 06 establishes an enterprise-grade, concurrency-safe job editing and version protection architecture for **HirrApp**. Prior to this module, concurrent edits between team members or across simultaneous browser tabs risked silent overwrites (lost updates). Additionally, ordinary updates lacked field-level immutability enforcement, allowing malicious callers to theoretically reassign job ownership (`userId` or `companyId`) or overwrite server-managed metrics (`applicationsCount`, `viewsCount`, `savedCount`).

Through Module 06, we implemented:
1. **Server-Enforced Optimistic Concurrency Protection**: Integrated JPA `@Version` on the canonical `JobPosting` entity with application-level version matching (`request.getVersion()` and HTTP `If-Match: "{version}"` headers), rejecting stale writes with HTTP `409 Conflict`.
2. **Standardized HTTP Header & DTO Version Propagation**: Emits HTTP `ETag: "{version}"` and includes `version` in `JobResponse`, `JobUpdateRequest`, `JobDraftRequest`, and `CompanyJobDto`.
3. **Safe Partial Update Semantics**: Omitted or `null` request fields preserve their existing database values intact, preventing accidental data wiping.
4. **Strict Immutable Metadata Safeguards**: System and ownership fields (`id`, `companyId`, `userId`, `createdAt`, `postedBy`, `applicationsCount`, `viewsCount`, `savedCount`) are protected against tampering during updates. Reassignment attempts are rejected with `400 Bad Request`.
5. **Zero Quota Consumption on Ordinary Edits**: Requisitions edited in `ACTIVE` or `DRAFT` status do not consume subscription posting credits or re-evaluate new posting limits.
6. **Field-Level Diff Auditing & Transactional Outbox**: Compares modified attributes on every update and records structured audit events via `SuperAdminAuditLogService` (`UPDATE_JOB`, `UPDATE_DRAFT`) with before/after versions, while emitting `job.updated` events through `TransactionalOutboxService`.
7. **Frontend Concurrency Conflict Resolution Workflow**: In `job-form.js`, when HTTP `409 Conflict` is returned, user unsaved edits are **never discarded**. A dedicated dialog displays side-by-side field differences between local edits and the server state, offering:
   - *Keep Local Edits*: dismiss dialog to continue local editing.
   - *Discard & Load Server Version*: refresh form with latest server state.
   - *Overwrite with My Changes*: adopt latest version token and re-save user changes without losing work.
8. **Automated Verification**: 12/12 new backend concurrency tests passing, 24/24 regression backend tests passing, and 21/21 frontend unit/integration tests passing.

---

## 2. Existing Update Architecture & Audit

Prior to Module 06, job editing was dispersed across multiple persona endpoints:
- `PUT /api/v1/jobs/manage/{id}` (`JobManagementController.updateJob`)
- `PUT /api/v1/jobs/manage/draft/{id}` (`JobManagementController.updateDraft`)
- `PUT /api/v1/companies/{companyId}/jobs/{jobId}` (`CompanyJobController.updateJob`)
- `PUT /api/v1/recruiter/jobs/{id}` (`RecruiterController.updateJob`)

### Verified Vulnerabilities Before Module 06:
- `JobDtoMapper.updateEntity` contained `if (req.getUserId() != null) entity.setUserId(req.getUserId());`, which allowed callers to arbitrarily reassign job ownership during an update.
- While `@Version` existed on the canonical entity, `JobManagementController` did not support standard HTTP conditional headers (`If-Match` / `ETag`).
- `CompanyJobDto` lacked a `version` field, causing updates routed through `CompanyJobController` to lose concurrency tracking tokens.
- `updateEntity` omitted `workMode` and salary formatting handling, leading to incomplete payload synchronization.
- Frontend job editing had no conflict resolution mechanism: stale writes caused unhandled errors or risk of losing hours of recruiter form entry.

---

## 3. Verified Concurrency Risks

| Concurrency Risk | Vulnerability | Module 06 Solution |
| :--- | :--- | :--- |
| **Lost Update (Silent Overwrite)** | Recruiter A and Recruiter B open Job #10 simultaneously at version 1. Recruiter A updates title to "Backend Lead" (saving version 2). Recruiter B subsequently saves salary changes based on version 1, overwriting Recruiter A's title changes back to "Backend Engineer". | Optimistic locking rejects Recruiter B's write with HTTP `409 Conflict`. Server state is preserved intact. |
| **Stale Autosave Collision** | User opens a draft in one tab while submitting the final published version in another. The background autosave timer fires with stale draft data, reverting the published requisition. | `updateDraft` verifies version token. Stale autosaves are rejected; local dirty state is preserved in browser LocalStorage. |
| **Ownership Hijacking** | Request payload contains an altered `userId` or `companyId`. | `JobManagementServiceImpl` explicitly detects mismatches against the existing job record and throws `BadRequestException("Cannot reassign job ownership userId via update")`. |
| **Data Loss via Partial Updates** | A partial update sending only `{ "title": "New Title" }` unintentionally overwriting omitted fields to null. | `JobDtoMapper.updateEntity` selectively maps non-null attributes only. Omitted fields retain original values. |

---

## 4. Shared-Service Changes (`JobManagementServiceImpl`)

The shared application service consolidates update execution:

1. **Existence & Entity Retrieval**:
   - `jobPostingRepository.findById(id).orElseThrow(...)`
2. **Tenant & Persona Authorization**:
   - Company Requisitions: verifies caller membership and recruitment permissions via `companyAccessPolicyService.enforceRecruitmentAccess(companyId, actor, "UPDATE_JOB")`. Restricted roles (such as Candidate or Interviewer) are denied.
   - Individual Requisitions: verifies `authenticatedUserId.equals(job.getUserId())`.
3. **Immutable Ownership Safeguards**:
   ```java
   if (request.getUserId() != null && job.getUserId() != null && !request.getUserId().equals(job.getUserId())) {
       throw new BadRequestException("Cannot reassign job ownership userId via update");
   }
   ```
4. **Optimistic Locking Verification**:
   ```java
   Long expectedVersion = request.getVersion();
   Long currentVersion = job.getVersion();
   if (expectedVersion != null && currentVersion != null && !currentVersion.equals(expectedVersion)) {
       log.warn("Stale job update rejected for job id={}, expected version={}, actual version={}", id, expectedVersion, currentVersion);
       throw new ObjectOptimisticLockingFailureException(JobPosting.class, id);
   }
   ```
5. **Field Change Detection**:
   - Compares before and after values for `title`, `subtitle`, `department`, `location`, `employmentType`, `experienceLevel`, `openingsCount`, `salaryRange`, `description`, `responsibilities`, `skills`, `contactEmail`, and `dynamicFormId`.
6. **Transactional Persistence & JPA Version Increment**:
   - `JobPosting updated = jobPostingRepository.save(job);`
7. **Audit & Outbox Recording**:
   - Outbox event: `job.updated` or `job.draft_updated` emitted with version and tenant ID.
   - Audit log: records `"UPDATE_JOB"` with changed fields list and version delta (`v1 -> v2`).
8. **Cache Invalidation**:
   - Invokes `invalidateJobCache(companyId, jobId)` to clear Redis detail and company list caches.

---

## 5. Optimistic-Locking Implementation & Concurrency Mechanism

We strictly reused the existing JPA `@Version` implementation on canonical `JobPosting`:
```java
@Version
private Long version;
```
### Why Optimistic Locking Was Chosen Over Pessimistic Locking:
- Requisition editing involves human "think time" (drafting descriptions, configuring compensation). Pessimistic database row locks (`SELECT ... FOR UPDATE`) held during open web forms exhaust database connection pools and cause deadlocks.
- Optimistic locking introduces zero database locking overhead during read operations, ensuring maximum read throughput while guaranteeing transactional integrity upon `UPDATE`.
- Standard Hibernate query: `UPDATE job_postings SET ... version = ? WHERE id = ? AND version = ?`. If rows affected is 0, Hibernate raises `OptimisticLockException`, which `GlobalExceptionHandler` converts to HTTP `409 Conflict`.

---

## 6. Database Changes and Migration Details

The canonical table `job_postings` already contains the required `version` column initialized in `schema.sql`:
```sql
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;
```
- **Port Compliance**: Preserved default PostgreSQL port `5432`.
- **Integrity Constraints**: No destructive DDL executed. All existing tables, foreign keys, and indexes remained intact.

---

## 7. DTO and API Contract Changes

### Standardized Endpoints:
- `GET /api/v1/jobs/manage/{id}`:
  - Returns `JobResponse` containing `version`.
  - Sets HTTP header: `ETag: "{version}"`.
- `PUT /api/v1/jobs/manage/{id}`:
  - Accepts `JobUpdateRequest` with optional `version` field.
  - Accepts optional HTTP header: `If-Match: "{version}"`.
  - Returns updated `JobResponse` with incremented `version` and new `ETag`.
  - Returns HTTP `409 Conflict` on version mismatch.
- `PUT /api/v1/jobs/manage/draft/{id}`:
  - Accepts `JobDraftRequest` with `version` and `If-Match` support.
  - Returns updated `JobResponse` with new `ETag`.
  - Returns HTTP `409 Conflict` on version mismatch.

### DTO Updates:
- `JobUpdateRequest`: added validation, sanitized `userId` mutation.
- `JobResponse`: includes `version`.
- `CompanyJobDto`: added `private Long version;` to maintain end-to-end version propagation through company management endpoints.
- `JobDtoMapper`: mapped `version` in `toCompanyJobDto` and `toResponse`.

---

## 8. Role and Ownership Safeguards

- **Company Admin / Recruiter**:
  - Update operations enforce `companyAccessPolicyService.enforceRecruitmentAccess(companyId, actorUsername, "UPDATE_JOB")`.
  - Recruiters cannot edit jobs belonging to a company they do not represent.
- **Restricted Roles (Interviewer / Candidate)**:
  - `enforceRecruitmentAccess` denies update access, returning `403 Forbidden` / `UnauthorizedException`.
- **Individual Job Poster**:
  - `JobPosting.getUserId()` is matched against `authenticatedUserId`. Any unauthorized user is denied (`403 Forbidden`).
- **Super Admin**:
  - Possesses elevated platform bypass privileges for platform governance.

---

## 9. Draft-Editing Behavior

- Draft edits remain in `DRAFT` status and **never** consume posting quotas or active posting allowances.
- Partial fields (e.g. title only, missing department or salary) are saved safely without premature validation errors.
- Version tracking applies to drafts, preventing stale browser autosave requests from overwriting newer draft edits.

---

## 10. Published-Job Editing Rules

- When an active job (`ACTIVE` / `PUBLISHED`) is edited, its lifecycle timestamps (`publishedAt`, `expiresAt`) are preserved unless explicitly rescheduled.
- Editing an existing job does not consume a posting credit.
- State transitions (e.g., closing, pausing) must follow the established state machine rules verified in Module 04.

---

## 11. Audit and Revision History vs. Concurrency Detection

It is critical to distinguish **concurrency protection** from **revision tracking**:
1. **Concurrency Protection (Optimistic Locking)**:
   - Purpose: Detects and rejects colliding concurrent writes in flight.
   - Mechanism: Single `version` column checked at commit time.
2. **Audit History (`SuperAdminAuditLogService`)**:
   - Purpose: Compliance, accountability, and forensic tracking.
   - Mechanism: Records who updated the requisition, what fields were modified (`[Changed: title, department]`), and the version transition (`v1 -> v2`).
3. **Historical Snapshots (Future Module 35)**:
   - Full point-in-time document snapshot restoration is deferred to Module 35 to prevent premature schema bloat.

---

## 12. Redis Cache Consistency

- Upon successful commit of `updateJob` or `updateDraft`, `invalidateJobCache(companyId, jobId)` is called:
  - Evicts cached job detail keys: `job::details::{jobId}`.
  - Evicts company job lists: `company::jobs::{companyId}::*`.
  - Evicts public search and filter summary caches.
- If an update is rejected due to a concurrency conflict (`409 Conflict`), the transaction aborts and cache keys remain untouched.

---

## 13. Frontend Conflict-Resolution Behavior (`job-form.js` & `job-form.css`)

### Workflow:
1. **Dirty Form Retention**: When `httpClient` receives HTTP `409 Conflict`, the form engine catches the error and **does not reset or clear** `this.formData`.
2. **Server Comparison Fetch**: The client fetches the current server job using `jobsAdapter.getJobForEdit(draftId, companyId)`.
3. **Conflict Modal Presentation**:
   - Displays a warning banner: *"Concurrent Update Conflict Detected"*.
   - Compares conflicting fields side-by-side in a responsive diff table (e.g., Local Title vs Server Title).
4. **Resolution Options**:
   - **Keep Local Edits**: Hides the modal, allowing the recruiter to review their work without loss.
   - **Discard & Load Server Version**: Overwrites form inputs with the latest server values, updates `this.version = serverVersion`, and resets dirty status.
   - **Overwrite with My Changes**: Adopts `this.version = serverVersion` and immediately re-submits the user's edits, resolving the conflict deliberately.

---

## 14. Files Created or Modified

### Modified Files:
- `src/main/java/com/hyrrapp/modules/company/dto/CompanyJobDto.java`
- `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyJobServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/jobs/dto/JobDtoMapper.java`
- `src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java`
- `src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java`
- `src/main/resources/static/app/company-admin/jobs/index.html`
- `src/main/resources/static/app/company-admin/jobs/jobs.js`
- `src/main/resources/static/js/api/adapters/jobs.adapter.js`
- `src/main/resources/static/js/components/job-form/job-form.js`
- `src/main/resources/static/js/components/job-form/job-form.css`

### Created Files:
- `src/test/java/com/hyrrapp/modules/jobs/JobEditingAndConcurrencyIntegrationTest.java`
- `src/test/javascript/job-editing-concurrency.test.mjs`
- `docs/audits/jobs/module-06-job-editing-versioning-concurrent-update-protection.md`

---

## 15. Automated Test Results

### 15.1 Java Backend Tests (`JobEditingAndConcurrencyIntegrationTest`)
- Command: `.\mvnw.cmd test -Dtest=JobEditingAndConcurrencyIntegrationTest`
- **Result: 12 tests run, 0 failures, 0 errors, 0 skipped** (Execution time: 36.9s).
- Verified test cases:
  1. `testSuccessfulJobUpdateWithMatchingVersion` — PASS
  2. `testStaleJobUpdateRejectedWithOptimisticLockException` — PASS
  3. `testStaleDraftUpdateRejectedWithOptimisticLockException` — PASS
  4. `testPartialUpdatePreservesOmittedFields` — PASS
  5. `testCannotReassignJobOwnerUserId` — PASS
  6. `testSystemMetadataRemainsImmutable` — PASS
  7. `testCrossTenantJobUpdateBlocked` — PASS
  8. `testIndividualCannotEditAnotherUsersJob` — PASS
  9. `testOrdinaryJobEditDoesNotConsumeQuota` — PASS
  10. `testGetJobByIdReturnsETag` — PASS
  11. `testUpdateJobParsesIfMatchHeader` — PASS
  12. `testAuditLogRecordsFieldChanges` — PASS

### 15.2 Backend Regression Tests (`Modules 04 & 05`)
- Command: `.\mvnw.cmd test "-Dtest=JobCreationFormAndDraftIntegrationTest,JobManagementServiceIntegrationTest"`
- **Result: 24 tests run, 0 failures, 0 errors, 0 skipped** (Execution time: 36.2s).

### 15.3 Frontend Concurrency Tests (`job-editing-concurrency.test.mjs`)
- Command: `node --test src/test/javascript/job-editing-concurrency.test.mjs`
- **Result: 8 tests run, 0 failures, 0 cancelled, 0 skipped** (Execution time: 148ms).

### 15.4 Frontend Regression Tests (`job-creation-form.test.mjs`)
- Command: `node --test src/test/javascript/job-creation-form.test.mjs`
- **Result: 13 tests run, 0 failures, 0 cancelled, 0 skipped** (Execution time: 170ms).

---

## 16. Exact Verification Commands

```powershell
# Run Module 06 Backend Concurrency & Editing Test Suite
.\mvnw.cmd test -Dtest=JobEditingAndConcurrencyIntegrationTest

# Run Backend Regression Test Suites (Modules 04 & 05)
.\mvnw.cmd test "-Dtest=JobCreationFormAndDraftIntegrationTest,JobManagementServiceIntegrationTest"

# Run Frontend Concurrency & Editing Test Suite
node --test src/test/javascript/job-editing-concurrency.test.mjs

# Run Frontend Regression Test Suite (Module 05)
node --test src/test/javascript/job-creation-form.test.mjs
```

---

## 17. Known Issues and Blockers

- **None**: All compilation, tests, and static checks passed with 0 errors.

---

## 18. Remaining Dependencies on Future Modules

- **Module 07 (Publishing, Scheduling & Expiration)**: Owns scheduled activation dates, automated expiration cron tasks, and reapproval workflows for published jobs.
- **Module 08 (Job Archival & Soft Deletion)**: Expands candidate retention policies and deep application relationship graph soft-deletion.
- **Module 17 (Subscription & Quota Management)**: Manages subscription checkout, Stripe webhooks, and invoice generation.
- **Module 32 (Audit Logs & Compliance Reporting)**: Provides super admin visual audit explorer for job edit history.
- **Module 35 (Revision Snapshots & Restoration)**: Implements point-in-time diff snapshots and single-click content rollback.
