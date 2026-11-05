# Operational Runbook: Notification Disaster Recovery & Database Restoration

## 1. Runbook Objective & Roles
- **Target Audience**: On-call SREs, Database Reliability Engineers, and Incident Commanders.
- **Scope**: Step-by-step procedures for mitigating outages, executing guarded database restorations, reconciling in-flight deliveries, and safely returning the notification service to normal operations.
- **Canonical Database**: PostgreSQL on port **5432** (`hyrrapp_notification`).

---

## 2. Emergency Recovery Phase Matrix

```mermaid
flowchart TD
    P1[Phase 1: Incident Assessment & Mode Transition] --> P2[Phase 2: Database Restoration Safeguards]
    P2 --> P3[Phase 3: Safe Restoration Execution]
    P3 --> P4[Phase 4: In-Flight Delivery Reconciliation]
    P4 --> P5[Phase 5: Redis Cache Reconstruction]
    P5 --> P6[Phase 6: Canary Validation & Full Resumption]
```

---

## 3. Step-by-Step Execution Guide

### Phase 1: Incident Assessment & Dispatch Gating
1. **Declare Incident** and alert on-call lead.
2. **Halt Outbound Dispatches Immediately**:
   Issue an administrative mode change to pause dispatches and prevent runaway emails:
   ```bash
   curl -X POST "http://localhost:8082/api/admin/observability/recovery/mode?mode=DISPATCH_PAUSED&reason=Outage+assessment+underway" \
     -H "Authorization: Bearer $SUPER_ADMIN_JWT"
   ```
3. **Check Service Recovery Status**:
   ```bash
   curl -X GET "http://localhost:8082/api/admin/observability/recovery/status" \
     -H "Authorization: Bearer $SUPER_ADMIN_JWT"
   ```
   *Expected Output: `currentMode: "DISPATCH_PAUSED"`, `dispatchAllowed: false`.*

---

### Phase 2: Backup Inspection & Integrity Validation
1. Identify the most recent validated backup directory in `./data/backups/`.
2. Inspect `manifest.json` and verify checksums:
   ```powershell
   Get-Content "./data/backups/notification-backup-<timestamp>/manifest.json" | ConvertFrom-Json
   ```
3. Test restoration safety gate in Dry-Run mode:
   ```powershell
   powershell.exe -ExecutionPolicy Bypass -File "scripts/recovery/restore-notification-database.ps1" `
     -BackupDir "./data/backups/notification-backup-<timestamp>" `
     -TargetHost "localhost" -TargetPort 5432 -TargetDb "hyrrapp_notification_dr" `
     -IsolatedConfirmation -DryRun
   ```

---

### Phase 3: Safe Restoration into Isolated Target
1. Transition service operational mode to `RECOVERY_IN_PROGRESS`:
   ```bash
   curl -X POST "http://localhost:8082/api/admin/observability/recovery/mode?mode=RECOVERY_IN_PROGRESS&reason=Executing+database+restoration" \
     -H "Authorization: Bearer $SUPER_ADMIN_JWT"
   ```
2. Execute the guarded restoration script with explicit isolated confirmation:
   ```powershell
   powershell.exe -ExecutionPolicy Bypass -File "scripts/recovery/restore-notification-database.ps1" `
     -BackupDir "./data/backups/notification-backup-<timestamp>" `
     -TargetHost "localhost" -TargetPort 5432 -TargetDb "hyrrapp_notification" `
     -IsolatedConfirmation
   ```

---

### Phase 4: In-Flight Delivery Reconciliation
1. Once database restoration completes, transition mode to `RECONCILIATION_IN_PROGRESS`:
   ```bash
   curl -X POST "http://localhost:8082/api/admin/observability/recovery/mode?mode=RECONCILIATION_IN_PROGRESS&reason=Reconciling+in-flight+deliveries" \
     -H "Authorization: Bearer $SUPER_ADMIN_JWT"
   ```
2. Trigger the delivery reconciliation service to deduplicate deliveries and cancel stale processing records:
   ```bash
   curl -X POST "http://localhost:8082/api/admin/observability/recovery/reconcile?batchSize=100&staleProcessingThresholdMinutes=15" \
     -H "Authorization: Bearer $SUPER_ADMIN_JWT"
   ```
3. Verify that `duplicatesPrevented` is logged and zero redundant emails are dispatched.

---

### Phase 5: Redis Cache Reconstruction & Sanitization
1. Sanitize stale unread badge counts, preferences, and locks:
   ```bash
   curl -X POST "http://localhost:8082/api/admin/observability/recovery/cache-reconstruct" \
     -H "Authorization: Bearer $SUPER_ADMIN_JWT" \
     -H "Content-Type: application/json" \
     -d "[]"
   ```
2. Confirm that response reports `flushAllAttempted: false` and confirms scoped deletion only.

---

### Phase 6: Canary Validation & Traffic Resumption
1. Transition mode to `RECOVERY_VALIDATION`:
   ```bash
   curl -X POST "http://localhost:8082/api/admin/observability/recovery/mode?mode=RECOVERY_VALIDATION&reason=Canary+verification" \
     -H "Authorization: Bearer $SUPER_ADMIN_JWT"
   ```
2. Send test canary notification to internal operator address:
   ```bash
   curl -X POST "http://localhost:8082/api/notifications" \
     -H "Authorization: Bearer $SUPER_ADMIN_JWT" \
     -H "Content-Type: application/json" \
     -d '{"userId": 1, "type": "GENERAL", "channel": "IN_APP", "title": "DR Canary Verification", "message": "Canary test"}'
   ```
3. If canary succeeds, return service to `NORMAL`:
   ```bash
   curl -X POST "http://localhost:8082/api/admin/observability/recovery/mode?mode=NORMAL&reason=Disaster+recovery+fully+validated+and+resumed" \
     -H "Authorization: Bearer $SUPER_ADMIN_JWT"
   ```
4. Verify audit history contains complete transition trail:
   ```bash
   curl -X GET "http://localhost:8082/api/admin/observability/recovery/audit-history" \
     -H "Authorization: Bearer $SUPER_ADMIN_JWT"
   ```

