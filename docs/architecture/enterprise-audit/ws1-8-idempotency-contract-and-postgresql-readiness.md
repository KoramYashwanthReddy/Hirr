# WS1.8 Idempotency Contract, Ledger Retention, and PostgreSQL Readiness

**Date:** 2026-10-22  
**Disposition:** The 24-hour cache expiry is now clock-testable and cleanup behavior is covered against H2. Durable key scope, post-deletion replay, ledger retention, and PostgreSQL verification still need review. **Module 06 remains NO-GO.**

## Repository and evidence review

Reviewed the working tree (822 pre-existing changed/untracked entries at start), WS1.3 through WS1.7 reports, the WS1 decisions, defect register, and Phase 1 plan. Source review covered the two `/jobs/{jobId}/apply` URL aliases on `JobApplicationController`, the generic `POST /api/applications` path, `IdempotencyService`, the API cache entity/repository, `JobApplicationServiceImpl`, its ledger entity/repository, application deletion methods, V74.1, test profile, PostgreSQL integration tests, and test dependencies. Existing changes were preserved; no reset, cleanup, stash, revert, commit, push, deployment, or database access occurred.

The two job-submission URLs (`/api/applications/jobs/{jobId}/apply` and `/api/applications/v1/jobs/{jobId}/apply`) invoke one controller method. Generic `POST /api/applications` creates a non-job application and does not use this idempotency flow or increment the cumulative job counter.

## Current idempotency behavior

| Concern | Current source behavior |
|---|---|
| API-cache key | Unique cache identity is normalized `(trimmed key, uppercased operation, lowercased actor email)`. The key is raw in `api_idempotency_records`. Actor email comes from the authenticated principal. |
| Target and payload binding | Target job ID and submission request are included in the JSON fingerprint. Jackson serialization is SHA-256 hashed; this is a serialization fingerprint, not a documented canonical semantic comparison. |
| Same key, different target/payload | Before cache expiry, the differing fingerprint returns the existing conflict behavior (HTTP 409 mapping). The target is bound through the fingerprint rather than the cache key columns. |
| Cache expiry | A record at or before `expiresAt` is reset to PENDING, its prior response/error is cleared, and its fingerprint and 24-hour window are replaced. A different request can therefore reuse the key after expiry. |
| Concurrent first use | `startOrCheckOperation` uses `REQUIRES_NEW` and the table has a unique index over key/operation/actor. It catches an insert integrity exception and attempts a reread, but there is no row-lock protocol around the existing-record path. PostgreSQL conflict/recovery behavior has not been exercised. |
| Submission serialization | `applyForJob` locks the parent job row, checks the durable ledger both before and after acquiring the lock, and writes the application, history, count, and ledger within one transaction. This serializes submissions for a job; it does not make the API cache and submission transaction atomic. |
| Failure | The controller records FAILED in a separate `REQUIRES_NEW` operation when submission throws. A different unexpired fingerprint still conflicts before FAILED retry handling. A crash after domain commit but before cache completion may leave PENDING; stale PENDING is reclaimable after five minutes and the ledger then guards an identical submission. |
| Response replay before expiry | COMPLETED cache record returns stored status, payload, and resource ID. The payload may contain personal application data. |
| Replay after expiry | The cache no longer returns its old response. The ledger looks up by job, user ID, and SHA-256 key hash. An unchanged request returns a response reconstructed from the current application; a changed request conflicts. If that application was hard-deleted, the service returns not found. |
| Hard delete | Candidate and admin deletion hard-delete the application row without deleting the ledger. The ledger does not have foreign keys to job, application, or user, so history survives those deletions. |

### Contract recommendation for review

Define the durable submission key identity as authenticated stable user ID + operation + target job + key, and bind a canonical request fingerprint to it. Same identity and same request should return the same durable outcome; same identity and changed request should conflict. Key reuse against another target should be explicitly either a new identity or a conflict, and that rule should not change at the 24-hour cache boundary. Keep the approved 24-hour response snapshot TTL as a cache/data-retention rule, separate from the durable deduplication rule.

This recommendation needs product approval because today's cache behavior conflicts cross-job key reuse during its 24-hour window while the ledger is job-scoped and permits reuse after expiry. The current durable ledger also cannot return the original outcome after hard deletion; it returns not found. To satisfy the previously approved “original result” intent after deletion, product must choose between retaining a minimal replayable outcome/tombstone, returning a stable deletion response, or revising the promise to apply only while the application exists. No API scope or response behavior change is made in WS1.8.

## Expiry, cleanup, and observability

`IdempotencyService` now uses a package-visible controllable `Clock` for time decisions. Access treats `expiresAt <= now` as expired. The derived cleanup query is now `deleteByExpiresAtLessThanEqual`, so cleanup includes records exactly at the boundary, matching access semantics. The 24-hour lifetime and hourly default cleanup cadence are unchanged.

The repository cleanup test verifies actual H2 persistence behavior: expired PENDING, FAILED, and COMPLETED records (including equality at the cutoff) are removed; a later expiry is retained. This confirms that current cleanup removes **all** statuses. Whether PENDING and FAILED records should be retained for diagnostics/recovery is not established by source or product requirements. Do not narrow cleanup to COMPLETED until their intended retention meaning and recovery needs are decided. Expired records may also be reclaimed on access before the scheduled cleanup runs.

`@EnableScheduling` is active on the application. The cleanup method's `@Scheduled` delay is configurable with `hyrrapp.idempotency.cleanup-interval-ms` and defaults to 3,600,000 ms; it is transactional. A focused test asserts this annotation/property and transaction declaration. No dedicated scheduler error handler, counter, metric, or alert was found. Spring's default scheduled-task exception behavior is not an operational alert; cleanup failure visibility is therefore absent. Concurrent cleanup/access is not reliably tested by the current mock/H2 setup and requires PostgreSQL contention testing. The timestamp column is `TIMESTAMP WITHOUT TIME ZONE`; nodes need consistent timezone/clock configuration.

## Durable ledger data and retention proposal

V74.1 creates a ledger with the following fields:

| Field | Purpose and data linkability |
|---|---|
| `job_id` | Groups a submission or aggregate with its job; linkable to a job record. |
| `application_id` | Locates the live application for replay; directly linkable while that row exists. |
| `applicant_user_id` | Scopes deduplication to an applicant; directly identifies/links an account. |
| `idempotency_key_hash` | Supports same-key lookup without storing the raw key; stable unsalted SHA-256 remains guessable/linkable. |
| `request_hash` | Detects materially changed request fingerprints without retaining the body; stable unsalted SHA-256 can be guessable for low-entropy payloads. |
| `record_type` | Distinguishes `BASELINE` aggregates from individual `SUBMISSION` rows. |
| `submission_count` | Adds the row's historical/submission contribution to cumulative count. |
| `submitted_at` | Records when the submission/baseline was recorded; may narrow the event to a person when joined with other data. |

The request body and raw key are not stored in the ledger. The table has no foreign keys by design, and no retention, anonymization, or erasure job is implemented.

The API cache and ledger have separate purposes and lifetimes: the cache temporarily stores raw key, actor email, and serialized response; the ledger preserves cumulative count and dedupe history. Hourly cache cleanup is eventual, so response payloads may outlive the 24-hour timestamp by up to the cleanup interval plus scheduler delay. V74.1 seeds one baseline row per current job using the greater of stored count and linked application rows; it cannot reconstruct historical hard-deleted rows or prove an inflated stored count was legitimate.

**Proposal for product/privacy/legal review (not applied):** retain row-level dedupe data while the application exists and for a proposed **30-day grace period after hard deletion**, then transactionally roll its count into a per-job aggregate baseline and remove `application_id`, `applicant_user_id`, key hash, and request hash. Keep the cumulative per-job aggregate for the life of the job/history requirement. The 30-day value is an engineering proposal for review, not an approved/legal retention period. V74.1 has no deletion timestamp, so implementation would first need to record the hard-delete/account-erasure event and define how it affects the grace window. After aggregation, an old key can no longer deduplicate or replay and may be reused; that consequence needs explicit product approval. If indefinite exact dedupe or replay is required, the linkable IDs/hashes need a documented purpose, access controls, and an approved retention exception. No legal-compliance conclusion is made here.

Decisions required: ledger retention duration; whether account deletion erases or pseudonymizes applicant links; whether job deletion permits retaining a non-identifying aggregate; key reuse after a retention purge; hard-delete replay/tombstone behavior; and whether PENDING/FAILED API cache rows are useful audit/recovery state. Do not delete ledger data or introduce an automatic retention period before approval.

## PostgreSQL readiness and safe execution plan

The six existing direct-PostgreSQL classes are `PostgresModule19BulkActionIntegrationTest`, `PostgresModule20SlaIntegrationTest`, `PostgresModule21DuplicateDetectionIntegrationTest`, `PostgresModule21IntegrationTest`, `WebhookRecoveryPostgresIntegrationTest`, and `WebhookDeliveryPostgresIntegrationTest` (27 declared test methods in WS1.7 inventory). The build has the PostgreSQL JDBC driver but no Testcontainers, Flyway, or Liquibase. H2 test configuration uses an in-memory database in PostgreSQL compatibility mode; it does not establish PostgreSQL DDL, lock, isolation, or migration behavior.

No Docker, `psql`, `pg_isready`, `postgres`, or `initdb` executable was available in the reviewed environment. The main application datasource defaults to localhost and was not contacted. The direct-PostgreSQL classes include fallback connection targets and credentials in test source; some tests create/drop tables. Their default target name is not proof that a database is disposable. They must not be run until CI supplies an explicitly isolated disposable instance and the actual host/database identity is verified. No database has been provisioned or contacted in WS1.8.

Minimum safe environment: PostgreSQL version matching the supported deployment; unique disposable database/container; credentials supplied by the test environment; explicit `test.postgres.url` / `test.postgres.user` / `test.postgres.password` or documented `TEST_POSTGRES_URL` and corresponding credentials; guard/assertion that the resolved target is the expected disposable database before any create/drop; network isolation from production; and retained logs/catalog evidence. Do not rely on source fallback connection values.

For V74.1, quiesce old writers; apply the reviewed manual migration chain through V68.1 and then V74.1 before deploying the new writer; inspect catalog columns, checks, partial unique indexes, baseline rows, and absence of FKs; test zero/matching/lower/higher/overflow baselines; reapply to establish intended repeatability; and capture rollback evidence. Then run same-job/different-applicant concurrency, same-key concurrency, same-key changed payload/target, no-key duplicate/reapplication, transaction failure after intermediate writes, cache expiry, hard delete/replay, and concurrent cleanup/access scenarios. Verify application/history/count/ledger rows and locks directly. Migration order, production schema parity, baseline accuracy, PostgreSQL constraint behavior, race outcomes, and transaction rollback remain unverified.

## Tests executed

Commands used the existing temporary Maven repository at `C:\Users\koram\AppData\Local\Temp\hirrapp-maven-repository` and the test profile's H2 database; no PostgreSQL selector was run.

- Focused selector: `IdempotencyServiceTest,ApiIdempotencyRecordCleanupRepositoryTest,JobApplicationControllerIntegrationTest,JobApplicationServiceTest,JobApplicationLifecycleIntegrationTest`.
- Final focused counts: **47 tests, 0 failures, 0 errors, 0 skipped** (12 idempotency unit tests, 1 H2 repository cleanup test, 9 controller tests, 9 service tests, 16 lifecycle tests). The initial repository-test attempt exposed missing test transaction handling, and the next attempt exposed H2 timestamp precision in a nanosecond fixture; both test setup issues were corrected before the passing run.
- Broad H2 selector excluding the six direct-PostgreSQL classes completed with Maven exit 0: **4,599 tests, 0 failures, 0 errors, 1 skipped, 539 Surefire reports**. The six excluded classes contain **27 declared test methods not run**; four annotations counted by a simple source search are `@TestInstance`, not test methods. The prior WS1.7 broad run (4,622 tests, 0 failures/errors, 3 skipped) is historical evidence, not a result of WS1.8.
- Direct PostgreSQL tests: **27 declared methods not run**. H2 results are not PostgreSQL verification.

## WS1 exit recommendation

Keep EA-15 partially remediated. Before WS1 exit, obtain product approval for stable key scope, behavior after application deletion, and ledger retention/erasure; determine whether expired PENDING/FAILED cache rows should be retained; add operational visibility for cleanup failures; and run V74.1 plus concurrent/replay/rollback scenarios on a verified disposable PostgreSQL instance. Until those gates close, do not claim durable original-result semantics across deletion, PostgreSQL readiness, or readiness for Module 06. **Module 06 remains NO-GO.**
