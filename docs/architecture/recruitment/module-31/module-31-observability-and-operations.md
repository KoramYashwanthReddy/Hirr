# Module 31: Observability & Operations

## 1. Operational Overview
Module 31 exposes operational endpoints, health indicators, metrics, and reconciliation controls to enable Site Reliability Engineers (SREs) and recruitment system administrators to monitor distributed consistency and trigger recovery actions.

---

## 2. Operational REST API Endpoints
All endpoints are rooted under `/api/v1/recruitment/consistency` and implemented in `RecruitmentConsistencyOperationsController`:

### 2.1 Distributed Workflow Health
- **Endpoint:** `GET /api/v1/recruitment/consistency/health`
- **Response:** `DistributedWorkflowHealthDto`
- **Payload Example:**
```json
{
  "systemStatus": "HEALTHY",
  "activeDiscrepanciesCount": 0,
  "lastSweepTimestamp": "2026-10-29T09:30:00",
  "pendingReconciliationsCount": 0,
  "failedReconciliationsCount": 0
}
```

### 2.2 Discrepancy Inspection
- **Endpoint:** `GET /api/v1/recruitment/consistency/discrepancies`
- **Query Parameters:** `status` (optional, defaults to `DETECTED`)
- **Response:** `List<ReconciliationDiscrepancyDto>`
- **Payload Example:**
```json
[
  {
    "id": 101,
    "reconciliationType": "OFFER_ACCEPTANCE_TO_PREHIRE",
    "entityId": 405,
    "entityType": "JOB_OFFER",
    "discrepancyDetails": "Accepted offer #405 missing PreHireWorkflow",
    "status": "DETECTED",
    "remediationAction": null,
    "createdAt": "2026-10-29T09:28:15"
  }
]
```

### 2.3 On-Demand Full Reconciliation Sweep
- **Endpoint:** `POST /api/v1/recruitment/consistency/reconcile/sweep`
- **Response:** `ReconciliationSummaryDto`
- **Payload Example:**
```json
{
  "totalInspected": 45,
  "discrepanciesDetected": 2,
  "remediatedCount": 2,
  "failedCount": 0,
  "summaryMessage": "Reconciliation sweep completed successfully."
}
```

### 2.4 Targeted Entity Reconciliation
- **Endpoint:** `POST /api/v1/recruitment/consistency/reconcile/offer/{offerId}`
- **Endpoint:** `POST /api/v1/recruitment/consistency/reconcile/hiring/{confirmationId}`
- **Endpoint:** `POST /api/v1/recruitment/consistency/reconcile/interview/{interviewId}`
- **Response:** `ReconciliationSummaryDto`

### 2.5 Authorized Compensation Execution
- **Endpoint:** `POST /api/v1/recruitment/consistency/compensate/interview/{interviewId}?reason=CandidateRequestedReschedule`
- **Endpoint:** `POST /api/v1/recruitment/consistency/compensate/offer/{offerId}?reason=AdministrativeRetraction`
- **Response:** `CompensationResultDto`

---

## 3. Metrics & Alerting Guidelines

| Metric Name | Threshold | Severity | Recommended Action |
| :--- | :--- | :--- | :--- |
| `recruitment.consistency.active_discrepancies` | > 10 for > 15m | Warning | Check background worker health; verify event consumer queue. |
| `recruitment.consistency.failed_remediations` | > 0 | Error | Inspect `recruitment_reconciliation_logs` for stack traces. |
| `recruitment.consistency.calendar_sync_stalled` | > 5 for > 30m | Warning | Verify external calendar provider credentials and rate limits. |
| `recruitment.consistency.unauthorized_compensation_attempts` | > 0 | Critical / Sec | Investigate unauthorized attempts to un-accept signed offers. |

