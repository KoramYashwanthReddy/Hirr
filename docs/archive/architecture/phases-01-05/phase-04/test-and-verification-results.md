# Module 04: Test and Verification Results

**Environment:** Windows 11 x64; Java 21.0.12; Maven Wrapper 3.9.16.  
**Date:** 2026-10-30, Asia/Calcutta.

## Commands and results

| Command/check | Exit | Result |
|---|---:|---|
| Static DDL/config inventory (`rg`, PowerShell text inspection) | 0 | Root schema: 344 anchored declaration lines, 331 unique names; 7 service `schema.sql` files, 47 unique names; 119 manual migration SQL files. No database was contacted. |
| `mvnw.cmd -B -Dtest=DatabaseOwnershipGuardrailTest,PostgresTestEnvironmentSafetyTest test` before assertion correction | 1 | 21 tests, 1 failure, 0 errors, 0 skipped. `testMigrationMonotonicOrdering` expected latest major 86 but repository contains major 126. Other 20 checks passed. |
| `mvnw.cmd -B -Dtest=DatabaseOwnershipGuardrailTest test` after correcting that stale assertion | 0 | 14 tests, 0 failures, 0 errors, 0 skipped. Includes migration naming/order, no matched destructive tokens in manual migrations, ownership metadata, port-5432 safety, stateless gateway/common checks, and generated DDL string tests. |
| `mvnw.cmd -B -Dtest=DatabaseOwnershipGuardrailTest,PostgresTestEnvironmentSafetyTest test` after correction | 0 | 21 tests, 0 failures, 0 errors, 0 skipped. The additional safety class exercises URL classification and opt-in flags. No `PostgresTestEnvironment.isAvailable()` call, PostgreSQL connection, container start, or migration was made. Testcontainers emitted Docker capability-discovery logs only. |
| `git diff --check` | 0 | No whitespace errors in the final changes. Existing Module 3 files remain present in the working tree. |

The test-only change updates the stale expected migration major from 86 to 126; it does not remove a check or broaden the accepted range. The guardrail suite's non-destructive SQL scan checks the manual migration directory, not root `schema.sql`.

## Database safety and migration validation

No PostgreSQL host/port/database was connected. No Docker Compose database was started. No SQL migration, schema initialization, restoration, reconciliation update, backup, or database-role change was executed. Port 5432 remains unchanged in the repository. The final passing tests are static/unit safety checks; they do not prove PostgreSQL DDL, connection credentials, database-per-service isolation, or a data migration.

Static review found 119 versioned manual SQL scripts and no `DROP TABLE`, `DROP COLUMN`, or `TRUNCATE` token in that directory. The base root `schema.sql` contains `ALTER TABLE ... DROP CONSTRAINT IF EXISTS`; because root base SQL initialization is enabled, do not run it against an unverified target. The generic integrity/restore scripts also contain state-changing SQL/restore behavior and were not executed.

## Unverified or blocked

* Active host, port, database, schema/search path, profile, and live data were not verified; no integration test was pointed at PostgreSQL.
* No service-specific PostgreSQL role or logical database exists in the inspected Compose configuration; a shared DB role is used there.
* No reconciliation ran because there is no approved source/target pair.
* Per-table entity, repository, JDBC/native query, scheduled job, and transaction ownership remains incomplete for 331 root names and 74 service entity files.
* The current ownership registry's unknown-table allow behavior and lack of repository enforcement remain open risks.
