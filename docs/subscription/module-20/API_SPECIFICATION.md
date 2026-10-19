# Module 20 — Reconciliation REST API Specification

All administrative endpoints require authentication and role `SUPER_ADMIN` or `FINANCE_ADMIN`.

Base Path: `/api/super-admin/billing/reconciliation`

---

## 1. Metrics & Runs

### `GET /metrics`
* **Description**: Returns aggregated metrics on open, critical, manual-review, and repaired discrepancies as well as active runs.
* **Response**: `ReconciliationMetricsDto`
```json
{
  "openDiscrepancies": 12,
  "criticalDiscrepancies": 1,
  "manualReviewRequired": 2,
  "autoRepaired": 48,
  "activeRuns": 0
}
```

### `GET /runs`
* **Description**: Returns a paginated list of historical and active reconciliation runs.
* **Query Parameters**: `status`, `runType`, `page`, `size`
* **Response**: `List<ReconciliationRunResponseDto>`

### `GET /runs/{id}`
* **Description**: Returns detailed progress and summary counts for a specific reconciliation run.
* **Response**: `ReconciliationRunResponseDto`

### `POST /runs`
* **Description**: Triggers an on-demand or scoped reconciliation run.
* **Request Body**: `ReconciliationRunRequestDto`
```json
{
  "scope": "GLOBAL",
  "runType": "ON_DEMAND",
  "targetId": null,
  "isDryRun": false
}
```
* **Response**: `ReconciliationRunResponseDto`

---

## 2. Discrepancy Management & Actions

### `GET /discrepancies`
* **Description**: Returns a paginated list of discrepancies with multi-attribute filtering.
* **Query Parameters**: `category`, `severity`, `status`, `entityType`, `page`, `size`
* **Response**: `List<ReconciliationDiscrepancyDto>`

### `GET /discrepancies/{id}`
* **Description**: Retrieves full evidence details, JSON snapshots, and audit trail for a discrepancy.
* **Response**: `ReconciliationDiscrepancyDto`

### `POST /discrepancies/{id}/repair`
* **Description**: Executes policy-governed automatic repair on an auto-repair eligible discrepancy.
* **Response**: `ReconciliationRepairResultDto`

### `POST /discrepancies/{id}/inquire-gateway`
* **Description**: Performs server-to-server gateway query via `PaymentProviderAdapter` to establish authoritative payment outcome.
* **Response**: `ReconciliationRepairResultDto`

### `POST /discrepancies/{id}/resolve`
* **Description**: Resolves, escalates, or ignores a discrepancy with mandatory administrative audit notes.
* **Request Body**: `ManualResolutionRequestDto`
```json
{
  "action": "RESOLVE",
  "resolutionNotes": "Verified bank statement manually via finance ledger entry."
}
```
* **Response**: `ReconciliationDiscrepancyDto`
