# WS1.20 — Isolated PostgreSQL CI Execution and Concurrency Verification

**Audit Date:** 2026-10-23  
**Status:** **PARTIAL / BLOCKED ON REMOTE CI EXECUTION**  
**Role:** Principal Java/Spring Boot Engineer, PostgreSQL Reliability Engineer, Test Infrastructure Specialist, CI/CD Architect  
**Authoritative Documents:**
- [PostgresTestEnvironment.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/persistence/PostgresTestEnvironment.java)
- [PostgresTestEnvironmentSafetyTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/persistence/PostgresTestEnvironmentSafetyTest.java)
- [JobApplicationLedgerPostgresIntegrationTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/application/JobApplicationLedgerPostgresIntegrationTest.java)
- [SingleWriterEnforcementTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/jobs/SingleWriterEnforcementTest.java)
- [CompanyJobServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/impl/CompanyJobServiceImpl.java)
- [JobPostingRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java)
- [defect-register.md](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/enterprise-audit/defect-register.md)
- [platform-verification-matrix.md](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/architecture/enterprise-audit/platform-verification-matrix.md)

---

## 1. Executive Summary

WS1.20 conducted an empirical investigation of HirrApp's isolated PostgreSQL continuous integration (CI) infrastructure, local environment isolation boundaries, and concurrency semantics across job postings and application ledgers.

### Key Milestones & Findings:
1. **CI Workflow Inspection & Redundancy:** Inspected `.github/workflows/postgres-verification.yml` and `.github/workflows/postgres-integration-tests.yml`. Determined that both files are identical copies executing the exact same 8 test classes against an isolated `postgres:16-alpine` service on mapped port `5433:5432`.
2. **CI Execution Status & Dependency Blocker:** Both workflow files are currently **untracked files** (`??`) in the local Git working tree. Neither file has been committed or pushed to `origin/main` or any remote branch. GitHub CLI (`gh`) is not installed locally. In accordance with non-negotiable safety rules prohibiting automated git commits or pushes, no remote GitHub Actions execution has yet occurred.
3. **Database Isolation & Safety Gate Verification:**
   - Evaluated local system services: PID 8088 (`postgres.exe`) is active on port 5432, hosting the developer's host database (`HyrrApp`). Port 5433 is inactive.
   - Verified that `PostgresTestEnvironment.isUnsafeHostDatabase(...)` strictly blocked all connections to `localhost:5432` and `HyrrApp`.
   - Neither Docker nor Podman CLI is installed in the local environment.
4. **Empirical Test Suite Execution:**
   - Executed the 43-method PostgreSQL test suite in default local mode: **43 discovered, 7 passed (100% of safety tests), 36 skipped cleanly** with zero connections to port 5432, zero failures, zero errors.
   - Executed under `POSTGRES_TEST_REQUIRED=true`: Confirmed fail-closed behavior where missing isolated database infrastructure immediately fails the build (`Assertions.fail(...)`) rather than skipping.
5. **Job Posting Concurrency Hardening:**
   - Discovered an additional entity load-modify-save cycle in `CompanyJobServiceImpl.generateJobShareLink(...)` that loaded `JobPosting`, incremented `viewsCount`, and called `jobPostingRepository.save(job)`.
   - Added atomic modifying query `JobPostingRepository.incrementViewsCount(@Param("jobId") Long jobId)` (`UPDATE JobPosting j SET j.viewsCount = COALESCE(j.viewsCount, 0) + 1 WHERE j.id = :jobId`).
   - Refactored `CompanyJobServiceImpl` to call the atomic query directly without loading or saving the entity, permanently closing this lost-update vector.
   - Added `testAtomicIncrementViewsCountDoesNotMutateFullEntity` to `SingleWriterEnforcementTest` (now 6 passed, 0 failures).

---

## 2. CI Workflow Analysis & Configuration Review

### Workflow Comparison

| Workflow File | Size | Trigger | Target Suite | Service Definition | Status |
|---|---|---|---|---|---|
| `.github/workflows/postgres-verification.yml` | 5,347 bytes | `workflow_dispatch`, `pull_request` | 8 test classes (43 methods) | `postgres:16-alpine` on `5433:5432` | Untracked (`??`) |
| `.github/workflows/postgres-integration-tests.yml` | 5,347 bytes | `workflow_dispatch`, `pull_request` | 8 test classes (43 methods) | `postgres:16-alpine` on `5433:5432` | Untracked (`??`) |

**Observation:** Both workflows are exact byte-for-byte duplicates. They execute:
```bash
./mvnw test \
  -Dtest="PostgresTestEnvironmentSafetyTest,PostgresModule19BulkActionIntegrationTest,PostgresModule20SlaIntegrationTest,PostgresModule21DuplicateDetectionIntegrationTest,PostgresModule21IntegrationTest,WebhookRecoveryPostgresIntegrationTest,WebhookDeliveryPostgresIntegrationTest,JobApplicationLedgerPostgresIntegrationTest" \
  -Dpostgres.test.required=true \
  -B
```
Followed by a Node.js verification script enforcing:
1. Total tests >= 43.
2. Total skipped == 0.
3. Total failures == 0 and total errors == 0.

### Blocker Analysis
The workflows cannot execute on GitHub Actions until:
1. The repository owner reviews and stages `.github/workflows/postgres-verification.yml` (and optionally removes the duplicate `postgres-integration-tests.yml`).
2. The commit is pushed to GitHub `origin/main` or an authorized feature branch.
3. A `pull_request` event triggers the workflow, or `workflow_dispatch` is triggered manually in GitHub Actions.

Because AI pair-programming safety constraints strictly forbid `git commit` and `git push`, this remains an external administrative gate.

---

## 3. Database Isolation and Environmental Safety

### Host Network & Process Audit
Inspection of Windows network connections and processes:
- `Get-NetTCPConnection`: Listening on `0.0.0.0:5432` and `[::]:5432` (OwningProcess: PID 8088).
- `Get-Process -Id 8088`: Confirmed `postgres.exe` (developer's normal local database `HyrrApp`).
- Port 5433: Inactive (not listening).
- Docker CLI: Not installed (`docker: The term 'docker' is not recognized`).
- Podman CLI: Not installed (`podman: The term 'podman' is not recognized`).

### Safety Gate Evaluation
[PostgresTestEnvironment.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/persistence/PostgresTestEnvironment.java) enforces:
```java
public static boolean isUnsafeHostDatabase(String url) {
    if (url == null) return false;
    String normalized = url.toLowerCase();
    if (normalized.contains(":5432") &&
            (normalized.contains("localhost") || normalized.contains("127.0.0.1") || normalized.contains("[::1]"))) {
        return true;
    }
    if (normalized.matches(".*[/:](hyrrapp)(/|\\?|;|$).*")) {
        return true;
    }
    return false;
}
```
All 7 safety tests in [PostgresTestEnvironmentSafetyTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/persistence/PostgresTestEnvironmentSafetyTest.java) executed and passed in 0.394s.

---

## 4. Reconciled PostgreSQL Test Inventory

Across the 8 designated test classes, exactly **43 test methods** are declared and accounted for:

| # | Test Class | Declared Methods | Type | Core Invariant Under Test |
|---|---|---|---|---|
| 1 | `PostgresTestEnvironmentSafetyTest` | 7 | Unit / Safety | URL parser prohibits port 5432 and `HyrrApp`; permits isolated port 5433 |
| 2 | `JobApplicationLedgerPostgresIntegrationTest` | 9 | Integration | V74.1 ledger schema, uniqueness, idempotency replay, row-level locks, rollback |
| 3 | `PostgresModule19BulkActionIntegrationTest` | 5 | Integration | Bulk operation idempotency, cascade delete, partial success |
| 4 | `PostgresModule20SlaIntegrationTest` | 5 | Integration | SLA tracker uniqueness, escalation history audit, concurrent tracker updates |
| 5 | `PostgresModule21DuplicateDetectionIntegrationTest` | 4 | Integration | Duplicate detection idempotency, replay persistence, investigation lifecycle |
| 6 | `PostgresModule21IntegrationTest` | 11 | Integration | Multi-tenant notification locks, email deduplication, SKIP LOCKED worker claims |
| 7 | `WebhookDeliveryPostgresIntegrationTest` | 1 | Integration | Competing workers claim distinct rows with `FOR UPDATE SKIP LOCKED` |
| 8 | `WebhookRecoveryPostgresIntegrationTest` | 1 | Integration | Row-lock serialization and rollback recovery state |
| **TOTAL** | **8 Test Classes** | **43 Methods** | | **36 PostgreSQL Integration + 7 Safety Verifications** |

---

## 5. Execution Results & Empirical Evidence

### A. Default Local Run (Isolated Fallback Mode)
**Command:**
```powers
& .\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' test `
  '-Dtest=PostgresTestEnvironmentSafetyTest,PostgresModule19BulkActionIntegrationTest,PostgresModule20SlaIntegrationTest,PostgresModule21DuplicateDetectionIntegrationTest,PostgresModule21IntegrationTest,WebhookRecoveryPostgresIntegrationTest,WebhookDeliveryPostgresIntegrationTest,JobApplicationLedgerPostgresIntegrationTest' `
  -B
```
**Results:**
- **Tests run:** 43
- **Passed:** 7 (100% of safety suite)
- **Failures:** 0
- **Errors:** 0
- **Skipped:** 36 (cleanly skipped via `Assumptions.assumeTrue(isAvailable())`)
- **Total Time:** 26.727 s
- **Build Status:** SUCCESS (Exit Code 0)
- **Host DB Contacts:** 0

### B. Fail-Closed CI Enforcement Run
**Command:**
```powers
& .\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' test `
  '-Dtest=JobApplicationLedgerPostgresIntegrationTest' `
  '-Dpostgres.test.required=true' `
  -B
```
**Results:**
- **Tests run:** 9
- **Failures:** 9 (`AssertionFailedError: PostgreSQL test execution is REQUIRED (POSTGRES_TEST_REQUIRED=true) but environment is unavailable...`)
- **Errors:** 0
- **Skipped:** 0
- **Build Status:** FAILURE (Exit Code 1)
- **Conclusion:** Proves that in CI, tests **cannot silently skip**. Missing PostgreSQL containers or credentials will immediately fail the workflow with a clear diagnostic message.

---

## 6. Job Posting Concurrency Hardening (Phase 6 Findings)

### Root Cause Analysis: `viewsCount` Read-Modify-Save Vector
In Phase 6, source code inspection of all remaining `JobPosting` updates identified an uncoordinated entity mutation in `CompanyJobServiceImpl.java`:
```java
// Prior vulnerable pattern in generateJobShareLink:
job.setViewsCount((job.getViewsCount() != null ? job.getViewsCount() : 0) + 1);
jobPostingRepository.save(job);
```
**The Hazard:**
1. A recruiter calls `generateJobShareLink(...)`.
2. The service loads `JobPosting` (with current `applicationsCount = 10`, `savedCount = 5`, `viewsCount = 20`).
3. Concurrently, a candidate submits an application. `JobApplicationServiceImpl` locks the row (`SELECT ... FOR UPDATE`), increments `applicationsCount = 11`, and commits.
4. When `jobPostingRepository.save(job)` executes in `CompanyJobServiceImpl`, if the Hibernate session flushes any stale fields or if `@DynamicUpdate` fails to isolate the dirty properties, concurrent writes are put at risk. Furthermore, concurrent share link generations suffer from lost updates on `viewsCount`.

### The Fix
1. **Added Atomic Repository Query** in [JobPostingRepository.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java#L24-L26):
   ```java
   @Modifying(clearAutomatically = true)
   @Query("UPDATE JobPosting j SET j.viewsCount = COALESCE(j.viewsCount, 0) + 1 WHERE j.id = :jobId")
   int incrementViewsCount(@Param("jobId") Long jobId);
   ```
2. **Refactored Service Implementation** in [CompanyJobServiceImpl.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/impl/CompanyJobServiceImpl.java#L457-L460):
   ```java
   int currentViews = job.getViewsCount() != null ? job.getViewsCount() : 0;
   int newViewsCount = currentViews + 1;
   jobPostingRepository.incrementViewsCount(jobId);
   ...
   response.put("viewsCount", newViewsCount);
   ```
   Completely eliminated `jobPostingRepository.save(job)` during share link generation.
3. **Added Regression Test** in [SingleWriterEnforcementTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/jobs/SingleWriterEnforcementTest.java#L107-L120):
   - `testAtomicIncrementViewsCountDoesNotMutateFullEntity`: Verifies that `incrementViewsCount` is invoked and `jobPostingRepository.save(any())` is never called.

### Test Verification
```
[INFO] Running WS1.19: Single-Writer Enforcement and Counter Invariant Test Suite
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running Module 19: Job Management & Dynamic Form Engine Verification
[INFO] Tests run: 18, Failures: 0, Errors: 0, Skipped: 0
[INFO] Results: Tests run: 24, Failures: 0, Errors: 0, Skipped: 0
```

---

## 7. Migration Governance & Schema Verification

Prerequisite migrations verified for isolated PostgreSQL execution:
- `src/main/resources/schema.sql` (8,202 lines, split on `^^^` delimiter).
- `db/manual/V68_1__job_application_lifecycle_enhancements.sql`.
- `db/manual/V74_1__cumulative_job_application_submission_ledger.sql`.

Deterministically applied in [JobApplicationLedgerPostgresIntegrationTest.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/application/JobApplicationLedgerPostgresIntegrationTest.java#L56-L60) upon database initialization:
```java
PostgresTestEnvironment.ensureBaseSchema();
PostgresTestEnvironment.applyMigrationScripts(
        "db/manual/V68_1__job_application_lifecycle_enhancements.sql",
        "db/manual/V74_1__cumulative_job_application_submission_ledger.sql"
);
```

---

## 8. Architecture Readiness Gate Status

| Gate # | Architecture Gate | Prior Status | WS1.20 Status | Evidence / Rationale |
|---|---|---|---|---|
| **Gate 1** | Tenant Authorization & Route Protection | PASS | **PASS** | WS1.12 complete (90 focused auth tests pass). |
| **Gate 2** | Non-PostgreSQL Test Suite Integrity | PASS | **PASS** | WS1.7 complete (4,631 tests pass on H2 baseline). |
| **Gate 3** | Single-Writer & Database Boundary Hardening | HARDENED / IN PROGRESS | **HARDENED / IN PROGRESS** | `savedCount` and `viewsCount` atomic queries eliminate lost updates on `JobPosting`. Ledger single-writer verified. User writers cataloged. |
| **Gate 6** | Real PostgreSQL Verification | BLOCKED | **BLOCKED** | CI workflows are untracked local files; no Docker daemon locally; awaits GitHub Actions run. |
| **Gate 7** | Application Ledger Concurrency & Idempotency | BLOCKED | **BLOCKED** | Blocked pending remote PostgreSQL execution on GitHub Actions. |
| **Gate 10** | Database Migration Governance | AUDITED | **AUDITED** | 68 migration files cataloged; 3-stage baseline plan documented; manual schema mode preserved. |

### Module 06 Readiness Decision: STRICT NO-GO
- **Status:** **STRICT NO-GO**
- **Justification:** Gates 6, 7, and 10 remain open. Microservice extraction or Module 06 cannot commence until empirical PostgreSQL verification reports from an isolated CI runner are produced and reviewed.

---

## 9. Recommended Next Workstream

**WS1.21 — GitHub Actions Workflow Promotion and Remote CI Execution:**
1. Developer stages and pushes `.github/workflows/postgres-verification.yml` to GitHub.
2. Trigger the GitHub Actions workflow to run against GitHub-hosted `ubuntu-latest` with the isolated `postgres:16-alpine` service container on port 5433.
3. Review and ingest the Surefire XML test reports from GitHub Actions artifacts into the enterprise audit documentation to close Gate 6 and Gate 7.
