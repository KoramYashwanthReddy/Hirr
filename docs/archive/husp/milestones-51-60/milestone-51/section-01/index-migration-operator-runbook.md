# Module 51 — Index Migration Operator Runbook (Scope M)

## 1. Scope and Objective

This runbook guides Site Reliability Engineers (SRE), Platform Administrators, and Search Engineers through the safe execution of zero-downtime search index migrations and reindexing operations across all four canonical index families (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`).

---

## 2. Pre-Migration Prerequisites

1. **Permissions Verification**:
   - Operator must authenticate as `ADMIN`, `SUPERADMIN`, or `SUPER_ADMIN`.
2. **Cluster Health Check**:
   - Verify OpenSearch cluster health is `GREEN` or `YELLOW` (never `RED`):
     ```bash
     curl -s -X GET "http://opensearch:9200/_cluster/health"
     ```
3. **Database Capacity**:
   - Ensure PostgreSQL primary database has sufficient read replicas or low peak utilization to handle keyset pagination queries.
4. **Active Migration Check**:
   - Confirm no other active migration is running on the target family:
     ```bash
     curl -H "Authorization: Bearer $ADMIN_JWT" \
          "http://localhost:8084/api/v1/search/admin/migration/plans"
     ```

---

## 3. Step-by-Step Migration Execution

### Step 1: Create Migration Plan
```bash
curl -X POST "http://localhost:8084/api/v1/search/admin/migration/plan" \
     -H "Authorization: Bearer $ADMIN_JWT" \
     -H "Content-Type: application/json" \
     -d '{
       "family": "JOB",
       "targetSchemaVersion": 2
     }'
```
*Note the returned `migrationId` (e.g. `mig-job-a1b2c3d4`).*

### Step 2: Provision Replacement Index
```bash
curl -X POST "http://localhost:8084/api/v1/search/admin/migration/provision?migrationId=mig-job-a1b2c3d4" \
     -H "Authorization: Bearer $ADMIN_JWT"
```

### Step 3: Trigger Historical Backfill
```bash
curl -X POST "http://localhost:8084/api/v1/search/admin/migration/backfill?migrationId=mig-job-a1b2c3d4&batchSize=200" \
     -H "Authorization: Bearer $ADMIN_JWT"
```
*Monitor progress by polling `GET /api/v1/search/admin/migration/status/mig-job-a1b2c3d4`.*

### Step 4: Verify Source-to-Index Consistency
```bash
curl -X POST "http://localhost:8084/api/v1/search/admin/migration/verify?migrationId=mig-job-a1b2c3d4&maxDiscrepancyPercentage=0.0" \
     -H "Authorization: Bearer $ADMIN_JWT"
```
*Ensure `passed: true` and `discrepancyCount: 0` before proceeding.*

### Step 5: Execute Zero-Downtime Atomic Cutover
```bash
curl -X POST "http://localhost:8084/api/v1/search/admin/migration/cutover?migrationId=mig-job-a1b2c3d4" \
     -H "Authorization: Bearer $ADMIN_JWT"
```
*Aliases are atomically updated and search caches are cleared.*

---

## 4. Emergency Rollback Procedure

If search latency degrades, error rates spike, or unexpected search regressions occur post-cutover:

```bash
curl -X POST "http://localhost:8084/api/v1/search/admin/migration/rollback" \
     -H "Authorization: Bearer $ADMIN_JWT" \
     -H "Content-Type: application/json" \
     -d '{
       "migrationId": "mig-job-a1b2c3d4",
       "reason": "Search latency spike > 500ms post-cutover"
     }'
```

Aliases revert instantly back to `v1` and caches are purged. Investigation can proceed without active production disruption.

