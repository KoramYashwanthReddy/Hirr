# WS1.5 - Job Application Counter Consistency Implementation

**Date:** 2026-10-22  
**Disposition:** implementation complete in the worktree; PostgreSQL verification remains open.  
**Product decisions:** the user approved a cumulative successful submission counter, durable history through hard deletion, and idempotency-key replay of the original response.

## Approved behavior

- `applications_count` measures successful application submissions for a job over time. Each new application row increments it once in the same transaction. Withdrawal, rejection, hiring, reopening, and deletion do not decrement it. A new valid submission after withdrawal or rejection is a new counted submission.
- A retry with the same `Idempotency-Key`, job, actor, and request returns the prior result. Reusing that key for a different request is a conflict. The header remains optional for old clients.
- The durable ledger retains history after application, user, or job hard deletion. It stores internal numeric applicant IDs, hashes of idempotency keys and request payloads, submission count, job/application IDs, and timestamp; it does not copy the application response or its PII.

## Implementation

- `JobApplicationServiceImpl.applyForJob` locks the parent `job_postings` row with `PESSIMISTIC_WRITE` before checking active duplicates and incrementing the count. Same-job writes serialize; different jobs can proceed independently. It checks a key before and after acquiring the lock to cover a same-key request waiting for the first transaction.
- The application, initial status history, counter update, and `SUBMISSION` ledger row are written in the same transaction. The ledger's partial unique indexes protect keyed submissions and application association. Per-job locking also makes the existing active duplicate check serialize same-candidate submissions.
- `@DynamicUpdate` limits unrelated job-field updates from writing a stale count column after another transaction increments it. This relies on the inspected job writers using managed entity updates; PostgreSQL concurrency verification remains required.
- Both application submission controller routes accept optional `Idempotency-Key`, preserve existing paths/statuses, and use the existing API idempotency record to cache the complete response for its configured 24-hour window. The permanent ledger remains the duplicate/count authority after that cache expires. After expiry, the ledger can reconstruct the current application response while the application remains; if the application was hard-deleted, keyed replay returns not found. Exact response replay therefore lasts for the API cache period.
- The ledger deliberately has no foreign keys so deletion does not erase history. This retains a numeric applicant identifier after user deletion; the product's retention/privacy policy must govern ledger retention and any legal erasure requirements.
- `V74_1__cumulative_job_application_submission_ledger.sql` creates the table/indexes and seeds one `BASELINE` record per existing job. Baseline count is `GREATEST(existing stored counter, currently linked application rows)`. Existing larger values are preserved because prior deleted rows and forged historical counts cannot be reconstructed. The script is manual and must be applied after V68 and before deploying the writer. The equivalent schema block is in `schema.sql`.
- Historical counters are therefore conservative but not historically provable. Read-only post-deployment reconciliation:

  ```sql
  SELECT j.id AS job_id,
         j.applications_count AS stored_count,
         COALESCE(SUM(l.submission_count), 0) AS ledger_count
  FROM job_postings j
  LEFT JOIN job_application_submission_ledger l ON l.job_id = j.id
  GROUP BY j.id, j.applications_count
  HAVING j.applications_count IS DISTINCT FROM COALESCE(SUM(l.submission_count), 0);
  ```

  Report drift before any repair and coordinate repairs with active submission traffic.

## Regression coverage and verification

- The lifecycle service regression asserts a successful application increments the stored count and writes one ledger record, and a same-key replay does not save another application or increment again.
- The Spring/H2 controller integration regression submits twice with one key, asserts both responses identify the same application, and verifies one application, one ledger row, and a count of one. It then hard-deletes the application and verifies the ledger and count remain; a retry inside the 24-hour response-cache window replays the original response. The test supplies required published-form answers from the test context.
- Focused Maven runs passed on 2026-10-22 with H2 and Redis disabled. The final rerun after the hard-delete assertion passed the controller integration class (9 tests) and service class (9 tests), with zero failures/errors. The earlier focused lifecycle selection also completed its lifecycle dynamic test cases; admin controller (3 tests) and mapper (6 tests) reports passed. No PostgreSQL tests were run.
- A full Maven run was started but not completed: it reached a test that declares the `dev` profile, so execution was interrupted to inspect the datasource before proceeding. Its Surefire report confirms that test context connected to `jdbc:h2:mem:hyrrapp_test`; it did not establish a completed full-suite result.
- PostgreSQL tooling/service was unavailable (`docker`, `psql`, and `pg_isready` not found; no database environment variables). No DB was contacted. H2 does not establish PostgreSQL row-lock behavior, manual migration validity, cross-transaction uniqueness, or concurrent same-job/different-job behavior. Run the migration and a concurrency/rollback suite on a newly provisioned disposable PostgreSQL instance before claiming production DB verification.
- The worktree was already highly dirty (814 short-status entries at inspection); no pre-existing changes were reset, stashed, or committed.

## Remaining gates

- PostgreSQL migration execution and concurrent same-job, different-job, same-candidate, retry, and rollback verification on a disposable instance.
- Historical baseline review against real data. The pre-migration stored count can contain forged or stale values and missing hard-deleted application history.
- Define the durable ledger's retention and privacy-erasure handling for numeric applicant IDs and long-term key/request hashes.
- Run the full Java suite only with a verified isolated datasource for every test profile; the current full-suite selection includes a `dev`-profile test.

**Module 06: NO-GO.** This implementation does not establish a clean release baseline, PostgreSQL behavior, deployed migration state, independently owned data, or authorization for service extraction. Keep HirrApp as a modular monolith pending those reviews.
