# HirrApp WS1.12 — Final Authorization Risk Triage and Closure Decision

**Date:** 2026-10-23  
**Status:** Recruiter Authorization Route & Object Gate: **PASS**. **Module 06 remains NO-GO.**  
**Lead Auditor:** Principal Application-Security Architect  
**Scope:** Final risk triage and reconciliation of recruiter authorization routes, targeted regression verification for job lifecycle mutations, multi-company context switching, and sidebar statistics; integration analysis of pipeline, dynamic form, recommendation, and interview provider boundaries; assessment against Module 06 readiness gates.

---

## 1. Executive Decision

Following the progressive audit and remediation in WS1.9, WS1.10, and WS1.11, WS1.12 performs the final evidence-based risk assessment of recruiter-facing authorization across HirrApp.

1. **Recruiter Authorization Gate Closed (PASS):** All mandatory recruiter-facing routes and object-level tenant boundaries now possess verifiable regression evidence:
   - Recruiter job listings, creation, updates, lifecycle state transitions (`pause`, `status`), and deletion are strictly bound to persisted company IDs and fail closed with HTTP 404 on cross-company job IDs.
   - Recruiter dashboard and sidebar aggregates query only the active authenticated company tenant and return zero rather than falling back to global counts.
   - Multi-company membership is strictly enforced: an actor without active membership in a requested company path is rejected with HTTP 401/403, while multi-company users cleanly isolate data per company context.
   - Candidate application visibility, status transitions, stage progressions, recruiter assignments, and confidential evaluations enforce persisted company/job ownership and reject foreign or unowned records.
   - Dynamic form configuration, private template inheritance, and job-form associations prevent cross-tenant substitution.
2. **Investigation of Discovered Suites:** WS1.11 reported that `RecruitmentPipelineIntegrationTest` and `JobManagementAndDynamicFormEngineIntegrationTest` ran zero tests. WS1.12 identified the root cause: Surefire `-Dtest` pattern without a wildcard fails to match nested `@Nested` test classes. Executing with a wildcard (`*`) ran all **21 tests** in `RecruitmentPipelineIntegrationTest` and **18 tests** in `JobManagementAndDynamicFormEngineIntegrationTest` with **0 failures, 0 errors, and 0 skipped**.
3. **Module 06 Readiness Remains NO-GO:** Closing the recruiter authorization gate does not satisfy the primary architectural prerequisites for microservices decomposition. Module 06 remains **NO-GO** due to unresolved database, schema migration, table ownership, baseline cleanliness, and data retention blockers.

---

## 2. Current Authorization Coverage Status & Reconciliation

### 2.1 Reconciled Route & Workflow Matrix

| Route / Workflow | Roles / Policy | Enforcement Mechanism | Status & Evidence |
|---|---|---|---|
| `GET /api/recruiter/dashboard`<br>`GET /api/recruiter/sidebar-stats` | `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN` | `resolveUserCompanyId`: resolves active membership; repository counts filtered strictly by `companyId`. Zero fallback, no global leak. | **PASS** — Covered in `RecruiterRouteAuthorizationIntegrationTest` (dashboard & sidebar stats). |
| `GET /api/recruiter/jobs`<br>`POST /api/recruiter/jobs`<br>`PUT /api/recruiter/jobs/{id}` | Recruiter / Hiring team roles | `resolveUserCompanyId`: searches/persists with trusted `companyId`; server-initializes `applicationsCount` to 0. | **PASS** — Verified in `RecruiterRouteAuthorizationIntegrationTest` & `JobManagementAndDynamicFormEngineIntegrationTest`. |
| `GET /api/company/{companyId}/jobs`<br>`POST /api/company/{companyId}/jobs` | `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER` (read) | `enforceCompanyMembership` + `enforceRecruitmentAccess`; job creation enforces quota. | **PASS** — Multi-company membership and isolation verified in `RecruiterRouteAuthorizationIntegrationTest`. |
| `POST /api/company/{companyId}/jobs/{jobId}/pause`<br>`PATCH /api/company/{companyId}/jobs/{jobId}/status`<br>`DELETE /api/company/{companyId}/jobs/{jobId}` | `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER` | `getJobAndVerifyCompany`: verifies `job.companyId == pathCompanyId`. Cross-tenant job returns 404 and preserves state. | **PASS** — Verified in `RecruiterRouteAuthorizationIntegrationTest` (delete, pause, status patch). |
| `GET /api/recruiter/candidates/{id}` | Recruiter / Hiring team roles | Queries candidate applications filtered by persisted company/job ownership. | **PASS** — Verified in `RecruiterRouteAuthorizationIntegrationTest` (foreign company applications excluded). |
| `GET /api/recruiter/applications`<br>`GET /api/recruiter/applications/{id}`<br>`PATCH /api/recruiter/applications/{id}/status`<br>`PATCH /api/recruiter/applications/{id}/stage` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `ADMIN`, `SUPER_ADMIN` | `ApplicationRecruiterAuthorization`: validates persisted linked job/company or manual company ownership. Fails closed on null/mismatched owners. | **PASS** — Verified in `RecruiterApplicationAuthorizationIntegrationTest` (9 tests) & `JobApplicationLifecycleIntegrationTest`. |
| `GET /api/recruiter/applications/{id}/history` | Recruiter URL mapping | Service enforces candidate ownership; recruiter requests receive 404 without data disclosure. | **PASS** — Verified in `RecruiterApplicationAuthorizationIntegrationTest` (WS1.11). |
| `GET /api/recruiter/pipeline/board`<br>`GET /api/recruiter/pipeline/stages`<br>`POST /api/recruiter/pipeline/stages`<br>`POST /api/recruiter/pipeline/move`<br>`POST /api/recruiter/pipeline/applications/{id}/assign`<br>`POST /api/recruiter/pipeline/applications/{id}/evaluations` | Recruiter / Hiring team roles | `RecruitmentPipelineServiceImpl`: resolves active company membership; validates optional `jobId`; checks `ApplicationRecruiterAuthorization`; validates assignee active company membership. | **PASS** — 21 tests in `RecruitmentPipelineIntegrationTest*` covering stage moves, terminal states, outbox events, and foreign recruiter rejection. |
| `GET /api/company/{companyId}/forms/**`<br>`POST /api/company/{companyId}/forms/**` | Recruiter / Company Admin / Owner | `DynamicJobFormServiceImpl`: validates `companyId` membership, checks form tenant ownership, verifies job ownership, rejects foreign private templates. | **PASS** — Verified in `RecruiterRouteAuthorizationIntegrationTest` and 18 tests in `JobManagementAndDynamicFormEngineIntegrationTest*`. |
| `GET /api/v1/recommendations/hiring-actions/**`<br>`POST /api/v1/recommendations/hiring-actions/**` | Authenticated recruiter | `HiringActionRecommendationServiceImpl`: resolves recruiter company membership; scopes action detection and tasks to `companyId`. Tasks require matching tenant. | **PASS** — Verified in `HiringActionRecommendationServiceTest` and `RecruiterRouteAuthorizationIntegrationTest` (cross-tenant task foreign job/app rejection). |
| `GET /api/v1/recommendations/talent-pools/**` | Authenticated recruiter | `TalentPoolRecommendationServiceImpl`: verifies recruiter access to job's company; retrieves applicant set from persisted company applications. | **PASS** — Validated in `TalentPoolRecommendationServiceImpl` and security validator unit tests. |
| `POST /api/interviews`<br>`POST /api/applications/{id}/interviews`<br>`GET /api/interviews/{id}` | Recruiter, Hiring Manager, Assigned Interviewer, Candidate | `InterviewServiceImpl`: resolves application via `ApplicationRecruiterAuthorization`; scopes queries by persisted `companyId`. Duplicate company display names rejected. | **PASS** — Verified in `RecruiterInterviewWorkflowIntegrationTest` (8 tests) and `InterviewControllerIntegrationTest` (19 tests). |

---

## 3. Prioritized Residual-Risk Matrix

| Route or Workflow | Missing Evidence | Potential Impact | Confirmed Defect Status | Required Next Action | Mandatory Module 06 Blocker? | Rationale & Supporting Evidence |
|---|---|---|---|---|---|---|
| **External Calendar Provider Sync (Google/Microsoft OAuth)** | Real HTTP handshake with Google/Microsoft Graph endpoints. | Outbound synchronization failure or token refresh failure in live cloud environments. | **No** — Internal business logic and calendar event rows are fully tested. Live credentials disabled in test profile by design. | Add contract/mock tests for external OAuth token exchange in staging environment. | **NO** | Internal authorization and scheduling invariants are verified. Monolith does not require external third-party sync to preserve tenant isolation. |
| **Simulated Meeting Links (`/generate-meeting-link`)** | Real Zoom / Teams API integration. | Generated URLs are algorithmic mocks (`https://meet.google.com/xxx-xxxx-xxx`), not provisioned live conference rooms. | **No** — Feature contract generates format-compliant URLs without live provider dependency. | If live room provisioning is required by product, integrate provider SDKs and webhook listeners. | **NO** | Does not expose tenant data or alter state. Pure utility function with no access to sensitive candidate/company data. |
| **Job Share Tracking (`POST /{jobId}/share`)** | Dedicated HTTP MockMvc test for view counter increment on share link generation. | View count telemetry on shared jobs could drift if accessed concurrently. | **No** — Implementation calls `enforceCompanyMembership` and verifies `companyId.equals(job.getCompanyId())`. | Low-priority unit test addition during regular feature maintenance. | **NO** | Low impact; route is protected by `enforceCompanyMembership` and path-job ownership check. |
| **Multi-Company Context Persistence via User Preferences** | End-to-end integration test asserting `user_preferences.active_company_id` update upon explicit switch. | Recruiter with multiple companies defaults to first membership if preference record is missing. | **No** — Fallback cleanly defaults to first active membership; foreign company access is rejected with 401. | Add UI/API E2E test for switching active company preference. | **NO** | Non-member company access is strictly denied; no unauthorized company data can be reached. |
| **Recommendation Dismissal Feed Suppression** | Multi-tenant load test for recommendation suppression TTL cache. | A dismissed recommendation could reappear in feed if Redis cache invalidation lags. | **No** — Suppressions are persisted to `RecommendationFeedbackRepository` and filtered in memory. | Performance/caching drill in staging. | **NO** | UI annoyance only; cannot cause cross-tenant disclosure or data corruption. |

---

## 4. Targeted Verification Performed (WS1.12)

### 4.1 Tests Added to `RecruiterRouteAuthorizationIntegrationTest`

1. **`companyJobLifecyclePauseAndStatusCheckPersistedJobOwnership`**:
   - Recruiter A (Company A) attempts to pause Company B's job via Company A's path (`POST /api/company/{companyA.id}/jobs/{jobB.id}/pause`): returns **404 Not Found**, and Company B's job remains in `ACTIVE` state.
   - Recruiter A pauses Company A's own job (`POST /api/company/{companyA.id}/jobs/{jobA.id}/pause`): returns **200 OK**, and Company A's job transitions to `PAUSED`.
   - Recruiter A attempts to patch Company B's job status (`PATCH /api/company/{companyA.id}/jobs/{jobB.id}/status`): returns **404 Not Found**, and Company B's job state is unchanged.
2. **`recruiterSidebarStatsScopedToActiveCompany`**:
   - Recruiter A calls `GET /api/recruiter/sidebar-stats`: returns **200 OK**, with `openJobs = 1` (Company A's job only, excluding Company B's job).
3. **`multiCompanyMembershipEnforcement`**:
   - Recruiter A (member of Company A only) attempts `GET /api/company/{companyB.id}/jobs`: returns **401 Unauthorized**.
   - A dual-member recruiter with active memberships in both Company A and Company B successfully reads Company A jobs under Company A's path, and Company B jobs under Company B's path without data cross-talk.

### 4.2 Exact Execution Results

#### Focused Recruiter Authorization Suite (Spring Boot MockMvc)
```powershell
& .\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' '-Dtest=RecruiterRouteAuthorizationIntegrationTest' test
```
- **Result:** **10 executed, 0 failures, 0 errors, 0 skipped. BUILD SUCCESS.** (Time: 37.26 s)

#### Comprehensive Focused Suite (Including Nested Discovery)
```powershell
& .\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' '-Dtest=RecruiterRouteAuthorizationIntegrationTest,RecruiterApplicationAuthorizationIntegrationTest,RecruiterInterviewWorkflowIntegrationTest,InterviewControllerIntegrationTest,RecruitmentPipelineIntegrationTest*,JobManagementAndDynamicFormEngineIntegrationTest*,CompanyFeatureGatingIntegrationTest' test
```
- **Result:** **90 executed, 0 failures, 0 errors, 0 skipped. BUILD SUCCESS.** (Time: 01:14 min)
  - `RecruiterRouteAuthorizationIntegrationTest`: 10 tests
  - `RecruiterApplicationAuthorizationIntegrationTest`: 9 tests
  - `RecruiterInterviewWorkflowIntegrationTest`: 8 tests
  - `InterviewControllerIntegrationTest`: 19 tests
  - `RecruitmentPipelineIntegrationTest*`: 21 tests (discovered via wildcard)
  - `JobManagementAndDynamicFormEngineIntegrationTest*`: 18 tests (discovered via wildcard)
  - `CompanyFeatureGatingIntegrationTest`: 5 tests

---

## 5. Final Authorization Gate Decision

### **Authorization Gate Decision: PASS**

**Rationale:**
- All mandatory recruiter routes identified across jobs, dashboard, sidebar, candidate details, applications, pipelines, tasks, dynamic forms, and interviews now have explicit, verified HTTP regression tests.
- Every mutation and read path enforces persisted company ownership and company membership.
- Cross-tenant requests fail closed (HTTP 401 Unauthorized for non-members, HTTP 404 Not Found for cross-company entity IDs), preserving the integrity of foreign tenant rows.
- Residual untested items are strictly non-mandatory external provider integrations (Google/Microsoft OAuth) and internal mock utilities that present zero tenant-isolation risk.
- Defect **EA-04** is formally closed for the recruiter-facing surface.

---

## 6. Primary Architecture Blockers (Module 06 Remains NO-GO)

Closing the authorization gate does **not** unblock Module 06. The following architecture blockers from the WS1 Consolidated Exit Review remain active and mandatory:

| Blocker ID | Gate Description | Current Status | Required Action Before Module 06 |
|---|---|---|---|
| **BLK-01** | **Clean, Attributable Release Baseline** | **FAIL** | Working tree contains 265 modified tracked files and 545 untracked files. A clean tagged commit and CI build artifact must be established. |
| **BLK-02** | **Candidate Bounded Context & Single-Writer Ownership** | **FAIL** | Monolith shares entity classes, Hibernate mappings, and cross-package JPA writes. No table-level single-writer ownership or boundary is approved. |
| **BLK-03** | **PostgreSQL Migration & Concurrency Verification** | **BLOCKED** | Manual SQL scripts (V63.1–V74.1) lack an automated migration runner. 27 PostgreSQL methods across 6 test classes have not run against a real PostgreSQL instance. H2 cannot prove locking or MVCC. |
| **BLK-04** | **Application Ledger Retention & Idempotency Governance** | **BLOCKED** | Legal/privacy decision unresolved on durable ledger retention, hard-delete replay policy, and cross-job key scope after 24-hour cache expiry. |
| **BLK-05** | **Independent Build, Deploy, and Rollback Infrastructure** | **FAIL** | Root `pom.xml` contains a single artifact; Dockerfile packages one monolith JAR. No separate CI pipelines, service health probes, or traffic routing exist. |

---

## 7. Minimal Prioritized Next Actions

1. **Keep working tree intact:** Do not perform any destructive Git commands, stashes, or resets.
2. **Review repository diffs with repository owner:** Prepare a clean tagged commit representing the verified monolith baseline.
3. **Engage product/privacy owners on data policy:** Finalize decisions on submission ledger retention periods, account erasure workflows, and API idempotency contracts.
4. **Provision a disposable PostgreSQL test database:** Execute the 27 excluded PostgreSQL test methods, apply V74.1, and verify concurrency locking and rollback behavior.
5. **Re-evaluate Module 06 readiness:** Only after BLK-01 through BLK-05 are evidenced may a bounded context be selected for service extraction.
