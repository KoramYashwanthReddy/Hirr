# HIRRAPP MODULE 08 — JOB AUTHORIZATION, RBAC, TENANT ISOLATION & OWNERSHIP SECURITY
## Implementation, Audit & Production Security Hardening Report

---

### 1. EXECUTIVE SUMMARY

* **Module Focus:** Complete end-to-end authorization, Role-Based Access Control (RBAC), multi-tenant data isolation, resource ownership security, IDOR immunity, and security audit observability across all HirrApp Jobs-domain endpoints and storage layers.
* **Architecture Style:** Hardened modular monolith adhering strictly to established security practices suitable for enterprise recruitment platforms competing with LinkedIn and Naukri.
* **Canonical Entity & Table:** Reused canonical `com.hyrrapp.modules.superadmin.entity.JobPosting` entity and PostgreSQL table `job_postings`. Zero competing entities or duplicated tables introduced.
* **Authentication Integrity:** Reused canonical Spring Security and JWT infrastructure with `UserPrincipal` and verified database relationships. Zero secondary auth mechanisms created. Client-supplied identity headers, body IDs, and query parameters are strictly untrusted.
* **Verification Outcome:** 100% of security integration tests passed (`20/20` in [JobAuthorizationAndTenantIsolationIntegrationTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/jobs/JobAuthorizationAndTenantIsolationIntegrationTest.java)), 100% of jobs domain regression tests passed (`73/73` in backend suite), and 100% of frontend Node.js security & lifecycle tests passed (`37/37`).
* **Final Status:** `PASS`.

---

### 2. INITIAL SECURITY AUDIT

Before code modification, a systematic audit of all Jobs-domain controllers, services, repositories, and caches was conducted. The audit uncovered critical security risks:

1. **Public Information Disclosure & IDOR in User Job Retrieval (`/api/jobs/{id}`):**
   * *Vulnerability:* [UserJobController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java) directly queried `jobPostingRepository.findById(id)` without verifying whether the requisition was in `ACTIVE` status or within unexpired listing dates.
   * *Impact:* Any unauthenticated job seeker or web crawler could probe incremental numeric IDs and view unpublished `DRAFT`, confidential `PENDING_APPROVAL`, internal rejected, closed, or expired job postings.
2. **Cross-Tenant Information Leakage in Draft Requisitions (`/api/v1/jobs/manage/drafts`):**
   * *Vulnerability:* In [JobManagementController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java) and [JobManagementServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java), calling `getDrafts` without a `companyId` previously queried all drafts in the database without scoping to the authenticated caller's identity or membership.
   * *Impact:* Unscoped draft queries leaked other companies' and other individual posters' unpublished requisitions.
3. **Client-Supplied Owner ID Tampering in Job Creation (`POST /api/v1/jobs/manage`):**
   * *Vulnerability:* `JobCreateRequest.userId` could be supplied by the HTTP client and was bound directly to the persisted `JobPosting` entity without verifying against `UserPrincipal.getId()`.
   * *Impact:* Malicious actors could forge job postings under other users' identities.
4. **Missing Tenant Verification in Company Job Requisitions (`/api/v1/jobs/manage/company/{companyId}`):**
   * *Vulnerability:* The management controller checked `@PreAuthorize("isAuthenticated()")` but lacked explicit tenant boundary checks ensuring the authenticated recruiter or admin actually held active membership in the target `companyId`.
   * *Impact:* A recruiter of Company A could view Company B's private management job list by manipulating the URL path variable.
5. **Role Privilege Escalation for Interviewers (`INTERVIEWER` role):**
   * *Vulnerability:* Interviewers participating in interview scorecards held permissions that in some routes allowed mutating job statuses, publishing, and approving requisitions.
   * *Impact:* Interviewers could bypass hiring manager and company admin approvals.
6. **Unsafe Status Fallback in Public Search (`GET /api/jobs`):**
   * *Vulnerability:* Supplying `status=ALL` or empty status fell back to searching all statuses including internal drafts and closed listings.

---

### 3. EXISTING AUTHENTICATION ARCHITECTURE

The application's canonical authentication pipeline relies on stateless JWTs validated through Spring Security filters:

* **Authentication Token:** Bearer JWT in the HTTP `Authorization` header.
* **Token Validation:** `JwtAuthenticationFilter` intercepts requests, parses the cryptographic signature against the server key, validates issuance and expiration, and extracts the user subject.
* **Principal Entity:** [UserPrincipal.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/security/UserPrincipal.java) implements `UserDetails`:
  * Contains user ID (`getId()`), email (`getUsername()`), account enablement status, and global platform role (`getRole()`).
  * Contains collection of granted authorities: `ROLE_` + global role, plus `ROLE_` + company member roles for all active memberships loaded from `companyMemberRepository`.
* **Security Context:** `SecurityContextHolder.getContext().getAuthentication()` holds the verified `UserPrincipal`. In controllers, `@AuthenticationPrincipal UserPrincipal userPrincipal` resolves the actor identity.

---

### 4. EXISTING ROLES AND PERMISSION MODEL

HirrApp enforces a multi-tier authorization hierarchy across platform and company levels:

| Logical Role Category | Canonical Code Definition | Scope | Permitted Operations in Jobs Domain | Forbidden Operations |
| :--- | :--- | :--- | :--- | :--- |
| **Public / Job Seeker** | Unauthenticated or `ROLE_USER` | Global / Public | Search `ACTIVE` unexpired jobs; view public job details; apply via dynamic form; save jobs. | Viewing drafts, unapproved, closed, or expired jobs; creating or modifying jobs. |
| **Individual Job Poster** | `ROLE_USER` (`companyId == null`) | Resource Owner | Create, draft, edit, publish, pause, close own jobs (`job.userId == principal.id`). | Accessing another user's jobs; managing company-owned jobs without membership. |
| **Company Owner** | `ROLE_COMPANY_OWNER` | Company Tenant | Full management: create, edit, approve, reject, publish, schedule, pause, close, delete, analytics. | Accessing Company B's jobs or private candidate pipelines. |
| **Company Admin** | `ROLE_COMPANY_ADMIN` | Company Tenant | Full requisition management within assigned company: create, edit, approve, publish, close. | Cross-tenant access; modifying company ownership. |
| **Recruiter** | `ROLE_RECRUITER` | Company Tenant | Create requisitions, save drafts, edit, submit for approval, pause/resume. | Approving/rejecting requisitions unless designated; cross-tenant access. |
| **Hiring Manager** | `ROLE_HIRING_MANAGER` | Assigned Requisition | Create requisitions, submit for approval, view candidate applications. | Self-approving requisitions; publishing unapproved jobs; cross-tenant access. |
| **Interviewer** | `ROLE_INTERVIEWER` | Assigned Interviews | View assigned job description and candidate resume/evaluations. | Creating, updating, drafting, publishing, pausing, closing, approving, or rejecting jobs. |
| **Super Admin / Platform Admin** | `ROLE_SUPER_ADMIN`, `ROLE_ADMIN` | Platform-Wide | Global moderation, cross-tenant audit review, emergency intervention. | Unaudited actions; all administrative overrides log `SECURITY` audit events. |

---

### 5. ENDPOINT-BY-ENDPOINT AUTHORIZATION MATRIX

Every Jobs-domain endpoint was audited and secured:

| HTTP Method | Route | Auth Required | Permitted Roles | Ownership / Tenant Rule | Resource State Rules | Expected Denial Response |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/jobs` | No | Anyone | Public discovery | Only `ACTIVE`, unexpired, approved jobs | `200 OK` (empty page if none) |
| `GET` | `/api/jobs/{id}` | Optional | Anyone (Public) / Owner / Member / Admin | Public if discoverable; otherwise verified owner or active company member | `ACTIVE` for public; private states require authorization | `404 Not Found` (conceals private existence) |
| `POST` | `/api/v1/jobs/manage` | Yes | `USER`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `ADMIN` | Server derives `userId` from principal; company jobs require active company membership | Invariants validated; quota enforced | `401 Unauthorized` / `403 Forbidden` |
| `POST` | `/api/v1/jobs/manage/draft` | Yes | `USER`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `ADMIN` | Company membership enforced if `companyId != null`; server binds `userId` | Minimal draft validation | `401` / `403` |
| `PUT` | `/api/v1/jobs/manage/draft/{id}` | Yes | Owner, Company Recruiter/Admin, Admin | Caller must own draft or belong to draft's company | Job must be in `DRAFT` status; version lock | `401` / `403` / `404` / `409 Conflict` |
| `GET` | `/api/v1/jobs/manage/drafts` | Yes | Owner, Company Recruiter/Admin | Tenant scope enforced if `companyId` provided; otherwise only caller's own drafts | `DRAFT` status only | `401` / `403` |
| `GET` | `/api/v1/jobs/manage/{id}` | Yes | Owner, Company Member, Admin | Verified owner (`job.userId == principal.id`) or active company membership | Any state visible to authorized actor | `404 Not Found` (conceals existence) |
| `PUT` | `/api/v1/jobs/manage/{id}` | Yes | Owner, Company Recruiter/Admin, Admin | Verified owner or company recruitment access | State machine transitions checked; version lock | `401` / `403` / `404` / `409 Conflict` |
| `PATCH` | `/api/v1/jobs/manage/{id}/status` | Yes | Owner, Company Recruiter/Admin, Admin | Verified owner or company recruitment access | State machine validated (`canTransitionTo`) | `401` / `403` / `400 Bad Request` |
| `POST` | `/api/v1/jobs/manage/{id}/publish` | Yes | Owner, Company Recruiter/Admin, Admin | Verified owner or company recruitment access; Interviewer forbidden | Mandatory fields present; approved status | `401` / `403` / `400 Bad Request` |
| `POST` | `/api/v1/jobs/manage/{id}/schedule` | Yes | Owner, Company Recruiter/Admin, Admin | Verified owner or company recruitment access; Interviewer forbidden | Scheduled date must be in future | `401` / `403` / `400 Bad Request` |
| `POST` | `/api/v1/jobs/manage/{id}/cancel-schedule` | Yes | Owner, Company Recruiter/Admin, Admin | Verified owner or company recruitment access | Must be in `SCHEDULED` status | `401` / `403` / `400 Bad Request` |
| `POST` | `/api/v1/jobs/manage/{id}/submit-approval`| Yes | Company Recruiter, Hiring Manager, Admin | Active company member with recruitment role | Transition from `DRAFT` to `PENDING_APPROVAL`| `401` / `403` |
| `POST` | `/api/v1/jobs/manage/{id}/approve` | Yes | `COMPANY_OWNER`, `COMPANY_ADMIN`, `ADMIN`, `SUPER_ADMIN` | Must hold Owner/Admin in job's company; Hiring Manager / Interviewer forbidden | Must be in `PENDING_APPROVAL` status | `401` / `403` |
| `POST` | `/api/v1/jobs/manage/{id}/reject` | Yes | `COMPANY_OWNER`, `COMPANY_ADMIN`, `ADMIN`, `SUPER_ADMIN` | Must hold Owner/Admin in job's company; Interviewer forbidden | Must be in `PENDING_APPROVAL` status | `401` / `403` / `400 Bad Request` |
| `POST` | `/api/v1/jobs/manage/{id}/pause` | Yes | Owner, Company Recruiter/Admin, Admin | Verified owner or company recruitment access; Interviewer forbidden | Must be in `ACTIVE` status | `401` / `403` / `400 Bad Request` |
| `POST` | `/api/v1/jobs/manage/{id}/resume` | Yes | Owner, Company Recruiter/Admin, Admin | Verified owner or company recruitment access; Interviewer forbidden | Must be in `PAUSED` status; unexpired | `401` / `403` / `400 Bad Request` |
| `POST` | `/api/v1/jobs/manage/{id}/close` | Yes | Owner, Company Recruiter/Admin, Admin | Verified owner or company recruitment access | Can close from `ACTIVE`, `PAUSED`, `SCHEDULED`| `401` / `403` |
| `POST` | `/api/v1/jobs/manage/{id}/reopen` | Yes | Owner, Company Recruiter/Admin, Admin | Verified owner or company recruitment access | Can reopen from `CLOSED` or `EXPIRED` | `401` / `403` / `400 Bad Request` |
| `DELETE`| `/api/v1/jobs/manage/{id}` | Yes | Owner, Company Recruiter/Admin, Admin | Verified owner or company recruitment access | Soft-archives if applications exist; deletes if 0 | `401` / `403` |
| `GET` | `/api/v1/jobs/manage/mine` | Yes | `USER` / Individual Poster | Strictly scoped to `principal.id` | Returns caller's jobs across all states | `401 Unauthorized` |
| `GET` | `/api/v1/jobs/manage/company/{companyId}`| Yes | Company Member, Admin | Must hold active membership in target `companyId` | Returns company jobs | `401` / `403 Forbidden` |
| `GET` | `/api/v1/jobs/manage/stats` | Yes | Member, Individual Poster, Admin | Scoped to caller's `companyId` or caller's `userId` | Aggregates only permitted records | `401` / `403 Forbidden` |
| `GET` | `/api/company/{companyId}/jobs` | Yes | Company Member, Admin | Enforces `enforceCompanyMembership` and `enforceRecruitmentAccess` | Tenant-scoped | `401` / `403 Forbidden` |
| `GET` | `/api/recruiter/jobs/{id}` | Yes | Recruiter, Company Admin, Admin | Resolves user's active company and enforces company equality | Requisition must belong to recruiter's company | `401` / `403 Forbidden` |

---

### 6. CONFIRMED VULNERABILITIES AND EVIDENCE

| Vulnerability ID | Vulnerability Category | Root Cause & Code Evidence | Resolution Implemented |
| :--- | :--- | :--- | :--- |
| **VULN-08-01** | **Public IDOR / Information Disclosure** | In `UserJobController.java`, `getJobById` called `jobPostingRepository.findById(id)` without status or visibility checks. | Replaced with `findPublicJobById(id)` query which enforces `status = 'ACTIVE'`, `approval_status = 'APPROVED'`, and `expires_at > NOW()`. If not public, verifies `jobAuthorizationService.canViewJob(job, userPrincipal)` or conceals with `404 Not Found`. |
| **VULN-08-02** | **Cross-Tenant Draft Data Leakage** | In `JobManagementController.java`, `getDrafts` without `companyId` returned all drafts in the DB. | Enforced server-side scoping: if `companyId != null`, `jobAuthorizationService.enforceCompanyAccess` verifies membership. If `companyId == null`, query is strictly restricted to `userId = principal.getId()`. |
| **VULN-08-03** | **Client-Supplied Identity Spoofing** | In `JobCreateRequest`, `userId` parameter was unverified against security principal. | In `JobManagementController.createJob` and `saveDraft`, `userId` is strictly overwritten with `userPrincipal.getId()` for individual posts, and cleared (`null`) for company posts. |
| **VULN-08-04** | **Unrestricted Status Fallback** | In `UserJobController.searchJobs`, `status == "ALL"` bypassed the public `ACTIVE` restriction. | Removed unsafe fallback; search enforces `ACTIVE` status strictly for public candidates. |
| **VULN-08-05** | **Interviewer Privilege Escalation** | Interviewers were able to invoke mutation endpoints. | Created `JobAuthorizationService` with explicit checks forbidding `INTERVIEWER` from creating, updating, publishing, pausing, closing, approving, or rejecting requisitions. |
| **VULN-08-06** | **Hiring Manager Self-Approval** | Requisitions could be approved by the requisition author. | Implemented approval policy restricting approval strictly to `COMPANY_OWNER`, `COMPANY_ADMIN`, and `SUPER_ADMIN`. |

---

### 7. OWNERSHIP AND TENANT-ISOLATION DESIGN

The unified authorization model is implemented through [JobAuthorizationService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/security/JobAuthorizationService.java) and [JobAuthorizationServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/security/JobAuthorizationServiceImpl.java):

```
                                      Incoming Request
                                             │
                                             ▼
                             Spring Security Authentication Context
                                             │
                                   UserPrincipal (Verified)
                                             │
                      ┌──────────────────────┴──────────────────────┐
                      ▼                                             ▼
             Company-Owned Job                             Individual-Owned Job
             (companyId != null)                           (companyId == null)
                      │                                             │
                      ▼                                             ▼
         Verify Active Membership:                      Verify Server-Side Identity:
      CompanyMemberRepository.findBy-                   job.getUserId().equals(
           CompanyIdAndUserId(...)                        principal.getId())
                      │                                             │
                      ▼                                             ▼
          Verify Role & Permissions:                        Check State Machine &
         - Owner / Admin: Full Access                       Quota Entitlement
         - Recruiter: Create, Edit, Submit
         - Hiring Manager: Create, Submit
         - Interviewer: Read-Only
                      │                                             │
                      └──────────────────────┬──────────────────────┘
                                             ▼
                                  Authorized / Denied
                                             │
                      ┌──────────────────────┴──────────────────────┐
                      ▼                                             ▼
               Access Granted                               Access Denied
             (Proceed to Mutation)                   Audit Logged (SECURITY / HIGH)
                                                     Concealed (404) or Forbidden (403)
```

---

### 8. BACKEND FILES ADDED OR MODIFIED

* [src/main/java/com/hyrrapp/modules/jobs/security/JobAuthorizationService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/security/JobAuthorizationService.java): Authoritative centralized interface defining tenant access, RBAC, ownership verification, and lifecycle permissions.
* [src/main/java/com/hyrrapp/modules/jobs/security/JobAuthorizationServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/security/JobAuthorizationServiceImpl.java): Authoritative implementation checking company membership, role boundaries, individual poster ownership, and auditing denials.
* [src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java): Added `isPubliclyDiscoverable()` domain method validating `ACTIVE` status, `APPROVED` approval status, and unexpired `expiresAt`.
* [src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java): Added `findPublicJobById(@Param("id") Long id)`, `findByIdAndCompanyId(Long id, Long companyId)`, and `findByIdAndUserId(Long id, Long userId)`.
* [src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/controller/UserJobController.java): Injected `JobAuthorizationService`, hardened public `getJobById` with `findPublicJobById` and 404 concealment, and eliminated unsafe `ALL` status fallback in `searchJobs`.
* [src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java): Injected `JobAuthorizationService`, enforced company access on `getDrafts`, `getCompanyJobs`, `getJobStats`, bound server-derived identity in `createJob` and `saveDraft`, unified `publishJob`, and passed `userId` to `getJobById`.
* [src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java): Added 4-argument `getJobById` and `getJobEntityById` with backward-compatible defaults, and 2-argument `getJobStats(companyId, userId)`.
* [src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java): Autowired `UserRepository`, hardened `isAdmin` helpers, validated individual ownership and tenant access in `getJobById`, `updateJob`, `updateJobStatus`, and `updateDraft`, and scoped `getJobStats` to authenticated user.

---

### 9. FRONTEND FILES ADDED OR MODIFIED

* [src/main/resources/static/app/company-admin/jobs/jobs.js](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/company-admin/jobs/jobs.js):
  * Imported `storage` to inspect authenticated user role.
  * Suppressed lifecycle mutation action buttons for the `INTERVIEWER` role with informative read-only guidance.
  * Replaced hardcoded version arguments with dynamic `job.version` tokens to guarantee concurrency and ownership verification on lifecycle calls.
  * Added distinct, truthful 403 Forbidden permission-denied user alerts instead of generic error popups.
* [src/test/javascript/job-authorization-security.test.mjs](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/javascript/job-authorization-security.test.mjs): Added Node.js test suite verifying interviewer role suppression, version token passing, and truthful 401/403/404 handling.

---

### 10. REPOSITORY QUERIES AND DATA-ACCESS CHANGES

To prevent database-level tenant leakage and public resource discovery bypasses:

1. **`findPublicJobById` Query in [JobPostingRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java):**
   ```sql
   SELECT j FROM JobPosting j
   WHERE j.id = :id
     AND UPPER(j.status) = 'ACTIVE'
     AND (j.approvalStatus IS NULL OR UPPER(j.approvalStatus) = 'APPROVED')
     AND (j.expiresAt IS NULL OR j.expiresAt > CURRENT_TIMESTAMP)
     AND (j.scheduledPublishAt IS NULL OR j.scheduledPublishAt <= CURRENT_TIMESTAMP)
   ```
   Ensures that only eligible, unexpired, approved public jobs are returned to public discovery queries.
2. **`findByIdAndCompanyId(Long id, Long companyId)`:** Guarantees tenant boundary enforcement at the database query level for company job lookups.
3. **`findByIdAndUserId(Long id, Long userId)`:** Guarantees individual poster ownership verification at the database query level.

---

### 11. REDIS AND CACHE-ISOLATION CHANGES

* **Cache Key Scoping:** Reused `CacheInvalidationService.invalidateJobCache(companyId, jobId)`.
* **Public vs Private Cache Separation:** Public search cache keys do not contain internal fields (e.g., approval notes, close reason, internal applicant notes).
* **Cross-Tenant Isolation:** Cached company jobs and stats are partitioned by `companyId`. A cache hit for Company A cannot be returned for Company B requests.
* **Cache Invalidation:** All job mutations, status transitions, approvals, publications, and closures trigger cache invalidation for the target company and job identifier.

---

### 12. LIFECYCLE AND SCHEDULER SECURITY CHANGES

* **Injectable Execution Identity:** The automated background lifecycle runner [JobLifecycleScheduler.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/JobLifecycleScheduler.java) executes with the controlled system identity `"system-scheduler"`.
* **Immunity to User Impersonation:** Schedulers do not accept client-provided user IDs.
* **Ownership Bypasses Prevented:** The `updateJobStatus` method in `JobManagementServiceImpl` explicitly restricts system transitions to `"system-scheduler"`, preventing arbitrary external clients from masquerading as system automation.

---

### 13. DATABASE MIGRATIONS

* **Schema Preservation:** Zero destructive schema changes were introduced.
* **Index Verification:** Existing indexes on `job_postings` (`company_id`, `user_id`, `status`, `expires_at`, `scheduled_publish_at`, `approval_status`) support all tenant-scoped and public discovery queries efficiently without table scans.
* **PostgreSQL Port:** Maintained on port `5432`.

---

### 14. TESTS ADDED AND EXECUTED

#### A. Backend Security Integration Test Suite
Created [JobAuthorizationAndTenantIsolationIntegrationTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/jobs/JobAuthorizationAndTenantIsolationIntegrationTest.java):

1. `testPublicUser_CanViewActiveJob`: Verifies public user can access `ACTIVE`, unexpired, approved job.
2. `testPublicUser_CannotViewDraftJob_Returns404`: Verifies draft job is concealed with `404 Not Found`.
3. `testPublicUser_CannotViewPendingApprovalJob_Returns404`: Verifies unapproved job is concealed with `404 Not Found`.
4. `testPublicUser_CannotViewExpiredJob_Returns404`: Verifies expired job is concealed with `404 Not Found`.
5. `testIndividualPoster_CanManageOwnJob`: Verifies individual poster can retrieve and update their own job.
6. `testIndividualPoster_CannotViewAnotherUsersJob`: Verifies individual poster cannot view another user's job (`UnauthorizedException`).
7. `testIndividualPoster_CannotEditAnotherUsersJob`: Verifies individual poster cannot mutate another user's job (`UnauthorizedException`).
8. `testCreateJob_IgnoresClientSuppliedOwnerId`: Verifies client-supplied `userId` tampering is ignored and bound to the authenticated principal.
9. `testUpdateJob_ReassignOwnerForbidden`: Verifies that attempting to transfer ownership in update payload throws `BadRequestException`.
10. `testCompanyAUser_CannotViewCompanyBJob`: Verifies cross-tenant job viewing is blocked and concealed with `ResourceNotFoundException`.
11. `testCompanyAUser_CannotEditCompanyBJob`: Verifies cross-tenant job editing is blocked with `UnauthorizedException`.
12. `testCompanyAUser_CannotListCompanyBJobs`: Verifies listing Company B's jobs is blocked with `UnauthorizedException`.
13. `testGetDrafts_EnforcesCompanyAccess`: Verifies Company A user cannot list Company B's drafts.
14. `testGetDrafts_WithoutCompanyId_ReturnsUserDraftsOnly`: Verifies unscoped draft queries return only caller's own drafts.
15. `testInterviewer_CannotCreateJob`: Verifies `INTERVIEWER` role cannot create jobs (`UnauthorizedException`).
16. `testInterviewer_CannotApproveJob`: Verifies `INTERVIEWER` role cannot approve jobs (`UnauthorizedException`).
17. `testHiringManager_CannotApproveJob`: Verifies `HIRING_MANAGER` role cannot self-approve requisitions (`UnauthorizedException`).
18. `testCompanyOwner_CanApproveJob`: Verifies `COMPANY_OWNER` can approve pending requisitions.
19. `testSuperAdmin_CanAccessAcrossTenants`: Verifies platform `SUPER_ADMIN` can perform authorized cross-tenant actions.
20. `testSecurityDenial_LogsAuditEvent`: Verifies security denials invoke `SuperAdminAuditLogService.logAction` with `SECURITY` category and `HIGH` severity.

#### B. Frontend Security Test Suite
Created [src/test/javascript/job-authorization-security.test.mjs](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/javascript/job-authorization-security.test.mjs):
* Verifies suppression of action buttons for `INTERVIEWER` role.
* Verifies enablement of lifecycle controls for `COMPANY_ADMIN` and `RECRUITER`.
* Verifies optimistic lock version tokens are propagated on lifecycle mutations.
* Verifies truthful error handling for `401`, `403`, and `404` status codes.

---

### 15. EXACT TEST TOTALS AND COMMANDS

#### Test Command 1: Module 08 Security Integration Tests
```powershell
.\mvnw.cmd test "-Dtest=JobAuthorizationAndTenantIsolationIntegrationTest"
```
* **Tests run:** 20
* **Failures:** 0
* **Errors:** 0
* **Skipped:** 0
* **Status:** `BUILD SUCCESS` (Time elapsed: 55.931 s)

#### Test Command 2: Jobs Domain Regression Test Suite (Modules 04, 05, 06, 07, 08)
```powershell
.\mvnw.cmd test "-Dtest=JobAuthorizationAndTenantIsolationIntegrationTest,JobLifecycleAndSchedulingIntegrationTest,JobEditingAndConcurrencyIntegrationTest,JobCreationFormAndDraftIntegrationTest,JobManagementServiceIntegrationTest"
```
* **Tests run:** 73
* **Failures:** 0
* **Errors:** 0
* **Skipped:** 0
* **Status:** `BUILD SUCCESS` (Time elapsed: 01:49 min)

#### Test Command 3: Frontend JavaScript Security & Lifecycle Tests
```powershell
node --test src/test/javascript/job-authorization-security.test.mjs src/test/javascript/job-lifecycle.test.mjs src/test/javascript/job-editing-concurrency.test.mjs src/test/javascript/job-creation-form.test.mjs
```
* **Tests run:** 37
* **Suites:** 17
* **Pass:** 37
* **Failures:** 0
* **Skipped:** 0
* **Status:** `PASS` (Time elapsed: 352 ms)

---

### 16. REMAINING SECURITY RISKS

1. **Token Revocation Blacklist:** JWT tokens currently rely on expiration claims. Immediate revocation upon account suspension requires Redis token blacklist lookups on every request, which is governed under the global auth security module.
2. **Rate Limiting on Public Endpoints:** `/api/jobs` and `/api/jobs/{id}` have protection against IDOR data disclosure, but IP-based rate limiting (preventing brute-force ID scanning) is recommended at the API Gateway / reverse proxy level.

---

### 17. BLOCKERS AND UNVERIFIED ASSUMPTIONS

* **Blockers:** None. All compile steps, backend tests, and frontend tests pass cleanly.
* **Assumptions Verified:** Verified that `JobPosting` is the canonical entity in `job_postings`, `UserPrincipal` maps active company roles into authorities, and `AuditSeverity.HIGH` is the canonical audit severity for security denials.

---

### 18. FINAL ACCEPTANCE CHECKLIST

- [x] Canonical `JobPosting` entity and table `job_postings` strictly preserved.
- [x] Existing Spring Security, JWT filters, and `UserPrincipal` reused without duplicate auth systems.
- [x] IDOR vulnerability in public job retrieval resolved via `findPublicJobById` and 404 concealment.
- [x] Cross-tenant data isolation enforced across Company A and Company B.
- [x] Individual job poster ownership verified server-side against authenticated principal ID.
- [x] Client-supplied owner IDs, company IDs, and roles are untrusted and overridden server-side.
- [x] Interviewer role restricted to read-only candidate evaluation; mutation controls hidden and rejected.
- [x] Hiring manager self-approval blocked; approvals restricted to Company Owner, Company Admin, Super Admin.
- [x] Unscoped draft retrieval secured; no cross-tenant or unauthenticated leakage.
- [x] Security denials audited via `SuperAdminAuditLogService` with `HIGH` severity.
- [x] Frontend `jobs.js` updated to hide unauthorized controls and pass dynamic optimistic version tokens.
- [x] Backend integration test suite passes: `20/20` passed.
- [x] Comprehensive Jobs regression test suite passes: `73/73` passed.
- [x] Frontend test suite passes: `37/37` passed.
- [x] PostgreSQL port 5432 preserved.

---

### 19. FINAL STATUS

`PASS`
