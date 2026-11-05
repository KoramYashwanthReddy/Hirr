# Module 48 — Database Migration Recovery & Expand-and-Contract Runbook

**Project:** HirrApp Enterprise Job Management & Recruitment Platform  
**Module:** 48 — Service Data Isolation, Event Consistency & Migration Recovery  
**Orchestration Service:** `com.hyrrapp.modules.persistence.migration.MigrationRecoveryEngine`  

---

## 1. Expand-and-Contract Migration Workflow

To support zero-downtime deployments and gradual service extraction, all schema migrations in HirrApp adhere to the four-phase **Expand-and-Contract** pattern.

```
+------------+       +-------------+       +------------+       +--------------+
|   EXPAND   | ----> |   MIGRATE   | ----> |   SWITCH   | ----> |   CONTRACT   |
+------------+       +-------------+       +------------+       +--------------+
  Additive DDL         Dual-write &          Reconcile &          Remove old
  columns/tables       checkpoints           switch I/O           structures
```

### 1.1 Phase 1 — Expand (Additive Changes Only)
- **Rules**:
  - Only additive operations are allowed (`ADD COLUMN`, `CREATE TABLE`, `CREATE INDEX`).
  - New columns MUST be nullable or have safe database default values.
  - Zero destructive statements (`DROP TABLE`, `DROP COLUMN`, `TRUNCATE`) are permitted (verified by `DatabaseOwnershipGuardrailTest.testNoDestructiveSqlInMigrations`).
  - The currently running application version remains 100% functional without referencing new structures.

### 1.2 Phase 2 — Migrate (Data Backfill & Durable Checkpointing)
- **Rules**:
  - Historical records are copied or transformed in bounded batches.
  - Progress is tracked via `MigrationLedgerEntity` recording `lastProcessedId` and `checkpointCursor`.
  - Batch transactions advance the checkpoint atomically with data mutation (`advanceCheckpoint`).
  - Duplicate execution is prevented by filtering queries: `WHERE id > :lastProcessedId ORDER BY id ASC LIMIT :batchSize`.

### 1.3 Phase 3 — Switch (Read/Write Cutover with Reconciliation Gate)
- **Rules**:
  - Application configuration or feature flags switch active reads/writes to the new schema or service.
  - Before cutover can be finalized, a mandatory reconciliation check is executed via `DataReconciliationService.reconcileTable()`.
  - If discrepancy count `> 0` or orphaned record count `> 0`, cutover is BLOCKED and flagged for `MANUAL_REVIEW_REQUIRED`.

### 1.4 Phase 4 — Contract (Safe Decommissioning)
- **Rules**:
  - Old columns or tables are removed only after confirming that zero active microservice instances or clients reference them.
  - Requires explicit rollback and recovery validation.

---

## 2. Failure Classification & Recovery Engine Protocol

The `MigrationRecoveryEngine` classifies every interruption or failure into one of five categories:

| Failure Category | Examples | Automated Action | Required Operator Action |
| :--- | :--- | :--- | :--- |
| `NONE` | Clean execution | Status = `COMPLETED` | None |
| `TRANSIENT_RETRYABLE` | Database lock wait timeout, temporary network drop, transient broker timeout | Status = `FAILED`, `canAutoResume() = true`. Safe for automatic resumption from checkpoint. | None if retries succeed. Monitor retry counter. |
| `DATA_CORRUPTION_MANUAL` | Record count mismatch, orphaned child references, integrity violation | Status = `MANUAL_REVIEW_REQUIRED`. Automatic retry strictly BLOCKED. | Investigate data discrepancies via `SuperAdminMigrationRecoveryController`. Resolve data issues manually before resuming. |
| `TARGET_CONFLICT_COMPENSATE` | Unique key violation in target table due to concurrent writes | Status = `FAILED`. Requires compensating cleanup of target duplicates. | Run compensating cleanup script; resume from checkpoint. |
| `SCHEMA_MISMATCH_BLOCKED` | Missing expected column, incompatible type alteration | Status = `MANUAL_REVIEW_REQUIRED`. Automatic retry strictly BLOCKED. | Deploy compatible schema migration; verify DDL before unblocking. |

---

## 3. Step-by-Step Operator Recovery Procedures

### 3.1 Scenario A: Process Crash / Unexpected Server Restart
- **Condition**: A worker node terminates abruptly during a batch migration.
- **System State**: The migration record in `migration_ledger_records` remains in status `RUNNING` or `FAILED`, with `lastProcessedId` safely recorded at the last committed batch.
- **Recovery Command**:
  ```http
  POST /api/v1/admin/migrations/{migrationId}/resume
  Authorization: Bearer <SUPER_ADMIN_JWT>
  ```
- **Engine Behavior**:
  1. Validates that `retryCount < maxRetries` and failure is retryable.
  2. Updates status to `RESUMING` and increments `retryCount`.
  3. Returns `ResumptionContext` indicating `lastProcessedId`.
  4. Worker resumes reading rows strictly where `id > lastProcessedId`. Zero rows are reprocessed or duplicated.

### 3.2 Scenario B: Reconciliation Discrepancy Failure
- **Condition**: Post-migration reconciliation detects missing records (`sourceCount != targetCount`).
- **System State**: Status is automatically set to `MANUAL_REVIEW_REQUIRED`.
- **Operator Procedure**:
  1. Inspect migration details:
     ```http
     GET /api/v1/admin/migrations/{migrationId}
     Authorization: Bearer <SUPER_ADMIN_JWT>
     ```
  2. Run detailed reconciliation check:
     ```http
     POST /api/v1/admin/migrations/data-ownership/reconcile
     Content-Type: application/json
     {
       "tableName": "user_documents",
       "sourceCount": 100,
       "targetCount": 95,
       "orphanedCount": 0
     }
     ```
  3. Identify missing source records and apply data repairs.
  4. Once reconciled, invoke complete endpoint to unblock phase transition.

### 3.3 Scenario C: Compensating Rollback
- **Condition**: Target schema proves unviable or migration strategy must be aborted.
- **Procedure**:
  ```http
  POST /api/v1/admin/migrations/{migrationId}/rollback
  Content-Type: application/json
  {
    "reason": "Aborting switch due to upstream consumer deprecation requirement"
  }
  ```
- **Engine Behavior**: Marks migration record as `ROLLED_BACK` and logs an immutable audit event in `super_admin_audit_logs`.
