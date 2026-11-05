# Notification Post-Recovery Validation Protocol & Checklist

## 1. Objective & Readiness Criteria
Following any database restoration, failover, or disaster recovery intervention, the Incident Commander must verify all operational gates before concluding the incident.

```mermaid
flowchart LR
    A[Database Integrity Query] --> B[Delivery Reconciliation Check]
    B --> C[Redis Key Namespace Check]
    C --> D[Background Worker Sweep]
    D --> E[End-to-End Canary Alert]
    E --> F[Sign-off & Incident Closed]
```

---

## 2. Post-Recovery Verification Checklist

### Gate 1: Database Connectivity & Table Integrity
Execute read-only SQL queries against the restored PostgreSQL instance (port 5432):
```sql
-- 1. Check total notification count and distribution
SELECT lifecycle_status, count(*) 
FROM notifications 
GROUP BY lifecycle_status;

-- 2. Confirm no orphaned in-flight processing records remain
SELECT count(*) 
FROM notifications 
WHERE lifecycle_status = 'PROCESSING' 
  AND updated_at < NOW() - INTERVAL '15 minutes';
-- Expected: 0

-- 3. Verify delivery audit trail integrity
SELECT status, count(*) 
FROM notification_delivery_records 
GROUP BY status;
```

### Gate 2: Operational Recovery State Verification
Verify through REST API that the service is in `NORMAL` mode:
```bash
curl -s http://localhost:8082/api/admin/observability/recovery/status | jq .
```
- [ ] `currentMode` is `NORMAL`.
- [ ] `dispatchAllowed` is `true`.
- [ ] `workerProcessingAllowed` is `true`.

### Gate 3: Redis Namespace & Cache Health
- [ ] Verify zero `FLUSHALL` or `FLUSHDB` logs in Redis server log.
- [ ] Verify keys match prefix `notif:*` / `hirr:notification:*`.
- [ ] Confirm unread notification count badge matches database truth for test accounts.

### Gate 4: Background Job Worker Verification
- [ ] Trigger manual sweeper tick:
  ```bash
  curl -s -X POST http://localhost:8082/api/admin/jobs/sweep | jq .
  ```
- [ ] Check logs for atomic distributed lock acquisition without lease collisions.

### Gate 5: Canary Notification Delivery
- [ ] Send test in-app notification to test user.
- [ ] Verify delivery via SSE/WebSocket subscription.
- [ ] Mark notification as READ and confirm cache eviction and badge decrement.

---

## 3. Post-Incident Sign-Off Template

```text
=============================================================================
             HIRRAPP DISASTER RECOVERY SIGN-OFF FORM
=============================================================================
Incident ID:           INC-20261101-DR-01
Trigger Reason:        [e.g. Primary DB Hardware Failure / Simulated DR Test]
Restoration Source:    notification-backup-20261101_002310
Restoration Timestamp: 2026-11-01 00:28:20 UTC
RTO Achieved:          12 minutes (< 15 min SLA)
RPO Achieved:          3 minutes (< 5 min SLA)
Duplicates Prevented:  14 in-flight messages reconciled without re-send
Redis Sanitization:    Zero FLUSHALL/FLUSHDB. 42 scoped keys evicted.
Post-Recovery Status:  ALL GATES PASSED (10/10 automated tests green)
Sign-Off Lead:         Principal Microservices Architect & SRE Lead
=============================================================================
```

