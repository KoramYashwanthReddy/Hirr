# REST API SPECIFICATION

## Module 18 — Failed Payment, Dunning & Recovery Engine

---

## 1. Customer Recovery Endpoints (`/api/v1/billing/recovery`)

All endpoints require JWT Bearer authentication and enforce strict tenant ownership.

### 1.1 GET `/api/v1/billing/recovery/cases/active`
- **Description**: Returns the active recovery case (if any) for the authenticated customer.
- **Security**: Customer JWT required.
- **Response**: `ApiResponse<PaymentRecoveryCaseDto>` (200 OK or empty content if none active).

### 1.2 GET `/api/v1/billing/recovery/cases/{id}`
- **Description**: Retrieves full details of a specific recovery case.
- **Security**: Verified ownership against authenticated customer ID.
- **Response**: `ApiResponse<PaymentRecoveryCaseDto>`.

### 1.3 GET `/api/v1/billing/recovery/cases/{id}/history`
- **Description**: Lists all historical recovery attempts for the case.
- **Security**: Verified ownership.
- **Response**: `ApiResponse<List<PaymentRecoveryAttemptDto>>`.

### 1.4 POST `/api/v1/billing/recovery/cases/{id}/retry`
- **Description**: Triggers immediate retry by the customer (subject to 15-minute cooldown).
- **Request Body**: `{ "paymentMethodToken": "optional_new_token" }`
- **Response**: `ApiResponse<PaymentRecoveryCaseDto>`.

### 1.5 POST `/api/v1/billing/recovery/cases/{id}/payment-method`
- **Description**: Updates payment method token / mandate and immediately retries payment.
- **Request Body**:
  ```json
  {
    "paymentMethodToken": "tok_card_visa_123",
    "mandateId": "mandate_456"
  }
  ```
- **Response**: `ApiResponse<PaymentRecoveryCaseDto>`.

---

## 2. Super Admin Endpoints (`/api/super-admin/billing/recovery`)

All endpoints require `SUPER_ADMIN` or `FINANCE_ADMIN` role.

### 2.1 GET `/api/super-admin/billing/recovery/metrics`
- **Description**: Returns live operational KPIs across the dunning engine.
- **Response**: `ApiResponse<DunningMetricsDto>`
  ```json
  {
    "openCases": 12,
    "actionRequiredCases": 4,
    "scheduledRetries": 8,
    "outcomePendingCases": 1,
    "recoveredCases": 45,
    "finalFailureCases": 3,
    "activeGracePeriodCases": 7,
    "recoverySuccessRate": 87.5
  }
  ```

### 2.2 GET `/api/super-admin/billing/recovery/cases`
- **Description**: Paginated filterable query across all recovery cases.
- **Query Params**: `search`, `status`, `category`, `page` (default 0), `size` (default 20).
- **Response**: `ApiResponse<PageResponse<PaymentRecoveryCaseDto>>`.

### 2.3 POST `/api/super-admin/billing/recovery/cases/{id}/retry`
- **Description**: Manual administrator retry bypass of cooldown.
- **Response**: `ApiResponse<PaymentRecoveryCaseDto>`.

### 2.4 POST `/api/super-admin/billing/recovery/cases/{id}/reschedule`
- **Description**: Reschedules next retry to an explicit future timestamp.
- **Request Body**: `{ "nextRetryAt": "2026-10-20T10:00:00" }`
- **Response**: `ApiResponse<PaymentRecoveryCaseDto>`.

### 2.5 POST `/api/super-admin/billing/recovery/cases/{id}/reconcile`
- **Description**: Audited reconciliation for ambiguous or out-of-band payments.
- **Request Body**:
  ```json
  {
    "action": "MARK_PAID",
    "providerPaymentId": "pay_live_ext_123",
    "notes": "Verified in Razorpay Dashboard by finance lead"
  }
  ```
- **Response**: `ApiResponse<PaymentRecoveryCaseDto>`.

### 2.6 POST `/api/super-admin/billing/recovery/cases/{id}/close`
- **Description**: Administratively closes a case as cancelled.
- **Request Body**: `{ "reason": "Customer agreed to cancel subscription" }`
- **Response**: `ApiResponse<PaymentRecoveryCaseDto>`.

### 2.7 POST `/api/super-admin/billing/recovery/trigger-job`
- **Description**: On-demand execution of the background retry worker.
- **Response**: `ApiResponse<Map<String, Object>>` with processed count.

### 2.8 POST `/api/super-admin/billing/recovery/reclaim-leases`
- **Description**: Reclaims stalled worker leases older than 5 minutes.
- **Response**: `ApiResponse<Map<String, Object>>` with reclaimed count.
