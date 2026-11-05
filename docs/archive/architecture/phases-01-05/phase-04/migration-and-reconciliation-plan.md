# Module 04: Migration and Reconciliation Plan

## Scope and current decision

Current state remains a shared-database transition. Module 2's target is separate logical databases and distinct users, but the repository still contains monolith cross-domain references and a Compose service database shared by several containers. No source/target PostgreSQL pair was identified and verified as disposable in this task. Therefore this plan is approved for preparation only; no data copy, DDL migration, cutover, or rollback was executed.

## Per-domain migration gates

Apply the following sequence independently to each owner-approved table set. Do not begin the next phase until its evidence is recorded in a migration change request and the target is confirmed disposable or approved.

1. **Inventory and freeze ownership.** Identify exact source database/schema, owner, all readers/writers, primary/unique keys, foreign keys, triggers, views, scheduled jobs, event consumers, PII classes, and current migration version. Capture configuration without recording secrets. Confirm backup and tested restore for the exact source and target.
2. **Expand.** Provision an empty target logical database and dedicated runtime/migration roles through reviewed infrastructure migrations. Add compatible columns/tables/constraints. Preserve old objects and existing app behavior. Never bind the target to port 5432 in tests; keep the protected developer service untouched.
3. **Backfill.** Copy deterministic batches keyed by immutable primary key, preserving IDs and timestamps. Make retries idempotent and record per-table checkpoints. Do not dual-write unrelated service databases synchronously. If changes during backfill must be captured, use an explicitly designed transactional outbox/change-capture path with replay deduplication.
4. **Reconcile.** Compare total and partitioned record counts, primary-key sets, uniqueness, nullability, check constraints, foreign-key or logical-reference orphans, domain invariants, and update watermarks. Use aggregate or hashed identifiers in reports; never export candidate or account PII to Markdown or build logs. A count match alone is insufficient.
5. **Read transition.** Compare source and target reads in shadow mode. Record mismatch rates without changing user-visible responses. Switch one read path at a time and retain the source as the rollback authority.
6. **Write transition.** Route writes to one authoritative owner only. Verify idempotency, outbox delivery, replay handling, permissions, and compensation for multi-service workflows. Do not allow concurrent independent writers to the same mutable table.
7. **Cutover and recovery.** Use a reversible routing/configuration switch. Define measurable acceptance thresholds and an on-call owner. If checks fail, route traffic back while the old source remains complete; reconcile writes made after cutover before retry. Do not restore a stale backup over a live database.
8. **Contract.** Remove old constraints/columns only in a later authorized release after telemetry proves no old readers/writers remain, backups are restorable, and the owner signs off. This module makes no contract changes.

## Known dependencies and ordering

* Identity (`users`) and company (`companies`) must be established before domains that reference them. Preserve IDs; never copy identity data into a service-owned shadow table as an independent source of truth.
* Job and company references in applications, and application references in interviews, are physical in the monolith today. Convert consumers to stable scalar IDs plus authenticated APIs/events and consistency checks before moving tables.
* Job publishing and quota consumption currently cross a business transaction boundary. Use owner-local transactions, idempotent requests, and a durable outbox/saga contract before splitting their storage; do not assume a distributed ACID transaction.
* Interview scheduling reaches into the applications repository in the monolith. Replace that dependency with an owner API/event projection and define freshness/authorization guarantees before extraction.
* Configuration/secret management, service-to-service identity, durable event delivery, operational monitoring, and backup practices are prerequisites in later roadmap work (including Modules 6, 7, 9, and 10). Do not claim the database cutover is complete until those gates are met.

## Reconciliation evidence and implementation limit

The repository has a `migration_ledger_records` entity/repository and a `MigrationRecoveryEngine`, but the engine records lifecycle/checkpoint state rather than copying rows. `DataReconciliationService` accepts counts and orphan counts as arguments; it does not run source/target SQL. `SchemaIsolationStrategy` only generates DDL strings. No scripts in this task were executed against a database.

Existing manual SQL migration files are kept unchanged. Static guardrails found 119 versioned scripts and no matched `DROP TABLE`, `DROP COLUMN`, or `TRUNCATE` tokens in that manual directory. The root `schema.sql` does contain `ALTER TABLE ... DROP CONSTRAINT IF EXISTS` clauses and has SQL-init enabled in its base profile; it was not run. A generic recovery script also contains `pg_restore --clean`, and the integrity script contains state-changing `UPDATE` statements despite its name. Neither script is a per-migration rollback and neither was executed.

## Recovery requirements before first live migration

* A source-consistent backup and a restore rehearsal against an identified isolated target.
* A per-domain forward migration and a reviewed recovery/compensation procedure; do not edit existing migration history or checksums.
* A checkpointed, idempotent backfill with row-level error quarantine and privacy-safe operational logs.
* Reconciliation queries reviewed against real table definitions and run read-only first.
* An explicit stop/rollback owner, traffic switch, write-freeze or event replay policy, and a method to reconcile post-cutover writes.

No migration candidate currently has enough verified access-path and environment evidence for cutover approval. The exact blocker is the unverified live database identity plus unresolved physical references and broad monolith access.
