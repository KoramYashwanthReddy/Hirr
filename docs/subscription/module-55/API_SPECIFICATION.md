# HirrApp Module 55 — REST API Specification

---

## Base Path: `/api/super-admin/billing/reconciliation`
**Authentication**: Required  
**Authorization**: `ROLE_SUPER_ADMIN`  

---

## 1. Endpoints Summary

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `GET` | `/overview` | Returns aggregate financial health KPIs, breakdown metrics, and SLA breaches |
| `GET` | `/aging` | Returns discrepancy aging cohorts (<24h, 1-3d, 3-7d, >7d) |
| `GET` | `/runs` | Paginated list of reconciliation execution runs |
| `POST` | `/runs` | Trigger a new reconciliation run (with optional scope, dryRun) |
| `GET` | `/runs/{id}` | Retrieve details of a specific execution run |
| `POST` | `/runs/{id}/retry` | Retry a failed or incomplete reconciliation run |
| `GET` | `/discrepancies` | Paginated, filterable exception queue |
| `GET` | `/discrepancies/export` | Export discrepancies to CSV |
| `GET` | `/discrepancies/{id}` | Retrieve full details of an exception, including evidence details JSON |
| `POST` | `/discrepancies/{id}/triage` | Triage exception (update status, priority, assignee) |
| `POST` | `/discrepancies/{id}/notes` | Append a new investigation note |
| `POST` | `/discrepancies/{id}/suppress` | Temporarily suppress an exception with reason and expiry |
| `POST` | `/discrepancies/{id}/unsuppress` | Explicitly lift suppression |
| `GET` | `/discrepancies/{id}/remediation/preview` | Generate dry-run remediation preview (zero financial side-effects) |
| `POST` | `/discrepancies/{id}/remediation/approve` | Dual-approval by independent operator (enforces separation of duties) |
| `POST` | `/discrepancies/{id}/repair` | Execute authoritative remediation |
| `POST` | `/discrepancies/{id}/manual-resolve` | Manually resolve, escalate, or ignore with justification |

---

## 2. Selected Payloads

### 2.1. Trigger Reconciliation Run (`POST /runs`)
```json
{
  "scope": "GLOBAL",
  "scopeTargetId": null,
  "dryRun": false
}
```

### 2.2. Triage Discrepancy (`POST /discrepancies/{id}/triage`)
```json
{
  "status": "IN_PROGRESS",
  "priority": "P1_CRITICAL",
  "assignee": "operator@hyrrapp.internal",
  "notes": "Assigned to billing ops for payment gateway investigation."
}
```

### 2.3. Remediation Approval (`POST /discrepancies/{id}/remediation/approve`)
```json
{
  "notes": "Verified against gateway settlement report #891. Approved."
}
```

### 2.4. Exception Suppression (`POST /discrepancies/{id}/suppress`)
```json
{
  "reason": "Scheduled gateway maintenance window",
  "durationHours": 72,
  "suppressedUntil": "2026-10-21T18:00:00"
}
```
