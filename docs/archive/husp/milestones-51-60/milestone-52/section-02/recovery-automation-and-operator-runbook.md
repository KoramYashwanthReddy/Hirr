# HUSP Module 52 — Recovery Automation and Operator Runbook

## 1. Operator Identity & Prerequisites

This runbook guides Site Reliability Engineers (SREs), Database Administrators (DBAs), and Platform Engineers during disaster recovery events on the Hirr Unified Search Platform (HUSP).

### Prerequisites:
- Superadmin or Admin credentials with bearer token (`ROLE_SUPERADMIN`).
- Access to the internal cluster management network or admin ingress.
- Access to OpenSearch cluster metrics and PostgreSQL health endpoints.

---

## 2. Emergency Recovery Runbook: Step-by-Step

### Phase 1: Incident Assessment & Degraded Continuity Activation
If OpenSearch is failing or returning persistent 5xx errors:

1. **Activate Degraded Business Continuity Mode**:
   ```bash
   curl -X POST "https://api.hyrrapp.com/api/v1/search/admin/recovery/degraded-mode?active=true" \
     -H "Authorization: Bearer $SUPERADMIN_TOKEN" \
     -H "Content-Type: application/json"
   ```
   *Expected Response*: `{"degradedModeActive": true}`  
   *Result*: End-user queries are immediately served by PostgreSQL projections.

2. **Execute Preflight Dependency Check**:
   ```bash
   curl -X POST "https://api.hyrrapp.com/api/v1/search/admin/recovery/preflight" \
     -H "Authorization: Bearer $SUPERADMIN_TOKEN"
   ```
   *Verify*: Check that `postgresqlReady: true`, `openSearchReady: true`, and `tombstonesAccessible: true`.

---

### Phase 2: Create Recovery Plan & Reconstruct Index
For recovering an index family (e.g., `CANDIDATE`):

1. **Create Disaster Recovery Plan**:
   ```bash
   curl -X POST "https://api.hyrrapp.com/api/v1/search/admin/recovery/plans" \
     -H "Authorization: Bearer $SUPERADMIN_TOKEN" \
     -H "Content-Type: application/json" \
     -d '{
       "indexFamily": "CANDIDATE",
       "scenario": "INDEX_ACCIDENTAL_DELETION",
       "notes": "Accidental deletion of candidate index during maintenance"
     }'
   ```
   *Output*: Returns JSON with `planId` (e.g., `dr-plan-a1b2c3d4`), `targetIndex` (`hirrapp_candidates_dr_1762065600000`), and `status: PLANNED`.

2. **Execute Disaster Recovery Reconstruction**:
   ```bash
   curl -X POST "https://api.hyrrapp.com/api/v1/search/admin/recovery/plans/{planId}/execute" \
     -H "Authorization: Bearer $SUPERADMIN_TOKEN"
   ```
   *Background Process*:
   - Creates new target index with optimal bulk ingestion settings.
   - Streams authoritative records from PostgreSQL, applying tombstone filters.
   - Evaluates pre-cutover consistency gate (`GATE_PASSED`).
   - Atomically switches alias `hirrapp_candidates_search` to target index.
   - Evicts L1 (Guava) and L2 (Redis) caches.
   - Transitions status to `CUTOVER_COMPLETED`.

---

### Phase 3: Post-Cutover Verification & Degraded Mode Deactivation

1. **Verify Plan Completion**:
   ```bash
   curl -X GET "https://api.hyrrapp.com/api/v1/search/admin/recovery/plans/{planId}" \
     -H "Authorization: Bearer $SUPERADMIN_TOKEN"
   ```
   *Verify*: `status: "CUTOVER_COMPLETED"`, `consistencyGatePassed: true`, `indexedDocumentCount` matches live database.

2. **Deactivate Degraded Continuity Mode**:
   ```bash
   curl -X POST "https://api.hyrrapp.com/api/v1/search/admin/recovery/degraded-mode?active=false" \
     -H "Authorization: Bearer $SUPERADMIN_TOKEN"
   ```
   *Result*: Production traffic routes back to the newly recovered OpenSearch index.

---

## 3. Emergency Rollback Procedure

If the newly recovered index exhibits anomalous query latency or mapping defects immediately after cutover:

1. **Trigger Emergency Rollback**:
   ```bash
   curl -X POST "https://api.hyrrapp.com/api/v1/search/admin/recovery/plans/{planId}/rollback" \
     -H "Authorization: Bearer $SUPERADMIN_TOKEN"
   ```
   *Result*: Alias is reverted back to `sourceIndex`, caches are purged, and plan status transitions to `ROLLED_BACK`.
2. **Re-activate Degraded Mode** if source index is also unhealthy.

