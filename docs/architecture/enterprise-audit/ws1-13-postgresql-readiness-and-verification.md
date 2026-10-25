# WS1.13 — PostgreSQL Readiness and Verification Report

**Date:** 2026-10-23  
**Role:** Principal Java/Spring Boot Database Engineer  
**Status:** **ENVIRONMENT AUDITED — DATABASE SAFETY GATE ENFORCED (NO CONNECTION TO UNIDENTIFIED/SHARED DB)**  
**Module 06 Readiness Decision:** **STRICT NO-GO**  
**Blocker BLK-03 Status:** **BLOCKED (CANNOT BE CLOSED)**  

---

## Executive Summary

Workstream WS1.13 evaluated the runtime environment, schema migrations, and test harness of HirrApp to determine whether a safe, disposable PostgreSQL environment is available to execute the project's **27 excluded direct-PostgreSQL test methods** across **six test classes**.

Following strict enterprise database safety guidelines:
1. **Container Tooling Absent:** Docker (`docker`) and Podman (`podman`) are not installed or registered in the environment path. Testcontainers is not present in `pom.xml`.
2. **Host Database Uncontrolled & Shared:** A local PostgreSQL 18 service (`postgresql-x64-18`) is active on `localhost:5432`. However, it hosts the developer's normal application database (`HyrrApp`) and is not an isolated, ephemeral, or guaranteed disposable test sandbox.
3. **Safety Gate Enforced:** In accordance with Phase 2 and Phase 4 directives, **no connection was attempted to `localhost:5432` or any unidentified/shared database**, and no destructive test DDL/DML was executed.
4. **27-Test Inventory & Schema Analysis Completed:** All 27 test methods across the six excluded classes were deeply inspected. A critical architectural gap was identified: **zero tests in the 27-method inventory exercise the V74.1 cumulative job application submission ledger, job counter pessimistic locking, or candidate submission concurrency**.
5. **Closure Status:** **BLK-03 remains BLOCKED**. Module 06 remains **NO-GO**. A complete, reproducible execution procedure for a dedicated disposable environment is established herein.

---

## 1. Environment Availability and Inspection Evidence

### 1.1 Git Working-Tree Status
The repository contains active work from prior audit workstreams. An inspection via `git status -s` confirmed:
* 265 modified tracked files.
* 545 untracked files/directories.
* **Preservation Guarantee:** No destructive git commands (`reset`, `clean`, `checkout`, `stash`) were executed. All tracked and untracked changes remain completely preserved.

### 1.2 Tooling Discovery
The operating environment was probed for disposable database orchestration mechanisms:
* **Docker CLI:** `Get-Command docker` returned **null** (not installed / not in PATH).
* **Podman CLI:** `Get-Command podman` returned **null** (not installed / not in PATH).
* **Host PostgreSQL Service:** Probing Windows services returned:
  ```text
  Status   Name               DisplayName
  ------   ----               -----------
  Running  postgresql-x64-18  postgresql-x64-18 - PostgreSQL Server
  ```
  PostgreSQL 18 binaries are located at `C:\Program Files\PostgreSQL\18\bin\`.

### 1.3 Build and Dependency Tooling Inspection
Inspection of `pom.xml` revealed:
* **No Testcontainers:** `org.testcontainers:postgresql` is not declared. The project has no automated mechanism to spin up ephemeral Docker database containers during Maven builds.
* **No Automated Migration Runner:** Neither Flyway (`org.flywaydb:flyway-core`) nor Liquibase (`org.liquibase:liquibase-core`) is present.
* **Manual SQL Directory:** Database evolution relies on 67 manually numbered SQL scripts in `src/main/resources/db/manual/` (spanning `V19_1` to `V74_1`).
* **Test Database Configuration:** `src/test/resources/application.yaml` defines the default test datasource as an in-memory H2 database:
  `jdbc:h2:mem:hyrrapp_test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE;MODE=PostgreSQL`.

---

## 2. Database Safety Assessment (Phase 2)

Before any test connection can be initiated, enterprise safety policy requires satisfying seven mandatory safety conditions:

| Safety Condition | Evaluation Result | Evidence & Technical Assessment |
|---|---|---|
| **1. Dedicated to testing** | **FAILED** | The local service `postgresql-x64-18` on `localhost:5432` is a host-level shared service that houses the developer's normal `HyrrApp` instance (`application.yaml` default). It is not an isolated test runner. |
| **2. Known target & settings** | **PARTIAL** | Port 5432 is known, but no dedicated ephemeral database catalog has been created or verified as distinct from developer data. |
| **3. Contents are disposable** | **FAILED** | A database on the host instance is persistent on disk. It is not managed by an ephemeral container or memory volume that is destroyed upon test completion. |
| **4. Prevents normal DB collision** | **FAILED** | The test classes default to `jdbc:postgresql://localhost:5432/hyrrapp_m21_test` with credentials falling back to developer defaults. If the target catalog does not exist or points to the host, cross-database mutation or credential reuse creates severe collision risk. |
| **5. Destructive operations restricted** | **FAILED** | The 27 test methods execute raw destructive DDL (`CREATE TABLE`, `DROP TABLE`) and raw DML (`DELETE FROM users`, `DELETE FROM companies`, `DELETE FROM verification_bulk_operations`). Running this on an uncontrolled host engine risks data loss. |
| **6. Safe credential handling** | **FAILED** | Four test classes contain hardcoded fallback credentials (`Yashwanth.Koram@03082005`) in source files, violating the rule against hardcoded secrets. Tests must only accept credentials from secure ephemeral environment injections. |
| **7. No production/shared DB selection** | **FAILED** | In the absence of network isolation (such as a Docker network bridge), localhost operations directly target the developer's workstation instance. |

### Enforced Safety Decision
Because multiple mandatory safety conditions **FAILED**, connecting to `localhost:5432` without proof of isolation violates the Phase 2 charter:
> *"If any condition cannot be established, do not connect. Do not delete or modify existing databases to create a test environment."*

**Execution Stop Enforced:** No connection was made to the local PostgreSQL instance.

---

## 3. Comprehensive Technical Inventory: 27 Excluded PostgreSQL Test Methods

The six excluded test classes comprise **27 declared `@Test` methods**. Below is the exhaustive specification of their behavior, schema requirements, concurrency assumptions, and cleanup needs.

### Class 1: `PostgresModule19BulkActionIntegrationTest` (5 Methods)
* **Location:** `src/test/java/com/hyrrapp/modules/company/PostgresModule19BulkActionIntegrationTest.java`
* **Driver / Connection:** Direct HikariCP datasource via JDBC Template (no `@SpringBootTest`).
* **Connection Config:** Reads `test.postgres.url` / `TEST_POSTGRES_URL` (default `jdbc:postgresql://localhost:5432/hyrrapp_m21_test`).
* **Prerequisite Migrations:** `V19_1__verification_bulk_actions.sql` and `users` table.

| Method | Behavior Under Test | Required Schema & Fixtures | Concurrency & Transaction Model | Cleanup Requirements | Expected Assertions | Execution Mode |
|---|---|---|---|---|---|---|
| `testModule19SchemaAndIndexes` | Verifies existence of bulk operation tables, unique index, and foreign key constraints in PostgreSQL. | `verification_bulk_operations`, `verification_bulk_item_results`, index `idx_verif_bulk_op_user_idemp_unique`. | Single-threaded metadata inspection via `information_schema` and `pg_indexes`. | None (read-only). | Table count = 1, item table count = 1, index count = 1, FK count >= 1. | Independent |
| `testPostgresIdempotencyUniqueConstraint` | Validates that duplicate bulk operation submissions with the same user ID and idempotency key are rejected by PostgreSQL. | `users` (seeded test user), `verification_bulk_operations`. | Sequential inserts with identical `(initiated_by_user_id, idempotency_key)`. | Target records deleted in test or teardown. | Second insert throws `DataAccessException` (PostgreSQL unique violation 23505). | Independent |
| `testPostgresPartialSuccessPersistence` | Tests persistence of bulk operations with status `PARTIALLY_COMPLETED` and mixed child item results (2 SUCCESS, 1 FAILED). | `verification_bulk_operations`, `verification_bulk_item_results`. | Transactional insert of parent and child records via JDBC Template. | Teardown deletes created rows. | Success count = 2, failed count = 1, retry-eligible case ID matches. | Independent |
| `testConcurrentBulkOperationsInsertion` | Tests concurrent insertion of 10 independent bulk operations without deadlocks or row locks. | `verification_bulk_operations`, `users`. | 10 concurrent worker threads coordinated by `CountDownLatch(1)` start latch and `doneLatch`. | Teardown deletes created operations. | All 10 threads complete within 10s; `successCounter == 10`. | Independent |
| `testPostgresCascadeDelete` | Verifies that deleting a parent bulk operation cascades to all associated item results in PostgreSQL. | `verification_bulk_operations`, `verification_bulk_item_results` with `ON DELETE CASCADE`. | Insert parent and child; `DELETE FROM verification_bulk_operations WHERE id = ?`. | Automatic via cascade. | Child count for deleted operation equals 0. | Independent |

---

### Class 2: `PostgresModule20SlaIntegrationTest` (5 Methods)
* **Location:** `src/test/java/com/hyrrapp/modules/company/PostgresModule20SlaIntegrationTest.java`
* **Driver / Connection:** Direct HikariCP datasource via JDBC Template.
* **Connection Config:** Reads `test.postgres.url` / `TEST_POSTGRES_URL`.
* **Prerequisite Migrations:** `V20_1__verification_sla_and_escalation.sql`, `users`, `companies`, `company_verification_cases`.

| Method | Behavior Under Test | Required Schema & Fixtures | Concurrency & Transaction Model | Cleanup Requirements | Expected Assertions | Execution Mode |
|---|---|---|---|---|---|---|
| `testPostgresSchemaTablesExist` | Confirms SLA policy, tracker, and escalation history tables exist in PostgreSQL public schema. | `verification_sla_policies`, `verification_case_sla_trackers`, `verification_escalation_history`. | Single-threaded metadata inspection via `information_schema.tables`. | None (read-only). | All three table names present in result set. | Independent |
| `testPostgresIndexesExist` | Asserts that SLA status/deadline performance indexes exist in PostgreSQL catalog. | `verification_case_sla_trackers`, `pg_indexes`. | Single-threaded index query. | None (read-only). | Index names match SLA deadline/status patterns. | Independent |
| `testUniqueConstraintOnCaseTracker` | Verifies that a verification case cannot have multiple active SLA trackers (enforces 1:1 case-to-tracker relation). | `company_verification_cases`, `verification_case_sla_trackers`. | Sequential insert of duplicate `verification_case_id`. | Deleted in test `finally` / teardown. | Second insert throws `DataAccessException` (SQLState 23505). | Independent |
| `testEscalationHistoryPersistenceAndAudit` | Verifies escalation history audit trail persistence and retrieval in PostgreSQL. | `verification_escalation_history`, `company_verification_cases`. | Single insert returning generated key; SELECT verification. | Cleaned up in method: `DELETE FROM verification_escalation_history WHERE id = ?`. | Reason string matches `"Executive manual escalation"`. | Independent |
| `testConcurrentTrackerUpdates` | Tests that 10 concurrent threads updating `total_paused_duration_minutes` atomically accumulate without lost updates. | `verification_case_sla_trackers` row. | 10 worker threads; `UPDATE ... SET total_paused_duration_minutes = total_paused_duration_minutes + ?`. | Cleaned up in method teardown. | `successCount == 10`, `failureCount == 0`, accumulated minutes > 0. | Coordinated (threads on same row) |

---

### Class 3: `PostgresModule21DuplicateDetectionIntegrationTest` (4 Methods)
* **Location:** `src/test/java/com/hyrrapp/modules/company/PostgresModule21DuplicateDetectionIntegrationTest.java`
* **Driver / Connection:** Direct HikariCP datasource via JDBC Template.
* **Connection Config:** Reads `test.postgres.url` / `TEST_POSTGRES_URL`.
* **Prerequisite Migrations:** `V21_2__duplicate_detection_and_idempotency.sql`, `companies`, `users`.

| Method | Behavior Under Test | Required Schema & Fixtures | Concurrency & Transaction Model | Cleanup Requirements | Expected Assertions | Execution Mode |
|---|---|---|---|---|---|---|
| `testConcurrentIdempotencyInserts` | Guarantees exactly one winner among 10 concurrent threads inserting identical API Idempotency Keys into PostgreSQL. | `api_idempotency_records` table with `uk_api_idemp_key_op_actor`. | 10 threads synchronized via `CyclicBarrier(10)` firing simultaneous `INSERT`. | Ephemeral records or test teardown. | `successCount == 1`, `duplicateViolationCount == 9`, winner status is `PENDING`. | Coordinated (10 threads racing) |
| `testIdempotentReplayPersistence` | Verifies that a completed idempotent response payload and status code are persisted and retrievable on replay. | `api_idempotency_records`. | Sequential insert of `COMPLETED` record with JSON payload; SELECT query. | None (ephemeral key). | Cached payload equals original JSON string. | Independent |
| `testDuplicateInvestigationLifecycle` | Validates optimistic locking (`version = version + 1`) across the duplicate investigation lifecycle (`DETECTED` -> `UNDER_REVIEW` -> `CONFIRMED_DUPLICATE`). | `company_duplicate_investigations`, 2 test companies, reviewer user. | Sequential version-checked UPDATE statements verifying row count = 1. | Teardown deletes test companies. | Intermediate status updates succeed; terminal status is `CONFIRMED_DUPLICATE`. | Independent |
| `testLegitimateReverificationResolution` | Tests investigation resolution allowing reverification (`ALLOW_REVERIFICATION`). | `company_duplicate_investigations`. | Insert `DETECTED` investigation; execute resolution update. | Teardown deletes test companies. | Updated status is `RESOLVED` with action `ALLOW_REVERIFICATION`. | Independent |

---

### Class 4: `PostgresModule21IntegrationTest` (11 Methods)
* **Location:** `src/test/java/com/hyrrapp/modules/company/PostgresModule21IntegrationTest.java`
* **Driver / Connection:** Direct HikariCP datasource + `PostgresIdempotentInsert` utility.
* **Connection Config:** Reads `test.postgres.url` / `TEST_POSTGRES_URL`.
* **Prerequisite Migrations:** `V21_1__notification_email_idempotency.sql`, `users`, `notifications`, `email_messages`.

| Method | Behavior Under Test | Required Schema & Fixtures | Concurrency & Transaction Model | Cleanup Requirements | Expected Assertions | Execution Mode |
|---|---|---|---|---|---|---|
| `testConcurrentNotificationInsertsSameKey` | Two competing threads inserting notification with same idempotency key; verifies PostgreSQL `ON CONFLICT DO NOTHING RETURNING id`. | `notifications` table with partial unique index on `idempotency_key`. | 2 threads racing via `CyclicBarrier(2)` on independent JDBC connections. | None (unique random key). | Both threads obtain the same winner ID; table count for key = 1. | Coordinated (2 threads) |
| `testConcurrentEmailInsertsSameKey` | Two competing threads inserting queued email with same idempotency key; verifies single persisted email winner. | `email_messages` table with partial unique index on `idempotency_key`. | 2 threads racing via `CyclicBarrier(2)` on independent JDBC connections. | None (unique random key). | Both threads receive identical winner ID; table count for key = 1. | Coordinated (2 threads) |
| `testDifferentCompaniesGenerateIndependentRecords` | Proves that notifications for different tenant companies with distinct keys do not collide. | `notifications`, `users`. | Two sequential inserts using `PostgresIdempotentInsert`. | None. | Both `InsertResult` handled; distinct non-equal IDs returned. | Independent |
| `testDifferentEventsOnSameCaseRemainDistinct` | Proves that distinct audit events for the same verification case persist as distinct notifications. | `notifications`, `users`. | Two sequential inserts with different event idempotency keys. | None. | Both inserted; distinct IDs returned. | Independent |
| `testReprocessingSameEventIsIdempotent` | Re-executing an already inserted event returns handled with empty `insertedId` and resolves existing ID. | `notifications`. | First insert succeeds; second insert encounters conflict DO NOTHING. | None. | First has ID; second `insertedId().isEmpty()`; existing ID matches first. | Independent |
| `testRollbackFollowedByRetry` | Proves that a rolled-back transaction releases the idempotency key, allowing subsequent retry to win. | `notifications`. | Connection 1 inserts and executes `conn.rollback()`; Connection 2 inserts and commits. | None. | Count after rollback is 0; retry succeeds as winner. | Coordinated (2 connections) |
| `testUnrelatedPersistenceFailuresPropagate` | Confirms that non-conflict failures (such as foreign key violations) propagate as `DataAccessException`. | `notifications` (foreign key to non-existent user). | Single insert attempting FK violation. | None. | Throws `DataAccessException`; exception is not swallowed. | Independent |
| `testConflictHandlingDoesNotAbortTransaction` | Proves that `ON CONFLICT DO NOTHING` in PostgreSQL leaves the transaction valid for subsequent queries and updates. | `notifications`. | Pre-insert row; start new transaction; execute conflicting insert; execute SELECT and UPDATE in same transaction. | Committed in transaction. | `ON CONFLICT` returns null row; subsequent SELECT and UPDATE succeed without transaction abort. | Independent |
| `testNullOrBlankKeyReturnsUnhandled` | Validates that null or blank idempotency keys bypass idempotent conflict logic and return unhandled. | `PostgresIdempotentInsert`. | Sequential calls with null and `"   "` keys. | None. | Both return `handled() == false`. | Independent |
| `testConcurrentWorkerClaimsMutualExclusion` | Verifies that two concurrent delivery workers using `SELECT ... FOR UPDATE LIMIT 5` claim disjoint email batches. | `email_messages` (10 seeded `QUEUED` emails). | 2 worker threads; `SELECT ... FOR UPDATE` followed by `UPDATE ... SET status='SENDING'`. | Seeded emails updated to `SENDING`. | Disjoint sets: no overlap in claimed IDs; total claimed = 10. | Coordinated (2 workers) |
| `testAbandonedSendingMessageAtMaxAttemptsFails` | Verifies cleanup query transitioning abandoned `SENDING` messages with max attempts to `FAILED`. | `email_messages` (seeded abandoned row with `attempt_count=5`). | Direct JDBC update query with interval check. | Cleaned up. | Exactly 1 row updated; terminal status is `FAILED`. | Independent |

---

### Class 5: `WebhookRecoveryPostgresIntegrationTest` (1 Method)
* **Location:** `src/test/java/com/hyrrapp/modules/webhook/recovery/WebhookRecoveryPostgresIntegrationTest.java`
* **Driver / Connection:** Direct JDBC `DriverManager.getConnection()`.
* **Connection Config:** Reads `WEBHOOK_PG_TEST_URL`, `WEBHOOK_PG_TEST_USER`, `WEBHOOK_PG_TEST_PASSWORD`.
* **Prerequisite Migrations:** Self-contained transient DDL.

| Method | Behavior Under Test | Required Schema & Fixtures | Concurrency & Transaction Model | Cleanup Requirements | Expected Assertions | Execution Mode |
|---|---|---|---|---|---|---|
| `concurrentReplayIsAcceptedOnceAndRollbackLeavesNoPartialRecoveryState` | Verifies row-lock serialization (`FOR UPDATE`), atomic recovery rollback, and concurrent replay mutual exclusion. | Self-creates transient tables: `wr_delivery_<uuid>`, `wr_dead_<uuid>`, `wr_audit_<uuid>`. | Competing threads via `CountDownLatch` and `SELECT ... FOR UPDATE`. | Dropped in `finally`: `DROP TABLE IF EXISTS wr_audit_*, wr_dead_*, wr_delivery_*`. | Rollback leaves 0 audit rows; first replay returns true, second false; duplicate insert throws SQLException. | Coordinated (2 threads) |

---

### Class 6: `WebhookDeliveryPostgresIntegrationTest` (1 Method)
* **Location:** `src/test/java/com/hyrrapp/modules/webhook/delivery/WebhookDeliveryPostgresIntegrationTest.java`
* **Driver / Connection:** Direct JDBC `DriverManager.getConnection()`.
* **Connection Config:** Reads `WEBHOOK_PG_TEST_URL`, `WEBHOOK_PG_TEST_USER`, `WEBHOOK_PG_TEST_PASSWORD`.
* **Prerequisite Migrations:** Self-contained transient DDL.

| Method | Behavior Under Test | Required Schema & Fixtures | Concurrency & Transaction Model | Cleanup Requirements | Expected Assertions | Execution Mode |
|---|---|---|---|---|---|---|
| `competingWorkersClaimDifferentRowsAndRollbackReleasesLock` | Verifies PostgreSQL row lock primitive `SELECT id FROM ... FOR UPDATE SKIP LOCKED LIMIT 1`. | Self-creates transient table: `webhook_claim_test_<uuid>`. | 2 worker threads coordinated by `CountDownLatch` racing to claim pending rows. | Dropped in `finally`: `DROP TABLE IF EXISTS webhook_claim_test_*`. | Workers claim distinct rows (`first != second`). | Coordinated (2 workers) |

---

## 4. Critical Gap: V74.1 Application Submission Ledger & Job Counter

A major finding of this audit is that **none of the 27 existing PostgreSQL test methods verify the application submission ledger or job counter locking**:

1. **V74.1 Migration Contents:**
   `V74_1__cumulative_job_application_submission_ledger.sql` defines:
   * Table `job_application_submission_ledger` (with `id`, `job_id`, `application_id`, `applicant_user_id`, `idempotency_key_hash`, `request_hash`, `record_type`, `submission_count`, `submitted_at`).
   * Partial unique index `uk_job_app_submission_idempotency` on `(job_id, applicant_user_id, idempotency_key_hash) WHERE idempotency_key_hash IS NOT NULL`.
   * Partial unique index `uk_job_app_submission_application` on `(application_id) WHERE application_id IS NOT NULL`.
   * Partial unique index `uk_job_app_submission_baseline` on `(job_id) WHERE record_type = 'BASELINE'`.
   * Seeding loop with `GREATEST(COALESCE(j.applications_count, 0)::BIGINT, COUNT(a.id))` and an overflow check against `INTEGER` capacity (2,147,483,647).
2. **Untested Architectural Behaviors on PostgreSQL:**
   * **Pessimistic Job Lock:** Serializing application submissions on `job_postings` (`SELECT ... FOR UPDATE`) in PostgreSQL.
   * **Transactional Integrity:** Combined write of `job_applications`, `application_status_history`, `job_postings.applications_count`, and `job_application_submission_ledger` in a single PostgreSQL transaction.
   * **Rollback Correctness:** Verification that an exception after writing the application row completely rolls back the ledger entry and counter increment in PostgreSQL.
   * **Unique Constraint Enforcement:** PostgreSQL enforcement of `uk_job_app_submission_idempotency` under concurrent submissions with identical idempotency keys.
   * **Baseline Migration Rehearsal:** Executing the PL/pgSQL loop against zero, matching, lower, and higher historical application counts.

> **Key Architecture Rule:** Even if all 27 existing PostgreSQL test methods were executed and passed, **BLK-03 could not be closed** because V74.1 and the application submission ledger would remain 100% unverified on PostgreSQL.

---

## 5. Exact Commands Executed

During this workstream, the following commands were executed for environmental inspection:

1. `git status -s` — Inspected working tree cleanliness without modification.
2. `pwsh -NoProfile -Command "Get-Command docker -ErrorAction SilentlyContinue; Get-Command podman -ErrorAction SilentlyContinue; Get-Service *postgres* -ErrorAction SilentlyContinue"` — Evaluated container engines and host services.
3. Multiple `view_file` calls — Inspected test classes, `pom.xml`, `application.yaml`, and migration scripts.

**Deliberate Omission:** No `mvn test` command targeting the PostgreSQL suites was launched against the host database, upholding Phase 2 database safety.

---

## 6. Test Counts and Execution Results

| Category | Count | Status | Notes |
|---|---|---|---|
| **Total Declared Direct-PostgreSQL Tests** | **27** | **Identified** | Across 6 test classes. |
| **Tests Executed against PostgreSQL** | **0** | **Enforced Safety Stop** | Stopped prior to connection due to lack of verified disposable environment. |
| **Tests Passed** | **0** | — | No execution claimed. |
| **Test Failures** | **0** | — | — |
| **Test Errors** | **0** | — | — |
| **Tests Skipped / Not Run** | **27** | **Unexecuted** | Safely preserved without unverified database mutations. |
| **Exit Code** | **N/A** | — | No test process launched. |

---

## 7. Confirmed PostgreSQL-Specific Defects and Architectural Issues

1. **DEF-PG-01: Hardcoded Secrets in Integration Test Source Files**
   * *Evidence:* `PostgresModule19BulkActionIntegrationTest`, `PostgresModule20SlaIntegrationTest`, `PostgresModule21DuplicateDetectionIntegrationTest`, and `PostgresModule21IntegrationTest` contain hardcoded password strings (`"Yashwanth.Koram@03082005"`).
   * *Remediation Required:* Refactor test classes to strictly require environment variables (e.g. `TEST_POSTGRES_PASSWORD`), falling back to null/skip if unset.
2. **DEF-PG-02: Configuration Fragmentation Across Test Classes**
   * *Evidence:* Classes 1–4 use `test.postgres.url` / `TEST_POSTGRES_URL` and `DB_USERNAME` / `DB_PASSWORD`. Classes 5–6 use `WEBHOOK_PG_TEST_URL`, `WEBHOOK_PG_TEST_USER`, and `WEBHOOK_PG_TEST_PASSWORD`.
   * *Remediation Required:* Standardize on a unified configuration harness (`TEST_POSTGRES_*`).
3. **DEF-PG-03: Lack of Ephemeral Container Test Infrastructure**
   * *Evidence:* No Testcontainers dependency in `pom.xml`; developer is forced to rely on manually provisioned host databases.
   * *Remediation Required:* Add `org.testcontainers:postgresql` with a reusable `@Container` profile for automated CI/local execution.
4. **DEF-PG-04: Test Suite Blind Spot on Application Submission Ledger (V74.1)**
   * *Evidence:* 0 of the 27 tests cover the critical `job_application_submission_ledger` table or job counter locking.
   * *Remediation Required:* Create a dedicated `JobApplicationLedgerPostgresIntegrationTest` class.

---

## 8. Reproducible Step-by-Step Execution Plan for Verified Disposable PostgreSQL

When a dedicated testing machine or CI runner is available, the following exact procedure must be followed to execute the tests safely:

### Step 1: Provision an Isolated Ephemeral PostgreSQL Instance
Run an ephemeral container with an isolated bridge network and non-persistent memory volume:
```bash
docker run --rm --name hirrapp-pg-disposable \
  -e POSTGRES_DB=hyrrapp_disposable_test \
  -e POSTGRES_USER=test_runner \
  -e POSTGRES_PASSWORD=disposable_secret_test_pw \
  -p 5433:5432 \
  -d postgres:18-alpine
```
*(Port 5433 is deliberately chosen to prevent any possibility of connecting to the default host port 5432).*

### Step 2: Apply Prerequisite Schema Migrations
Execute the migration scripts in strict dependency order against `hyrrapp_disposable_test`:
1. Core schema tables: `users`, `companies`, `company_verification_cases`, `job_postings`, `job_applications`.
2. Module 19: `src/main/resources/db/manual/V19_1__verification_bulk_actions.sql`.
3. Module 20: `src/main/resources/db/manual/V20_1__verification_sla_and_escalation.sql`.
4. Module 21: `src/main/resources/db/manual/V21_1__notification_email_idempotency.sql` and `V21_2__duplicate_detection_and_idempotency.sql`.
5. Module 68: `src/main/resources/db/manual/V68_1__job_application_lifecycle_enhancements.sql`.
6. Ledger: `src/main/resources/db/manual/V74_1__cumulative_job_application_submission_ledger.sql`.

### Step 3: Set Unified Environment Variables
```powershell
$env:TEST_POSTGRES_URL = "jdbc:postgresql://localhost:5433/hyrrapp_disposable_test"
$env:TEST_POSTGRES_USER = "test_runner"
$env:TEST_POSTGRES_PASSWORD = "disposable_secret_test_pw"
$env:WEBHOOK_PG_TEST_URL = "jdbc:postgresql://localhost:5433/hyrrapp_disposable_test"
$env:WEBHOOK_PG_TEST_USER = "test_runner"
$env:WEBHOOK_PG_TEST_PASSWORD = "disposable_secret_test_pw"
```

### Step 4: Execute the 27 PostgreSQL Test Methods
```powershell
& .\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' test `
  -Dtest=PostgresModule19BulkActionIntegrationTest,PostgresModule20SlaIntegrationTest,PostgresModule21DuplicateDetectionIntegrationTest,PostgresModule21IntegrationTest,WebhookRecoveryPostgresIntegrationTest,WebhookDeliveryPostgresIntegrationTest
```

### Step 5: Execute New V74.1 Ledger Concurrency Tests
Run the newly created `JobApplicationLedgerPostgresIntegrationTest` to verify:
* 10 concurrent submissions on the same job serializing on row lock.
* Rollback of partial submission leaving 0 ledger records.
* Duplicate idempotency key rejection by PostgreSQL unique index.

### Step 6: Destroy the Disposable Environment
```bash
docker stop hirrapp-pg-disposable
```

---

## 9. Blocker Status & Module 06 Readiness Decision

### Blocker Status: BLK-03 CANNOT BE CLOSED
* **Gate:** PostgreSQL Migration & Concurrency Verification.
* **Status:** **BLOCKED (OPEN)**.
* **Justification:** No verified disposable PostgreSQL environment was available without risking developer host state. The 27 direct-PostgreSQL test methods remain unexecuted against a live PostgreSQL instance. Furthermore, V74.1 submission ledger concurrency tests are missing from the repository.

### Module 06 Readiness Decision: STRICT NO-GO
Module 06 cannot begin. All five primary architecture blockers remain active:
1. **BLK-01 (Clean Baseline):** FAIL (unreviewed modified and untracked files).
2. **BLK-02 (Bounded Context & Single-Writer):** FAIL (shared JPA domain; job table written across multiple packages).
3. **BLK-03 (PostgreSQL Verification):** **BLOCKED** (no safe disposable PostgreSQL environment available; 27 tests unexecuted; V74.1 unverified).
4. **BLK-04 (Application Ledger Data Governance):** BLOCKED (unresolved product/privacy decisions on retention, hard-delete replay, and cross-job key scoping).
5. **BLK-05 (Independent Build/Deploy Infrastructure):** FAIL (single monolith JAR, no separate build/deployment artifacts).

Module 06 remains strictly **NO-GO** until all five gates are evidenced and satisfied.
