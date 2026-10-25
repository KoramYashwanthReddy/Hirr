# WS1.7 - Regression Failure Analysis and PostgreSQL Readiness

**Date:** 2026-10-22  
**Disposition:** The two WS1.6 billing test errors were caused by test security-context isolation. The isolated H2 Java suite now passes with six direct-PostgreSQL classes excluded. PostgreSQL readiness remains blocked.  
**Recommendation:** Module 06 remains NO-GO.

## Repository preservation

At inspection, `git status --short` reported 822 entries. The worktree already contained the WS1.5/WS1.6 implementation and extensive unrelated work. No reset, clean, stash, revert, commit, push, deployment, or database connection was made. WS1.7 changes are limited to the billing security test fixture and this report plus related audit notes.

## WS1.6 error analysis

The saved Surefire XML for `PremiumSecurityAndAbusePreventionTest` recorded two errors (not assertion failures):

| Test | Exception path | Setup and intended behavior |
|---|---|---|
| `testExpiredOrCanceledSubscriptionFailsClosed` | `UnauthorizedException: Authentication is required to access subscription features` at `EntitlementSecurityEvaluator.resolveCurrentUser:70` → `hasCompanyEntitlement:138` → test line 361. | The test stubs `recruiter@acme.com` and sets a `UsernamePasswordAuthenticationToken` with `ROLE_RECRUITER`, then expects `false` for an expired subscription. |
| `testUserRoleDoesNotGrantEntitlementDirectly` | Same exception path, then test line 382. | The test stubs the same recruiter and authenticated role token, then expects `false` when role membership alone does not provide paid entitlement. |

`resolveCurrentUser` rejects a missing, unauthenticated, nameless, or anonymous principal before it looks up the user or evaluates company membership/subscription. The stack trace does not identify which authentication predicate failed at runtime. The tests' recruiter fixture is enabled; their role and company setup is not the source of this exception. Both methods passed individually, the whole 21-test class passed by itself, and the five related billing security classes passed together. The errors reproduced in the 4,622-test broad run before the fix.

The suite uses `forkCount=0`, so test classes share the Maven JVM. `PremiumSecurityAndAbusePreventionTest` previously mutated the current `SecurityContext` in its nested tests without resetting it for each test or clearing it afterward. The fixture now installs a fresh empty context in the outer `@BeforeEach` and clears it in `@AfterEach`. The entitlement implementation and the two `assertFalse` expectations were left unchanged. After this change the class passed 21/21, the five related billing security classes passed 99/99, and the broad suite completed with zero errors. This supports test-state leakage as the cause; no entitlement-policy defect was demonstrated.

The only earlier WS1.6 production-code change in this scope is in the company API idempotency service. It has no call path to `EntitlementSecurityEvaluator` or `SecurityContextHolder`; the tests had been reported as failing after that change, but source inspection found no causal link. No completed broad run immediately before WS1.6 is available to prove the errors predated it. The broad green rerun after isolating the fixture resolves the reported regression without changing application security behavior.

## Idempotency expiry review

- `ApiIdempotencyRecord.expiresAt` is set to 24 hours when a new operation starts and when an expired/failed/stale operation is reused. On access, `expiresAt <= LocalDateTime.now()` clears the old response status, payload, resource ID, and error, then starts a new `PENDING` window. The comparison treats equality as expired. The existing regression exercises an already-expired record and verifies response clearing; it does not freeze time or test exact equality.
- Time comes directly from `LocalDateTime.now()` rather than an injected clock. New-record and stale/failed retry timestamps use multiple `now()` calls, so the expiration is approximately 24 hours from record creation, with a small timestamp-call difference. No clock-controlled test currently proves the exact boundary or behavior across different host time zones. The SQL column is timestamp-without-time-zone; production nodes must use a consistent clock/time-zone configuration.
- `@EnableScheduling` is present on the application class. The hourly job uses `hyrrapp.idempotency.cleanup-interval-ms`, defaulting to 3,600,000 ms. No profile-specific override or scheduling disablement was found. The regression verifies delegation to the repository, not Spring scheduler invocation or database deletion behavior.
- Cleanup invokes `ApiIdempotencyRecordRepository.deleteByExpiresAtBefore(now)` inside a transaction. The repository is typed only to `ApiIdempotencyRecord`/`api_idempotency_records`; it cannot delete `JobApplicationSubmissionLedger` rows. It deletes all expired API-idempotency statuses, including `PENDING` and `FAILED`, as well as completed response snapshots. Only expiry filtering is explicit. The job-submission ledger protects count/idempotency after API-cache deletion, but equivalent durable guards do not exist for every API operation using this shared service.
- No custom scheduler error handler was found. Spring's default scheduled-task error handling logs and suppresses task exceptions so later executions can continue; there is no explicit metric or alert for cleanup failure. H2 unit tests do not exercise a cleanup/access race. PostgreSQL locking and transaction behavior remain unverified.
- The API cache table stores the raw idempotency key and actor email, plus a SHA-256 request fingerprint and serialized response payload. Its 24-hour expiry bounds the intended lifetime of cached response data, subject to cleanup execution. The hourly cleanup is an eventual deletion, not an exact 24-hour erasure deadline.

## Durable submission-ledger retention and replay

`job_application_submission_ledger` retains `job_id`, nullable `application_id` and `applicant_user_id`, SHA-256 idempotency-key and request hashes, record type, submission count, and timestamp. It does not store the raw key or request body. The key/request hashes are stable, unsalted digests; low-entropy values may be susceptible to guessing, and the numeric identifiers remain linkable personal data. The manual V74.1 schema deliberately has no foreign keys, so application, account, or job deletion does not erase a ledger entry. No ledger retention, pseudonymization, or erasure process is implemented or approved.

The response cache and durable ledger have separate lifetimes. Within the 24-hour API-cache window, the original serialized response can replay even if the application has since been hard-deleted. After expiry, the submission service checks the ledger: if the application still exists it reconstructs the current response; if the application was deleted it returns not found. Thus exact original-response replay is not guaranteed after expiry or deletion, despite the original product wording approving replay of the original result.

During the API-cache window, the shared key/op/actor record rejects a different request. Once that record expires, it is reset and permits a new attempt. The permanent ledger uniqueness scope is `(job_id, applicant_user_id, SHA-256(key))`; for the same job/applicant it replays an identical request or conflicts on a changed request. The same key can therefore identify a different job submission after the 24-hour cache window. Product must confirm whether idempotency keys are intentionally time-bound and job-scoped, and whether hard-deleted submissions should replay a tombstone/original outcome or return not found. No retention or key-scope changes were made.

## PostgreSQL availability and safe verification plan

`docker`, `psql`, `pg_isready`, `postgres`, and `initdb` are unavailable. `pom.xml` has the PostgreSQL JDBC driver but no Testcontainers, Flyway, or Liquibase dependency. The test profile selects isolated in-memory H2 in PostgreSQL compatibility mode; the main datasource defaults to `localhost:5432/HyrrApp`. That default was not contacted. No migration or PostgreSQL test was run.

The safe next step is to obtain an explicitly disposable PostgreSQL instance in Docker-capable CI or a dedicated test environment, with a unique database/container identity and credentials supplied by that environment. Before execution, verify the target identity and isolation; do not use the main datasource default. Then:

1. Quiesce old application writers; apply the documented migration chain through V68.1, then V74.1, before deploying the new writer.
2. Inspect the PostgreSQL catalog for column types, checks, partial unique indexes, baseline uniqueness, lookup index, and deliberate absence of FKs. Exercise baseline jobs with zero, matching, lower, higher, and over-`INTEGER` counts; confirm the over-limit case rolls back. Reapply V74.1 and verify repeat behavior.
3. Run concurrent same-job submissions by different applicants, concurrent same-key submissions, different-job submissions, changed-payload/target retries, and no-key active duplicate/reapplication cases. Record HTTP results, conflicts/retries, application rows, ledger rows, and counters.
4. Inject a failure after intermediate writes and verify application, status history, count, and ledger all roll back. Test replay after API-cache expiry, hard deletion before and after expiry, and final historical counts.
5. Use only that disposable instance for cleanup/deletion or reset operations. Preserve its logs and catalog/test evidence with the migration revision and exact database target.

## Verification results

- The two reported methods were run individually: 1 test each, 0 failures/errors/skips, Maven exit 0.
- `PremiumSecurityAndAbusePreventionTest` after fixture isolation: 21 tests, 0 failures/errors/skips, Maven exit 0.
- Related billing security batch (`PremiumAndProEntitlementFoundationTest`, `SubscriptionEntitlementEngineSecurityTest`, `SubscriptionApiAuthorizationAndOwnershipSecurityTest`, `BillingSecurityTestingAndThreatModelValidationTest`, and the affected class): 99 tests, 0 failures/errors/skips, Maven exit 0.
- Related application/idempotency batch (`JobApplicationControllerIntegrationTest`, `JobApplicationServiceTest`, `JobApplicationLifecycleIntegrationTest`, `IdempotencyServiceTest`, and the five billing classes): 142 tests, 0 failures/errors/skips, Maven exit 0. These use the H2 test profile. This combined batch ran before the fixture-only cleanup; the final broad run after cleanup included the same classes.
- Final broad Maven H2 run: **4,622 tests, 0 failures, 0 errors, 3 skipped, 544 Surefire reports; Maven exit 0.** Six direct-PostgreSQL classes were excluded for unverified database targets: 27 declared `@Test` methods were not run. The broad run is not PostgreSQL verification.
- No PostgreSQL schema/catalog, migration, locking, concurrency, rollback, or deletion behavior was tested. H2 results do not close those gates.

The first non-elevated targeted invocation stopped during Maven test compilation because javac could not read the cached Spring Boot JAR; it ran zero tests. The same command rerun with access to the existing temporary Maven repository compiled and passed. Successful command selectors were `-Dtest=PremiumSecurityAndAbusePreventionTest$ServerSideEntitlementEnforcementTests#testExpiredOrCanceledSubscriptionFailsClosed`, the corresponding `#testUserRoleDoesNotGrantEntitlementDirectly`, `-Dtest=PremiumSecurityAndAbusePreventionTest`, the five-class billing selector above, and the broad selector `-Dtest=*,!PostgresModule19BulkActionIntegrationTest,!PostgresModule20SlaIntegrationTest,!PostgresModule21DuplicateDetectionIntegrationTest,!PostgresModule21IntegrationTest,!WebhookRecoveryPostgresIntegrationTest,!WebhookDeliveryPostgresIntegrationTest`.

**Module 06: NO-GO.** PostgreSQL migration/concurrency evidence, historical baseline review, submission-ledger privacy/retention policy, and confirmation of post-expiry key/replay semantics remain outstanding.
