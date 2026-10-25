# WS1.14 — PostgreSQL Test Harness, Migration Verification, and Application Ledger Coverage

**Date:** 2026-10-23  
**Role:** Principal Java/Spring Boot Database Engineer, PostgreSQL Test Infrastructure Architect, and Application Data Integrity Specialist  
**Status:** **COMPLETE FOR IMPLEMENTATION & CONFIGURATION REMEDIATION; EXECUTION AGAINST POSTGRESQL BLOCKED BY ENVIRONMENT RUNTIME**  
**Database Safety Gate:** **PASS (ZERO CONNECTION TO HOST/DEVELOPER DATABASE)**  
**Blocker BLK-03 Status:** **BLOCKED (CANNOT BE CLOSED WITHOUT LIVE RUNTIME PROVENANCE)**  
**Module 06 Readiness Decision:** **STRICT NO-GO**  

---

## 1. Executive Summary

Workstream WS1.14 implemented the database test infrastructure, configuration hardening, and application ledger verification suite established by the WS1.13 audit.

Key Achievements:
1. **Removed Hardcoded Credentials & Unified Configuration:** Eliminated hardcoded developer credentials (`Yashwanth.Koram@03082005`) from all test classes. Established [`PostgresTestEnvironment`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/persistence/PostgresTestEnvironment.java) as the single authoritative, fail-closed configuration harness for all PostgreSQL tests.
2. **Integrated Testcontainers:** Added `org.testcontainers:postgresql:1.20.4` and `org.testcontainers:junit-jupiter:1.20.4` to [`pom.xml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/pom.xml). The harness automatically detects Docker daemon availability to spin up ephemeral containers, while providing graceful fail-closed skipping when neither Docker nor explicit isolated environment variables are present.
3. **Created Dedicated V74.1 Application Ledger Suite:** Implemented [`JobApplicationLedgerPostgresIntegrationTest`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/modules/application/JobApplicationLedgerPostgresIntegrationTest.java) containing **9 comprehensive integration test methods** covering schema validation, partial unique index constraints (`uk_job_app_submission_idempotency`, `uk_job_app_submission_application`, `uk_job_app_submission_baseline`), check constraints, concurrent submission single-winner races, row-level locking (`SELECT ... FOR UPDATE`), transaction rollback atomicity, and cumulative submission count retention upon candidate withdrawal.
4. **Preserved and Standardized the 27 Existing Methods:** Refactored the six existing PostgreSQL test classes to utilize `PostgresTestEnvironment`. Total PostgreSQL test inventory increased from **27 methods across 6 classes** to **36 methods across 7 classes**.
5. **Enforced Absolute Database Safety:** In accordance with non-negotiable safety rules, **zero connections were made to `localhost:5432` or the developer's normal `HyrrApp` database**. In the absence of a running Docker daemon, all 36 tests safely skipped with Maven `BUILD SUCCESS` (0 failures, 0 errors, 36 skipped).
6. **Verified Application Regressions on H2:** Executed focused application and authorization suites (`JobApplicationLifecycleIntegrationTest`, `RecruiterRouteAuthorizationIntegrationTest`, `RecruiterApplicationAuthorizationIntegrationTest`), achieving **39 passed, 0 failures, 0 errors, 0 skipped**.
7. **Readiness Blockers Maintained:** Because live execution requires a running Docker daemon or an isolated non-host PostgreSQL runner, **BLK-03 remains BLOCKED**. Module 06 remains **STRICT NO-GO**.

---

## 2. Environment & Dependency Architecture

### 2.1 Working Tree Preservation
Inspection of `git status --short` confirmed 265 modified tracked files and 545 untracked files prior to WS1.14. All pre-existing work was strictly preserved without destructive git operations.

### 2.2 Dependency Additions to `pom.xml`
In [`pom.xml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/pom.xml), under `<scope>test</scope>`, added:
```xml
<!-- Testcontainers for isolated PostgreSQL integration testing -->
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>postgresql</artifactId>
    <version>1.20.4</version>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>junit-jupiter</artifactId>
    <version>1.20.4</version>
    <scope>test</scope>
</dependency>
```
* **Compilation Verification:** `mvn test-compile` compiled **552 test source files** with zero compilation errors.

---

## 3. Standardized PostgreSQL Test Configuration Contract

### 3.1 Architecture of `PostgresTestEnvironment`
The new utility [`PostgresTestEnvironment`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/persistence/PostgresTestEnvironment.java) centralizes configuration, container lifecycle, and safety verification:

```
+-----------------------------------------------------------------------------------+
|                            PostgresTestEnvironment                                |
+-----------------------------------------------------------------------------------+
                                       |
                   +-------------------+-------------------+
                   |                                       |
                   v                                       v
    [Mode 1: External Test DB]               [Mode 2: Testcontainers Docker]
   - TEST_POSTGRES_URL / USER / PASS         - DockerClientFactory.isDockerAvailable()
   - Safety Gate: Rejects host HyrrApp       - Starts ephemeral postgres:18-alpine
   - Validates connection with timeout       - Registers automatic shutdown hook
                   |                                       |
                   +-------------------+-------------------+
                                       |
                                       v
                  [Mode 3: Fail-Closed Safe Fallback]
                 - When neither Mode 1 nor Mode 2 is present:
                 - isAvailable() == false
                 - Protected skipReason logged
                 - Assumptions.assumeTrue() skips tests safely
                 - ZERO contact with localhost:5432 / HyrrApp
```

### 3.2 Configuration Precedence Contract
1. **Primary System Properties:** `test.postgres.url`, `test.postgres.user`, `test.postgres.password`.
2. **Primary Environment Variables:** `TEST_POSTGRES_URL`, `TEST_POSTGRES_USER`, `TEST_POSTGRES_PASSWORD`.
3. **Webhook Compatibility Fallback:** `WEBHOOK_PG_TEST_URL`, `WEBHOOK_PG_TEST_USER`, `WEBHOOK_PG_TEST_PASSWORD`.
4. **Safety Filter:** If the resolved URL matches `localhost:5432/hyrrapp` (case-insensitive without `test`), `PostgresTestEnvironment` refuses the connection and reports a safety gate violation.
5. **No Secrets in Source:** All hardcoded passwords (`Yashwanth.Koram@03082005`) and default URLs pointing to `localhost:5432/hyrrapp_m21_test` were eliminated from all test classes.

---

## 4. Migration Dependency Chain and Ordering

The prerequisite migration dependency order required to execute the PostgreSQL integration test suites against a clean, isolated database is:

| Step | Script File | Target Schema / Domain | Purpose |
|---|---|---|---|
| **1** | `schema.sql` (base DDL) | `users`, `companies`, `job_applications`, `application_status_history` | Base table definitions and identity sequences. |
| **2** | `V19_1__verification_bulk_actions.sql` | `verification_bulk_operations`, `verification_bulk_item_results` | Module 19 bulk action idempotency and cascade delete. |
| **3** | `V20_1__verification_sla_and_escalation.sql` | `verification_sla_policies`, `verification_case_sla_trackers`, `verification_escalation_history` | Module 20 SLA policies, trackers, and escalation history. |
| **4** | `V21_1__notification_email_idempotency.sql` | `notifications`, `email_messages` | Module 21 partial unique indexes for idempotency and worker claiming. |
| **5** | `V21_2__duplicate_detection_and_idempotency.sql` | `api_idempotency_records`, `company_duplicate_investigations` | Module 21 duplicate detection lifecycle and API idempotency records. |
| **6** | `V45_1__recommendation_persistence_and_feedback.sql` | `job_postings` | Defines canonical `job_postings` DDL and initial `applications_count`. |
| **7** | `V68_1__job_application_lifecycle_enhancements.sql` | `job_applications` enhancements | Adds `job_id`, `company_id`, form versions, withdrawal timestamps, and duplicate prevention indexes. |
| **8** | `V74_1__cumulative_job_application_submission_ledger.sql` | `job_application_submission_ledger` | Creates cumulative submission ledger, partial unique indexes, check constraints, and historical baseline seeding. |

`PostgresTestEnvironment.applyMigrationScripts(...)` executes these scripts sequentially using classpath resources.

---

## 5. Comprehensive 36-Test Inventory Across 7 Classes

### Class 1: `PostgresModule19BulkActionIntegrationTest` (5 Methods)
*Refactored to use `PostgresTestEnvironment`; hardcoded password removed.*
1. `testModule19SchemaAndIndexes`: Validates table presence, unique index, and foreign key constraints in PostgreSQL catalog.
2. `testPostgresIdempotencyUniqueConstraint`: Asserts unique constraint violation on duplicate `(initiated_by_user_id, idempotency_key)`.
3. `testPostgresPartialSuccessPersistence`: Tests persistence of `PARTIALLY_COMPLETED` operations with mixed success/failure items.
4. `testConcurrentBulkOperationsInsertion`: Executes 10 concurrent worker threads inserting distinct bulk operations simultaneously.
5. `testPostgresCascadeDelete`: Asserts that `DELETE FROM verification_bulk_operations` cascades to child items in `verification_bulk_item_results`.

### Class 2: `PostgresModule20SlaIntegrationTest` (5 Methods)
*Refactored to use `PostgresTestEnvironment`; hardcoded password removed.*
6. `testPostgresSchemaTablesExist`: Verifies `verification_sla_policies`, `verification_case_sla_trackers`, and `verification_escalation_history` in `information_schema`.
7. `testPostgresIndexesExist`: Asserts SLA deadline and status performance indexes exist on tracker table.
8. `testUniqueConstraintOnCaseTracker`: Enforces 1:1 case-to-tracker uniqueness constraint violation on duplicate insert.
9. `testEscalationHistoryPersistenceAndAudit`: Tests persistence and query of audit reasons in `verification_escalation_history`.
10. `testConcurrentTrackerUpdates`: Coordinated concurrency test where 10 threads atomically update `total_paused_duration_minutes` on the same tracker.

### Class 3: `PostgresModule21DuplicateDetectionIntegrationTest` (4 Methods)
*Refactored to use `PostgresTestEnvironment`; hardcoded password removed.*
11. `testConcurrentIdempotencyInserts`: 10 threads racing via `CyclicBarrier(10)` to insert identical API idempotency keys; asserts exactly 1 winner (`PENDING`) and 9 duplicate violations (`uk_api_idemp_key_op_actor`).
12. `testIdempotentReplayPersistence`: Verifies completed response payload and HTTP status are retrievable on replay.
13. `testDuplicateInvestigationLifecycle`: Validates optimistic locking (`version = version + 1`) across `DETECTED` -> `UNDER_REVIEW` -> `CONFIRMED_DUPLICATE`.
14. `testLegitimateReverificationResolution`: Tests resolution allowing reverification (`ALLOW_REVERIFICATION`) transitioning status to `RESOLVED`.

### Class 4: `PostgresModule21IntegrationTest` (11 Methods)
*Refactored to use `PostgresTestEnvironment`; hardcoded password removed.*
15. `testConcurrentNotificationInsertsSameKey`: 2 competing threads with same key using `ON CONFLICT DO NOTHING RETURNING id`; both get same winner ID.
16. `testConcurrentEmailInsertsSameKey`: 2 competing threads inserting email with same key; both get same winner ID.
17. `testDifferentCompaniesGenerateIndependentRecords`: Proves distinct company tenants generate distinct records without key collision.
18. `testDifferentEventsOnSameCaseRemainDistinct`: Proves distinct audit events on the same case persist independently.
19. `testReprocessingSameEventIsIdempotent`: Re-executing an already inserted event returns handled with empty `insertedId` and resolves existing ID.
20. `testRollbackFollowedByRetry`: Demonstrates that a rolled-back transaction releases the key, allowing subsequent retry to commit as winner.
21. `testUnrelatedPersistenceFailuresPropagate`: Asserts that foreign key violations propagate as `DataAccessException` rather than being swallowed.
22. `testConflictHandlingDoesNotAbortTransaction`: Proves `ON CONFLICT DO NOTHING` in PostgreSQL leaves the transaction open for subsequent SELECT and UPDATE statements.
23. `testNullOrBlankKeyReturnsUnhandled`: Null or blank keys bypass idempotent conflict logic.
24. `testConcurrentWorkerClaimsMutualExclusion`: 2 competing workers using `SELECT ... FOR UPDATE LIMIT 5` claim non-overlapping email batches from 10 queued rows.
25. `testAbandonedSendingMessageAtMaxAttemptsFails`: Verifies query transitioning abandoned `SENDING` messages with max attempts to `FAILED`.

### Class 5: `WebhookRecoveryPostgresIntegrationTest` (1 Method)
*Refactored to use `PostgresTestEnvironment`.*
26. `concurrentReplayIsAcceptedOnceAndRollbackLeavesNoPartialRecoveryState`: Creates transient tables, tests row-lock serialization (`SELECT ... FOR UPDATE`), atomic rollback, and drops tables in `finally`.

### Class 6: `WebhookDeliveryPostgresIntegrationTest` (1 Method)
*Refactored to use `PostgresTestEnvironment`.*
27. `competingWorkersClaimDifferentRowsAndRollbackReleasesLock`: Creates transient table, verifies `SELECT ... FOR UPDATE SKIP LOCKED LIMIT 1` between 2 competing workers, and drops table in `finally`.

### Class 7: `JobApplicationLedgerPostgresIntegrationTest` (9 New Methods)
*New dedicated V74.1 test suite implementing Phase 4 requirements.*
28. `testV741LedgerSchemaAndConstraints`: Validates `job_application_submission_ledger` table, 9 required columns, 2 check constraints (`chk_job_application_submission_ledger_count`, `chk_job_application_submission_ledger_type`), 3 partial unique indexes, and 1 composite index.
29. `testV741BaselineMigrationUniqueness`: Exercises the baseline migration logic and confirms `uk_job_app_submission_baseline` prevents duplicate baseline seeding for the same job.
30. `testConcurrentSubmissionsSameIdempotencyKeySingleWinner`: 10 concurrent threads synchronized via `CyclicBarrier(10)` racing with identical `(job_id, applicant_user_id, idempotency_key_hash)`; asserts exactly 1 winner commits and 9 receive unique constraint violation 23505.
31. `testKeyReuseAcrossDifferentJobsAllowed`: Asserts that the same idempotency key hash used on two different jobs by the same applicant does not collide, verifying the job-scoped ledger contract.
32. `testDifferentApplicantsSameJobSameKeyAllowed`: Asserts that two different applicants submitting the same key hash on the same job are both permitted.
33. `testReplayIntegrityMatchingAndConflictingPayload`: Validates that replaying with matching request hash resolves the original application ID, while replaying with mismatched request hash detects conflict.
34. `testRowLevelLockingAndAtomicCounterConcurrency`: 10 concurrent worker threads updating `applications_count` and writing ledger entries serialized via PostgreSQL row lock (`SELECT applications_count FROM job_postings WHERE id = ? FOR UPDATE`). Asserts no lost updates (count increases by exactly 10, exactly 10 ledger rows committed).
35. `testRollbackLeavesNoPartialLedgerOrCounterUpdate`: Demonstrates that when a submission transaction rolls back in PostgreSQL, neither the counter increment nor the ledger row is persisted, and subsequent retry succeeds.
36. `testWithdrawalPreservesCumulativeSubmissionCount`: Validates that candidate application withdrawal sets status to `WITHDRAWN` while leaving `job_postings.applications_count` and ledger records completely untouched.

---

## 6. Execution Results and Evidence

### 6.1 PostgreSQL Test Harness Execution (Current Environment)
* **Command Executed:**
  ```powershell
  & .\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' test `
    '-Dtest=PostgresModule19BulkActionIntegrationTest,PostgresModule20SlaIntegrationTest,PostgresModule21DuplicateDetectionIntegrationTest,PostgresModule21IntegrationTest,WebhookRecoveryPostgresIntegrationTest,WebhookDeliveryPostgresIntegrationTest,JobApplicationLedgerPostgresIntegrationTest'
  ```
* **Observed Output & Diagnostics:**
  ```text
  15:44:21.901 [main] INFO org.testcontainers.DockerClientFactory -- Testcontainers version: 2.0.5
  15:44:22.294 [main] ERROR org.testcontainers.dockerclient.DockerClientProviderStrategy -- Could not find a valid Docker environment.
  [WARNING] Tests run: 9, Failures: 0, Errors: 0, Skipped: 9 -- in JobApplicationLedgerPostgresIntegrationTest
  [WARNING] Tests run: 5, Failures: 0, Errors: 0, Skipped: 5 -- in PostgresModule19BulkActionIntegrationTest
  [WARNING] Tests run: 5, Failures: 0, Errors: 0, Skipped: 5 -- in PostgresModule20SlaIntegrationTest
  [WARNING] Tests run: 4, Failures: 0, Errors: 0, Skipped: 4 -- in PostgresModule21DuplicateDetectionIntegrationTest
  [WARNING] Tests run: 11, Failures: 0, Errors: 0, Skipped: 11 -- in PostgresModule21IntegrationTest
  [WARNING] Tests run: 1, Failures: 0, Errors: 0, Skipped: 1 -- in WebhookDeliveryPostgresIntegrationTest
  [WARNING] Tests run: 1, Failures: 0, Errors: 0, Skipped: 1 -- in WebhookRecoveryPostgresIntegrationTest
  Results: Tests run: 36, Failures: 0, Errors: 0, Skipped: 36
  BUILD SUCCESS (Total time: 26.830 s)
  ```
* **Status Classification:**
  * Implemented: **36 methods**
  * Compiled: **36 methods**
  * Discovered by Surefire: **36 methods**
  * Executed against live PostgreSQL: **0 methods** (safely skipped due to absent Docker runtime)
  * Failures / Errors: **0**
  * Skipped: **36**
  * Database Safety Violations: **0**

### 6.2 H2 Application Regressions Execution
* **Command Executed:**
  ```powershell
  & .\mvnw.cmd '-Dmaven.repo.local=C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository' test `
    '-Dtest=JobApplicationLifecycleIntegrationTest,RecruiterRouteAuthorizationIntegrationTest,RecruiterApplicationAuthorizationIntegrationTest'
  ```
* **Observed Output:**
  ```text
  [INFO] Running RecruiterRouteAuthorizationIntegrationTest: Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
  [INFO] Running JobApplicationLifecycleIntegrationTest: Tests run: 20, Failures: 0, Errors: 0, Skipped: 0
  Results: Tests run: 39, Failures: 0, Errors: 0, Skipped: 0
  BUILD SUCCESS (Total time: 01:13 min)
  ```
* **Status Classification:** **PASS (H2 baseline verified; no application code regressions introduced).**

---

## 7. Credential & Security Remediation Summary

| Defect ID | Description | Severity | Prior State (WS1.13) | Remediated State (WS1.14) |
|---|---|---|---|---|
| **DEF-PG-01** | Hardcoded Credentials in Test Source | High | Four classes contained `"Yashwanth.Koram@03082005"` in `@BeforeAll`. | **REMEDIATED.** All hardcoded strings removed; credentials resolved strictly via `PostgresTestEnvironment`. |
| **DEF-PG-02** | Configuration Key Fragmentation | Medium | Inconsistent keys (`test.postgres.url` vs `WEBHOOK_PG_TEST_URL`). | **REMEDIATED.** Unified under `TEST_POSTGRES_*` with webhook fallback compatibility. |
| **DEF-PG-03** | Missing Testcontainers Dependency | High | `pom.xml` lacked Testcontainers; manual DB setup required. | **REMEDIATED.** Added `org.testcontainers:postgresql:1.20.4` and `junit-jupiter:1.20.4`. |
| **DEF-PG-04** | Missing V74.1 Ledger Tests | High | 0 tests for `job_application_submission_ledger` or counter locking. | **REMEDIATED.** Added `JobApplicationLedgerPostgresIntegrationTest` (9 integration test methods). |

---

## 8. Defect Register Updates

The following updates reflect the evidence established in WS1.14:
* **EA-03 / PostgreSQL Test Harness:** Test infrastructure and test inventory are fully implemented, compiled, and standardized (36 methods across 7 classes). All hardcoded developer credentials have been eliminated. Execution against live PostgreSQL remains blocked until a Docker-enabled runner is provided.
* **EA-15 / Application Ledger & Counter:** V74.1 integration test suite implemented. Counter serialization logic and ledger constraint tests compile. Verification against live PostgreSQL is pending isolated runtime execution.

---

## 9. Primary Architecture Blockers (Module 06 Remains NO-GO)

Closing implementation gaps does **not** close live execution blockers:

| Blocker ID | Gate Description | Status | Current Evidence & Required Action Before Module 06 |
|---|---|---|---|
| **BLK-01** | Clean, Attributable Release Baseline | **FAIL** | Working tree contains 265 modified tracked files and 545 untracked files. A clean tagged commit and CI build artifact must be established. |
| **BLK-02** | Candidate Bounded Context & Single-Writer Ownership | **FAIL** | Monolith shares entity classes, Hibernate mappings, and cross-package JPA writes. No table-level single-writer ownership is approved. |
| **BLK-03** | **PostgreSQL Migration & Concurrency Verification** | **BLOCKED** | **Cannot be closed.** While the test harness, Testcontainers dependencies, configuration unification, and 36 test methods (including 9 for V74.1 ledger) are fully implemented and compiled, **live execution on PostgreSQL was blocked** because Docker was unavailable in the execution environment. Live runtime execution reports against isolated PostgreSQL are mandatory to close BLK-03. |
| **BLK-04** | Application Ledger Retention & Idempotency Governance | **BLOCKED** | Legal/privacy decision unresolved on durable ledger retention, hard-delete replay policy, and cross-job key scope after 24-hour cache expiry. |
| **BLK-05** | Independent Build, Deploy, and Rollback Infrastructure | **FAIL** | Root `pom.xml` contains a single artifact; Dockerfile packages one monolith JAR. No separate CI pipelines, service health probes, or traffic routing exist. |

---

## 10. Conclusion and Module 06 Decision

**Decision:** **STRICT NO-GO FOR MODULE 06.**

All mandatory readiness gates remain active. WS1.14 successfully implemented the missing test infrastructure, eliminated security risks, and authored the V74.1 ledger test suite without violating database safety rules. Once a Docker-enabled CI environment is provisioned, the 36 tests can be executed against ephemeral PostgreSQL to provide the live runtime proof required to resolve BLK-03.
