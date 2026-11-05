# Module 04: Data Ownership Implementation

**Status: PARTIALLY VERIFIED**  
**Assessment date: 2026-10-30**

## Decision

Use shared-database logical ownership as the safe current transition (Module 2 Option A). Treat separate logical PostgreSQL databases with distinct runtime roles (Module 2 Option C) as the next target, not as an implemented state. Do not move tables, create databases, or change connection targets in this module: the active database identity, its contents, schema search path, and service credentials cannot be verified from repository files alone. The migration would also break current physical foreign keys and monolith repository paths.

## Verified current architecture

* The monolith uses a PostgreSQL datasource with environment-based host/database properties. Its base configuration defaults to host port 5432, `ddl-auto: validate`, and SQL initialization mode `always` with `classpath:schema.sql`. Production and staging profiles use validation and disable SQL initialization.
* `docker-compose.yml` maps its local PostgreSQL container to loopback port 5432. The microservices Compose file maps a different PostgreSQL container to host port 5433 (container port 5432), creates the single database `hyrrapp_services`, and supplies the shared `postgres` role to the core backend, billing, and notification containers. No Compose command was run.
* Fourteen service artifacts exist. Seven have `src/main/resources/schema.sql`; these declare 47 unique table names. The remaining services use JPA mappings without a checked-in service schema file. Many service base profiles default to separate in-memory H2 databases with `ddl-auto: update`; some have `schema.sql` initialization configured. Billing and notification have production profiles that validate and disable SQL initialization. These profile defaults do not prove production database isolation.
* Seven service SQL files are unqualified. Static comparison found same-name tables in both monolith and service DDL for identity, profile, billing, notification, and recommendation. If both sets target the same PostgreSQL database/search path, `CREATE TABLE IF NOT EXISTS` may silently retain the first definition. This is a deployment risk, not a claim that these DDL files were executed together.
* The root schema contains 331 unique table names from 344 declaration lines (Module 1/2 reports count 346 `CREATE TABLE` matches). The 119 files under `src/main/resources/db/manual/` are version-named SQL but no Flyway or Liquibase dependency/runner was found. The monolith and selected services also use Spring SQL initialization for schema files.

## Ownership implementation found

`DatabaseOwnershipRegistry` declares 33 table descriptors across 10 logical domains. Only 29 descriptor names appear among the root schema's 331 unique table names; 302 root names are unregistered. Four descriptors (`refresh_tokens`, `job_form_definitions`, `workspace_entitlements`, `consumer_inbox`) were not found in the root DDL. Its `targetSchema` values are metadata: no active datasource schema, entity schema, or PostgreSQL role assignment applies them. `validateWriteOwnership` has no production caller found by static search, and unregistered tables are allowed by `isWritePermitted`.

The monolith includes 388 entity source files and 388 repository source files by annotation/interface scan. Module 1 identifies direct cross-domain repository injection. For example, `InterviewSchedulingServiceImpl` injects `JobApplicationRepository` and accesses billing entitlement service; the Module 1 audit also records application-to-jobs repository and jobs-to-billing calls. Extracted applications already has a jobs HTTP client, but monolith in-process paths remain. The full per-table reader/writer and native-SQL call graph is not complete; the ownership matrix marks unverified rows accordingly.

`MigrationRecoveryEngine` records migration ledger state and checkpoints. `DataReconciliationService` compares counts and orphan counts supplied by its caller; it does not query a source and target or move records. `SchemaIsolationStrategy` generates `CREATE SCHEMA` and `ALTER TABLE ... SET SCHEMA` strings but does not execute them. These are useful scaffolds, not evidence of isolated databases or completed migrations.

## Changes made in Module 4

* Corrected `DatabaseOwnershipGuardrailTest`'s stale expected latest manual migration from `V86_1` to the checked-in `V126_1`; the inventory assertions remain intact.
* Added six Module 4 architecture, ownership, migration, security, test-results, and verification reports. The ownership appendix enumerates declared root and service DDL table names and distinguishes registry metadata from active enforcement.

No datasource target, schema, database role, existing migration, business repository, or application record was changed. The evidence does not support a safe physical database split yet.

## Main blockers

1. Replace or stage the cross-domain foreign keys and in-process repository dependencies before moving their tables. Verified examples include `job_applications.user_id -> users.id`, `interviews.application_id -> job_applications.id`, and V68_1 constraints from applications to `job_postings` and `companies`.
2. Complete the reader/writer, JPA entity, native SQL, scheduled job, and event-consumer inventory for all 331 root table names and all service mappings.
3. Resolve duplicate service/monolith table definitions and establish the active source of truth per domain.
4. Provision and test per-service database identities, runtime credentials, migration credentials, backup/restore, monitoring, and connection limits only in an approved environment.
5. Bind versioned migrations to service owners and add table-specific reconciliation/cutover evidence. Existing ledger and reconciliation classes alone do not perform this work.

The localhost 5432 port and the checked-in PostgreSQL service mappings were left unchanged. No database connection or migration was executed.
