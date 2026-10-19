# Module 21: REST API Specification

## 1. Overview

Module 21 provides two distinct API surfaces:
1. **Customer Self-Service Refund APIs (`/api/v1/billing/refunds`)**:
   Protected by `BillingOwnershipGuard` to guarantee complete tenant isolation and block IDOR attacks.
2. **Super Admin Operations APIs (`/api/v1/billing/admin/refunds`)**:
   Restricted to `ROLE_SUPER_ADMIN` and `ROLE_BILLING_ADMIN` for enterprise oversight, approvals, provider submission, and reconciliation.

---

## 2. Customer Endpoints

### 2.1 Check Refund Eligibility
- **Route**: `GET /api/v1/billing/refunds/eligibility`
- **Security**: `@PreAuthorize("isAuthenticated()")` (enforces account/customer ID ownership)
- **Query Parameters**:
  - `transactionId` (Long, required): Original payment transaction identifier.
  - `amount` (BigDecimal, optional): Prospective refund amount.
- **Response `200 OK`**:
  ```json
  {
    "success": true,
    "message": "Refund eligibility evaluated",
    "data": {
      "eligible": true,
      "transactionId": 100,
      "transactionNo": "TXN-10000000",
      "billingAccountId": 50,
      "subscriptionId": 10,
      "invoiceId": 200,
      "originalAmount": 1000.00,
      "currency": "USD",
      "priorRefundedAmount": 0.00,
      "reservedAmount": 0.00,
      "remainingRefundableAmount": 1000.00,
      "provider": "STRIPE",
      "requiresApproval": false,
      "approvalThreshold": 5000.00,
      "rejectionReasons": []
    }
  }
  ```

### 2.2 Submit Customer Refund Request
- **Route**: `POST /api/v1/billing/refunds/request`
- **Security**: Authenticated customer with access to the underlying billing account.
- **Request Body**:
  ```json
  {
    "transactionId": 100,
    "billingAccountId": 50,
    "amount": 250.00,
    "currency": "USD",
    "reason": "UNUSED_PRORATION",
    "customerNotes": "Downgraded unused enterprise seats",
    "idempotencyKey": "cust_ref_a7b8c9d0-1122-3344"
  }
  ```
- **Response `200 OK`**:
  ```json
  {
    "success": true,
    "message": "Refund operation created",
    "data": {
      "id": 15,
      "refundNo": "REF-20261018-0015",
      "transactionId": 100,
      "amount": 250.00,
      "currency": "USD",
      "status": "PROCESSING",
      "approvalStatus": "NOT_REQUIRED",
      "reason": "UNUSED_PRORATION",
      "createdAt": "2026-10-18T04:30:00"
    }
  }
  ```

### 2.3 Query Refund by Reference Number
- **Route**: `GET /api/v1/billing/refunds/{refundNo}`
- **Security**: IDOR protected against cross-tenant retrieval.

### 2.4 Query Customer Refund History
- **Route**: `GET /api/v1/billing/refunds/history?billingAccountId={id}`
- **Security**: Validates caller ownership of `billingAccountId`.

---

## 3. Super Admin Operations Endpoints

### 3.1 Live Refund Metrics
- **Route**: `GET /api/v1/billing/admin/refunds/metrics`
- **Security**: `hasAnyRole('SUPER_ADMIN', 'BILLING_ADMIN')`
- **Response `200 OK`**:
  ```json
  {
    "success": true,
    "message": "Refund metrics retrieved",
    "data": {
      "totalRefundedAmount": 12850.00,
      "todayRefundedAmount": 1200.00,
      "pendingApprovalCount": 3,
      "processingCount": 2,
      "reconciliationRequiredCount": 1,
      "succeededCount": 45,
      "failedCount": 2
    }
  }
  ```

### 3.2 List & Filter Refunds
- **Route**: `GET /api/v1/billing/admin/refunds/list`
- **Query Parameters**: `status`, `customerType`, `search`

### 3.3 Admin Initiated Refund
- **Route**: `POST /api/v1/billing/admin/refunds/request`

### 3.4 Approve Refund (Enforcing Separation of Duties)
- **Route**: `POST /api/v1/billing/admin/refunds/{id}/approve`
- **Request Body**:
  ```json
  {
    "action": "APPROVE",
    "notes": "Verified enterprise client SLA degradation"
  }
  ```
- **Security Enforcement**: Returns `403 FORBIDDEN` / `SecurityException` if actor requested the refund.

### 3.5 Reject Refund
- **Route**: `POST /api/v1/billing/admin/refunds/{id}/reject`
- **Request Body**:
  ```json
  {
    "action": "REJECT",
    "notes": "Duplicate claim; transaction already reversed"
  }
  ```

### 3.6 Submit Approved Refund to Provider
- **Route**: `POST /api/v1/billing/admin/refunds/{id}/submit`

### 3.7 Trigger Automated Reconciliation
- **Route**: `POST /api/v1/billing/admin/refunds/{id}/reconcile`
- Queries payment provider adapter for authoritative status and finalizes or escalates accordingly.
