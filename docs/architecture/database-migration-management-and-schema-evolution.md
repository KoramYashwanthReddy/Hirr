# HirrApp Architecture Specification: Database Migration Management & Schema Evolution

**Module:** 14 of 120  
**Phase:** Phase 3 — Service Contracts & Distributed Data Architecture  
**Status:** Approved & Implemented  
**Date:** November 2026  

---

## 1. Executive Summary & Architectural Invariant

Database migration and schema evolution in the HirrApp Enterprise Platform follow a **SQL-First, Version-Controlled, Immutable, Non-Destructive Expand-and-Contract Architecture**. In alignment with **ADR-0001** (Modular Monolith with Logical Isolation) and **ADR-0003** (PostgreSQL Central RDBMS with Schema and Package Boundaries), the database schema is the authoritative single source of truth.

Hibernate schema auto-generation (`ddl-auto: update` or `create-drop`) is **strictly prohibited** in all deployed environments. Instead, `spring.jpa.hibernate.ddl-auto` is locked to `validate`, ensuring that Java JPA entity mappings must strictly conform to the PostgreSQL relational DDL without runtime mutations.

---

## 2. Migration Framework & Strategy Selection

### 2.1 Repository Audit & Existing Conventions
An audit of the HirrApp repository revealed:
1. **Fresh Installation Baseline:** `src/main/resources/db/schema.sql` initialized with `spring.sql.init.separator=^^^` and `spring.sql.init.schema-locations=classpath:db/schema.sql`.
2. **Versioned Increments:** `src/main/resources/db/manual/` containing sequentially numbered scripts adhering to the Flyway convention: `V<major>_<minor>__<lower_snake_case_description>.sql` (tracking from `V1_1` up to `V230_1`).
3. **Migration Ledger Table:** `migration_ledger_records` and `support_migration_history` providing immutable checkpoint logs, failure tracking, and phase transitions.

### 2.2 Framework Decision
Rather than introducing competing migration tools or dual runtimes (such as layering Liquibase over an existing Flyway-convention SQL pipeline), HirrApp standardizes on the **SQL-First Versioned Migration Framework**:
- Scripts use native PostgreSQL DDL/DML.
- Idempotent execution via `IF NOT EXISTS` / `DO $$ BEGIN ... END $$;`.
- Checksums and execution metadata recorded in `support_migration_history`.

---

## 3. Versioning & Immutability Rules

1. **Unique Version Allocation:** Every migration script must have a monotonically increasing version tag: `V<major>_<minor>__<description>.sql`.
2. **Strict Immutability:** Once a migration script is committed and applied in any shared, staging, or production database, it is **strictly immutable**. Editing an existing migration file is an architectural violation.
3. **Forward-Fix Compensating Protocol:** Any bug, syntax error, or oversight in an applied script must be resolved by authoring a new forward migration (e.g., `V231_1`), accompanied by reconciliation notes.
4. **No History Tampering:** Modifying records in `migration_ledger_records` or `support_migration_history` is prohibited.

---

## 4. Expand-and-Contract Deployment Protocol

To support rolling deployments and eliminate deployment-time downtime, schema changes follow the four-stage Expand-and-Contract protocol:

```
  ┌────────────────────────────────────────────────────────┐
  │ 1. EXPAND                                              │
  │    - Add nullable columns or safe column defaults      │
  │    - Create new tables alongside legacy tables         │
  │    - Add non-blocking indexes (IF NOT EXISTS)          │
  └──────────────────────────┬─────────────────────────────┘
                             │
                             ▼
  ┌────────────────────────────────────────────────────────┐
  │ 2. TRANSITION                                          │
  │    - Deploy application version supporting both schemas│
  │    - Read from new columns with fallback to old        │
  │    - Dual-write where continuous sync is required      │
  └──────────────────────────┬─────────────────────────────┘
                             │
                             ▼
  ┌────────────────────────────────────────────────────────┐
  │ 3. BACKFILL                                            │
  │    - Run idempotent, bounded batch data migrations     │
  │    - Cursor checkpointing via migration_ledger_records │
  │    - No table locks; bounded transaction duration      │
  └──────────────────────────┬─────────────────────────────┘
                             │
                             ▼
  ┌────────────────────────────────────────────────────────┐
  │ 4. CONTRACT                                            │
  │    - Verify zero dependencies across active app nodes  │
  │    - Drop obsolete columns/tables in scheduled window  │
  │    - Requires point-in-time recovery backup            │
  └────────────────────────────────────────────────────────┘
```

---

## 5. Destructive Operations & Data Preservation Policy

1. **Destructive Statements Prohibited:** `DROP TABLE`, `DROP COLUMN`, and `TRUNCATE` are blocked in automated CI/CD pipelines and deployment scripts.
2. **Safe Backfilling:** When transforming existing records (e.g., migrating rewards to Hirr Credits), operations must:
   - Use bounded batch sizes (maximum 500 records per transaction).
   - Record progress in `migration_ledger_records`.
   - Never overwrite or discard unparseable rows without logging to error ledgers.
3. **Rollback Strategy Classification:**
   - `FORWARD_FIX_ONLY`: Default for additive DDL. Reverting the database is not performed; rolling back the application code is safe because all additions are backward compatible.
   - `COMPENSATING_SCRIPT`: Required for data mutations or state backfills.
   - `RESTORE_POINT`: Mandatory prerequisite for contract-phase table drops.

---

## 6. Compatibility Matrix & Multi-Version Support

| Application Version | Minimum Schema Version | Maximum Schema Version | Status | Expand/Contract Stage | Breaking Changes |
|---|---|---|---|---|---|
| `1.0.0` | `V1_1` | `V220_24` | `DEPRECATED` | CONTRACT | None |
| `1.1.0` | `V220_1` | `V227_1` | `ACTIVE` | TRANSITION | None |
| `1.2.0` | `V228_1` | `V230_1` | `ACTIVE` | EXPAND | None (Target Support Baseline) |

---

## 7. Migration Governance APIs & UI Center

- **REST Endpoints:** Secured under `/api/v1/support/migrations/*` requiring `ADMIN` or `SUPER_ADMIN` roles.
  - `GET /summary` — Migration engine and version metrics
  - `GET /catalog` — Registered migrations with filtering by domain, phase, and risk
  - `GET /{id}` — Deep metadata, rollback strategy, affected tables, and SQL preview
  - `GET /compatibility` — Application and database compatibility windows
  - `GET /validate` — Schema parity and entity-mapping verification
  - `GET /verify` — Automated non-destructive DDL and naming convention scan
- **UI Center:** Implemented at `frontend/app/admin/database-migrations/` and wired into the Admin Portal navigation.

---

## 8. Deferred Work & Module 15 Transition

- **Deferred to Module 15:** Transactional Outbox pattern, idempotent event consumer inbox, and distributed event delivery guarantees (`hyrrapp.events`).
- **Deferred to Module 106–115:** Disaster recovery cross-region failover, automated point-in-time database snapshot orchestrations, and full canary deployment pipelines.

