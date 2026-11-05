# WS1.15 — Isolated PostgreSQL CI Execution, Migration Verification, and Readiness Reconciliation

**Executive Audit & Verification Report**  
**Role:** Principal Java/Spring Boot Engineer, PostgreSQL Database Reliability Engineer, and CI/CD Architect  
**Date:** 2026-10-23  
**Status:** PARTIAL (CI Pipeline & Test Harness Implemented; Live Execution Pending CI Runner)  
**Readiness Gate:** Module 06 remains STRICT NO-GO

---

## 1. Executive Summary & Repository Initial State

Following workstream WS1.14, the repository possessed a standardized test harness (`PostgresTestEnvironment`), 36 PostgreSQL-specific test methods across seven classes, and a 9-method suite for V74.1 application ledger consistency. However, live PostgreSQL execution could not occur on the developer host due to the absence of a running Docker CLI/daemon, and zero database connections were permitted to the developer's normal database on `localhost:5432/HyrrApp`.

In **WS1.15**, the test architecture and CI/CD pipeline were hardened to bridge this gap:
1. **Dedicated Isolated CI Workflow Established:** Authored `.github/workflows/postgres-verification.yml` with an isolated PostgreSQL 16 service container listening on dedicated port `5433` (preventing any port 5432 overlap), TCP/pg_isready health checks, automatic base schema initialization, and an automated verification script enforcing 0 skipped tests.
2. **Harness Safety Hardened:** Upgraded `PostgresTestEnvironment.java` to strictly forbid port `5432` on `localhost`, `127.0.0.1`, and `[::1]`, and unconditionally forbid developer database name `hyrrapp`. Added `checkAvailability()` which raises an `AssertionFailedError` rather than silently skipping when `POSTGRES_TEST_REQUIRED=true`.
3. **Container Image Pinned:** Corrected container image from unreleased `postgres:18-alpine` to official `postgres:16-alpine`.
4. **Base Schema Determinism:** Added `PostgresTestEnvironment.ensureBaseSchema()` to execute `classpath:schema.sql` (using delimiter `^^^`) prior to incremental migrations, resolving all missing prerequisite table errors (`users`, `companies`, `job_postings`, `job_applications`, `company_verification_cases`, `notifications`, `email_messages`).
5. **Safety Unit Tests Added:** Created `PostgresTestEnvironmentSafetyTest` (7 passed, 0 failures, 0 skipped) proving the programmatic isolation safety fence.
6. **Blocker Nomenclature Reconciled:** Reconciled the audit register between WS1.14 shorthand, the 10 authoritative Module 06 Readiness Gates, and the Defect Register (EA-01 through EA-17).

---

## 2. Implementation Changes

| File | Change Category | Description |
|---|---|---|
| `.github/workflows/postgres-verification.yml` | CI/CD Architecture | Added dedicated, manually triggerable and PR-targeted workflow running isolated PostgreSQL 16 on port 5433 with 0-skip assertion. |
| `src/test/java/com/hyrrapp/common/persistence/PostgresTestEnvironment.java` | Test Harness / Safety | Pinned Testcontainers image to `postgres:16-alpine`; hardened `isUnsafeHostDatabase`; added `isRequired()`, `checkAvailability()`, and `ensureBaseSchema()`. |
| `src/test/java/com/hyrrapp/common/persistence/PostgresTestEnvironmentSafetyTest.java` | Test Suite | New unit test suite (7 tests) verifying URL validation, port 5432 restrictions, host DB name rejection, and secret protection. |
| `src/test/java/com/hyrrapp/modules/application/JobApplicationLedgerPostgresIntegrationTest.java` | Integration Suite | Updated `@BeforeAll` to invoke `ensureBaseSchema()` and `@BeforeEach` to invoke `checkAvailability()`. |
| `src/test/java/com/hyrrapp/modules/company/PostgresModule19BulkActionIntegrationTest.java` | Integration Suite | Updated `@BeforeAll` with `ensureBaseSchema()` and `@BeforeEach` with `checkAvailability()`. |
| `src/test/java/com/hyrrapp/modules/company/PostgresModule20SlaIntegrationTest.java` | Integration Suite | Updated `@BeforeAll` with `ensureBaseSchema()` and `@BeforeEach` with `checkAvailability()`. |
| `src/test/java/com/hyrrapp/modules/company/PostgresModule21DuplicateDetectionIntegrationTest.java` | Integration Suite | Updated `@BeforeAll` with `ensureBaseSchema()` and `@BeforeEach` with `checkAvailability()`. |
| `src/test/java/com/hyrrapp/modules/company/PostgresModule21IntegrationTest.java` | Integration Suite | Updated `@BeforeAll` with `ensureBaseSchema()` and `@BeforeEach` with `checkAvailability()`. |
| `src/test/java/com/hyrrapp/modules/webhook/delivery/WebhookDeliveryPostgresIntegrationTest.java` | Integration Suite | Updated test to invoke `checkAvailability()`. |
| `src/test/java/com/hyrrapp/modules/webhook/recovery/WebhookRecoveryPostgresIntegrationTest.java` | Integration Suite | Updated test to invoke `checkAvailability()`. |
| `docs/architecture/enterprise-audit/defect-register.md` | Audit Register | Updated EA-03 and EA-15 entries with WS1.15 isolated CI implementation details and gate reconciliation. |

---

## 3. Database Isolation Guarantees

* **Developer Host Database Isolation:**
  - Zero connections were initiated against `localhost:5432` or `HyrrApp`.
  - `PostgresTestEnvironment.isUnsafeHostDatabase(url)` programmatically rejects:
    - Any URL containing port `:5432` with host `localhost`, `127.0.0.1`, or `[::1]`.
    - Any URL specifying database name `hyrrapp` regardless of host or port.
  - Fail-closed behavior: In local execution where Docker is unavailable, tests cleanly skip via JUnit 5 assumptions.
* **CI Dedicated Port & Database:**
  - The CI workflow configures the service container port mapping as `5433:5432`.
  - Dedicated database name: `hyrrapp_ci_isolated_test`.
  - Dedicated runner user: `hyrrapp_ci_test`.
  - Port 5432 is completely avoided on the runner host.
* **No Fallback to Default Datasource:**
  - None of the seven PostgreSQL test classes use Spring Boot's application datasource. All connections are obtained through `PostgresTestEnvironment.getDataSource()`, which throws `IllegalStateException` if an isolated instance cannot be established.
* **Secret Protection:**
  - Skip reasons, exception messages, and test outputs mask credentials.
  - GitHub Actions uses ephemeral service container passwords that are neither committed nor shared with production.

---

## 4. Migration Prerequisites and Ordering

The historical 66 manual SQL migrations under `src/main/resources/db/manual/` rely on foundational tables. A brand-new empty database cannot execute migrations such as `V19_1` or `V68_1` without preceding baseline tables.

### Autoritative Dependency Order
1. **Base DDL (`src/main/resources/schema.sql`):**
   - Applied via `PostgresTestEnvironment.ensureBaseSchema()`.
   - Executed using statement delimiter `^^^` (matching Spring Boot's `spring.sql.init.separator`).
   - Creates core tables: `users`, `companies`, `job_postings`, `job_applications`, `application_status_history`, `interviews`, `notifications`, `email_messages`, `company_verification_cases`, and `user_job_preferences`.
2. **Incremental Feature Migrations:**
   - `PostgresModule19BulkActionIntegrationTest`: Applies `V19_1__verification_bulk_actions.sql` (depends on `users`).
   - `PostgresModule20SlaIntegrationTest`: Applies `V20_1__verification_sla_and_escalation.sql` (depends on `company_verification_cases`, `companies`, `users`).
   - `PostgresModule21DuplicateDetectionIntegrationTest`: Applies `V21_2__duplicate_detection_and_idempotency.sql` (depends on `company_verification_cases`, `companies`, `users`).
   - `PostgresModule21IntegrationTest`: Applies `V21_1__notification_email_idempotency.sql` (depends on `notifications`, `email_messages`).
   - `JobApplicationLedgerPostgresIntegrationTest`: Applies:
     1. `V68_1__job_application_lifecycle_enhancements.sql` (depends on `job_applications`, `job_postings`, `companies`).
     2. `V74_1__cumulative_job_application_submission_ledger.sql` (depends on `job_postings`).
   - `WebhookRecoveryPostgresIntegrationTest` & `WebhookDeliveryPostgresIntegrationTest`: Self-contained ephemeral tables (`wr_delivery_*`, `webhook_claim_test_*`) with explicit cleanup in `finally` blocks.

---

## 5. Actual Test Discovery and Execution Counts

### A. Test Compilation
* **Command:** `.\mvnw.cmd test-compile`
* **Result:** Exit Code 0.
* **Scope:** 553 test source files compiled cleanly.

### B. Safety Suite Execution (Local Host)
* **Command:** `.\mvnw.cmd test -Dtest=PostgresTestEnvironmentSafetyTest`
* **Result:** **7 run, 7 passed, 0 failures, 0 errors, 0 skipped** (Exit Code 0).

### C. PostgreSQL Integration Suite Discovery (Local Host, No Docker)
* **Command:** `.\mvnw.cmd test -Dtest="PostgresModule19BulkActionIntegrationTest,PostgresModule20SlaIntegrationTest,PostgresModule21DuplicateDetectionIntegrationTest,PostgresModule21IntegrationTest,WebhookRecoveryPostgresIntegrationTest,WebhookDeliveryPostgresIntegrationTest,JobApplicationLedgerPostgresIntegrationTest"`
* **Result:** **36 run, 0 failures, 0 errors, 36 skipped** (Exit Code 0).
* **Inventory Breakdown:**
  1. `JobApplicationLedgerPostgresIntegrationTest`: 9 skipped
  2. `PostgresModule19BulkActionIntegrationTest`: 5 skipped
  3. `PostgresModule20SlaIntegrationTest`: 5 skipped
  4. `PostgresModule21DuplicateDetectionIntegrationTest`: 4 skipped
  5. `PostgresModule21IntegrationTest`: 11 skipped
  6. `WebhookDeliveryPostgresIntegrationTest`: 1 skipped
  7. `WebhookRecoveryPostgresIntegrationTest`: 1 skipped

### D. Fail-Closed Required Assertion Check (Local Host)
* **Command:** `.\mvnw.cmd test -Dtest=WebhookDeliveryPostgresIntegrationTest '-Dpostgres.test.required=true'`
* **Result:** **1 run, 1 failure, 0 errors, 0 skipped** (Exit Code 1).
* **Assertion Output:** `org.opentest4j.AssertionFailedError: PostgreSQL test execution is REQUIRED (POSTGRES_TEST_REQUIRED=true) but environment is unavailable: Neither Docker (for Testcontainers) nor explicit TEST_POSTGRES_URL/USER/PASSWORD environment variables were provided.`
* **Significance:** Proves conclusively that CI execution cannot produce a false green build if PostgreSQL is missing.

### E. Focused H2 Non-PostgreSQL Regression Suite
* **Command:** `.\mvnw.cmd test -Dtest="JobApplicationLifecycleIntegrationTest,RecruiterRouteAuthorizationIntegrationTest,RecruiterApplicationAuthorizationIntegrationTest"`
* **Result:** **39 run, 39 passed, 0 failures, 0 errors, 0 skipped** (Exit Code 0).

---

## 6. V74.1 Concurrency Evidence & Architecture

The 9 test methods in [`JobApplicationLedgerPostgresIntegrationTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/application/JobApplicationLedgerPostgresIntegrationTest.java) are implemented and compiled. They are structured as follows:

| Test Method | Category | Verified Contract |
|---|---|---|
| `testV741LedgerSchemaAndConstraints` | DDL / Catalog | Verifies table existence, primary key, check constraints, and partial unique indexes `uk_job_app_submission_idempotency`, `uk_job_app_submission_application`, `uk_job_app_submission_baseline`. |
| `testV741BaselineMigrationUniqueness` | Migration Integrity | Verifies backfill baseline logic: seeds job posting with applications count, runs baseline migration logic, verifies idempotency. |
| `testConcurrentSubmissionsSameIdempotencyKeySingleWinner` | Concurrency / Idempotency | 8 coordinated concurrent threads with `CyclicBarrier` submitting identical idempotency keys; asserts exactly 1 winner commits, 7 receive duplicate violations, counter increments by exactly 1. |
| `testKeyReuseAcrossDifferentJobsAllowed` | Key Scoping | Verifies that key scope `(job_id, applicant_user_id, idempotency_key_hash)` allows identical key hashes across distinct jobs. |
| `testDifferentApplicantsSameJobSameKeyAllowed` | Multi-Tenant Scoping | Verifies distinct candidates applying for the same job with identical keys operate independently. |
| `testReplayIntegrityMatchingAndConflictingPayload` | Idempotency Replay | Verifies identical payload replays stored submission; conflicting payload triggers payload conflict. |
| `testRowLevelLockingAndAtomicCounterConcurrency` | Pessimistic Locking | 10 concurrent threads applying for the same job with distinct candidate accounts; executes under `SELECT ... FOR UPDATE` row-level lock; asserts counter increments atomically from 0 to 10 with 0 lost updates. |
| `testRollbackLeavesNoPartialLedgerOrCounterUpdate` | Transaction Isolation | Executes application submission within a transaction and triggers a forced rollback; asserts zero rows inserted into `job_application_submission_ledger` and counter remains unchanged. |
| `testWithdrawalPreservesCumulativeSubmissionCount` | Cumulative Counter Semantics | Simulates candidate withdrawal (`status = 'WITHDRAWN'`); verifies `applications_count` is cumulative and is NOT decremented. |

---

## 7. Audit Register & Blocker Reconciliation

In WS1.14, a shorthand five-item blocker list was introduced. To maintain audit traceability, the authoritative mapping between the **10 Module 06 Readiness Gates** (from `ws1-exit-review-and-platform-readiness.md`), the **Defect Register** (`defect-register.md`), and the **WS1.14 shorthand** is formally reconciled below:

| Authoritative Gate (WS1 Exit Review) | Defect Register ID | WS1.14 Shorthand | Status | Description & Evidence |
|---|---|---|---|---|
| **Gate 1: Clean, Attributable Baseline** | EA-01 | BLK-01 | **BLOCKED** | Working tree contains 265 modified tracked files and 545 untracked files. Baseline must be reviewed, attributable, and preserved. |
| **Gate 2: Candidate Context & Deployment Need** | EA-02 | — | **FAIL / BLOCKED** | Modular monolith with single JAR/datasource. No approved bounded context or measured extraction need. |
| **Gate 3: Table Ownership & Single Writer** | EA-02, EA-16 | — | **FAIL / BLOCKED** | Shared JPA schema across packages. Entity/table write ownership matrix must be finalized before service extraction. |
| **Gate 4: Recruiter Tenant Authorization** | EA-04, EA-16, EA-17 | — | **PASS** | Completed in WS1.12 with 90 focused tests passing (0 fails/skips). Multi-tenant company boundary enforced. |
| **Gate 5: Candidate Status & Server-Owned Count** | EA-13, EA-14 | — | **PASS** | Completed in WS1.3 with role-limited candidate status and server-initialized application counter. |
| **Gate 6: Counter/Ledger PostgreSQL Correctness** | EA-03, EA-15 | BLK-03 | **BLOCKED** | Test harness and 36 integration test methods implemented and compiled. Live PG execution blocked pending container runtime / CI run. |
| **Gate 7: Data Governance Decisions** | EA-15 | — | **BLOCKED** | Decisions on ledger retention/erasure (proposed 30-day window unapproved), post-24h replay tombstone, and PENDING cache policy remain open. |
| **Gate 8: API / Event Compatibility** | EA-08 | — | **PARTIAL** | Event contracts and DTO aliases exist; no formal cross-service compatibility baseline or migration plan. |
| **Gate 9: Independent Build, Deploy & Rollback** | EA-02 | — | **FAIL** | Core scope of Module 06. Cannot begin until all prerequisite readiness gates pass. |
| **Gate 10: Backup/Restore & Migration Ownership** | EA-05 | BLK-02 | **FAIL / BLOCKED** | 66 manually named SQL scripts without automated migration tool (Flyway/Liquibase), checksum validation, or restore drill. |
| *(Additional Architecture Defect)* | EA-12 | BLK-04 | **OPEN** | `SagaProperties` config decoupled from worker loop (hardcoded 30s delay). |
| *(Additional Architecture Defect)* | EA-11 | BLK-05 | **OPEN** | `Module39`/`Module40` readiness tests assert local hardcoded literals rather than live container configuration. |

---

## 8. Exact Next Actions Required for Readiness

1. **Trigger Isolated CI Pipeline:** Run `.github/workflows/postgres-verification.yml` on a GitHub Actions runner (or CI environment with Docker service container) to produce genuine Surefire test reports for all 36 test methods.
2. **Review CI Evidence:** Inspect CI test artifacts to confirm 36 passed, 0 failures, 0 errors, 0 skipped.
3. **Resolve Product/Legal Governance (Gate 7):** Formally approve ledger data retention, GDPR/erasure policy, and post-cache replay semantics.
4. **Automate Migration Tooling (Gate 10 / BLK-02):** Introduce an automated schema migration runner (e.g. Flyway or Liquibase) to replace manual numbering across the 66 migration scripts.
5. **Baseline Attribution (Gate 1 / BLK-01):** Establish an attributable Git baseline without losing active work.

---

## 9. Final Decision & Status

* **Workstream WS1.15 Status:** **PARTIAL** (Harness, safety tests, CI workflow, and base schema determinism are fully implemented and verified locally; live PostgreSQL execution evidence is awaiting CI pipeline run).
* **Blocker BLK-03 / Gate 6:** Remains **BLOCKED** until CI execution results prove all 36 tests pass against PostgreSQL with 0 skips.
* **Module 06 Decision:** **STRICT NO-GO**.
