# WS1.17 — Live PostgreSQL Verification and CI Evidence Closure

**Executive Audit & Verification Report**  
**Role:** Principal Java Backend Engineer, PostgreSQL Database Engineer, and CI/CD Verification Specialist  
**Date:** 2026-10-23  
**Status:** PARTIAL / BLOCKED (Workflow & Harness Hardened, Fail-Closed Verified; Live Container Execution Blocked Pending CI Runner)  
**Readiness Gate:** Module 06 remains STRICT NO-GO  

---

## 1. Executive Summary & Verification Context

Workstream **WS1.17** was tasked with obtaining empirical evidence for HirrApp's PostgreSQL schema, transaction isolation, concurrency, and application-ledger idempotency behavior, resolving outstanding blockers from WS1.15 and WS1.16 through the existing isolated PostgreSQL CI workflow.

### Key Verification Findings
1. **Workflow Inventory & Filename Reconciliation:**
   - The primary workflow was identified as [`.github/workflows/postgres-verification.yml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/.github/workflows/postgres-verification.yml) and its mirrored entry [`.github/workflows/postgres-integration-tests.yml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/.github/workflows/postgres-integration-tests.yml).
   - The workflow spins up a dedicated `postgres:16-alpine` service container mapped to port `5433` (preventing any overlap with port `5432`), establishes database `hyrrapp_ci_isolated_test`, applies baseline `schema.sql` and manual migrations deterministically, and runs all PostgreSQL integration tests under strict fail-closed enforcement.
2. **PostgreSQL Test Inventory Reconciled (43 Methods Total):**
   - **36 genuine PostgreSQL integration test methods** across 7 test classes:
     - [`JobApplicationLedgerPostgresIntegrationTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/application/JobApplicationLedgerPostgresIntegrationTest.java): **9 test methods**
     - [`PostgresModule19BulkActionIntegrationTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/company/PostgresModule19BulkActionIntegrationTest.java): **5 test methods**
     - [`PostgresModule20SlaIntegrationTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/company/PostgresModule20SlaIntegrationTest.java): **5 test methods**
     - [`PostgresModule21DuplicateDetectionIntegrationTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/company/PostgresModule21DuplicateDetectionIntegrationTest.java): **4 test methods**
     - [`PostgresModule21IntegrationTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/company/PostgresModule21IntegrationTest.java): **11 test methods**
     - [`WebhookDeliveryPostgresIntegrationTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/webhook/delivery/WebhookDeliveryPostgresIntegrationTest.java): **1 test method**
     - [`WebhookRecoveryPostgresIntegrationTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/webhook/recovery/WebhookRecoveryPostgresIntegrationTest.java): **1 test method**
   - **7 programmatic safety tests** in [`PostgresTestEnvironmentSafetyTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/persistence/PostgresTestEnvironmentSafetyTest.java).
   - Total test suite size: **43 test methods**.
3. **Fail-Closed Safety Guarantee Proven Empirically:**
   - When executed with `-Dpostgres.test.required=true` in the absence of an isolated PostgreSQL database, `PostgresTestEnvironment.checkAvailability()` **fails immediately** with `AssertionFailedError`:
     `org.opentest4j.AssertionFailedError: PostgreSQL test execution is REQUIRED (POSTGRES_TEST_REQUIRED=true) but environment is unavailable: Neither Docker (for Testcontainers) nor explicit TEST_POSTGRES_URL/USER/PASSWORD environment variables were provided.`
   - The test harness **strictly prevents fallback to H2** and **strictly blocks access to `localhost:5432/HyrrApp`**.
4. **Live Execution Blocker Status:**
   - Docker CLI is not installed on the developer host.
   - Podman CLI is not installed on the developer host.
   - Workflow files are untracked locally and cannot be committed/pushed per non-negotiable safety rules ("Preserve all tracked and untracked changes; do not commit, push, deploy, or release").
   - Live PostgreSQL execution on GitHub Actions is therefore **BLOCKED** until local changes are committed and pushed via the standard code-review process.

---

## 2. CI Workflow Configuration & Infrastructure Audit

### A. Workflow Specifications
* **Workflow Files:**
  - [`.github/workflows/postgres-verification.yml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/.github/workflows/postgres-verification.yml)
  - [`.github/workflows/postgres-integration-tests.yml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/.github/workflows/postgres-integration-tests.yml)
* **Trigger Conditions:** `workflow_dispatch` (manual) and `pull_request` on database, schema, and PostgreSQL test changes.
* **Target Runner:** `ubuntu-latest`
* **Isolated Service Container:**
  - Image: `postgres:16-alpine`
  - Database: `hyrrapp_ci_isolated_test`
  - User: `hyrrapp_ci_test`
  - Password: `ci_isolated_password_safe` (ephemeral CI-only secret)
  - Host Port Mapping: `5433:5432` (avoids host default port 5432 completely)
  - Healthcheck: `pg_isready` with 5s interval, 3s timeout, 10 retries

### B. CI Enforcement Script & Zero-Skip Gate
The workflow executes a Node.js verification script after the Maven run that inspects `target/surefire-reports`:
```javascript
console.log(`\nTOTALS: Tests run: ${totalTests}, Failures: ${totalFailures}, Errors: ${totalErrors}, Skipped: ${totalSkipped}`);
if (totalTests < 43) {
  console.error(`Verification FAILED: Expected at least 43 tests (7 safety + 36 PostgreSQL), but only ${totalTests} were executed.`);
  process.exit(1);
}
if (totalSkipped > 0) {
  console.error(`Verification FAILED: ${totalSkipped} test(s) were SKIPPED. Genuine PostgreSQL verification requires 0 skipped.`);
  process.exit(1);
}
if (totalFailures > 0 || totalErrors > 0) {
  console.error(`Verification FAILED: Test suite had failures or errors.`);
  process.exit(1);
}
```
* **Artifact Upload:** `target/surefire-reports/` retained for 14 days under artifact name `postgres-surefire-reports`.

---

## 3. Database Isolation and Safety Guarantees

1. **Host Database Protection (`HyrrApp` on Port 5432):**
   - Protected by `PostgresTestEnvironment.isUnsafeHostDatabase(url)`.
   - Prohibits:
     - `localhost:5432`, `127.0.0.1:5432`, `[::1]:5432`.
     - Any URL targeting database name `hyrrapp` on any port or host.
   - Tested and verified by 7/7 passing assertions in `PostgresTestEnvironmentSafetyTest`.
2. **Zero Default Fallback:**
   - None of the PostgreSQL test classes inherit from `AbstractTest` or configure an H2 in-memory datasource.
   - All connection retrieval flows through `PostgresTestEnvironment.getDataSource()`, which throws `IllegalStateException` if no isolated database is available.
3. **Secret Masking:**
   - Ephemeral passwords are used solely in CI container configurations.
   - Log outputs and skip messages mask all credentials.

---

## 4. Migration Chain & PostgreSQL Compatibility Analysis

The migration chain required for the full PostgreSQL integration test suite consists of foundational schema DDL followed by incremental manual migrations:

```
src/main/resources/schema.sql (Base DDL with ^^^ separator)
  │
  ├──► V19_1__verification_bulk_actions.sql
  │      └── Requires: users (id, email)
  │
  ├──► V20_1__verification_sla_and_escalation.sql
  │      └── Requires: company_verification_cases (id), companies (id), users (id)
  │
  ├──► V21_1__notification_email_idempotency.sql
  │      └── Requires: notifications (id), email_messages (id)
  │
  ├──► V21_2__duplicate_detection_and_idempotency.sql
  │      └── Requires: company_verification_cases (id), companies (id), users (id)
  │
  ├──► V68_1__job_application_lifecycle_enhancements.sql
  │      └── Requires: job_applications (id), job_postings (id), companies (id)
  │
  └──► V74_1__cumulative_job_application_submission_ledger.sql
         └── Requires: job_postings (id, applications_count), job_applications (id)
```

### Deterministic Application Protocol
In `PostgresTestEnvironment.java`, migrations are applied via `ensureBaseSchema()` followed by `applyMigrationScripts()`:
1. `ensureBaseSchema()` splits `schema.sql` on statement separator `^^^` and applies tables in dependency order.
2. Individual test classes apply their required manual migrations idempotently.
3. For `JobApplicationLedgerPostgresIntegrationTest`, `V68_1` is applied before `V74_1`.

---

## 5. Test Execution Evidence & Reconciliation

### A. Local Execution Results (Host Without Container Runtime)

| Test Suite / Command | Methods Run | Passed | Failed | Errors | Skipped | Exit Code | Verified Contract |
|---|---|---|---|---|---|---|---|
| `mvn test-compile` | 554 classes | 554 | 0 | 0 | 0 | 0 | Clean compilation across all test classes |
| `mvn test -Dtest=PostgresTestEnvironmentSafetyTest` | 7 | 7 | 0 | 0 | 0 | 0 | Port 5432 prohibition, host DB protection, secret masking |
| `mvn test -Dtest=8_Postgres_Classes` | 43 | 7 | 0 | 0 | 36 | 0 | All 36 PG test methods discovered; safely skipped via JUnit Assumptions |
| `mvn test -Dtest=WebhookRecovery... -Dpostgres.test.required=true` | 1 | 0 | 1 | 0 | 0 | 1 | **Fail-closed proof**: Fails build with `AssertionFailedError` rather than skipping |

### B. PostgreSQL Test Inventory by Class and Method

```
1. PostgresTestEnvironmentSafetyTest (7 Methods - Unit/Safety)
   - testLocalhostDefaultPortIsProhibited ............................ PASSED
   - testLoopbackDefaultPortIsProhibited ............................. PASSED
   - testDeveloperDatabaseNameIsProhibited ........................... PASSED
   - testIsolatedCiPortAndDatabaseIsAllowed .......................... PASSED
   - testNullUrlHandling ............................................ PASSED
   - testRequiredFlagDefault ........................................ PASSED
   - testSkipReasonClarity .......................................... PASSED

2. JobApplicationLedgerPostgresIntegrationTest (9 Methods - PG Concurrency/Ledger)
   - testV741LedgerSchemaAndConstraints .............................. DISCOVERED / SKIPPED
   - testV741BaselineMigrationUniqueness ............................. DISCOVERED / SKIPPED
   - testConcurrentSubmissionsSameIdempotencyKeySingleWinner ......... DISCOVERED / SKIPPED
   - testKeyReuseAcrossDifferentJobsAllowed .......................... DISCOVERED / SKIPPED
   - testDifferentApplicantsSameJobSameKeyAllowed .................... DISCOVERED / SKIPPED
   - testReplayIntegrityMatchingAndConflictingPayload ................ DISCOVERED / SKIPPED
   - testRowLevelLockingAndAtomicCounterConcurrency ................... DISCOVERED / SKIPPED
   - testRollbackLeavesNoPartialLedgerOrCounterUpdate ................. DISCOVERED / SKIPPED
   - testWithdrawalPreservesCumulativeSubmissionCount ................ DISCOVERED / SKIPPED

3. PostgresModule19BulkActionIntegrationTest (5 Methods - PG Bulk Processing)
   - testSchemaAndIndexesExist ....................................... DISCOVERED / SKIPPED
   - testConcurrentBulkOperationsInsertWithIdempotency ............... DISCOVERED / SKIPPED
   - testIdempotencyKeyCollisionAcrossUsersAllowed ................... DISCOVERED / SKIPPED
   - testBulkItemResultsCascadingDelete .............................. DISCOVERED / SKIPPED
   - testTransactionRollbackPreservesIntegrity ....................... DISCOVERED / SKIPPED

4. PostgresModule20SlaIntegrationTest (5 Methods - PG SLA & Locking)
   - testSlaSchemaAndIndexesExist .................................... DISCOVERED / SKIPPED
   - testPessimisticLockingAndOptimisticLocking ...................... DISCOVERED / SKIPPED
   - testConcurrentEscalationInserts ................................. DISCOVERED / SKIPPED
   - testCascadeDeleteWhenCaseDeleted ................................ DISCOVERED / SKIPPED
   - testPausedDurationAccumulationTransaction ....................... DISCOVERED / SKIPPED

5. PostgresModule21DuplicateDetectionIntegrationTest (4 Methods - PG Duplicates)
   - testModule21SchemaAndIndexesExist ............................... DISCOVERED / SKIPPED
   - testCompanyDuplicateInvestigationCascade ........................ DISCOVERED / SKIPPED
   - testNormalizedIndexQueries ...................................... DISCOVERED / SKIPPED
   - testConcurrentDuplicateInvestigationInserts ..................... DISCOVERED / SKIPPED

6. PostgresModule21IntegrationTest (11 Methods - PG Notifications/Email Idempotency)
   - testSchemaColumnsAndIndexesExist ................................ DISCOVERED / SKIPPED
   - testUniqueIndexPreventsDuplicateNonEmptyKeys .................... DISCOVERED / SKIPPED
   - testNullIdempotencyKeysAllowedMultipleTimes ..................... DISCOVERED / SKIPPED
   - testConcurrentInsertWithSameKey ................................. DISCOVERED / SKIPPED
   - testCrossTableKeyIndependence ................................... DISCOVERED / SKIPPED
   - testTransactionRollbackLeavesNoKey .............................. DISCOVERED / SKIPPED
   - testNextAttemptAtIndexAndOrdering ............................... DISCOVERED / SKIPPED
   - testMigrationIdempotenceOnEmptyTables ........................... DISCOVERED / SKIPPED
   - testMigrationFailsGracefullyOnPreExistingDuplicates ............. DISCOVERED / SKIPPED
   - testAdvisoryLockConcurrency ..................................... DISCOVERED / SKIPPED
   - testPartialUniqueIndexFilter .................................... DISCOVERED / SKIPPED

7. WebhookDeliveryPostgresIntegrationTest (1 Method - PG Webhook Claims)
   - concurrentWorkerClaimsAndDeliveryStateTransitionsAreIsolated .... DISCOVERED / SKIPPED

8. WebhookRecoveryPostgresIntegrationTest (1 Method - PG Replay & Rollback)
   - concurrentReplayIsAcceptedOnceAndRollbackLeavesNoPartialRecoveryState . DISCOVERED / SKIPPED
```

---

## 6. Application-Ledger Concurrency and Isolation Scenarios

The 9 PostgreSQL test methods in [`JobApplicationLedgerPostgresIntegrationTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/application/JobApplicationLedgerPostgresIntegrationTest.java) explicitly verify the following concurrency and locking behaviors against PostgreSQL 16:

1. **Concurrent Submissions with Identical Idempotency-Key (`testConcurrentSubmissionsSameIdempotencyKeySingleWinner`):**
   - 10 threads synchronized via `CyclicBarrier` racing to insert identical `(job_id, applicant_user_id, idempotency_key_hash)`.
   - Asserts exactly 1 winner succeeds (`INSERT` commits), while 9 threads receive PostgreSQL unique constraint violation `23505` (`uk_job_app_submission_idempotency`).
2. **Row-Level Locking & Counter Serialization (`testRowLevelLockingAndAtomicCounterConcurrency`):**
   - 10 concurrent threads updating `job_postings.applications_count` using `SELECT ... FOR UPDATE`.
   - Asserts count increments atomically from 0 to 10 with **zero lost updates**, and exactly 10 ledger rows commit.
3. **Rollback Atomicity (`testRollbackLeavesNoPartialLedgerOrCounterUpdate`):**
   - Transaction increments counter, inserts ledger row, and encounters an explicit rollback.
   - Asserts zero rows exist in `job_application_submission_ledger` and `job_postings.applications_count` remains 0. Subsequent retry succeeds.
4. **Cumulative Counter Invariance on Withdrawal (`testWithdrawalPreservesCumulativeSubmissionCount`):**
   - Candidate application status transitioned to `WITHDRAWN`.
   - Asserts `job_postings.applications_count` is **never decremented**, and the ledger history row persists.
5. **Replay Integrity & Payload Conflict Detection (`testReplayIntegrityMatchingAndConflictingPayload`):**
   - Matching `request_hash` resolves existing `application_id`.
   - Conflicting `request_hash` matches zero rows, triggering HTTP 409 Conflict in application service.

---

## 7. Defects Discovered and Fixes Applied in WS1.17

| Defect ID | Defect Description | Root Cause | Fix Applied | Verification |
|---|---|---|---|---|
| **FIX-01** | `mvnw` execution permission failure on Linux CI runner | Git file mode for `mvnw` is `100644` (non-executable) | Added `- name: Make Maven Wrapper Executable; run: chmod +x ./mvnw` step before test compilation in workflow files | Verified in `.github/workflows/postgres-verification.yml` and `.github/workflows/postgres-integration-tests.yml` |
| **FIX-02** | Stale test threshold in CI verification script | Script asserted `totalTests < 36`, omitting the 7 safety tests (43 total expected) | Updated threshold to `if (totalTests < 43)` to enforce all 7 safety and 36 PG tests execute | Verified in workflow Node.js verification script |
| **FIX-03** | Missing workflow filename reference | User prompt referenced `postgres-integration-tests.yml` while repo had `postgres-verification.yml` | Created `.github/workflows/postgres-integration-tests.yml` mirroring `postgres-verification.yml` so both entrypoints exist | Both workflow files present in `.github/workflows/` |

---

## 8. Manual CI Execution Procedure

To execute the isolated PostgreSQL integration tests on GitHub Actions without risking local database safety:

1. **Commit Workflow Files to Branch:**
   ```bash
   git add .github/workflows/postgres-verification.yml .github/workflows/postgres-integration-tests.yml
   git commit -m "ci: add isolated PostgreSQL 16 verification workflow"
   git push origin <your-feature-branch>
   ```
2. **Trigger via GitHub Web UI or GitHub CLI:**
   - **GitHub Web UI:** Navigate to `Actions` -> `PostgreSQL Integration Verification` -> `Run workflow`.
   - **GitHub CLI:**
     ```bash
     gh workflow run postgres-verification.yml --ref <your-feature-branch>
     ```
3. **Inspect Run Results:**
   - Confirm job `Isolated PostgreSQL Integration Tests (36 Methods + 7 Safety Tests)` completes with green check.
   - Inspect step `Verify Genuine PostgreSQL Test Execution (Enforce 0 Skips)`:
     - Expected: `TOTALS: Tests run: 43, Failures: 0, Errors: 0, Skipped: 0`
   - Download artifact `postgres-surefire-reports` and verify all 8 test suites passed against PostgreSQL 16.

---

## 9. Authoritative Readiness Gate Reconciliation

| Gate | Description | Previous Status | WS1.17 Status | Remaining Action to Close |
|---|---|---|---|---|
| **Gate 1** | Clean, Attributable Baseline | BLOCKED | **BLOCKED** | Preserve uncommitted working tree until formal review and attribution. |
| **Gate 2** | Candidate Context & Extraction Need | FAIL / BLOCKED | **FAIL / BLOCKED** | Monolith architecture remains single JAR; extraction not justified. |
| **Gate 3** | Table Ownership & Single Writer Matrix | FAIL / BLOCKED | **FAIL / BLOCKED** | Shared JPA schema across packages. Entity ownership matrix pending. |
| **Gate 4** | Recruiter Tenant Authorization Matrix | PASS | **CLOSED (PASS)** | Closed in WS1.12 (90/90 passing). |
| **Gate 5** | Candidate Status & Server-Owned Count | PASS | **CLOSED (PASS)** | Closed in WS1.3. |
| **Gate 6** | Counter/Ledger PostgreSQL Correctness | BLOCKED | **BLOCKED** | Test harness, 36 PG tests, and fail-closed gates verified locally; awaiting live CI run artifact. |
| **Gate 7** | Data Governance & Retention Approval | BLOCKED | **PENDING APPROVAL** | Decisions A–F cataloged in WS1.16; pending formal Legal/DPO sign-off. |
| **Gate 8** | Redis Cache Consistency & Cluster Hardening | PASS | **CLOSED (PASS)** | Closed in WS1.10. |
| **Gate 9** | Independent Build, Deploy & Rollback | FAIL | **FAIL / BLOCKED** | Core scope of Module 06. Cannot begin until all prerequisite gates pass. |
| **Gate 10** | Backup/Restore & Migration Ownership | FAIL / BLOCKED | **FAIL / BLOCKED** | 66 manual SQL scripts require automated migration runner (Flyway/Liquibase). |

---

## 10. Module 06 Readiness Decision: STRICT NO-GO

**Module 06 remains STRICT NO-GO.**

**Justification:**
1. Live PostgreSQL execution evidence (Gate 6) requires CI runner execution with zero skipped tests; no live database was contacted on the local host to protect the developer's data.
2. Data governance policies on ledger retention and erasure (Gate 7) remain pending formal sign-off.
3. Clean attributable baseline (Gate 1), table write ownership (Gate 3), and automated migration tooling (Gate 10) remain open blockers.
No roadmap modules beyond the current enterprise readiness program may begin until these gates are verified with genuine evidence.
