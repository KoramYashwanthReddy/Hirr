# HirrApp Notification Service — PostgreSQL Disaster Recovery & Restoration Runbook

## 1. Scope & Invariants
This operational runbook governs disaster recovery, replica promotion, point-in-time recovery (PITR), and data reconciliation for the **HirrApp Notification & Delivery Service** PostgreSQL database.

### Strict Safety Invariants
- **Port Invariant**: All PostgreSQL instances operate on standard port **5432**.
- **Non-Destructive Invariant**: Operators must NEVER execute unverified `DROP DATABASE`, `TRUNCATE`, or wide unchecked `DELETE` statements.
- **Authority Check Invariant**: Never promote a replica without verifying that the primary node has been fenced or isolated to prevent split-brain write divergences.

## 2. Emergency Assessment & Diagnostic Workflow
When a database failure alert fires (e.g. `PostgreSqlUnreachableAlert`, `ReplicationLagSpikeAlert`):

```bash
# 1. Probe connectivity to port 5432
pg_isready -h primary-db.notification.hyrrapp.internal -p 5432 -U notification_app

# 2. Inspect streaming replication lag on primary (if responsive)
SELECT client_addr, application_name, state, sync_state,
       pg_wal_lsn_diff(pg_current_wal_lsn(), replay_lsn) AS replay_lag_bytes
FROM pg_stat_replication;

# 3. Query local service recovery status endpoint
curl -s -H "Authorization: Bearer $ADMIN_JWT" \
  https://notification.hyrrapp.com/api/admin/regional-resilience/status
```

## 3. Replica Promotion Procedure (Warm Standby Activation)
If the primary database in `us-east-1` is unrecoverable:

1. **Step 1: Fence Outbound Dispatch in Primary**
   ```bash
   curl -X POST https://notification.hyrrapp.com/api/admin/regional-resilience/fence \
     -H "Authorization: Bearer $ADMIN_JWT" \
     -H "Content-Type: application/json" \
     -d '{"regionId":"us-east-1","fenced":true,"actor":"sre-incident-commander","reason":"Evacuating us-east-1 due to primary DB storage outage"}'
   ```

2. **Step 2: Verify Target Replica Lag & Readiness**
   ```bash
   curl -s -H "Authorization: Bearer $ADMIN_JWT" \
     "https://notification.hyrrapp.com/api/admin/regional-resilience/preflight?targetRegionId=us-west-2"
   ```

3. **Step 3: Trigger PostgreSQL Standby Promotion (Target Replica)**
   ```bash
   # On us-west-2 standby database node:
   pg_ctl promote -D /var/lib/postgresql/data
   # Or on RDS/Aurora:
   aws rds promote-read-replica --db-instance-identifier notification-db-us-west-2
   ```

4. **Step 4: Update Regional Service Authority**
   ```bash
   curl -X POST https://notification-west.hyrrapp.com/api/admin/regional-resilience/failover \
     -H "Authorization: Bearer $ADMIN_JWT" \
     -H "Content-Type: application/json" \
     -d '{"sourceRegionId":"us-east-1","targetRegionId":"us-west-2","actor":"sre-incident-commander","justification":"Promoting us-west-2 to primary writer"}'
   ```

5. **Step 5: Run In-Flight Delivery Reconciliation**
   ```bash
   curl -X POST https://notification-west.hyrrapp.com/api/admin/observability/recovery/reconcile \
     -H "Authorization: Bearer $ADMIN_JWT" \
     -d "batchSize=200&staleProcessingThresholdMinutes=10"
   ```

## 4. Point-in-Time Recovery (PITR) for Logical Corruption
If data was logically corrupted (e.g., unintended bad migration or table truncation):
1. Freeze application traffic (`setRecoveryMode(RECOVERY_ONLY)`).
2. Restore latest base backup from S3/GCS archive.
3. Configure `recovery.signal` and `recovery_target_time = '2026-11-01 02:30:00 UTC'`.
4. Start PostgreSQL, verify data integrity hashes with `PostgreSqlRestorationValidator`.
5. Execute `reconstructAndSanitizeCaches()` before restoring client traffic.

