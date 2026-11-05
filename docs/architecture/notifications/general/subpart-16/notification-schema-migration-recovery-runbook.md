# Notification Schema Migration Recovery & Disaster Runbook

## 1. Overview & Purpose
This runbook provides actionable procedures for Site Reliability Engineers (SREs), Database Administrators (DBAs), and on-call engineers to diagnose, halt, remediate, and recover from failed schema migrations in HirrApp's `hyrrapp-notification-service`.

## 2. Recovery Principles
1. **Zero Database Wipe:** Never execute `DROP DATABASE`, `DROP SCHEMA`, or unqualified `TRUNCATE` against production/staging databases.
2. **Backward Compatibility Preservation:** Migrations are designed to be additive (Expand-Contract model). A failed step in an "Expand" phase does not break existing application traffic.
3. **Audit Trail Integrity:** All migration checkpoints are persisted to `notification_migration_checkpoints` and Flyway's `flyway_schema_history`.
4. **Idempotent Retries:** Remediation scripts must be idempotent and use `IF NOT EXISTS` / `ADD COLUMN IF NOT EXISTS` semantics.

---

## 3. Incident Classifications & Triage

| Severity | Symptom | Impact | Primary Action |
|----------|---------|--------|----------------|
| **P1** | Lock timeout on DDL; application queries blocked on table lock | High application latency / connection pool exhaustion | Terminate blocking DDL session; release advisory locks |
| **P2** | Migration failed during deployment startup (Pod CrashLoopBackOff) | Service unable to boot; previous pods still serving traffic | Halt deployment rollout; inspect migration logs; run repair |
| **P3** | Checkpoint integrity verification failed post-migration | Application functioning but metadata mismatch detected | Run manual validation query; reconcile schema checksum |

---

## 4. Triage & Step-by-Step Recovery Procedures

### Scenario A: Migration Fails During Spring Boot Startup (Flyway Lock / Error)

**Symptoms:**
- Pod logs display `FlywayException` or `Migration V... failed`.
- Service container terminates with exit code 1.

**Procedure:**
1. **Identify the exact failed statement:**
   ```bash
   kubectl logs <failed-notification-pod> -n hirrapp | grep -A 10 "Migration V"
   ```
2. **Inspect Flyway Schema History:**
   ```sql
   SELECT installed_rank, version, description, type, script, checksum, installed_by, execution_time, success
   FROM flyway_schema_history
   ORDER BY installed_rank DESC
   LIMIT 5;
   ```
3. **If the script failed halfway and `success = false`:**
   - Review whether any DDL was applied (PostgreSQL supports transactional DDL for most statements except `CREATE INDEX CONCURRENTLY`).
   - If PostgreSQL rolled back the transaction automatically, clean up the failed Flyway state:
     ```sql
     -- Verify failure record
     SELECT * FROM flyway_schema_history WHERE success = false;
     
     -- Remove failed row after verifying clean rollback
     DELETE FROM flyway_schema_history WHERE success = false AND version = '<failed_version>';
     ```
   - Alternatively, invoke Flyway repair tool or endpoint if configured.

### Scenario B: DDL Acquires Exclusive Lock and Causes Connection Starvation

**Symptoms:**
- Active database connections spike to pool maximum (`hikari.active_connections = max`).
- PostgreSQL query logs show `exclusive lock waiting on relation notification_events`.

**Procedure:**
1. **Find the blocking process:**
   ```sql
   SELECT pid, usename, client_addr, state, query_start, wait_event, query
   FROM pg_stat_activity
   WHERE wait_event_type = 'Lock' OR query ILIKE '%ALTER TABLE%'
   ORDER BY query_start ASC;
   ```
2. **Terminate the blocking migration process gracefully:**
   ```sql
   SELECT pg_cancel_backend(<pid_of_blocking_query>);
   ```
3. **If unresponsive, terminate forcefully:**
   ```sql
   SELECT pg_terminate_backend(<pid_of_blocking_query>);
   ```
4. **Post-Incident Remediation:**
   - Check `lock_timeout` setting. In PostgreSQL, ensure all DDL operations specify:
     ```sql
     SET LOCAL lock_timeout = '5s';
     ```
   - Add indices concurrently: `CREATE INDEX CONCURRENTLY IF NOT EXISTS`.

### Scenario C: Corrupted or Inconsistent Checkpoint Integrity

**Symptoms:**
- Health check endpoint `/api/admin/schema-governance/verify-integrity` returns `integrityPassed = false`.
- Checkpoint checksum does not match current catalog tables or expected columns.

**Procedure:**
1. **Run integrity verification via Admin API:**
   ```bash
   curl -X POST https://api.hirrapp.com/api/admin/schema-governance/verify-integrity \
     -H "Authorization: Bearer <ADMIN_JWT>"
   ```
2. **Inspect detected discrepancy:**
   - Look at the `issuesFound` array in the JSON response (e.g., missing column, invalid data type, missing index).
3. **Apply Compensating Additive Script:**
   - Author a hotfix migration (e.g., `V13_1__hotfix_missing_column.sql`) following the forward-only evolution policy.
   - Never modify or replace historical migration files that have already been applied to any environment.

---

## 5. Rollback vs Forward-Fix Decision Matrix

| Situation | Recommended Path | Rationale |
|-----------|------------------|-----------|
| Additive column/table migration failed before commit | **Retry Forward** | Clean transactional rollback occurred; fix syntax/permission and redeploy. |
| Additive migration partially committed (non-transactional DDL) | **Forward-Fix Script** | Author compensating idempotent migration rather than manual destructive rollback. |
| Destructive column drop attempted | **Prohibited** | Violates Expand-Contract policy. Restrict and deprecate column via JPA `@Transient` or ignore. |
| Production performance regression due to new index | **Drop Index Concurrently** | `DROP INDEX CONCURRENTLY IF EXISTS <idx_name>;` to relieve write lock contention without dropping tables. |

---

## 6. Verification Checklist Post-Recovery
- [ ] Flyway schema history shows all applied rows with `success = true`.
- [ ] `notification_migration_checkpoints` updated with recovery version and `integrity_status = 'PASSED'`.
- [ ] Notification service pod starts and passes liveness probe `/actuator/health/liveness`.
- [ ] Readiness probe passes `/actuator/health/readiness`.
- [ ] Test notification delivery executes end-to-end without SQL or JPA mapping exceptions.

