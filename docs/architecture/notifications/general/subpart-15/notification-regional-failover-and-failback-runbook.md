# HirrApp Notification Service — Regional Failover & Failback Step-by-Step Runbook

## 1. Overview & Authority
This operational runbook defines the exact sequence of steps required to execute an emergency cross-region failover from the primary region (`us-east-1`) to the warm standby region (`us-west-2`), as well as the controlled failback sequence to restore primary authority.

## 2. Emergency Failover Procedure (us-east-1 -> us-west-2)

### Step 1: Pre-Flight Safety Validation
Ensure the standby region is healthy, database replicas are reachable, and replication lag is within the 60-second RPO threshold:
```bash
curl -s -H "Authorization: Bearer $ADMIN_JWT" \
  "https://notification.hyrrapp.com/api/admin/regional-resilience/preflight?targetRegionId=us-west-2"
```

### Step 2: Dry-Run Simulation (Recommended)
Simulate the failover plan without altering production routing:
```bash
curl -X POST https://notification.hyrrapp.com/api/admin/regional-resilience/simulate-dry-run \
  -H "Authorization: Bearer $ADMIN_JWT" \
  -H "Content-Type: application/json" \
  -d '{"sourceRegionId":"us-east-1","targetRegionId":"us-west-2","actor":"oncall-sre","justification":"Pre-failover dry run check"}'
```

### Step 3: Fencing Primary Writer Authority
Revoke writer authority from `us-east-1` to guarantee zero split-brain write conflicts:
```bash
curl -X POST https://notification.hyrrapp.com/api/admin/regional-resilience/fence \
  -H "Authorization: Bearer $ADMIN_JWT" \
  -H "Content-Type: application/json" \
  -d '{"regionId":"us-east-1","fenced":true,"actor":"oncall-sre","reason":"Fencing primary prior to promotion"}'
```

### Step 4: Promote Standby Database & Service Authority
Promote PostgreSQL in `us-west-2` and instruct the regional coordinator to assume primary authority:
```bash
curl -X POST https://notification-west.hyrrapp.com/api/admin/regional-resilience/failover \
  -H "Authorization: Bearer $ADMIN_JWT" \
  -H "Content-Type: application/json" \
  -d '{"sourceRegionId":"us-east-1","targetRegionId":"us-west-2","actor":"oncall-sre","justification":"Disaster failover promotion"}'
```

### Step 5: Repoint Ingress / DNS Traffic
Update Route 53 or Cloudflare global DNS routing to point `notification.hyrrapp.com` to the `us-west-2` load balancer.

### Step 6: Post-Failover Cache Sanitization & In-Flight Reconciliation
```bash
curl -X POST https://notification-west.hyrrapp.com/api/admin/observability/recovery/sanitize-caches \
  -H "Authorization: Bearer $ADMIN_JWT"

curl -X POST https://notification-west.hyrrapp.com/api/admin/observability/recovery/reconcile \
  -H "Authorization: Bearer $ADMIN_JWT" \
  -d "batchSize=500&staleProcessingThresholdMinutes=15"
```

---

## 3. Controlled Failback Procedure (us-west-2 -> us-east-1)
Once `us-east-1` infrastructure is restored and has caught up with WAL replication from `us-west-2`:

### Step 1: Verify Replication Convergence
Ensure zero replication lag between `us-west-2` (temporary writer) and `us-east-1` (replica).

### Step 2: Execute Coordinated Failback
```bash
curl -X POST https://notification-west.hyrrapp.com/api/admin/regional-resilience/failback \
  -H "Authorization: Bearer $ADMIN_JWT" \
  -H "Content-Type: application/json" \
  -d '{"sourceRegionId":"us-west-2","targetRegionId":"us-east-1","actor":"oncall-sre","justification":"Planned failback to restored primary"}'
```

### Step 3: Shift DNS & Unfence Primary
Repoint global DNS routing back to `us-east-1`. Verify `hasWriterAuthority=true` on `us-east-1` and resume normal operation.

