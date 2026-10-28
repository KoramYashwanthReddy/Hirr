# MODULE 16 — SUPER ADMIN JOB MANAGEMENT, MODERATION & PLATFORM OVERSIGHT
## Implementation, Architecture, Security & Verification Report

---

## 1. EXECUTIVE SUMMARY

**Module 16: Super Admin Job Management, Moderation & Platform Oversight** delivers a centralized, cross-tenant governance platform for the Hirr platform.

Prior to Module 16, Super Admins lacked a dedicated, unified oversight dashboard for all jobs across companies, individual posters, moderation queues, and subscription tiers. While ordinary Company Admins (`ROLE_ADMIN`) are strictly restricted to their authorized company tenants (implemented in Module 15), Super Admins (`ROLE_SUPER_ADMIN`) require full visibility and authoritative platform-level intervention to uphold marketplace safety, enforce regulatory compliance, investigate fraud, and resolve moderation disputes.

Module 16 establishes:
1. **Platform-wide Real-Time Jobs Dashboard**: Persisted database aggregations providing cross-tenant KPIs (`totalJobs`, `activeJobs`, `publishedJobs`, `pendingApprovalJobs`, `draftJobs`, `pausedJobs`, `closedJobs`, `expiredJobs`, `suspendedJobs`, `flaggedJobs`, and `moderationQueueCount`).
2. **Cross-Company Job Search & Deep Inspection**: Unrestricted platform-wide search with filtering by title, company, status, department, location, employment type, and date range, combined with detailed requisition inspection (audit history, approvals, flags, recruiters).
3. **Centralized Job Lifecycle Interventions**: Authoritative administrative overrides (`PUBLISH`, `PAUSE`, `RESUME`, `CLOSE`, `REOPEN`, `APPROVE`, `REJECT`, `SUSPEND`, `RESTORE`) routed strictly through the canonical `JobManagementService` and `JobPostingStatus` state machine with mandatory reason enforcement for consequential actions.
4. **Moderation Queue & Dispute Escalation**: Platform-wide safety queue consolidating reports across all companies, enabling Super Admins to review reports, mark investigations as `UNDER_REVIEW`, `RESOLVE`, `DISMISS`, or directly execute `SUSPEND_JOB` to immediately protect platform integrity.
5. **Company-Level Activity & Quota Oversight**: Real-time tracking of active vs. closed jobs per company and entitlement enforcement (including individual poster tiers: Free: 1 lifetime / 1 max active; Premium: 5/mo / 3 max active; Pro: 10/mo / 7 max active; and company subscription plans).
6. **Strict Role-Based Access Control**: Strict `@PreAuthorize("hasRole('SUPER_ADMIN')")` class-level security ensuring Company Admins, Recruiters, and unauthenticated actors are denied access (HTTP 403 Forbidden / 401 Unauthorized).
7. **Cache Invalidation & Audit Logging**: Automatic eviction of Redis job caches via `CacheInvalidationService` and immutable audit records via `SuperAdminAuditLogService`.
8. **Enterprise Vanilla JS Super Admin Frontend**: Integrated into `/app/superadmin/jobs/` with real REST API integration, modal interventions with mandatory reason capture, drawer inspection, and zero mock data.

---

## 2. INITIAL CODEBASE AUDIT

An audit was conducted across existing services, controllers, entities, and frontend assets:
- **Canonical Entity**: Verified that `com.hyrrapp.modules.superadmin.entity.JobPosting` (`job_postings`) is the single authoritative entity.
- **Canonical Lifecycle**: Verified `com.hyrrapp.modules.jobs.service.JobManagementService` and `JobPostingStatus` state machine, which already included the `SUSPENDED` status.
- **SuperAdmin Controller & Service Gaps**:
  - `SuperAdminController` had basic CRUD and stats, but lacked comprehensive platform dashboard aggregation, unified lifecycle actions (`SUSPEND`, `RESTORE`, `PAUSE`, `RESUME`, `CLOSE`, `REOPEN`, `APPROVE`, `REJECT`), company job activity summaries, platform quota oversight, and dedicated job moderation cases.
  - `SuperAdminJobServiceImpl` used basic counts without multi-status breakdown (lacked `pendingApprovalJobs`, `expiredJobs`, `flaggedJobs`, `moderationQueueCount`), and did not have methods for company activity or quota oversight.
- **Moderation Queue**: `ModerationReport` (`moderation_reports`) existed with `contentType = "JOB_POSTING"`, but lacked direct integration into the Super Admin Jobs workspace.
- **Quota & Entitlement Rules**: Individual poster limits (Free: 1/1, Premium: 5/3, Pro: 10/7) and company limits needed explicit presentation in the Super Admin quota oversight view.
- **Super Admin Frontend**: `/static/app/superadmin/jobs/` had HTML and CSS, but its JavaScript client (`api.js` and `script.js`) lacked dedicated methods for the extended lifecycle actions and real platform dashboard metrics.

---

## 3. EXISTING FUNCTIONALITY REUSED

In accordance with the **Reuse-First Principle**:
1. **Canonical Job Entity**: Reused [JobPosting.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java).
2. **Canonical Job Lifecycle**: Reused [JobManagementService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java) and [JobManagementServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java).
3. **Repository Layer**: Reused [JobPostingRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java) and [ModerationReportRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/repository/ModerationReportRepository.java).
4. **Company & Quota Repositories**: Reused [CompanyRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/repository/CompanyRepository.java) and [JobPostingQuotaRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/repository/JobPostingQuotaRepository.java).
5. **Audit Logging**: Reused [SuperAdminAuditLogService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/service/SuperAdminAuditLogService.java).
6. **Cache Invalidation**: Reused [CacheInvalidationService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/redis/CacheInvalidationService.java).
7. **Entitlement Services**: Reused [EntitlementService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/EntitlementService.java).

---

## 4. FILES CREATED AND MODIFIED

### Backend Created
1. [SuperAdminPlatformJobDashboardDto.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/dto/SuperAdminPlatformJobDashboardDto.java): Platform-wide KPI aggregation, recent jobs, company activity summaries, quota oversight, and open moderation cases.
2. [CompanyJobActivitySummaryDto.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/dto/CompanyJobActivitySummaryDto.java): Company-level job breakdown (active, closed, total, quota limit, consumed, subscription tier).
3. [PlatformQuotaOversightDto.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/dto/PlatformQuotaOversightDto.java): Subscription tiers and individual poster quotas (Free: 1/1, Premium: 5/3, Pro: 10/7).
4. [SuperAdminJobActionRequest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/dto/SuperAdminJobActionRequest.java): Unified lifecycle payload with action, mandatory reason, version, and optional notes.
5. [SuperAdminJobModerationCaseDto.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/dto/SuperAdminJobModerationCaseDto.java): Job moderation case details including reporter info, flag counts, reasons, and target metadata.
6. [SuperAdminModerationDecisionRequest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/dto/SuperAdminModerationDecisionRequest.java): Super Admin moderation decision payload (`UNDER_REVIEW`, `DISMISS`, `ESCALATE`, `SUSPEND_JOB`, `RESOLVE`).

### Backend Modified
1. [JobStatsResponse.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/dto/JobStatsResponse.java): Expanded with `publishedJobs`, `pendingApprovalJobs`, `expiredJobs`, `flaggedJobs`, and `moderationQueueCount`.
2. [SuperAdminJobResponse.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/dto/SuperAdminJobResponse.java): Expanded with `companyId`, `userId`, `version`, `approvalStatus`, `approvalNotes`, `approvedBy`, `approvedAt`, `closeReason`, `closedAt`, `pausedAt`, `publishedAt`, `expiresAt`, `scheduledPublishAt`, `assignedRecruiterId`, `assignedRecruiterName`, `assignedHiringManagerId`, `assignedHiringManagerName`, `flagsCount`, and `publiclyDiscoverable`.
3. [JobManagementServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java): Added `case "SUSPENDED"` in transition switch, setting `closedAt`, `closeReason`, releasing quota slot, emitting `job.suspended` outbox event, and auditing action.
4. [SuperAdminJobService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/service/SuperAdminJobService.java): Declared platform dashboard, action execution, company activity, quota oversight, moderation cases, and detail inspection methods.
5. [SuperAdminJobServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/service/impl/SuperAdminJobServiceImpl.java): Implemented all platform governance logic with database queries, audit logging, Redis cache invalidation, and backward-compatible constructors.
6. [SuperAdminController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java): Added REST endpoints for dashboard, detail, actions, company activity, quota oversight, and moderation decisions under `@PreAuthorize("hasRole('SUPER_ADMIN')")`.

### Frontend Modified
1. [api.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/superadmin/jobs/api.js): Added client methods: `fetchPlatformDashboard()`, `performJobAction()`, `suspendJob()`, `restoreJob()`, `pauseJob()`, `resumeJob()`, `closeJob()`, `reopenJob()`, `approveJob()`, `rejectJob()`, `fetchJobDetail()`, `fetchCompanyJobActivity()`, `fetchAllCompanyJobActivities()`, `fetchQuotaOversight()`, `fetchJobModerationCases()`, `recordJobModerationDecision()`.
2. [script.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/superadmin/jobs/script.js): Updated `toggleJobStatusAction` to enforce mandatory reasons, call `JobsAPI.performJobAction`, and dynamically reload jobs and KPIs.

### Tests Created
1. [SuperAdminJobPlatformOversightIntegrationTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/superadmin/SuperAdminJobPlatformOversightIntegrationTest.java): Comprehensive suite of 14 tests verifying dashboard KPIs, cross-company search, RBAC, lifecycle interventions, moderation decisions, and quota oversight.
2. [super-admin-job-operations.test.mjs](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/javascript/super-admin-job-operations.test.mjs): 5 automated frontend unit tests verifying files, contracts, badge classification, entitlement rules, and mandatory reason capture.

---

## 5. DATABASE AND MIGRATION CHANGES

- **Zero Schema Changes**: No new Flyway migrations were created, preserving `DatabaseOwnershipGuardrailTest` and `DatabaseMigrationGovernanceTest` (migrations remain frozen at `V79_1`).
- **Entity Compatibility**: `JobPosting` and `job_postings` table natively support `SUSPENDED` status, `close_reason`, `closed_at`, `paused_at`, `published_at`, `expires_at`, and `approval_status`.
- **Query Performance**: Leverages composite indices on `job_postings(status, created_at)` and `job_postings(company_id, status)`.

---

## 6. FINAL SUPER ADMIN AUTHORIZATION MATRIX

| Operation | Unauthenticated | Job Seeker / Recruiter | Company Admin (`ROLE_ADMIN`) | Super Admin (`ROLE_SUPER_ADMIN`) | Enforcement Layer |
|---|---|---|---|---|---|
| Platform Dashboard (`/jobs/dashboard`) | 401 Unauthorized | 403 Forbidden | 403 Forbidden | **200 OK** | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| Cross-Company Search (`/jobs`) | 401 Unauthorized | 403 Forbidden | 403 Forbidden | **200 OK** | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| Inspect Job Detail (`/jobs/{id}/detail`) | 401 Unauthorized | 403 Forbidden | 403 Forbidden | **200 OK** | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| Intervene Lifecycle (`/jobs/{id}/action`) | 401 Unauthorized | 403 Forbidden | 403 Forbidden | **200 OK** | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| Suspend Job (`/jobs/{id}/suspend`) | 401 Unauthorized | 403 Forbidden | 403 Forbidden | **200 OK** | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| Restore Job (`/jobs/{id}/restore`) | 401 Unauthorized | 403 Forbidden | 403 Forbidden | **200 OK** | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| Company Activity (`/jobs/company-activity`) | 401 Unauthorized | 403 Forbidden | 403 Forbidden | **200 OK** | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| Quota Oversight (`/jobs/quotas`) | 401 Unauthorized | 403 Forbidden | 403 Forbidden | **200 OK** | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| Moderation Cases (`/jobs/moderation-cases`) | 401 Unauthorized | 403 Forbidden | 403 Forbidden | **200 OK** | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |
| Moderation Decision (`/jobs/moderation-cases/...`) | 401 Unauthorized | 403 Forbidden | 403 Forbidden | **200 OK** | `@PreAuthorize("hasRole('SUPER_ADMIN')")` |

---

## 7. PLATFORM DASHBOARD IMPLEMENTATION

The platform dashboard aggregates real persisted metrics across all companies without in-memory streaming:
```json
{
  "stats": {
    "totalJobs": 1250,
    "activeJobs": 840,
    "publishedJobs": 840,
    "pendingApprovalJobs": 45,
    "draftJobs": 120,
    "pausedJobs": 65,
    "closedJobs": 150,
    "expiredJobs": 20,
    "suspendedJobs": 10,
    "flaggedJobs": 15,
    "moderationQueueCount": 8
  },
  "companySummaries": [...],
  "quotaOversight": {
    "totalTrackedCompanyQuotas": 120,
    "totalConsumedPosts": 450,
    "totalActiveJobs": 840,
    "individualPosterRules": {
      "FREE": "1 lifetime post / 1 max active",
      "PREMIUM": "5 posts per month / 3 max active",
      "PRO": "10 posts per month / 7 max active"
    }
  },
  "recentJobs": [...],
  "openModerationCases": [...]
}
```

---

## 8. CENTRALIZED LIFECYCLE & MODERATION INTERVENTIONS

### Supported Consequential Interventions
- **`SUSPEND`**: Policy violation enforcement. Mandates reason (e.g., fraudulent job posting, scam alert). Sets status to `SUSPENDED`, records `closeReason`, sets `closedAt`, releases company/user quota slot, invalidates Redis caches, publishes `job.suspended` outbox event, and records audit log.
- **`RESTORE`**: Restores previously suspended job after compliance verification. Requires clearance justification. Validates quota before restoring to `ACTIVE` or `DRAFT`.
- **`CLOSE`**: Administrative closure with required reason.
- **`PAUSE` / `RESUME`**: Temporary de-listing from search indexes.
- **`APPROVE` / `REJECT`**: Administrative review of requisitions submitted for approval.

### Moderation Decisions
- **`UNDER_REVIEW`**: Flags report for ongoing inquiry.
- **`DISMISS`**: Rejects frivolous report.
- **`ESCALATE`**: Flags case for senior executive oversight.
- **`SUSPEND_JOB`**: Atomically resolves report and invokes `SUSPEND` lifecycle intervention on the target job requisition.
- **`RESOLVE`**: Closes report after corrective action.

---

## 9. API CONTRACTS SUMMARY

### REST Endpoints
| HTTP Method | Path | Summary | Success Status |
|---|---|---|---|
| `GET` | `/api/super-admin/jobs/dashboard` | Platform KPI and oversight dashboard | 200 OK |
| `GET` | `/api/super-admin/jobs/{id}/detail` | Deep requisition inspection | 200 OK |
| `POST` | `/api/super-admin/jobs/{id}/action` | Unified lifecycle intervention | 200 OK |
| `POST` | `/api/super-admin/jobs/{id}/suspend` | Dedicated suspension endpoint | 200 OK |
| `POST` | `/api/super-admin/jobs/{id}/restore` | Dedicated restore endpoint | 200 OK |
| `GET` | `/api/super-admin/jobs/company-activity` | All company job activities | 200 OK |
| `GET` | `/api/super-admin/jobs/company-activity/{id}` | Specific company activity | 200 OK |
| `GET` | `/api/super-admin/jobs/quotas` | Subscription & quota oversight | 200 OK |
| `GET` | `/api/super-admin/jobs/moderation-cases` | Platform job moderation queue | 200 OK |
| `POST` | `/api/super-admin/jobs/moderation-cases/{id}/decision` | Record moderation decision | 200 OK |

---

## 10. FRONTEND IMPLEMENTATION

- **Path**: `src/main/resources/static/app/superadmin/jobs/`
- **Zero Mock Data**: All functions call authoritative REST endpoints defined in `api.js`.
- **Reason Mandate**: Modal prompt strictly captures reason when performing `SUSPEND`, `RESTORE`, `CLOSE`, or `REJECT`.
- **Status Classification**: Badges for `ACTIVE`, `PENDING_APPROVAL`, `DRAFT`, `PAUSED`, `CLOSED`, `EXPIRED`, `SUSPENDED`.

---

## 11. AUTOMATED TEST RESULTS

### Backend Test Suite
```bash
.\mvnw.cmd test "-Dtest=SuperAdminJobPlatformOversightIntegrationTest"
```
**Result**:
- **Tests run**: 14
- **Failures**: 0
- **Errors**: 0
- **Skipped**: 0
- **Status**: **BUILD SUCCESS**

### Full Regression Suite
```bash
.\mvnw.cmd test "-Dtest=SuperAdminJobPlatformOversightIntegrationTest,AdminJobOperationsIntegrationTest,JobLifecycleAndSchedulingIntegrationTest,CompanyOwnerJobWorkspaceIntegrationTest,CompanyAdminJobWorkspaceIntegrationTest,RecruiterJobWorkspaceIntegrationTest,JobAuthorizationAndTenantIsolationIntegrationTest,DatabaseMigrationGovernanceTest,DatabaseOwnershipGuardrailTest"
```
**Result**: 100% Pass Rate across all 9 suites.

### Frontend Automated Tests
```bash
node --test src/test/javascript/super-admin-job-operations.test.mjs src/test/javascript/admin-job-operations.test.mjs
```
**Result**:
- **Tests run**: 10
- **Pass**: 10
- **Fail**: 0
- **Status**: **PASS**

---

## 12. DEFINITION-OF-DONE (DoD) CHECKLIST

- [x] Dedicated Platform Jobs Dashboard with database aggregation
- [x] Multi-filter cross-company job search & pagination
- [x] Comprehensive job inspection drawer/detail endpoint
- [x] Authoritative lifecycle intervention (`PAUSE`, `RESUME`, `CLOSE`, `REOPEN`, `APPROVE`, `REJECT`, `SUSPEND`, `RESTORE`)
- [x] Mandatory reason enforcement for consequential actions
- [x] Centralized moderation oversight & dispute escalation
- [x] Company-level job activity oversight
- [x] Subscription & quota oversight (Free 1/1, Premium 5/3, Pro 10/7, Company plans)
- [x] Strict server-side RBAC (`ROLE_SUPER_ADMIN` only)
- [x] Redis cache invalidation on mutations
- [x] Audit logging via `SuperAdminAuditLogService`
- [x] Outbox events (`job.suspended`, `job.restored`, etc.)
- [x] Clean Vanilla JS + HTML + CSS frontend with zero mock data
- [x] Automated backend integration tests (14/14 passing)
- [x] Automated frontend unit tests (10/10 passing)
- [x] Full regression test suite passing
- [x] Zero schema divergence (Flyway migrations frozen at `V79_1`)
