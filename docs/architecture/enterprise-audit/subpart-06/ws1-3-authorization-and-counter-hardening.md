# WS1.3 Authorization and Job Counter Hardening

**Date:** 2026-10-22  
**Scope:** Candidate application status authorization and client control of `job_postings.applications_count`. No microservices, schema, or deployment changes.

## Findings and changes

### Candidate status authorization

The authenticated `PATCH /api/applications/{id}/status` endpoint called `ApplicationPipelineServiceImpl.updateStatus`. The service loaded the application by both ID and principal user ID, but then applied a broad lifecycle transition map without checking the actor's role. The persisted role enum identifies candidates as `Role.USER`; targets such as `SCREENING`, `SHORTLISTED`, `OFFER`, and `HIRED` were therefore reachable by a candidate who owned the application.

`ApplicationPipelineServiceImpl.updateStatus` now permits only `Role.USER` requesting `WITHDRAWN` after the ownership lookup. Other actors and candidate requests for recruiter pipeline states receive Spring Security's established 403 authorization response. The ownership lookup remains first, preserving the existing 404 behavior for another user's application. The valid-state transition check still rejects withdrawal from terminal `REJECTED` or `WITHDRAWN` states. Candidate withdrawal remains available through `POST /api/applications/{id}/withdraw`.

Recruiter state changes remain on `RecruiterJobApplicationController` and `JobApplicationServiceImpl.updateStatusByRecruiter`, where the controller role gate and service company-access checks apply. Existing integration coverage verifies valid recruiter progression and denies a recruiter from another company. The service skips company membership enforcement for applications whose `companyId` is null; tenant meaning for such legacy records remains an open issue. The candidate `POST /{id}/reopen` operation remains unchanged; whether rejected applications should be reopenable is still a product policy question.

### Server controlled application count

`RecruiterController.createJob` accepted a persistence `JobPosting` as JSON and saved the caller's `applicationsCount` without initialization. Creation now always sets that field to zero. Its update method already copies an allowlist of editable fields into a persisted row and does not copy `applicationsCount`, so an update preserves the stored count.

Other request paths reviewed:

| Path | Request boundary | Count behavior |
|---|---|---|
| `POST /api/recruiter/jobs` | `JobPosting` entity | Server initializes to zero. |
| `PUT /api/recruiter/jobs/{id}` | `JobPosting` entity | Copies editable fields only; stored count is preserved. |
| Company job create/update | `CompanyJobDto` | Create builds an entity with zero; update explicitly maps editable fields and ignores the DTO count. |
| Super Admin job create | `CreateJobRequest` | Request has no count field; service initializes to zero. |
| Read/response DTOs | `JobPosting`, `CompanyJobDto`, public/admin response DTOs | Expose the count for reading; no corresponding ordinary write path was found. |

The only production increment found remains `JobApplicationServiceImpl.applyForJob`, which reads the entity count, increments in Java, and saves the job in the same transaction as the application. No decrement or reconciliation path was found. `JobPosting` has no observed `@Version`, atomic increment, or lock. Concurrent increments and full-row write races remain unresolved; no database constraint or migration was introduced. The intended meaning of the counter (total, active, or distinct candidates) also remains undecided.

## Regression coverage

- `ApplicationPipelineServiceTest`: candidate requests for `HIRED` and `SHORTLISTED` are denied; candidate withdrawal from active states succeeds; invalid terminal-state withdrawal is rejected.
- `ApplicationPipelineControllerIntegrationTest`: authenticated candidate cannot self-promote to `HIRED` or `SHORTLISTED`; candidate withdrawal succeeds; another user's application stays hidden; unauthenticated access returns 401; invalid candidate transition is denied.
- Existing `JobApplicationLifecycleIntegrationTest`: recruiter lifecycle progression remains valid and cross-company access is denied.
- `CompanyFeatureGatingIntegrationTest`: recruiter job creation ignores a supplied nonzero count; recruiter job update preserves the persisted count when the request supplies a different value.

## Verification

Focused command (temporary repository avoids the restricted default path):

```powershell
.\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' '-Dtest=ApplicationPipelineServiceTest,ApplicationPipelineControllerIntegrationTest,CompanyFeatureGatingIntegrationTest,JobApplicationLifecycleIntegrationTest' test
```

The final focused invocation also included `ValidationAndExceptionIntegrationTest` and `PersistenceIntegrityTest`:

```powershell
.\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' '-Dtest=ApplicationPipelineServiceTest,ApplicationPipelineControllerIntegrationTest,CompanyFeatureGatingIntegrationTest,JobApplicationLifecycleIntegrationTest,ValidationAndExceptionIntegrationTest,PersistenceIntegrityTest' test
```

**Result:** BUILD SUCCESS; 77 tests, 0 failures, 0 errors, 0 skipped. The test profile uses H2 and disables Redis. PostgreSQL schema behavior and concurrent writes were not exercised.

The prior test attempt could not create `C:\.m2\repository`. The wrapper script's earlier fallback used `$HOME/.m2`; in this Windows context `$HOME` can resolve at the drive root. The existing working-tree version of `mvnw.cmd` already contains an uncommitted correction that prefers `%USERPROFILE%\.m2`. The current test invocation explicitly used a temporary local repository and did not change global Maven settings or delete the existing cache. Reading the existing cache under the sandbox also failed when javac closed an archive; the successful run used the approved out-of-sandbox invocation.

The first broader run exposed two tests that expected candidate recruiter-state transitions. Their fixtures were changed to assert terminal-state rejection and candidate-authorized withdrawal persistence, respectively. The final broader command was:

```powershell
.\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' test
```

**Result:** BUILD SUCCESS; 4,622 tests, 0 failures, 0 errors, 3 skipped. This is the configured H2 profile with Redis disabled, not PostgreSQL/Redis or production verification.

## Compatibility and remaining decisions

- Response JSON and entity shape are unchanged. `applicationsCount` remains readable. Recruiter job-create clients that send a count now receive a created job with count zero; update clients cannot overwrite it.
- Candidate status requests other than `WITHDRAWN` now receive 403. This intentionally changes behavior for clients that used the candidate-owned route to perform recruiter lifecycle updates. The supported withdrawal route remains available. Recruiter workflow routes retain their existing role, tenant, and transition behavior.
- Decide whether a candidate may reopen a rejected application, and define handling for recruiter updates to legacy applications without `companyId`.
- Define counter semantics and then separately validate atomicity, reconciliation, historical data, and PostgreSQL migration requirements before changing its consistency model.
- Do not begin Module 06. The broader WS1 data-ownership, API-contract, tenant, and PostgreSQL gates remain outstanding.

## Safest next task

Define and verify `applications_count` semantics and a PostgreSQL-backed atomic update/reconciliation design on a disposable database, including duplicate/withdrawal history and legacy null-company records. Keep that work independent of service extraction.
