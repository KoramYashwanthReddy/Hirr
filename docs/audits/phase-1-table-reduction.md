# Phase 1: table inventory, ownership, and retirement gates

## Purpose

Phase 1 establishes a production-backed inventory and a safe candidate set before any table is merged or dropped. It covers the whole deployed PostgreSQL estate, including the core backend and service applications. Repository SQL files alone do not establish which tables exist in production or whether those tables are still in use.

## Current repository evidence

- `src/main/resources/db/schema.sql` declares 495 distinct core tables.
- The working-tree `src/main/resources/db/migration/V1__core_schema_baseline.sql` also declares 495 distinct core tables. It is a clean-install baseline, not evidence of the production table count.
- The repository has 382 historical core scripts under `src/main/resources/db/manual/`; these are not automatically applied by the documented Flyway setup.
- Static scanning found 1,111 explicitly named `@Table` mappings in core Java source. This count includes tables supplied by later/domain migrations and does not prove that every mapping exists in a specific database.
- The local microservices compose configuration currently points multiple service applications at the same PostgreSQL database. Repeated table names across service baselines/entities therefore need ownership and runtime-schema review; they must not be treated as disposable duplicates by name alone.
- A user-provided pgAdmin screenshot shows `COUNT(*) = 1,124` for `public` base tables. The accompanying statistics export identifies database `HyrrApp`, PostgreSQL `18.4`, and collection time `2026-11-22 08:28:31+05:30`. The count is confirmed for that connection at screenshot time; per-table exact counts, other schemas, and a trustworthy application-usage window remain outstanding.
- A user-provided FK export contains 946 constraints: 429 distinct referencing tables and 164 distinct referenced tables, for 481 tables in the FK graph. Assuming the export is from the same database snapshot as the 1,124-table count, 643 public tables do not appear on either side of a declared FK. This is only a structural fact; it does not classify those tables as unused or safe to merge.
- A user-provided PostgreSQL statistics export contains 1,000 distinct `public` tables and ends at `support_troubleshooting_flows`, while the confirmed total is 1,124. It is therefore incomplete for the full inventory.
- In that 1,000-row export, `n_live_tup`, `n_dead_tup`, and insert/update/delete counters are all zero, `stats_reset` is blank, and every table has `seq_scan = 2`. Eighty-four tables have nonzero `seq_tup_read`. These are estimates/cumulative statistics, not exact row counts; the sequential scans are consistent with inventory scans and cannot be used as application-usage evidence. The export shows nonzero tuple reads and nontrivial table sizes for some tables, so it does not establish that the database is empty.

The numeric gap between the screenshot's live count (1,124) and the current core baseline count (495) is 629 tables. This is a count comparison, not a table-by-table reconciliation: it does not establish which tables are missing, obsolete, or safe to remove. The exports so far do not contain a complete per-table exact row count and trustworthy usage window. No table is approved for deletion by this inventory document.

## Inventory procedure

1. Produce a sanitized, restorable production snapshot and record its source timestamp, PostgreSQL version, database/schema list, and migration history. Do not include row contents, credentials, or PII in the inventory artifact.
2. Run [`scripts/database/phase1_inventory.sql`](../../scripts/database/phase1_inventory.sql) in pgAdmin Query Tool against the snapshot. It creates a session-local temporary table to collect exact counts and reports relation ownership, sizes, indexes, and foreign-key edges. Exact counts scan every table; do not run it on the production primary.
3. Run [`scripts/database/phase1_live_stats.sql`](../../scripts/database/phase1_live_stats.sql) on the production primary to capture activity counters, table estimates, and the database statistics reset time. This query reads catalogs/statistics without scanning table contents. Counters are since-reset and are not a complete historical usage log; a zero scan count is not a deletion signal by itself. Replica-side counters must not substitute for primary application-usage counters.
4. For each table, map all declarations and consumers: clean-install baseline, Flyway/manual/service migrations, JPA entities, repositories, native SQL, scheduled jobs, API/event handlers, reporting, operations scripts, and external integrations.
5. Assign one accountable service/module owner and a lifecycle/retention class. Record production row count, dependent objects, tenant scope, data sensitivity, retention/legal-hold requirements, read/write activity evidence window, and candidate action.
6. Classify each table as `retain`, `merge candidate`, `retire candidate`, or `unknown`. The table owner and data/compliance owner must sign off on any candidate; `unknown` remains retained.

## Candidate decision rules

- Same name in separate service schemas/databases is not a duplicate. Same name in a shared physical schema with multiple writers is an ownership defect requiring an explicit single-writer decision.
- Similar names or overlapping fields are not sufficient evidence to merge. Prove equivalent keys, row meaning, tenant scope, uniqueness, foreign keys, retention, and transaction boundaries first.
- Empty estimates, zero scans, stale `last_analyze`, or absence of a `JpaRepository` are not sufficient evidence to drop a table.
- Never combine financial ledgers, security/audit evidence, privacy requests, legal holds, or records with independent locking/retention rules just to reduce the count.
- Keep historical manual migrations immutable. Correct current clean-install baselines separately, and use a new versioned forward migration for databases that already exist.
- Prefer expand-and-contract: stop new writes, deploy code that no longer depends on the source, backfill and reconcile any merge, observe through the agreed rollback window, then remove the old object in a later migration. Do not use `CASCADE`.

## Per-change release gates

Before a migration is approved, its change record must include:

- exact source and destination table names, owners, columns, constraints, indexes, and row counts from the same snapshot;
- deterministic merge keys and explicit conflict rules, including duplicate, null, orphan, and tenant-isolation handling;
- retention/legal review and a tested backup/PITR restore point;
- compatibility rollout order, feature/API fallback, migration lock and duration estimate, and a bounded maintenance/online-DDL plan;
- pre/post reconciliation queries proving row counts, key coverage, financial totals where applicable, foreign-key integrity, and no cross-tenant movement;
- an operational abort threshold, monitoring window, rollback or forward-recovery procedure, and a second-person approval.

Every migration must be rehearsed on a recent production-sized restore using the same PostgreSQL major version. Verify both fresh-install behavior and upgrade-from-current-schema behavior; Hibernate `validate` alone does not prove data correctness or Postgres-specific migration behavior.

## Phase 1 exit criteria

Phase 1 is complete only when every production table has an owner, purpose, exact row count, usage-evidence window, dependency map, retention classification, and signed disposition; the verified baseline is reconciled with application/service migration histories; and each approved retirement has a tested migration and recovery procedure. The numeric reduction target is recalculated from this verified baseline rather than assumed from source-file counts.
