# HirrApp Job Creation and Management Codebase Audit

**Audit date:** 2026-10-20 (Asia/Calcutta)  
**Repository:** `careertrack-backend`  
**Audit mode:** Read-only source inspection; this document is the only new file created for the audit.

> **Coverage qualification:** This repository is the Spring Boot backend plus a large static web application; no separate frontend repository was present at this root. Repository inventory and targeted dependency searches were performed, and the primary posting write paths were read in detail. The requested exhaustive per-file audit is **not complete**: 5,490 repository files and 1,733 broad filename/content search candidates make it unsafe to claim every indirect consumer, configuration, test, and UI dependency was individually audited in this run. Counts and scope below state the boundary explicitly. Files found by broad search are not automatically considered job-related. This is a useful evidence-based state report, not a certification of full coverage.

## 1. Executive Summary

Job creation is **fragmented at the API/business-logic layer** but writes to one canonical JPA entity and table: `com.hyrrapp.modules.superadmin.entity.JobPosting` and `job_postings`. The most direct write paths are:

1. Company-scoped `/api/company/{companyId}/jobs` → `CompanyJobController` → `CompanyJobServiceImpl`.
2. Recruiter `/api/recruiter/jobs` → `RecruiterController` directly → `JobPostingRepository`.
3. Platform `/api/super-admin/jobs` → `SuperAdminController` → `SuperAdminJobServiceImpl`.

They use different request shapes, defaults, ownership decisions, status handling, auditing, and response DTOs. The company and recruiter paths perform company verification/membership checks, while Super Admin is platform-scoped. The recruiter and company flows do not call `EntitlementService.enforceJobPostingQuota`; quota logic exists but enforcement in the posting path was not found. The company job UI API module returns hardcoded data and the Hiring Manager page contains static sample requisitions. A Company Owner jobs UI is present but is not the same module as Company Admin. The Super Admin Jobs UI has API calls, but some failure paths return successful-looking fallback data and its moderation/activity data is fabricated in the backend service.

**Findings:** 2 High, 7 Medium, 2 Low (11 total). Severity reflects source evidence and likely impact, not an executed exploit. No exploit was executed; potential security concerns remain subject to targeted tests.

The safe path to centralization is to retain `JobPosting` and `JobPostingRepository`, first establish one shared application service for validation, company scope, lifecycle, quota, persistence, and cache invalidation; then adapt existing endpoint contracts rather than deleting endpoints before caller migration.

## 2. Audit Scope and Repository Baseline

- Root: `D:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
- Branch: `main`, tracking `origin/main`.
- Commit: `2abd110511df24391aa56f6e90549b9d3a151894`.
- Working tree: already contains numerous modified source, static UI, and test files, plus untracked documentation/source/tests. None were changed by this audit. In particular, `SecurityConfig.java`, company/recruiter-adjacent frontend files, and a user integration test already had modifications; findings are based on the current working-tree contents, not a clean commit snapshot.
- Technology evidenced by repository: Java/Spring Boot, Maven (`pom.xml`, `mvnw`, `mvnw.cmd`), JPA, static HTML/CSS/JavaScript served from `src/main/resources/static`, SQL scripts under `src/main/resources/db/manual`, and Java/Maven plus JavaScript tests.
- `rg --files` inventory: 5,490 files. Broad filename search for job/vacancy/opening/position/recruitment/application/company/security/subscription concepts yielded 1,733 candidates (intentionally overinclusive). Explicit job/vacancy/opening/position filename matches: 182. A focused source anchor search (`JobPosting`, `job_postings`, and primary API roots) found 122 files.
- Modules relevant to the inspected path: `company`, `superadmin`, `recruiter`, `hiringmanager`, `application`, `billing`, `recommendation`, `user`, plus static role applications and manual SQL.
- Frontend source lives inside this backend repository; no independent frontend package manifest or generated API client was established by the inspected files.

## 3. Audit Methodology and Evidence Standards

The repository was enumerated with `rg --files`; source was searched for posting entity/table and endpoint anchors; primary controllers, services, entity, DTOs, quota service, UI API modules, and schema SQL were read. Claims labeled confirmed below point to specific methods/endpoints. Claims that need whole-app/runtime proof are labeled unverified or blocked. Existing test names and test source were discovered, but no tests were run. No application, configuration, schema, or production data was modified.

Detailed source inspection in this pass covered 21 explicitly inventoried files or focused file sections: the primary company/recruiter/Super Admin controllers and services; company access policy; posting entity/DTO/repository; quota service; candidate application service; the Company Admin and Super Admin API/UI files; Hiring Manager page; and three relevant SQL scripts. Search-identified files not read end-to-end are not represented as fully inspected.

## 4. Repository and Module Inventory

| Area | Inspected scope / evidence | Audit status |
|---|---|---|
| Backend | `src/main/java/com/hyrrapp/modules/{company,superadmin,recruiter,hiringmanager,application}` and adjacent billing/recommendation/user consumers | Primary posting paths inspected; indirect consumers partial |
| Static UI | `src/main/resources/static/app/company-admin/jobs`, `company-owner/recruitment/jobs`, `recruiter/jobs`, `hiring-manager/jobs`, `superadmin/jobs`, `user/jobs`, user job details and company jobs tab | Relevant directories discovered; only Company Admin API/JS and Super Admin API/Hiring Manager page inspected closely |
| Persistence | `JobPosting`, `JobPostingRepository`, `V45_1` and indexes in `V59_1`, `V60_1` | Main table inspected; all later schema evolution and live schema state unverified |
| Security | `CompanyJobController` annotations, `RecruiterController` class guard, `SuperAdminController` class guard, `CompanyAccessPolicyServiceImpl` | Relevant access path inspected; global filter/CORS/CSRF configuration not fully re-audited because working tree is modified |
| Billing | `EntitlementService.canPostJob` / `enforceJobPostingQuota` | Logic inspected; call graph indicates no invocation from the three creation paths, but exhaustive cross-repository call analysis remains open |
| Integrations | Applications, recommendations, saved jobs, candidate matching, cache invalidation references | Consumer relationships discovered; end-to-end flows partially inspected |
| Tests/docs | Relevant tests and extensive module docs discovered by search | Test evidence not individually audited exhaustively; none executed |

## 5. File-by-File Audit Inventory

The table below lists the primary files individually inspected and their verified responsibilities. Other search hits among the 122 content-anchor files remain identified but not fully inspected; the report does **not** claim complete file-level coverage.

### Backend and database

| File path | File responsibility | Role(s) | Related API/database | Status | Finding IDs | Recommended action |
|---|---|---|---|---|---|---|
| `src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java` | Company-scoped list/detail/create/update/status/delete/share endpoints; role annotations | Owner, Company Admin, Recruiter, Hiring Manager, Interviewer, Admin, Super Admin | `/api/company/{companyId}/jobs`; `job_postings` via service | Inspected | JOB-AUTH-001, JOB-API-001 | Keep as compatibility adapter; bind actor explicitly and centralize calls |
| `src/main/java/com/hyrrapp/modules/company/service/CompanyJobService.java` | Company jobs service contract | Company roles | CompanyJobServiceImpl | Inspected | JOB-ARCH-001 | Retain or evolve as shared domain service boundary |
| `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyJobServiceImpl.java` | Company-scoped persistence, defaults, mapping, computed stats, ownership check | Company roles | `JobPostingRepository`, `CompanyRepository`, applications | Inspected | JOB-ARCH-001, JOB-API-002, JOB-UI-001 | Extract shared validation/lifecycle/persistence logic; remove illustrative defaults and computed fake breakdowns |
| `src/main/java/com/hyrrapp/modules/company/service/CompanyAccessPolicyService.java` | Membership and recruiting approval contract | Company roles | Company membership / verification | Inspected | — | Reuse as policy input; make capability rules authoritative |
| `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyAccessPolicyServiceImpl.java` | Active membership, company state and APPROVED verification checks | Company roles; admin bypass | Company and member repositories | Relevant methods inspected | — | Reuse; add/verify permission granularity and tests |
| `src/main/java/com/hyrrapp/modules/company/dto/CompanyJobDto.java` | Company jobs request/response DTO | Company roles | Company jobs API | Inspected | JOB-ARCH-001 | Reconcile contract with canonical API while preserving adapters |
| `src/main/java/com/hyrrapp/modules/recruiter/controller/RecruiterController.java` | Recruiter dashboard, job read/create/update, application pipeline | Owner, Company Admin, Recruiter, Admin, Super Admin | `/api/recruiter/jobs`; `job_postings` | Job handlers and class auth inspected | JOB-ARCH-001, JOB-AUTH-002, JOB-API-003 | Route posting operations through shared service; preserve recruiter-specific API |
| `src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminController.java` | Platform job CRUD/oversight endpoints under platform guard | Super Admin | `/api/super-admin/jobs` | Job section inspected | JOB-ARCH-001 | Keep platform moderation/admin boundary, share domain service |
| `src/main/java/com/hyrrapp/modules/superadmin/service/impl/SuperAdminJobServiceImpl.java` | Platform posting create/status/delete, stats and company/activity/moderation response mapping | Super Admin | `JobPostingRepository`, audit log, applications | Inspected | JOB-UI-002, JOB-INT-001 | Keep oversight; replace fabricated moderation/activity values with persisted evidence or report unavailable |
| `src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java` | JPA model for `job_postings` | All posting writers/readers | `job_postings` | Inspected | JOB-DB-001 | Retain canonical entity; add explicit relations/constraints/versioning only after migration review |
| `src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java` | Shared repository and search queries | All | `job_postings` | Identified and query callers traced; full query inventory partial | — | Keep; audit every query and status convention before centralization |
| `src/main/java/com/hyrrapp/modules/superadmin/dto/CreateJobRequest.java` | Validated platform create contract | Super Admin | `/api/super-admin/jobs` | Inspected | JOB-ARCH-001 | Map to shared validated command |
| `src/main/java/com/hyrrapp/modules/billing/service/EntitlementService.java` | Plan limit evaluation and `enforceJobPostingQuota` | Company accounts | Billing repositories | Inspected | JOB-AUTH-003 | Wire enforcement to canonical create/publish path and add atomic/concurrency-safe quota checks |
| `src/main/java/com/hyrrapp/modules/application/service/impl/JobApplicationServiceImpl.java` | Candidate application links to posting by ID, with legacy lookup behavior | Job seeker | Applications and `JobPostingRepository` | Relevant lookup inspected | JOB-INT-002 | Verify persisted job ID linkage end-to-end; avoid title/company fallback ambiguity |
| `src/main/resources/db/manual/V45_1__recommendation_persistence_and_feedback.sql` | Creates `job_postings`, saved jobs, recommendation feedback/impressions | All / candidate | SQL tables and indexes | Job sections inspected | JOB-DB-001 | Establish migration runner/order and schema ownership; add missing FK/constraints in reviewed migration |
| `src/main/resources/db/manual/V59_1__recommendation_search_filter_and_index_optimization.sql` | Search/filter indexes on `job_postings` | All | SQL indexes | Identified and relevant statements inspected | — | Retain; validate against actual query plans |
| `src/main/resources/db/manual/V60_1__recommendation_performance_scalability_and_resilience.sql` | Deadline/status index | All | SQL index | Identified and relevant statement inspected | — | Retain; verify live DDL application |

### Frontend paths examined

| File path | File responsibility | Role(s) | Related API/database | Status | Finding IDs | Recommended action |
|---|---|---|---|---|---|---|
| `src/main/resources/static/app/company-admin/jobs/index.html` | Company Admin job list shell | Company Admin | Imports jobs module | Identified; markup spot-checked | JOB-UI-001 | Connect to live list and provide create/edit workflows |
| `src/main/resources/static/app/company-admin/jobs/jobs.js` | Company Admin cards, filters, modal and interactions | Company Admin | `jobs.api.js` | Relevant sections inspected | JOB-UI-001 | Replace hardcoded data and wire form actions to API |
| `src/main/resources/static/app/company-admin/jobs/jobs.api.js` | Company Admin metrics/jobs provider | Company Admin | No network call; static arrays | Inspected | JOB-UI-001 | Replace stubs with authenticated API client |
| `src/main/resources/static/app/company-admin/jobs/jobs.css` | Job list styling | Company Admin | UI only | Identified, not deeply reviewed | — | Review alongside functional UI work |
| `src/main/resources/static/app/hiring-manager/jobs/index.html` | Static hiring manager requisition list and KPIs | Hiring Manager | No API shown in inspected page | Inspected | JOB-UI-003 | Connect only if product policy grants management; otherwise make view clearly data-backed/read-only |
| `src/main/resources/static/app/superadmin/jobs/api.js` | Super Admin job fetch/detail/status API helper | Super Admin | `/api/super-admin/jobs`, fallbacks | Inspected | JOB-UI-002 | Remove misleading success fallback; make endpoint selection explicit |

### Identified but not fully inspected file groups

Search found **122** files matching selected source anchors and **182** files with explicit job/vacancy/opening/position names. This includes likely indirect consumers and false positives such as generic background jobs. In-scope identified-but-not-detailed groups include:

- Company Owner UI: `src/main/resources/static/app/company-owner/recruitment/jobs/{jobs.html,jobs.js,jobs.api.js,jobs.css}`.
- Recruiter UI: `src/main/resources/static/app/recruiter/jobs/*`, `job-details/*`.
- Candidate discovery/details/company jobs: `src/main/resources/static/app/user/jobs/*`, `user/job-detail/*`, `user/view-company/tabs/jobs/*`.
- Candidate and company APIs: `UserJobController`, `JobPreferenceController`, `JobAlertController`, `RecommendationFeedController`, `CandidateJobMatchingController`, `JobApplicationController` and associated services/DTOs/repositories/entities.
- Applications and persistence: `JobApplication`, application history, repositories, status pipeline and email/websocket event consumers.
- Additional role screens and global routing/security/configuration, SQL evolution, tests, docs, and cross-module analytics/reporting.

These paths are inventory leads, not completed file audits. Full paths can be enumerated by `rg --files` combined with the concepts listed above; the broad filename match count is deliberately not misrepresented as the count of relevant files.

## 6. Role-by-Role Job Creation Assessment

- **Company Owner:** `POST /api/company/{companyId}/jobs` accepts creation; service requires active membership with `COMPANY_OWNER`, then approved/operational company state. Owner UI module exists under `company-owner/recruitment/jobs`, but its API-to-controller chain was not fully followed. Company Admin job API frontend is hardcoded and does not prove persistence.
- **Company Admin:** Same company-scoped backend create path, constrained to active membership and company verification. Its separate Company Admin UI uses hardcoded metrics and eight sample rows, so no functioning create path was verified from that UI.
- **Recruiter:** Both company-scoped create and `/api/recruiter/jobs` exist. Recruiter controller class guard allows Admin, Super Admin, Company Owner, Company Admin, Recruiter; create derives target company and checks company verification for the current user. Separate service/DTO/default behavior establishes duplicated write logic. No recruiter job frontend execution was traced end-to-end.
- **Hiring Manager:** Company scoped controller permits read/detail/share but not create/update/status/delete; service membership checks and permission capability checks further restrict reads. The separate Hiring Manager HTML has a “Post New Requisition” button and static sample rows; no creation API is present in the inspected page. Backend creation is not granted through the company controller. This UI is unsupported as a working creation flow.
- **Admin:** `CompanyAccessPolicyServiceImpl.enforceCompanyMembership` bypasses company membership for platform `ADMIN` and `SUPER_ADMIN`. Company jobs controller allows both platform roles. Super Admin job API class restriction is `SUPER_ADMIN`; whether `ADMIN` has another platform job route was not fully traced. Ordinary company creation by Admin is technically permitted on company route.
- **Super Admin:** Platform endpoint supports create, list/detail, status update and delete; service persists to same `JobPosting` entity. Creation does not bind a company ID in `CreateJobRequest`, so it can create an unassociated posting with free-form company name. It does not use company verification/membership or quota; this may be a platform moderation/admin use case, but behavior needs explicit policy.
- **Job seeker / individual:** Candidate-facing discovery, save, alert, matching and application modules exist. No creation write endpoint for postings was found in the audited paths; no job creation permission is established. Candidate application integration was only partially examined.
- **Interviewer:** Company jobs controller grants read/detail/share roles, but not job create/update/status/delete; no creation path established.
- **Moderator / service accounts:** Moderator occurs in specific verification endpoint overrides, not shown as a job creator. No background service job-posting creator was verified. More exhaustive role and service identity review remains outstanding.

## 7. Role Permission Matrix

Labels reflect inspected backend/API evidence; “Unverified” means the complete user workflow or all routes were not established.

| Role | Create draft | Edit draft | Duplicate | Approval | Publish/status | Edit published | Pause/close/reopen | Archive/delete | Assign team | Analytics | Moderate/report | Backend / frontend status |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Company Owner | Allowed via company API (status defaults ACTIVE, not draft) | Allowed | Not supported | Not supported | Allowed via arbitrary status patch | Allowed | Allowed by arbitrary status patch; transitions unvalidated | Delete allowed | Not exposed by inspected DTO | Allowed subject to membership capability | Not supported | Backend present; Owner UI caller unverified |
| Company Admin | Allowed via company API | Allowed | Not supported | Not supported | Allowed | Allowed | Arbitrary status string | Delete allowed | Not exposed | Allowed subject to capability | Not supported | Backend present; Company Admin UI is mocked |
| Recruiter | Allowed on two APIs | Allowed | Not supported | Not supported | Allowed | Allowed | Arbitrary status string | Delete allowed | Not exposed | Company path has stats; recruiter stats are global | Not supported | Backend present, duplicated; UI unverified |
| Hiring Manager | Not supported by controller | Not supported | Not supported | Not supported | Not supported | Not supported | Not supported | Not supported | Not established | Company stats route permits role, permission evaluated | Not supported | Static UI suggests unsupported actions; no working create integration established |
| Interviewer | Not supported | Not supported | Not supported | Not supported | Not supported | Not supported | Not supported | Not supported | Not supported | Stats route excludes role | Not supported | Read/detail/share route only, subject to company policy |
| Admin | Allowed via company API (membership bypass) | Allowed | Not supported | Not supported | Allowed; platform admin API uncertain | Allowed | Arbitrary status | Delete allowed | Not exposed | Allowed on company path | Limited platform route unclear | Backend broad capability; UI/API mapping partial |
| Super Admin | Allowed via platform and company routes | Allowed via company route | Not supported | Not supported | Allowed | Allowed | Status patch | Delete allowed | Not exposed | Platform stats | Moderation UI exists but response is illustrative | Platform backend verified; some UI behavior unsafe/misleading |
| Job seeker | Not supported | Not supported | Not supported | Not supported | Not supported | Not supported | Not supported | Not supported | Not supported | Candidate-level matching/discovery | Report UI/API existence not fully traced | Candidate consumption exists; no posting write role found |

## 8. Complete Job Creation Execution Traces

### Company-scoped workflow (backend trace; UI link incomplete)

1. Route/module is `/app/company-admin/jobs/` or Owner recruitment jobs; Company Admin `jobs.js` imports `jobs.api.js`.
2. Company Admin `jobs.api.js` returns hardcoded metrics and eight sample jobs; it does not issue a request. Therefore no verified UI submission handler connects this screen to creation.
3. If a client calls `POST /api/company/{companyId}/jobs`, controller role guard permits Admin, Super Admin, Owner, Company Admin, Recruiter.
4. Controller takes `CompanyJobDto`; it uses current principal username, but falls back to a literal personal name if principal is null.
5. `CompanyJobServiceImpl.createJob` checks active membership for Owner/Admin/Recruiter (platform admin bypass occurs inside access policy), then approved active company state.
6. Service loads company display name if found, but does not fail if company lookup returns empty after access check. It fills numerous missing fields with sample defaults, sets status to request status or `ACTIVE`, and saves `JobPosting`.
7. The saved entity is mapped back to `CompanyJobDto`; status is not transition-validated. The visible method does not invoke posting quota, audit history, assignment persistence, notification, or cache invalidation.
8. Response returns to caller; UI refresh and reload persistence are unverified because the visible UI API is static.
9. Candidate discovery and application linkage to this exact saved record was not fully traced in this pass.

### Recruiter workflow (backend trace; frontend link incomplete)

1. Recruiter routes are guarded at class level for Admin, Super Admin, Owner, Company Admin, Recruiter.
2. `POST /api/recruiter/jobs` accepts the JPA `JobPosting` entity directly, resolves target company from user/body, checks user-aware company recruitment access, replaces `companyId`/company name and defaults blank status to `ACTIVE`.
3. It saves directly via `JobPostingRepository`, then invalidates job cache. It does not invoke `EntitlementService` quota or shared company job service. Creation validation of title/description/status is absent in the visible handler; direct entity binding exposes over-posting risk.
4. Response serializes the entity; no UI-to-endpoint submission was proven.

### Super Admin workflow (backend trace; UI partially connected)

1. `/api/super-admin/jobs` is under controller-level `hasRole('SUPER_ADMIN')` and Super Admin jobs API helper attempts `superAdminApi.getJobs` then several fallback URLs.
2. `POST /api/super-admin/jobs` validates `CreateJobRequest` title/company/location and calls `SuperAdminJobServiceImpl.createJob`.
3. Service synthesizes company domain/contact defaults, defaults status to ACTIVE, saves a `JobPosting` with no company association field from request, and attempts audit log (audit exceptions swallowed).
4. Returns `SuperAdminJobResponse`; UI helper fetches detail and toggles status, but on total failure `toggleJobStatus` returns `{success:true}` as if successful.
5. Moderation/activity endpoints return hardcoded/synthesized checks and timestamps rather than stored moderation/audit events.

No flow above was executed against a running application/database. Frontend validation, request auth headers, success refresh, candidate discovery, and database survival after reload remain unverified.

## 9. Frontend Pages, Forms, and API Integration Map

| Role/page | Evidence | Current assessment |
|---|---|---|
| Company Admin `/app/company-admin/jobs/` | `jobs.js` imports `jobs.api.js`; API returns literals and sample rows | Mocked UI; no create form/API persistence verified |
| Company Owner `/app/company-owner/recruitment/jobs/` | Four job page assets discovered | UI exists; caller chain not audited end-to-end |
| Recruiter `/app/recruiter/jobs/` | Jobs and detail API assets discovered | UI exists; endpoint wiring not proven |
| Hiring Manager `/app/hiring-manager/jobs/` | Static cards, hardcoded KPIs and buttons | Mocked/static; “Post New Requisition” has no backend workflow in inspected page |
| Super Admin `/app/superadmin/jobs/` | `api.js` calls platform endpoints with legacy fallbacks | Partially connected; failed status action can report success; page JS not fully audited |
| Job seeker `/app/user/jobs/`, `/app/user/job-detail/` | Discovery/detail/API assets found | Candidate flow exists; full caller/API mapping not audited |
| Public company job tab | `user/view-company/tabs/jobs/*` found | Candidate consumer; detailed behavior unverified |

No accessibility or responsive behavior audit was completed. Form constraints, role guards in routing/navigation, all API header/error handling, and HTML escaping must be reviewed in a follow-up.

## 10. Backend Controllers, Services, and Business Logic Map

- **Company jobs:** Controller at `/api/company/{companyId}/jobs`, service `CompanyJobServiceImpl`, persistence `JobPostingRepository`. Read path uses membership plus `VIEW_JOBS`; stats uses `VIEW_JOB_ANALYTICS`; details uses `VIEW_JOB`; writes use membership role list plus recruitment approval.
- **Recruiter jobs:** `/api/recruiter/jobs` in a broad recruiter controller. Entity-bound POST and direct repository save; separate PUT performs partial field copying. Class-level role restriction does not itself encode a company member's assigned job scope.
- **Super Admin jobs:** `/api/super-admin/jobs` and `/stats`, `/{id}`, `/{id}/applications`, `/company`, `/activity`, `/moderation`, POST, PATCH status, DELETE. Platform service handles posting records and audit attempt.
- **Candidate job discovery:** `/api/jobs` and `/api/v1/recommendations/jobs` callers are visible in frontend; complete owning controller and filtering authorization were not audited here.
- **Applications:** `JobApplicationServiceImpl` looks up canonical `JobPosting` by ID in the inspected section, but admin listing includes title/company fallback queries. No complete event contract audit was done.

## 11. Database Entities, Tables, and Relationships

| Entity/table | Relationship and evidence | Notes |
|---|---|---|
| `JobPosting` / `job_postings` | Long identity ID; nullable `companyId` scalar; fields for title, company string/domain, location, type, department, experience, deadline string, status string, counts, content and timestamps | No JPA relation or `@Version`; DDL has no company FK and company_id nullable. No enum constraint or status check observed. |
| `JobApplication` / likely `job_applications` | Application service/repository references posting ID and also legacy title/company queries | Actual schema/FK and delete behavior not established in this pass. |
| `user_saved_jobs` | `user_id`, `job_id`, unique `(user_id, job_id)`; FK to job postings with `ON DELETE CASCADE` | Confirmed in `V45_1`. |
| `candidate_job_matches` | `job_id` FK to `job_postings(id)` with cascade | Confirmed in `V53_1`; entity/recalculation flow not fully inspected. |
| Recommendation feedback/impressions | Related tables created in `V45_1`, may carry job identifiers | Exact full constraints and producer/consumer need additional review. |

`V45_1` defines indexes on company, status, location and creation time; `V59_1` adds status/created, status/location, status/employment and company/status indexes; `V60_1` adds status/deadline. SQL files are under a `manual` directory; actual deployment/execution order and production schema drift were not verified. Salary and deadline are strings, status is free text, company relation lacks an FK, and optimistic locking is absent from the inspected entity.

## 12. Complete API Endpoint Inventory

This is the inspected primary write/management endpoint set, not a complete inventory of all candidate, analytics, reporting, and indirect job APIs.

| Method/path | Handler | Access evidence | Persistence / caller | Status |
|---|---|---|---|---|
| GET `/api/company/{companyId}/jobs` | `CompanyJobController.getCompanyJobs` | 7-role annotation + service membership/capability | repository search; Company Admin UI mocked | Backend implemented, frontend link unverified |
| GET `/api/company/{companyId}/jobs/stats` | `getCompanyJobStats` | Excludes Interviewer at annotation; membership/capability | repository + application stats | Implemented; numbers partly derived/illustrative |
| GET `/api/company/{companyId}/jobs/{jobId}` | `getJobDetails` | 7 roles + membership/capability and company ID check | `job_postings` | Implemented |
| POST `/api/company/{companyId}/jobs` | `createJob` | Admin/Super Admin/Owner/Admin/Recruiter; service membership/approval | Saves `JobPosting` | Implemented, defaults and validation gaps |
| PUT `/api/company/{companyId}/jobs/{jobId}` | `updateJob` | Same writer roles; company ownership checked | Saves `JobPosting` | Implemented, no transition/optimistic checks |
| PATCH `/api/company/{companyId}/jobs/{jobId}/status` | `updateJobStatus` | Same writer roles | Arbitrary string status persisted | Implemented, transition validation absent |
| DELETE `/api/company/{companyId}/jobs/{jobId}` | `deleteJob` | Same writer roles | Hard delete `JobPosting` | Implemented; historical retention/cascade implications unclear |
| POST `/api/company/{companyId}/jobs/{jobId}/share` | `generateShareLink` | 7 roles | Service implementation partially inspected | Endpoint present; link semantics unverified |
| GET `/api/recruiter/jobs` | `RecruiterController.getJobs` | Controller class roles | `JobPostingRepository.searchJobs` | Implemented; company filtering not evident in handler |
| POST `/api/recruiter/jobs` | `createJob` | Controller class roles + user-aware company approval | Direct entity save + cache invalidate | Implemented, separate write logic |
| PUT `/api/recruiter/jobs/{id}` | `updateJob` | Controller class roles + company approval | Direct entity update | Implemented, object ownership policy needs audit |
| GET `/api/super-admin/jobs/stats` | Super Admin controller | Controller `SUPER_ADMIN` | global repository counts | Implemented |
| GET `/api/super-admin/jobs` | Super Admin controller | `SUPER_ADMIN` | search repository | Implemented |
| GET `/api/super-admin/jobs/{id}` | Super Admin controller | `SUPER_ADMIN` | repository | Implemented |
| GET `/api/super-admin/jobs/{id}/applications` | Super Admin controller | `SUPER_ADMIN` | applications by company name | Implemented; association may be ambiguous |
| GET `/api/super-admin/jobs/{id}/company` | Super Admin controller | `SUPER_ADMIN` | service returns company data with defaults | Present; synthetic claims observed |
| GET `/api/super-admin/jobs/{id}/activity` | Super Admin controller | `SUPER_ADMIN` | generated activity entries | Present; not backed by a complete event history |
| GET `/api/super-admin/jobs/{id}/moderation` | Super Admin controller | `SUPER_ADMIN` | generated moderation object | Present; illustrative values |
| POST `/api/super-admin/jobs` | Super Admin controller | `SUPER_ADMIN`; `@Valid CreateJobRequest` | saves `JobPosting` + best-effort audit | Implemented separate creation path |
| PATCH `/api/super-admin/jobs/{id}/status` | Super Admin controller | `SUPER_ADMIN` | saves status + best-effort audit | Implemented; no lifecycle validation |
| DELETE `/api/super-admin/jobs/{id}` | Super Admin controller | `SUPER_ADMIN` | hard delete + best-effort audit | Implemented |

## 13. Job Lifecycle and Status Transition Analysis

Observed statuses include `ACTIVE`, `DRAFT`, `PAUSED`, `CLOSED`, `ARCHIVED`, and `SUSPENDED` (the Super Admin stats count these). Company service stats count active/paused/closed-or-archived/draft. Creation defaults to `ACTIVE` in company, recruiter, and Super Admin paths. There is no inspected central enum/state machine governing posting transitions; status update accepts arbitrary strings. No approval/pending state workflow was verified. Scheduling, automatic expiry, reopening rules, revision history, rollback and audit-complete transition records were not verified. “Draft creation” is therefore not equivalent to a controlled draft workflow.

## 14. Company Association, Team Assignment, and Tenant Isolation

Company endpoint verifies the job's `companyId` equals path company ID and enforces active membership for company roles; platform roles bypass membership. Recruiter workflow derives a target company and checks user-aware approved-company access, but its GET handler calls a generic search with no visible company filter. The entity stores company ID as nullable scalar with no FK. Super Admin creation accepts free-text company and has no `companyId` request field. No recruiter/hiring manager assignment relation exists on the inspected posting model. Therefore same-company scope is partially enforced on company routes, but recruiter listing/object-level isolation and platform-created unassociated records require additional policy and test review.

## 15. Subscription, Entitlement, and Posting Limit Enforcement

`EntitlementService.canPostJob` and `enforceJobPostingQuota` implement plan-derived active job limits. However, neither of the inspected company, recruiter, nor Super Admin creation handlers/service methods invokes quota enforcement. No publish-time enforcement was found in the inspected paths. The limit implementation reads subscription/plan state and counts supplied by caller; atomicity under concurrent creates was not established. Treat backend quota enforcement as **missing from the verified creation paths**, not as a functioning control.

## 16. Applications, Recommendations, Calendar, Notifications, and Other Integrations

- Applications reference `JobPosting` by ID in parts of service logic, while admin queries can fall back to job title/company matching. Super Admin job applications lookup uses company name, so identical company names may conflate records. Full referential integrity and application behavior on hard deletion were not verified.
- Recommendations, candidate matching, saved jobs, job alerts, job discovery and analytics consume `JobPosting` according to discovered source references and SQL FKs. These establish shared-record consumption, but not end-to-end freshness or visibility correctness.
- Recruiter create invalidates job cache; the company-scoped and Super Admin create/update/status paths have no equivalent invalidation visible in the inspected methods. Other event listeners or repository-level invalidation may exist and were not exhaustively traced.
- Notification, calendar/interview, webhook, and external job-board flows were not fully traced. Do not assume create notifications or exactly-once event processing.

## 17. Duplicate Implementations and Architectural Inconsistencies

**Confirmed duplication:** Three creation/write paths independently populate and save `JobPosting`. This is duplicated business logic, not duplicate entity/table. Company service maps `CompanyJobDto`; recruiter binds `JobPosting` directly; Super Admin maps `CreateJobRequest`. Defaults and `postedBy`/company association differ. Super Admin is intentionally platform-scoped; the company/recruiter overlap is not justified by evidence as a deliberate compatibility adapter.

**Representation differences:** `CompanyJobDto` uses `requirements`, salary numeric/currency/display flags and status breakdown; `JobPosting` uses `skills`, string `salaryRange`, counters and status. Super Admin response has additional fields. Some differences may be UI-specific, but no canonical contract mapping was established.

**Not confirmed:** A second posting entity/table was not found in the inspected anchor search; several types named `VerificationBackgroundJob` or generic `BackgroundJob` are unrelated to job postings. Do not merge them with posting domain types.

## 18. Security and Data Integrity Findings

### JOB-AUTH-001 — High — Company endpoint principal fallback

- **Evidence:** `CompanyJobController.createJob` supplies a hardcoded personal name when `UserPrincipal` is null. Service membership enforcement still requires authenticated SecurityContext and should reject anonymous access, so no anonymous bypass is confirmed; the fallback can nevertheless create misleading attribution if principal injection is unexpectedly absent while context authentication exists.
- **Affected files:** `CompanyJobController.createJob`, `CompanyJobServiceImpl.createJob`.
- **Impact:** Incorrect actor attribution/audit provenance.
- **Verification:** Authenticated integration request with principal resolution and inspect persisted `postedBy`.
- **Remediation:** Require principal and derive actor exclusively from authenticated server identity; test no caller-supplied actor override.

### JOB-AUTH-002 — High — Recruiter object scope and entity over-posting risk

- **Evidence:** `RecruiterController.createJob` accepts `JobPosting` directly. `getJobs` uses generic `searchJobs(query,status,null,null,null,...)`, with no company ID in the shown query arguments. Update loads a job by ID then resolves company from the loaded record; user-aware company approval is checked, but recruiter assignment/active membership matching that job's company was not demonstrated in the excerpt. This is a confirmed overly broad binding/query shape; exploitability across helpers needs test confirmation.
- **Scenario:** A permitted recruiter requests broad listings or binds fields not intended for create; test if another company's jobs are returned or mutable.
- **Impact:** Potential cross-company data exposure/modification and mass assignment.
- **Remediation:** DTO allowlist, mandatory company scope in list and item policy, verify exact active membership and role assignment; security tests with two tenants.

### JOB-AUTH-003 — High — Posting quotas not wired into creation

- **Evidence:** `EntitlementService.enforceJobPostingQuota` exists, but no invocation in the inspected creation path methods. Creation handlers save directly or call company service without entitlement enforcement.
- **Impact:** Plan posting limits can be bypassed through these backend APIs.
- **Remediation:** Enforce quota in shared create/publish transaction and test limit boundary and concurrent requests.

### JOB-API-001 — Medium — No shared input validation/lifecycle contract

- **Evidence:** Company DTO has no visible validation annotations; company and recruiter paths default missing content and allow caller status. Company status patch persists arbitrary string. Super Admin request validates only title/company/location.
- **Impact:** Inconsistent, incomplete or invalid postings and uncontrolled lifecycle states.
- **Remediation:** Shared validated command and explicit transition service; reject invalid salary/date/status and empty required content.

### JOB-API-002 — Medium — Illustrative defaults persisted as business content

- **Evidence:** `CompanyJobServiceImpl.createJob` supplies example department/location/salary/description/responsibilities/skills and “Untitled Job” defaults; `SuperAdminJobServiceImpl` supplies synthetic values for optional company/domain/contact fields.
- **Impact:** Incomplete submissions can become apparently live records containing misleading content.
- **Remediation:** Remove placeholder persistence defaults; make required fields explicit and distinguish draft from published validation.

### JOB-UI-001 — Medium — Company Admin jobs API is hardcoded

- **Evidence:** `jobs.api.js` returns constant metrics and eight sample jobs, without fetch/API client. Existing controller therefore is not connected through this module.
- **Impact:** UI indicates data and management that do not reflect persisted records; no UI create flow verified.
- **Remediation:** Wire authenticated requests and real errors/loading/empty states; integration test reload persistence.

### JOB-UI-002 — Medium — Super Admin UI reports failed status update as success

- **Evidence:** `superadmin/jobs/api.js` tries two PATCH URLs and returns `{success:true,message:'Status updated'}` if neither succeeds.
- **Impact:** Operator can believe a moderation/status action persisted when it did not.
- **Remediation:** Return/throw failure and show server result; test all failures.

### JOB-UI-003 — Low — Hiring Manager page presents a nonfunctional create affordance

- **Evidence:** Static `hiring-manager/jobs/index.html` includes hardcoded requisitions and a “Post New Requisition” button; inspected backend controller does not permit Hiring Manager create.
- **Impact:** User expectation mismatch and potentially confusing UI.
- **Remediation:** Align UI with actual permission or implement an explicit delegated request/approval workflow later.

### JOB-INT-001 — Low — Super Admin activity and moderation are synthetic

- **Evidence:** `SuperAdminJobServiceImpl.getJobActivityLogs` creates publication/moderation events from timestamps; `getJobModeration` hardcodes passed checks, verified company and score.
- **Impact:** Admin oversight screen can display assertions without underlying evidence.
- **Remediation:** Source persisted audit/moderation records; return unknown/not reviewed when no evidence exists.

### JOB-INT-002 — Medium — Application association can fall back to textual identity

- **Evidence:** `JobApplicationServiceImpl.getAllApplicationsForAdmin(jobId,...)` first searches title and company name and then title only when results are empty; Super Admin job application lookup also searches company name. This is not an ID-only association.
- **Impact:** Duplicate titles/companies may associate applications incorrectly in admin views.
- **Remediation:** Verify/create a durable job ID FK and query by ID; migration/backfill before removing legacy fallback.

### JOB-ARCH-001 — Medium — Job creation and update rules are duplicated across three APIs

- **Evidence:** Company service, recruiter controller, and Super Admin service independently construct/save `JobPosting`; they use distinct request contracts and defaults. The Super Admin route has a distinct platform purpose, but no shared domain service was observed underneath these paths.
- **Affected files:** `CompanyJobServiceImpl`, `RecruiterController`, `SuperAdminJobServiceImpl`, `CompanyJobDto`, `CreateJobRequest`.
- **Verification:** Compare endpoint behavior for identical create/update inputs and inspect all callers before consolidation.
- **Impact:** Fixes to required fields, lifecycle, security and quotas can be applied inconsistently; records vary by entry point.
- **Remediation:** Add shared posting application service and retain controllers as role-aware adapters.

## 19. Feature Coverage Matrix

| Feature | Current status | Evidence | Missing or broken behavior | Impact | Recommended action | Priority |
|---|---|---|---|---|---|---|
| Create posting | Implemented, unverified | Three backend write paths | No E2E proof; divergent defaults | Inconsistent records | Shared validated service | P1 |
| Draft creation/edit | Partially implemented | Status accepts DRAFT; CRUD exists | No controlled draft contract/autosave | Draft may appear live/default | P1 |
| Duplicate job | Missing in inspected posting APIs | No duplicate endpoint found | No copy workflow | Manual recreation | P3 |
| Rich description/skills/salary fields | Partially implemented | Entity and DTO fields | Strings/defaults differ; no validation proven | Poor data quality | P1 |
| Publish/pause/close/archive | Partially implemented | status patch | Arbitrary status, no transitions/approval | Invalid states | P1 |
| Scheduled publish/expiry | Missing/unverified | Deadline string only; index exists | No posting scheduler traced | Stale live jobs | P2 |
| Company association | Partially implemented | companyId scalar and checks | Nullable/no FK; Super Admin free-text record | Orphans/mismatch | P1 |
| Team assignment | Missing in inspected model | No assignment relation in JobPosting | No recruiter/HM ownership | Scope unclear | P2 |
| Tenant isolation | Partially implemented | Company scoped service checks | Recruiter list query lacks visible scope | Cross-tenant risk | P0/P1 security verification |
| Subscription quota | Backend only / not wired | Entitlement service method | Create path does not enforce | Limit bypass | P1 |
| Candidate discovery | Implemented, unverified | User jobs/recommendation assets and APIs found | End-to-end visibility not traced | Discovery mismatch possible | P1 verification |
| Saved jobs/alerts/matching | Implemented, unverified | Related modules, tables/tests | Not audited end-to-end | Unclear freshness | P2 |
| Applications | Partially implemented | Service and APIs; text fallback | Job identity can be title/company-based | Misassociation risk | P1 |
| Analytics | Partially implemented | Company stats, counters, recommendation analytics | Stats include derived/potentially synthetic values | Misleading metrics | P2 |
| Moderation/activity | Mocked or hardcoded | Super Admin service literals | Not persisted evidence | Trust/safety false assurance | P1 |
| Notifications/cache | Partially implemented | Recruiter cache invalidation; email templates exist | No consistent create/update invalidation/events proven | Stale/quiet updates | P2 |
| Search performance | Implemented, unverified | Search repository, indexes | No plan/runtime measurements | Unknown scale | P2 |
| Advanced future features (templates, bulk, multilingual, boards, AI, A/B) | Missing/unverified | No verified posting workflow in inspected files | Future scope | No current defect assertion | P4 |

## 20. Existing Test Inventory and Verification Results

Discovered relevant tests include `JobApplicationServiceTest`, `JobApplicationControllerIntegrationTest`, `SimilarJobRecommendationServiceTest`, `JobRecommendationServiceTest`, `CandidateJobMatchingServiceTest`, JavaScript `job-seeker-discovery-feed.test.mjs`, `candidate-job-matching.test.mjs`, and company feature-gating integration coverage that calls recruiter creation. No JavaScript test was executed. Attempted ` .\\mvnw.cmd -Dtest=JobApplicationServiceTest test`; it stopped before Maven with wrapper error `icm : Cannot index into a null array` / `Cannot start maven from wrapper`. `mvn -version` also failed because `mvn` is not recognized on PATH. The test result is therefore **blocked, not passed or failed**. A focused next verification needs a working Java 21/Maven environment and any configured local test services.

## 21. Confirmed Bugs and Unverified Risks

Confirmed from source: mock Company Admin jobs provider; misleading Super Admin success fallback; synthetic moderation/activity; duplicated create implementations; quota helper absent from inspected creation call paths; arbitrary status persistence. Potential security risks needing reproducible tests: recruiter cross-company list/item access, entity over-posting, unaudited applicant/job ID consistency, and attribution fallback. No exploit was executed, so these are not claimed as exploited vulnerabilities.

## 22. Missing Features and Incomplete Workflows

No verified shared validation and lifecycle engine, approval workflow, assignment model, draft-first publish flow, scheduler/expiry integration, duplicate endpoint, revision history, reliable activity/moderation record, team permission matrix per job, or complete frontend-to-backend create path across Owner/Admin/Recruiter was established. Candidate discovery/apply integration exists in parts but needs identity and visibility verification. These are implementation gaps or audit gaps according to the feature matrix, not all confirmed release requirements.

## 23. Centralized Jobs Backend Readiness Assessment

**Readiness: low to moderate; the persistence foundation already exists.** The canonical entity, repository, and table are shared, which avoids data migration between multiple posting tables. Business logic is not centralized: company service and recruiter controller independently create/update, while Super Admin service has a separate privileged workflow. Contracts/status rules vary. A shared backend is feasible by reusing `JobPosting`, `JobPostingRepository`, company access policy, entitlement services, and existing endpoint contracts as adapters. Resolve status semantics, company ownership rules, and application FK/legacy mappings before changing write behavior.

## 24. Recommended Remediation Plan

1. **P0 — Verify recruiter object-level tenant boundaries and close any confirmed leak.** Reuse CompanyAccessPolicyService and CompanyMemberRepository; add two-company authorization tests before broadening access.
2. **P1 — Introduce one shared posting application service** using `JobPosting` and `JobPostingRepository`; company/recruiter/Super Admin controllers call it with explicit actor, scope, and capability. Preserve existing API routes while clients migrate.
3. **P1 — Enforce quotas and company verification** in the shared publish/create transaction; ensure atomic capacity reservation/concurrency behavior.
4. **P1 — Replace static/mock role UIs and false-success handling** with actual API client calls, visible errors and persisted reload behavior.
5. **P1 — Make application/job association ID-based** and confirm schema FK/backfill; keep compatibility reads until legacy data is reconciled.
6. **P2 — Define lifecycle state machine and input constraints** (draft vs publish, valid transitions, salary/date checks, optimistic locking and audit events).
7. **P2 — Persist team assignments, moderation, and activity** only where product policy requires them; remove synthetic assertions.
8. **P3/P4 — Improve analytics/search, then evaluate advanced integrations** after core correctness.

## 25. Prioritized Implementation Roadmap

| Priority | Existing modules to reuse | Likely modifications | Genuinely new files |
|---|---|---|---|
| P0 | Company access policy, recruiter controller/service tests | Recruiter list/update scoping, DTO binding, authorization | Tests only if existing suites cannot cover tenant boundaries |
| P1 | `JobPosting`, repository, CompanyJobService, entitlement, cache invalidation, existing controllers | Shared application service; adapt three write paths; UI API modules; application ID mapping | Shared service/command only if no equivalent abstraction exists; migration for FK only after schema audit |
| P2 | Existing company activity/audit, scheduler/background jobs, lifecycle docs | Status transition validation, scheduler, persistence audit | History/assignment entities only if no existing equivalent found after full audit |
| P3/P4 | Recommendation/search/analytics modules | Targeted indexing/reporting/advanced features | Per approved product scope |

Do not remove legacy endpoints until frontend callers, external integrations, and compatibility requirements have been enumerated and migrated.

## 26. Regression and Acceptance Test Plan

Tests to add or run during implementation: valid draft and publish; required field and salary/deadline validation; each role allowed/denied; tenant A cannot list/read/update tenant B job; recruiter assignment boundary; admin/superadmin policy; company unapproved/suspended gate; quota below/at/over limit including concurrent requests; invalid state transition; idempotent/retried submission; DB failure transaction; UI API error and reload; candidate search/detail/save/apply points to exact job ID; closed/expired job cannot accept applications; cache invalidates once; persisted moderation/activity evidence only. None of these scenarios was executed as part of this report.

## 27. Audit Limitations and Outstanding Questions

- Exhaustive per-file audit of all 122 anchor hits and 1,733 broad candidates was not completed; see qualification and inventory.
- No service was started and no DB was connected, so no runtime behavior or live schema was verified.
- Targeted test command attempted and blocked: `.\\mvnw.cmd -Dtest=JobApplicationServiceTest test` (wrapper PowerShell null-array error; no Maven executable available). No JavaScript tests run.
- Current working tree is heavily modified. Findings describe current files; attribution to the checked-in commit cannot be isolated without reviewing diffs.
- Global `SecurityConfig`, role enum sources, route configuration, all Company Owner/Recruiter/Job Seeker UI scripts, application schema, candidate API controllers, cache/event listeners, manual migration execution, and all indirect consumers need focused follow-up.
- Determine product policy for Admin company-level creation, Super Admin unassociated listings, Hiring Manager requisition requests, and whether status `ACTIVE` means published.
- Counts: 5,490 repository files; 182 explicit job/vacancy/opening/position filename matches; 122 focused source anchor hits. Detailed inspection set: 21 files/sections; 101 of the 122 anchor hits were not individually detailed here (overlap and search false positives mean this is not a final relevant-file count). Supported roles assessed: 8 named roles (Owner, Company Admin, Recruiter, Hiring Manager, Interviewer, Admin, Super Admin, job seeker); service identities and any additional roles remain unverified. Primary job management endpoints inventoried: 21. Core posting entity/table: 1 (`JobPosting` / `job_postings`); directly related and consumer tables identified in this pass: at least 5. Named relevant tests discovered: at least 7; test suite count not established.

## 28. Final Conclusion

HirrApp already shares one posting table and entity, but it does not yet have one authoritative job creation and lifecycle implementation. Company Owner/Admin/Recruiter capabilities overlap across APIs, while the visible Company Admin and Hiring Manager experiences are mock/static, and the Super Admin oversight surface includes synthetic evidence and a false-success fallback. Company approval and membership checks exist, but quota enforcement is not present in the inspected write paths and recruiter tenant scoping needs security tests. Centralization should start by reusing the existing posting entity/repository and existing policy/billing modules behind a shared service, then adapting callers without removing routes. The audit is intentionally marked partial until indirect files, full security/configuration, test suites, schema application, and frontend traces are completed.

## Findings Summary

| Severity | Count | Finding IDs |
|---|---:|---|
| Critical | 0 | — |
| High | 2 | JOB-AUTH-002, JOB-AUTH-003 |
| Medium | 7 | JOB-AUTH-001, JOB-API-001, JOB-API-002, JOB-UI-001, JOB-UI-002, JOB-INT-002, JOB-ARCH-001 |
| Low | 2 | JOB-UI-003, JOB-INT-001 |

No critical findings were confirmed. Total: **11 (2 High, 7 Medium, 2 Low)**.
