# WS1.9 — Recruiter Authorization Hardening

**Date:** 2026-10-22  
**Status:** **PASS** for the confirmed recruiter application ownership gap and the exercised routes. This does not certify every recruiter endpoint or change the Module 06 NO-GO.

## Finding and execution path

Candidate manual submission through `POST /api/applications` persists candidate-entered company/job text while leaving `JobApplication.companyId` and `jobId` unset. Recruiter detail and status mutation previously enforced company access only when `companyId` was non-null. Consequently, an authenticated recruiter-role user could read or change an unowned manual application through the recruiter application detail/status path. Related recruiter list, interview, and recruitment-pipeline operations also used free-text company names or a first-company fallback in some paths, so the defect was not limited to the original detail/status methods.

The candidate-owned history route was separately traced to `findByIdAndUserId`; its existing candidate ownership check remains. Administrative application operations remain on the explicitly role-protected admin controller.

## Authorization contract implemented

- Authentication and recruiter/company role checks remain enforced at the security/controller boundary.
- A recruiter operation must resolve the application tenant from persisted relationships: the linked job's company when a job is linked, or the persisted `companyId` for a manual application without a job.
- When both job and application company IDs exist, they must agree. A missing job, job without company, missing tenant on a manual application, or inconsistent relationship is denied.
- The resolved company is passed through the existing company access policy, which validates active/approved company and actor account/membership authorization.
- `companyName`, `jobTitle`, a client-supplied company ID, and the recruiter's first/default company do not establish application ownership.
- The recruiter list validates each returned record. A specified job must resolve to its company; a supplied company filter must match that relationship.
- Explicit admin routes retain their existing authorization behavior; this change does not grant recruiter access to unowned rows.
- Missing application behavior continues to use existing service/controller not-found conventions.

## Source changes

- Added `ApplicationRecruiterAuthorization` as the shared service-side owner resolver and policy enforcement point.
- Updated `JobApplicationServiceImpl` for recruiter list/detail/status authorization and job/company relationship validation.
- Updated `RecruitmentPipelineServiceImpl` to remove company-name and first-membership owner fallbacks and to validate pipeline records against persisted ownership.
- Updated `RecruiterController` recruiter application, interview, status, and statistics paths to use persisted company ownership; missing company context no longer falls back to global application counts.
- Added company-scoped interview repository queries in `InterviewRepository`.
- Added `COMPANY_OWNER` to the supported recruiter application controller role set, consistent with the existing pipeline controller.
- Updated lifecycle and pipeline tests to inject and exercise the shared authorization policy.
- Added `RecruiterApplicationAuthorizationIntegrationTest` with real application security/JWT and MockMvc coverage.

## Regression coverage

Nine HTTP integration tests cover: authorized recruiter access to company-owned manual applications; valid job-linked ownership; cross-company read/write denial; denial for recruiter without company membership; existing not-found behavior for missing applications; unowned free-text manual application denial on detail and status routes; missing job-company and inconsistent company/job denial; unauthenticated and non-recruiter denial; and authorized administrative access to an unowned manual record. Test methods establish their own request authentication through JWT and execute within rollback transactions.

## Verification

Both Maven invocations used the H2 test profile and exited 0 (`BUILD SUCCESS`). PostgreSQL was not contacted.

Focused command (selected suites):

```powershell
& .\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' '-Dtest=JobApplicationLifecycleIntegrationTest,RecruitmentPipelineIntegrationTest,RecruiterApplicationAuthorizationIntegrationTest,JobApplicationControllerIntegrationTest,ApplicationPipelineControllerIntegrationTest,AdminJobApplicationControllerIntegrationTest' test
```

**73 tests, 0 failures, 0 errors, 0 skipped.** This includes all nine HTTP authorization tests and the related lifecycle, pipeline, candidate, and admin application tests.

Broad safe H2 command (the six direct-PostgreSQL test classes excluded):

```powershell
& .\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' '-Dtest=*,!PostgresModule19BulkActionIntegrationTest,!PostgresModule20SlaIntegrationTest,!PostgresModule21DuplicateDetectionIntegrationTest,!PostgresModule21IntegrationTest,!WebhookRecoveryPostgresIntegrationTest,!WebhookDeliveryPostgresIntegrationTest' test
```

**4,614 tests, 0 failures, 0 errors, 1 skipped; 546 Surefire XML reports; Maven exit 0.** No PostgreSQL migration, connection, or behavior is established by these H2 results. No external database was contacted.

`git diff --check` was also run. It reported whitespace/EOF findings across the already-dirty worktree, including unrelated files; those were not mass-edited. No destructive Git operation, commit, deployment, or migration was performed.

## Remaining concerns and limits

- This closes the confirmed null-company application ownership bypass on the inspected recruiter application, interview, and pipeline paths, with H2 integration evidence. It is not an exhaustive authorization certification of every recruiter endpoint or every route/object pair; broader review remains EA-04.
- Existing legacy manual applications with no persisted ownership remain inaccessible to recruiters until a trusted ownership workflow is established. Their free-text company labels are not migrated or treated as proof.
- The broad H2 suite does not prove PostgreSQL behavior. The application ledger migration/concurrency, backup/restore, and migration ownership gates remain open.
- The worktree already contained extensive user changes and cannot establish a clean attributable release baseline.
- Module 06 implementation was not started. **Module 06 remains NO-GO** under the existing readiness policy.
