# Module 28: API Specification

## 1. Customer Usage Endpoints (`/api/v1/billing/usage`)

All endpoints in this group derive context from the authenticated user and their active company membership. Ownership is strictly verified via `BillingOwnershipGuard`.

### 1.1 `GET /api/v1/billing/usage`
Retrieve the comprehensive usage summary for the caller's active billing account.
- **Query Params**:
  - `companyId` (optional, Long): Target company ID.
- **Response**: `ApiResponse<AccountUsageSummaryDto>` (HTTP 200 OK)
```json
{
  "success": true,
  "message": "Usage summary retrieved successfully",
  "data": {
    "billingAccountId": 42,
    "companyId": 10,
    "currentPeriodStart": "2026-10-01T00:00:00",
    "currentPeriodEnd": "2026-11-01T00:00:00",
    "metrics": [
      {
        "metricKey": "job_postings",
        "displayName": "Job Postings",
        "measurementUnit": "postings",
        "currentUsage": 12.0000,
        "configuredLimit": 50,
        "unlimited": false,
        "remainingUsage": 38.0000,
        "percentConsumed": 24.0,
        "quotaExceeded": false,
        "lastRecordedAt": "2026-10-18T08:30:00"
      }
    ]
  }
}
```

### 1.2 `GET /api/v1/billing/usage/metrics`
Retrieve active customer-visible metric definitions.
- **Response**: `ApiResponse<List<UsageMetricDto>>`

### 1.3 `GET /api/v1/billing/usage/history`
Retrieve paginated, append-only usage event history for the billing account.
- **Query Params**:
  - `companyId` (optional, Long)
  - `metricKey` (optional, String)
  - `page` (optional, default 0)
  - `size` (optional, default 20)
- **Response**: `ApiResponse<Page<UsageRecordDto>>`

### 1.4 `GET /api/v1/billing/usage/{metricKey}`
Retrieve granular consumption details and quota metrics for a single metric key.
- **Path Param**: `metricKey` (String)
- **Query Params**: `companyId` (optional, Long)
- **Response**: `ApiResponse<MetricUsageSummaryDto>`

---

## 2. Super Admin Usage Management Endpoints (`/api/v1/billing/admin/usage` & `/api/super-admin/billing/usage`)

Requires `ROLE_SUPER_ADMIN`.

### 2.1 `GET /metrics`
List all usage metric definitions (both active and inactive).

### 2.2 `POST /metrics`
Create or update a usage metric definition.
- **Body**: `CreateUsageMetricRequest`

### 2.3 `GET /accounts/{billingAccountId}`
Inspect live usage summary and period limits for any billing account.

### 2.4 `GET /events`
Paginated audit search across all usage records with filters for `billingAccountId`, `metricKey`, and `status`.

### 2.5 `POST /adjustments`
Record an audited usage adjustment or reversal.
- **Body**: `CreateUsageAdjustmentRequest` (`billingAccountId`, `originalRecordId`, `adjustmentQuantity`, `reason`)

### 2.6 `GET /stats`
Operational health telemetry: total metric count, recorded event volume, total adjustments, and recent activity.

### 2.7 `POST /record-event`
Administrative manual ingestion or test invocation of usage events.
- **Body**: `RecordUsageRequest`
