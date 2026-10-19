# HirrApp Module 37: API Specification & Operational Endpoints

---

## 1. Tenant Operations Status API

### `GET /api/v1/operations/{operationId}`
Queries the operational lifecycle, completion status, or failure details of a long-running, asynchronous, or retryable business operation.

**Authorization:** Authenticated User (`ROLE_USER`, `ROLE_RECRUITER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`).
**Tenant Isolation:** Non-super-admins are strictly forbidden from viewing operations belonging to another organization.

#### Request Parameters
- `operationId` (Path, required): Either internal database ID (Long) or canonical idempotency key (String).

#### Success Response (`200 OK`)
```json
{
  "success": true,
  "message": "Operation status retrieved",
  "data": {
    "id": 105,
    "idempotencyKey": "chk_20261018_org101_annual",
    "scope": "ACCOUNT:101",
    "billingAccountId": 101,
    "operationType": "CHECKOUT_CREATE",
    "status": "SUCCEEDED",
    "resourceId": "chk_live_890123",
    "attemptCount": 1,
    "createdAt": "2026-10-18T13:30:00",
    "updatedAt": "2026-10-18T13:30:02",
    "completedAt": "2026-10-18T13:30:02",
    "errorCategory": null,
    "errorMessage": null,
    "responsePayload": "{\"checkoutId\":\"chk_live_890123\",\"status\":\"OPEN\"}"
  }
}
```

#### Error Responses
- `403 Forbidden`: Caller attempted cross-tenant inspection.
- `404 Not Found`: Operation identifier does not exist.

---

## 2. Super Admin Operational Coordination Console

All endpoints prefixed with `/api/v1/admin/operation-coordination` or `/api/super-admin/billing/idempotency`.
**Authorization:** `ROLE_SUPER_ADMIN` only.

### A. List Idempotency Records
`GET /api/v1/admin/operation-coordination`

**Query Parameters:**
- `status`: Optional filter (`SUCCEEDED`, `IN_PROGRESS`, `WAITING_FOR_EXTERNAL_RESULT`, `RECONCILIATION_REQUIRED`, etc.).
- `operationType`: Optional filter (`CHECKOUT_CREATE`, `SUBSCRIPTION_RENEW`, `REFUND_PROCESS`, etc.).
- `scope`: Optional filter (`ACCOUNT:101` or `GLOBAL`).
- `page`: Page index (default: 0).
- `size`: Page size (default: 20).

### B. Operation Detail
`GET /api/v1/admin/operation-coordination/{id}`

Returns complete operational record including `fencingToken`, `ownerWorkerId`, `lastHeartbeatAt`, and `providerOperationRef`.

### C. Trigger Stale Operation Recovery
`POST /api/v1/admin/operation-coordination/recover`

Executes an immediate manual sweep for expired processing leases, recovering abandoned workers and marking ambiguous gateway timeouts as `RECONCILIATION_REQUIRED`.

**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "Stale operation recovery executed",
  "data": {
    "recoveredCount": 2
  }
}
```

### D. Authoritative Reconciliation
`POST /api/v1/admin/operation-coordination/{id}/reconcile?resolution={RESOLUTION}`

Authoritatively resolves an ambiguous or stalled operation.

**Supported Resolutions:**
- `RESOLVE_SUCCESS`
- `ALLOW_RETRY`
- `TERMINATE_FAILURE`
- `CANCEL`

### E. Operational Live Metrics
`GET /api/v1/admin/operation-coordination/metrics`

Returns live metrics across operation states and duplicate requests prevented.

**Response (`200 OK`):**
```json
{
  "success": true,
  "message": "Live idempotency statistics retrieved",
  "data": {
    "totalRecords": 150,
    "succeeded": 120,
    "inProgress": 10,
    "waitingForExternalResult": 5,
    "retryScheduled": 3,
    "failedFinal": 8,
    "failedRetryable": 2,
    "outcomeUnknown": 1,
    "reconciliationRequired": 1,
    "cancelled": 0,
    "duplicatesPrevented": 45
  }
}
```
