# Module 29: API Specification

## 1. Customer Quota Endpoints (`/api/v1/billing/quotas`)

All endpoints in this group enforce authenticated caller resolution and company membership verification via `BillingOwnershipGuard`.

### 1.1 `GET /api/v1/billing/quotas`
Retrieve the comprehensive quota summary for the authenticated account or company.
- **Query Params**:
  - `companyId` (optional, Long): Target company ID.
- **Response**: `ApiResponse<AccountQuotaSummaryDto>` (HTTP 200 OK)
```json
{
  "success": true,
  "message": "Quota summary retrieved successfully",
  "data": {
    "billingAccountId": 100,
    "companyId": 500,
    "periodStart": "2026-10-01T00:00:00",
    "periodEnd": "2026-11-01T00:00:00",
    "quotas": [
      {
        "metricKey": "job_postings",
        "displayName": "Active Job Postings",
        "featureKey": "FEATURE_JOB_POSTING",
        "currentUsage": 8.0000,
        "activeReservations": 1.0000,
        "totalConsumed": 9.0000,
        "configuredLimit": 10.0000,
        "remainingAllowance": 1.0000,
        "unlimited": false,
        "quotaExceeded": false,
        "nearLimitWarning": true,
        "percentConsumed": 90.0,
        "enforcementMode": "HARD_BLOCK",
        "measurementUnit": "postings"
      }
    ]
  }
}
```

### 1.2 `GET /api/v1/billing/quotas/{metricKey}`
Retrieve granular quota and usage details for a specific metric.
- **Path Param**: `metricKey` (String)
- **Query Params**: `companyId` (optional, Long)
- **Response**: `ApiResponse<QuotaStatusDto>`

### 1.3 `POST /api/v1/billing/quotas/evaluate`
Pre-flight evaluation preview for proposed operations before execution.
- **Body**: `QuotaEvaluationRequest`
  - `metricKey` (String, required)
  - `requestedQuantity` (BigDecimal, default 1)
  - `dryRun` (boolean, true)
- **Response**: `ApiResponse<QuotaEvaluationResult>`

### 1.4 `GET /api/v1/billing/quotas/warnings`
Retrieve list of metrics currently approaching or exceeding warning thresholds.
- **Query Params**: `companyId` (optional, Long)
- **Response**: `ApiResponse<List<QuotaStatusDto>>`

### 1.5 `POST /api/v1/billing/quotas/reserve`
Atomic capacity reservation before launching expensive or asynchronous operations.
- **Body**: `QuotaReservationRequest`
  - `metricKey` (String, required)
  - `reservationKey` (String, required idempotency key)
  - `requestedQuantity` (BigDecimal, required)
  - `ttlSeconds` (Long, default 900)
- **Response**: `ApiResponse<QuotaReservationDto>` (HTTP 200 OK or HTTP 403 Forbidden on QuotaExceededException)

### 1.6 `POST /api/v1/billing/quotas/release`
Explicit cancellation and capacity restoration for aborted operations.
- **Query Params**:
  - `reservationKey` (String)
  - `billingAccountId` (Long)
  - `metricKey` (String)
  - `reason` (String, optional)
- **Response**: `ApiResponse<QuotaReservationDto>`

---

## 2. Super Admin Quota Endpoints (`/api/v1/billing/admin/quotas` & `/api/super-admin/billing/quotas`)

Requires `ROLE_SUPER_ADMIN`.

### 2.1 `GET /policies`
Paginated listing of all configured quota policies.
- **Query Params**: `page`, `size`
- **Response**: `ApiResponse<Page<QuotaPolicyDto>>`

### 2.2 `POST /policies`
Administrative creation or updating of quota policies across accounts or plans.
- **Body**: `CreateQuotaPolicyRequest`
- **Response**: `ApiResponse<QuotaPolicyDto>`

### 2.3 `GET /accounts/{billingAccountId}`
Live quota status inspection across all metrics for any specific billing account.

### 2.4 `GET /reservations`
Global paginated audit inspection of active, committed, released, and expired reservations.

### 2.5 `POST /reservations/{reservationId}/release`
Audited administrative manual release of stuck reservations.

### 2.6 `POST /reservations/cleanup`
Triggered cleanup background sweep expiring stale unfinalized reservations.

### 2.7 `GET /stats`
Operational health telemetry: policy count, active reservations, committed volume, release and expiration counts.
