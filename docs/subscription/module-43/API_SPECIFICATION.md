# HirrApp Module 43: API Specification

## 1. Administrative Endpoints (`SuperAdminBillingAuditController`)
Base path: `/api/v1/admin/billing/audit`
Security requirement: `hasRole('SUPER_ADMIN')`

---

### 1.1 List / Filter Billing Audit Logs
* **Method**: `GET /api/v1/admin/billing/audit`
* **Query Parameters**:
  - `billingAccountId` (Long, optional)
  - `action` (String, optional)
  - `eventCategory` (String: `SUBSCRIPTION`, `PAYMENT`, `REFUND`, `INVOICE`, `PLAN_PRICING`, `SECURITY`, `SYSTEM`, optional)
  - `actorEmail` (String, optional)
  - `targetEntity` (String, optional)
  - `targetEntityId` (String, optional)
  - `outcome` (String, optional)
  - `correlationId` (String, optional)
  - `startDate` (ISO-8601, optional)
  - `endDate` (ISO-8601, optional)
  - `page` (int, default: 0)
  - `size` (int, default: 20, max: 100)
* **Response**: `ApiResponse<Page<BillingAuditLogDto>>`

---

### 1.2 Get Single Audit Event
* **Method**: `GET /api/v1/admin/billing/audit/{eventId}`
* **Response**: `ApiResponse<BillingAuditLogDto>`

---

### 1.3 Get Resource History Timeline
* **Method**: `GET /api/v1/admin/billing/audit/resources/{resourceType}/{resourceId}`
* **Response**: `ApiResponse<List<BillingAuditLogDto>>`

---

### 1.4 Get Audit Metrics & Telemetry
* **Method**: `GET /api/v1/admin/billing/audit/metrics`
* **Response**: `ApiResponse<BillingAuditMetricsDto>`
  - Total events, 24h events, critical alerts, category counts, outcome breakdown, actor type distribution.

---

### 1.5 Export Audit Logs to CSV
* **Method**: `GET /api/v1/admin/billing/audit/export`
* **Query Parameters**: Same filter criteria as search.
* **Security**: Enforces formula injection protection (CWE-1236) by single-quoting prefix characters (`=`, `+`, `-`, `@`, `\t`, `\r`).
* **Response**: `text/csv; charset=UTF-8` with attachment header.

---

### 1.6 Verify Cryptographic Hash Chain
* **Method**: `POST /api/v1/admin/billing/audit/integrity/verify`
* **Request Body**:
  ```json
  {
    "partitionKey": "GLOBAL",
    "fromSequence": 1,
    "toSequence": 1000
  }
  ```
* **Response**: `ApiResponse<AuditIntegrityVerificationResultDto>`

---

### 1.7 Verify Single Record Hash
* **Method**: `GET /api/v1/admin/billing/audit/integrity/records/{eventId}`
* **Response**: `ApiResponse<AuditRecordVerificationDto>`

---

### 1.8 Get Verification Run by Run ID
* **Method**: `GET /api/v1/admin/billing/audit/integrity/verification-runs/{runId}`
* **Response**: `ApiResponse<AuditIntegrityRunDto>`

---

## 2. Customer Scoped Endpoints (`BillingAccountController`)
Base path: `/api/v1/billing/account`
Security requirement: `hasAnyRole('USER', 'COMPANY_ADMIN', 'COMPANY_OWNER')`

---

### 2.1 Get Account Audit Trail (IDOR Defended)
* **Method**: `GET /api/v1/billing/account/{accountId}/audit-trail`
* **Query Parameters**:
  - `page` (int, default: 0)
  - `size` (int, default: 20)
* **Security Validation**:
  - Validates caller ownership using `BillingOwnershipGuard.assertCanAccessBillingAccount(auth, accountId)`.
  - Rejects cross-tenant access with `TenantAccessViolationException` (HTTP 403).
* **Response**: `ApiResponse<Page<BillingAuditLogDto>>`
