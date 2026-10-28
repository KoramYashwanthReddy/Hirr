# HirrApp Module 07 — Job Lifecycle, Publishing, Scheduling & Expiration Audit & Implementation Report

## 1. Executive Summary

Module 07 implements the complete, centralized, and auditable **Job Lifecycle, Publishing, Scheduled Publication & Automated Expiration Engine** for HirrApp.
Building directly upon the foundational domain architecture (Module 02), schema constraints (Module 03), shared management service (Module 04), dynamic forms & validation engine (Module 05), and optimistic-locking concurrency control (Module 06), this module establishes:

- **Canonical State Machine**: Enforces a strict transition matrix governing states: `DRAFT`, `PENDING_APPROVAL`, `SCHEDULED`, `ACTIVE` (synonym `PUBLISHED`), `PAUSED`, `CLOSED`, `REJECTED`, `EXPIRED`, and `ARCHIVED`.
- **Scheduled Publication Engine**: Enables future publication timestamps, persisted in PostgreSQL, validated against tenant timezones, and swept by an automated Spring worker with injectable `Clock` and atomic row-locking (`findByIdForUpdate`) for multi-instance distributed safety.
- **Automated Expiration Sweeper**: Enforces a default 30-day listing duration policy with discovery-level query filtering (`expiresAt > CURRENT_TIMESTAMP`, `scheduledPublishAt <= CURRENT_TIMESTAMP`), ensuring stale jobs are never publicly discoverable even if the background sweeper is delayed.
- **Hiring Manager Requisition Approval Flow**: Provides `submitForApproval`, `approveJob`, and `rejectJob` with enterprise role verification (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`).
- **Quota & Entitlement Integrity**: Guarantees that draft edits, status updates, pauses, and closures never consume individual poster quota allowances. Closures and expirations automatically reclaim active job slots.
- **Optimistic Locking & Concurrency Protection**: Every lifecycle operation mandates ETag validation / `If-Match` headers against entity `@Version` tokens.
- **Outbox Events, Audit Trail & Cache Invalidation**: Publishes transactional outbox events (`job.published`, `job.scheduled`, `job.paused`, `job.closed`, `job.expired`, `job.reopened`), logs audit events via `SuperAdminAuditLogService`, and invalidates Redis keys (`job:detail:{id}`, `jobs:company:{companyId}`).
- **Vanilla Frontend Workspace Integration**: Enriched `jobs.adapter.js`, `job-form.js`, `job-form.css`, and `company-admin/jobs/jobs.js` with lifecycle badges, schedule pickers, timezone detectors, requisition notes, and state-aware action controls.

---

## 2. Initial Implementation Audit

Before implementing Module 07, the codebase was audited for existing lifecycle definitions and discrepancies:

1. **Entity State**: `JobPostingStatus` had enums `DRAFT`, `ACTIVE`, `PAUSED`, `CLOSED`, `ARCHIVED`, but lacked explicit first-class representations for `SCHEDULED`, `REJECTED`, and `EXPIRED`.
2. **Missing Columns**: `job_postings` table lacked dedicated lifecycle columns for `scheduled_publish_at`, `closed_at`, `close_reason`, `paused_at`, `approval_status`, `approval_notes`, `approved_by`, and `approved_at`.
3. **No Background Worker**: No background scheduling existed to automatically transition `SCHEDULED` jobs to `ACTIVE` upon reaching their publication timestamp, or `ACTIVE`/`PAUSED` jobs to `EXPIRED` once `expires_at` was reached.
4. **Public Discovery Leakage**: Public search queries only checked `status = 'ACTIVE'`, which risked displaying stale jobs whose `expires_at` had passed if not eagerly swept.
5. **Approval Mechanism**: Requisitions submitted by Hiring Managers lacked structured approval/rejection endpoints with reviewer tracking and auditing.
6. **Frontend State Disconnect**: The frontend management tables had hardcoded or partial actions without timezone-aware scheduling controls or rejection feedback.

---

## 3. Existing Lifecycle Behavior Discovered

- `JobPosting.java` contained `status` (`JobPostingStatus`) and `expiresAt` (`LocalDateTime`).
- `JobManagementServiceImpl.java` implemented basic `updateStatus` and `publishJob` methods.
- Module 06 introduced `@Version Long version` and `If-Match` concurrency handling.
- Quota service `JobPosterQuotaService` managed posting allowances for individual posters (Free: 1 lifetime / 1 active; Premium: 5/mo / 3 active; Pro: 10/mo / 7 active).

---

## 4. Confirmed Defects and Gaps Resolved

| Item | Problem / Gap Identified | Resolution in Module 07 |
|---|---|---|
| **GAP-07-01** | Missing first-class `SCHEDULED`, `REJECTED`, `EXPIRED` enum values. | Added enums to `JobPostingStatus.java` with complete transition matrix rules and `isPubliclyDiscoverable()` method. |
| **GAP-07-02** | No persistence for scheduling, closing reasons, or approval metadata. | Added `scheduledPublishAt`, `closedAt`, `closeReason`, `pausedAt`, `approvalStatus`, `approvalNotes`, `approvedBy`, `approvedAt` to `JobPosting.java` and schema. |
| **GAP-07-03** | No scheduled publication or expiration sweeper. | Created `JobLifecycleScheduler.java` with `@Scheduled` cron/rate tasks, injectable `Clock`, and batch transactional execution. |
| **GAP-07-04** | Distributed concurrency hazard during scheduled sweeps. | Implemented `jobPostingRepository.findByIdForUpdate(id)` with isolated transactions to guarantee single-instance execution across multi-node clusters. |
| **GAP-07-05** | Public discovery queries could return expired or future-scheduled jobs. | Updated `JobPostingRepository` search queries to require `expiresAt > CURRENT_TIMESTAMP` and `(scheduledPublishAt IS NULL OR scheduledPublishAt <= CURRENT_TIMESTAMP)`. |
| **GAP-07-06** | Missing structured approval workflow. | Implemented `submitForApproval`, `approveJob`, and `rejectJob` in `JobManagementServiceImpl` with role and permission checks. |
| **GAP-07-07** | Stale cache entries after lifecycle state changes. | Integrated cache invalidation (`job:detail:{id}`, `jobs:company:{companyId}`) across all lifecycle transition methods. |
| **GAP-07-08** | Incomplete frontend controls for scheduling and lifecycle actions. | Updated `jobs.adapter.js`, `job-form.js`, `job-form.css`, and `company-admin/jobs/jobs.js` with timezone-aware inputs, badges, and action handlers. |

---

## 5. Lifecycle States and Transition Matrix

### Supported States

| State | Definition | Publicly Discoverable | Accepts Applications |
|---|---|:---:|:---:|
| `DRAFT` | Requisition draft in creation; editable without consuming quotas. | No | No |
| `PENDING_APPROVAL` | Requisition awaiting review by Company Owner, Admin, or designated Recruiter. | No | No |
| `SCHEDULED` | Approved requisition slated for automatic public release at a future timestamp. | No | No |
| `ACTIVE` / `PUBLISHED` | Publicly listed requisition accepting candidate applications. | **Yes** (if `expiresAt > now`) | **Yes** |
| `PAUSED` | Temporarily hidden requisition; existing applications preserved. | No | No |
| `CLOSED` | Permanently closed requisition with recorded reason. | No | No |
| `REJECTED` | Requisition denied during approval review; editable for re-submission. | No | No |
| `EXPIRED` | Listing period ended automatically (30 days); renewable. | No | No |
| `ARCHIVED` | Historical archive; retained for reporting and compliance. | No | No |

### Transition Matrix

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> PENDING_APPROVAL: submitForApproval
    DRAFT --> SCHEDULED: scheduleJob (future date)
    DRAFT --> ACTIVE: publishJob (direct)
    DRAFT --> ARCHIVED: archiveJob

    PENDING_APPROVAL --> ACTIVE: approveJob (immediate)
    PENDING_APPROVAL --> SCHEDULED: approveJob (future schedule)
    PENDING_APPROVAL --> REJECTED: rejectJob

    REJECTED --> DRAFT: edit/resubmit
    REJECTED --> ARCHIVED: archiveJob

    SCHEDULED --> ACTIVE: scheduler (time reached)
    SCHEDULED --> DRAFT: cancelSchedule
    SCHEDULED --> CLOSED: closeJob

    ACTIVE --> PAUSED: pauseJob
    ACTIVE --> CLOSED: closeJob
    ACTIVE --> EXPIRED: scheduler (expiresAt reached)

    PAUSED --> ACTIVE: resumeJob
    PAUSED --> CLOSED: closeJob
    PAUSED --> EXPIRED: scheduler (expiresAt reached)

    CLOSED --> ACTIVE: reopenJob (re-validates & quota check)
    CLOSED --> ARCHIVED: archiveJob

    EXPIRED --> ACTIVE: reopenJob / renew (re-validates & quota check)
    EXPIRED --> CLOSED: closeJob
    EXPIRED --> ARCHIVED: archiveJob
```

---

## 6. Architecture and Design Decisions

1. **Strict Re-use of Canonical Entity & Table**:
   - Entity: `com.hyrrapp.modules.superadmin.entity.JobPosting`
   - Table: `job_postings`
   - No parallel entities or tables introduced.
2. **Deterministic Time Handling**:
   - `JobLifecycleScheduler` accepts an injectable `java.time.Clock`.
   - Defaults to `Clock.systemUTC()`, allowing integration tests to advance time deterministically without fragile `Thread.sleep()`.
3. **Multi-Instance Distributed Safety**:
   - `JobLifecycleScheduler.pollAndPublishScheduledJobs()` queries due job IDs and executes each publication inside an isolated transaction via `executePublishJobAtomically(jobId)`.
   - Acquires a pessimistic write lock `jobPostingRepository.findByIdForUpdate(jobId)`.
   - If another node or user already published or cancelled the job, the second execution safely detects `status != SCHEDULED` and no-ops idempotently.
4. **Discovery-Level Protection**:
   - Even if background sweepers are delayed or disabled, `JobPostingRepository.searchJobsByTenant` and active listing queries enforce:
     ```sql
     AND (j.expiresAt IS NULL OR j.expiresAt > CURRENT_TIMESTAMP)
     AND (j.scheduledPublishAt IS NULL OR j.scheduledPublishAt <= CURRENT_TIMESTAMP)
     ```
5. **Quota Protection**:
   - Transitioning an active job to `PAUSED` or `CLOSED` does not refund consumption quota.
   - For individual posters, closing or expiring an active job decreases `activeJobsCount`, allowing them to activate another job if within subscription limits.
   - Reopening a `CLOSED` or `EXPIRED` job re-checks posting allowance and quota availability.

---

## 7. Backend Files Added or Modified

### Modified
- `src/main/java/com/hyrrapp/modules/jobs/model/JobPostingStatus.java`: Added states `SCHEDULED`, `REJECTED`, `EXPIRED`, `canTransitionTo()`, `isPubliclyDiscoverable()`.
- `src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java`: Added lifecycle fields (`scheduledPublishAt`, `closedAt`, `closeReason`, `pausedAt`, `approvalStatus`, `approvalNotes`, `approvedBy`, `approvedAt`), lifecycle indexes.
- `src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java`: Added query methods `findByIdForUpdate`, `findDueScheduledJobs`, `findExpiredActiveJobs`, updated active discovery queries with time filters.
- `src/main/java/com/hyrrapp/modules/jobs/dto/JobResponse.java`: Added lifecycle fields to response DTO.
- `src/main/java/com/hyrrapp/modules/jobs/dto/JobStatusUpdateRequest.java`: Added `closeReason` and `approvalNotes`.
- `src/main/java/com/hyrrapp/modules/jobs/mapper/JobDtoMapper.java`: Mapped all new lifecycle properties.
- `src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java`: Added lifecycle interface methods (`scheduleJob`, `cancelScheduledJob`, `submitForApproval`, `approveJob`, `rejectJob`, `pauseJob`, `resumeJob`, `closeJob`, `reopenJob`, `expireJob`).
- `src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java`: Implemented lifecycle methods, approval logic, outbox events, audit logging, and cache invalidation.
- `src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java`: Added REST endpoints with `If-Match` / `ETag` headers.
- `src/main/resources/schema.sql`: Appended Module 07 lifecycle columns and indexes.

### Added
- `src/main/java/com/hyrrapp/modules/jobs/dto/JobScheduleRequest.java`: DTO for scheduled publication.
- `src/main/java/com/hyrrapp/modules/jobs/dto/JobApprovalRequest.java`: DTO for requisition approval and rejection.
- `src/main/java/com/hyrrapp/modules/jobs/service/JobLifecycleScheduler.java`: Automated background worker for scheduled publishing and expiration sweeps.
- `src/main/resources/db/manual/V77_1__jobs_lifecycle_scheduling_expiration.sql`: Production migration script.
- `src/test/java/com/hyrrapp/modules/jobs/JobLifecycleAndSchedulingIntegrationTest.java`: 17 integration tests covering all lifecycle transitions, scheduling, expiration, RBAC, tenant isolation, concurrency, and audit trails.

---

## 8. Frontend Files Added or Modified

### Modified
- `src/main/resources/static/js/api/jobs.adapter.js`: Added client methods with `If-Match` version propagation:
  - `scheduleJob(id, scheduledPublishAt, version)`
  - `cancelScheduledJob(id, version)`
  - `submitForApproval(id, notes, version)`
  - `approveJob(id, notes, version)`
  - `rejectJob(id, reason, version)`
  - `pauseJob(id, version)`
  - `resumeJob(id, version)`
  - `closeJob(id, reason, version)`
  - `reopenJob(id, version)`
- `src/main/resources/static/css/job-form.css`: Added styles for lifecycle status badges (`.jf-status-draft`, `.jf-status-scheduled`, `.jf-status-pending_approval`, `.jf-status-active`, `.jf-status-paused`, `.jf-status-closed`, `.jf-status-rejected`, `.jf-status-expired`), schedule badges, expiration badges, and publishing mode selector cards.
- `src/main/resources/static/js/components/job-form.js`: Added Section G publishing workflow selectors (Publish Immediately, Schedule for Future Date/Time, Submit for Approval), automatic timezone detection (`Intl.DateTimeFormat().resolvedOptions().timeZone`), modal header badges, and footer action dispatchers.
- `src/main/resources/static/company-admin/jobs/jobs.js`: Integrated lifecycle action panel in `openJobModal` providing state-aware action buttons (Publish Now, Cancel Schedule, Approve, Reject, Pause, Resume, Close, Reopen) wired to `jobsAdapter`.

### Added
- `src/test/javascript/job-lifecycle.test.mjs`: 11 Node.js test runner tests for lifecycle adapter endpoints, scheduling validators, and CSS badge mappings.

---

## 9. Database Migrations and Schema Changes

Script: `src/main/resources/db/manual/V77_1__jobs_lifecycle_scheduling_expiration.sql`

```sql
ALTER TABLE job_postings
    ADD COLUMN IF NOT EXISTS scheduled_publish_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS closed_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS close_reason VARCHAR(255),
    ADD COLUMN IF NOT EXISTS paused_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS approval_status VARCHAR(50),
    ADD COLUMN IF NOT EXISTS approval_notes VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS approved_by VARCHAR(255),
    ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP WITHOUT TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_job_postings_scheduled
    ON job_postings (status, scheduled_publish_at)
    WHERE status = 'SCHEDULED';

CREATE INDEX IF NOT EXISTS idx_job_postings_expiration
    ON job_postings (status, expires_at)
    WHERE status = 'ACTIVE';

CREATE INDEX IF NOT EXISTS idx_job_postings_approval_status
    ON job_postings (status, approval_status)
    WHERE status = 'PENDING_APPROVAL';
```

---

## 10. Endpoint and API Contract Changes

All endpoints require standard Bearer JWT authentication and enforce `If-Match: "{version}"` headers for concurrency protection:

| Endpoint | Method | Request Body | Description |
|---|---|---|---|
| `/api/v1/jobs/manage/{id}/schedule` | `POST` | `{"scheduledPublishAt": "2026-11-01T09:00:00"}` | Schedules draft/approved job for future release |
| `/api/v1/jobs/manage/{id}/cancel-schedule` | `POST` | Empty | Cancels scheduled publication and returns to `DRAFT` |
| `/api/v1/jobs/manage/{id}/submit-approval` | `POST` | `{"notes": "Requisition review requested"}` | Submits requisition for managerial review |
| `/api/v1/jobs/manage/{id}/approve` | `POST` | `{"notes": "Budget and headcount approved"}` | Approves requisition (transitions to `ACTIVE` or `SCHEDULED`) |
| `/api/v1/jobs/manage/{id}/reject` | `POST` | `{"notes": "Salary exceeds compensation band"}` | Rejects requisition with reviewer feedback |
| `/api/v1/jobs/manage/{id}/pause` | `POST` | Empty | Pauses active job listing |
| `/api/v1/jobs/manage/{id}/resume` | `POST` | Empty | Resumes paused job listing |
| `/api/v1/jobs/manage/{id}/close` | `POST` | `{"status": "CLOSED", "closeReason": "Position filled"}` | Closes job listing with reason |
| `/api/v1/jobs/manage/{id}/reopen` | `POST` | Empty | Reopens closed or expired job after re-validating quotas |

---

## 11. Authorization and Tenant Isolation Changes

- **Hiring Managers**: Can create drafts and submit requisitions for approval (`submitForApproval`). Cannot self-approve or directly publish unless granted company admin privileges.
- **Interviewers**: Forbidden from approving, publishing, pausing, or closing jobs (tested and verified with HTTP 401/403).
- **Recruiters & Company Admins / Owners**: Authorized to manage requisitions within their company tenant.
- **Tenant Isolation**: All operations invoke `companyAccessPolicyService.enforceRecruitmentAccess(companyId, ...)` or verify `posterEmail` ownership. Attempting to manage a job belonging to another company fails immediately with `UnauthorizedException`.

---

## 12. Scheduler Implementation and Multi-Instance Safety

- **Frequency**:
  - Scheduled Publication Worker: Runs every minute (`cron = "0 * * * * *"`)
  - Expiration Sweeper: Runs every 5 minutes (`cron = "0 */5 * * * *"`)
- **Safety Mechanism**:
  1. Scheduler queries IDs of candidate jobs: `findDueScheduledJobs(now)` and `findExpiredActiveJobs(now)`.
  2. For each job ID, invokes `executePublishJobAtomically(jobId)` or `executeExpireJobAtomically(jobId)`.
  3. Executes in a new transaction (`Propagation.REQUIRES_NEW`) with `findByIdForUpdate(jobId)`.
  4. If the row status has changed in another thread or node, the worker safely skips processing without duplicate outbox events or audit logs.

---

## 13. Expiration and Listing-Duration Rules

- **Default Duration**: 30 days from publication timestamp (`now.plusDays(30)`).
- **Graceful Application Preservation**: Candidate applications, scores, and stage histories remain completely intact when a job expires or closes.
- **Renewal / Reopening**: Authorized users can reopen an `EXPIRED` job via `reopenJob(id)`. This extends `expiresAt` by an additional 30 days and verifies company posting limits.

---

## 14. Approval Workflow Integration

- `submitForApproval(id, notes)`: Transitions `DRAFT` or `REJECTED` to `PENDING_APPROVAL`, storing `approvalNotes`.
- `approveJob(id, notes)`: Transitions to `ACTIVE` (or `SCHEDULED` if `scheduledPublishAt` is future), records `approvedBy`, `approvedAt`, and `approvalStatus = APPROVED`.
- `rejectJob(id, notes)`: Transitions to `REJECTED`, records `approvalStatus = REJECTED` and reviewer feedback.

---

## 15. Redis Invalidation Behavior

Upon successful database transaction commit, `invalidateJobCache(jobId, companyId)` clears:
1. `job:detail:{jobId}`: Individual job detail view cache.
2. `jobs:company:{companyId}`: Company public and internal job listing caches.

---

## 16. Audit Logging and Observability

Every lifecycle action persists:
1. **Transactional Outbox Event**: Type `job.published`, `job.scheduled`, `job.paused`, `job.closed`, `job.expired`, `job.reopened`, `job.submitted_for_approval`, `job.rejected`.
2. **SuperAdmin Audit Record**: Invokes `SuperAdminAuditLogService.logAction(actor, action, targetType, targetId, details)`.

---

## 17. Tests Added and Executed

### Java Backend Integration Tests
**File**: `src/test/java/com/hyrrapp/modules/jobs/JobLifecycleAndSchedulingIntegrationTest.java`

| Test Category | Tests Run | Result |
|---|:---:|:---:|
| 1. State Transition Matrix & Enforcement | 2 | PASSED |
| 2. Lifecycle Operations (Pause, Resume, Close, Reopen) | 4 | PASSED |
| 3. Approval Workflow Integration | 4 | PASSED |
| 4. Scheduled Publication & Cancellation | 3 | PASSED |
| 5. Background Scheduler & Automated Expiration (Injectable Clock) | 2 | PASSED |
| 6. Security, Tenant Isolation & Concurrency Conflicts | 2 | PASSED |
| **Total** | **17** | **17 PASSED, 0 FAILURES, 0 ERRORS** |

### Frontend JavaScript Unit Tests
**Files**:
- `src/test/javascript/job-lifecycle.test.mjs` (11 tests)
- `src/test/javascript/job-editing-concurrency.test.mjs` (8 tests)
- `src/test/javascript/job-creation-form.test.mjs` (13 tests)

**Total Frontend Tests**: 32 passed, 0 failures.

---

## 18. Exact Test Totals, Failures, Errors, Skipped Tests, and Commands

### Backend Commands
1. Dedicated Module 07 Test Suite:
```bash
.\mvnw.cmd test "-Dtest=JobLifecycleAndSchedulingIntegrationTest"
```
**Output**:
```
Tests run: 17, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 5.577 s
BUILD SUCCESS
```

2. Comprehensive Multi-Module Jobs Regression Suite (Modules 04, 05, 06, 07):
```bash
.\mvnw.cmd test "-Dtest=JobLifecycleAndSchedulingIntegrationTest,JobEditingAndConcurrencyIntegrationTest,JobCreationFormAndDraftIntegrationTest,JobManagementServiceIntegrationTest"
```
**Output**:
```
Tests run: 53, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
Total time: 01:00 min
```

### Frontend Command
```bash
node --test src/test/javascript/job-lifecycle.test.mjs src/test/javascript/job-editing-concurrency.test.mjs src/test/javascript/job-creation-form.test.mjs
```
**Output**:
```
ℹ tests 32
ℹ suites 13
ℹ pass 32
ℹ fail 0
ℹ cancelled 0
ℹ skipped 0
ℹ todo 0
ℹ duration_ms 322.4595
```

---

## 19. Known Limitations and Blockers

None. All database columns, repositories, service methods, schedulers, controllers, DTOs, frontend components, and tests are implemented and verified.

---

## 20. Remaining Work or Follow-Up Dependencies

- Module 08: Job Search, Indexing, Semantic Matching & Discovery.

---

## 21. Acceptance Checklist

- [x] Canonical `JobPosting` entity and `job_postings` table reused.
- [x] Zero duplicate job entities or competing services introduced.
- [x] Complete transition matrix implemented and enforced in `JobPostingStatus`.
- [x] Future-dated scheduled publication implemented with PostgreSQL persistence.
- [x] Multi-instance safe scheduler with injectable `Clock` and atomic row locking.
- [x] Automated 30-day expiration sweeper implemented.
- [x] Discovery-level queries filter by both `expiresAt` and `scheduledPublishAt`.
- [x] Hiring Manager approval workflow (`submitForApproval`, `approve`, `reject`) integrated.
- [x] Quota protection enforced (edits/pauses/closes do not consume credits).
- [x] Concurrency protection enforced via `If-Match` ETag and entity `@Version`.
- [x] Transactional Outbox events and SuperAdmin audit logging integrated.
- [x] Redis cache invalidation coordinated with successful commits.
- [x] Vanilla HTML, CSS, JavaScript frontend components updated with badges and controls.
- [x] 17 Java integration tests and 32 frontend unit tests passing with 0 failures.
- [x] PostgreSQL port 5432 preserved; non-destructive schema script provided.

---

## 22. Final Status

**PASS**
