# Module 29 — API Contracts and Operations

## 1. Executive Summary

Module 29 exposes standardized REST API endpoints for webhook ingestion, targeted subscription reconciliation, global administrative sweeps, reconciliation audit retrieval, and manual webhook replay. All API payloads adhere to the standard `ApiResponse<T>` envelope established in earlier modules.

---

## 2. API Endpoint Specification

### 2.1 Webhook Ingestion Endpoint
- **URL**: `POST /api/v1/billing/webhooks/razorpay`
- **Security**: Public endpoint; authenticated cryptographically via `X-Razorpay-Signature`.
- **Headers**:
  - `Content-Type: application/json`
  - `X-Razorpay-Signature: <hmac_hex>`
  - `X-Razorpay-Event-Id: <provider_event_id>` (optional)
- **Response (200 OK)**:
```json
{
  "status": "ACCEPTED",
  "eventId": "wh_evt_8c91a0f443b8",
  "providerEventId": "evt_001",
  "eventType": "payment.captured",
  "duplicate": false
}
```
- **Error Responses**:
  - `400 Bad Request`: Invalid signature, missing payload, or unconfigured secret.
  - `413 Payload Too Large`: Body exceeds 256 KB.

---

### 2.2 Targeted Subscription Reconciliation
- **URL**: `POST /api/v1/billing/subscriptions/reconciliation/targeted`
- **Security**: `ROLE_COMPANY_ADMIN` (for own company) or `ROLE_SUPER_ADMIN`.
- **Request Body**:
```json
{
  "companyId": 1001,
  "subscriptionId": 55,
  "reason": "Customer reported billing discrepancy"
}
```
- **Response (200 OK)**:
```json
{
  "success": true,
  "message": "Targeted reconciliation completed successfully",
  "data": {
    "subscriptionId": 55,
    "companyId": 1001,
    "previousStatus": "ACTIVE",
    "reconciledStatus": "ACTIVE",
    "discrepancyType": "PENDING_DOWNGRADE_MATURED",
    "actionTaken": "DOWNGRADE_APPLIED",
    "details": "Matured scheduled downgrade to plan 10 (v1) applied",
    "reconciledAt": "2026-10-31T16:20:00",
    "correlationId": "corr-rec-01"
  }
}
```

---

### 2.3 Global Reconciliation Sweep (Super Admin)
- **URL**: `POST /api/v1/billing/subscriptions/reconciliation/global`
- **Security**: `ROLE_SUPER_ADMIN` only.
- **Response (200 OK)**:
```json
{
  "success": true,
  "message": "Global subscription reconciliation run completed",
  "data": {
    "totalEvaluated": 150,
    "totalReconciled": 3,
    "discrepanciesHealed": 3,
    "errorsEncountered": 0,
    "startedAt": "2026-10-31T16:00:00",
    "completedAt": "2026-10-31T16:00:04",
    "correlationId": "global-sweep-492"
  }
}
```

---

### 2.4 Reconciliation Audit History
- **URL**: `GET /api/v1/billing/subscriptions/reconciliation/audits/{subscriptionId}`
- **Security**: `ROLE_COMPANY_ADMIN` (for own company) or `ROLE_SUPER_ADMIN`.
- **Response (200 OK)**:
```json
{
  "success": true,
  "data": [
    {
      "id": 1,
      "companyId": 1001,
      "subscriptionId": 55,
      "previousStatus": "ACTIVE",
      "reconciledStatus": "ACTIVE",
      "discrepancyType": "SCHEDULED_DOWNGRADE",
      "actionTaken": "DOWNGRADE_SCHEDULED",
      "details": "Scheduled downgrade to plan COMPANY_BASIC at 2026-11-15T00:00:00",
      "correlationId": "corr-downgrade-01",
      "triggeredBy": "admin@acme.com",
      "createdAt": "2026-10-31T10:00:00"
    }
  ]
}
```

---

### 2.5 Webhook Event Manual Replay (Super Admin)
- **URL**: `POST /api/v1/billing/subscriptions/reconciliation/webhooks/{eventId}/replay`
- **Security**: `ROLE_SUPER_ADMIN` only.
- **Response (200 OK)**:
```json
{
  "success": true,
  "message": "Webhook event replayed successfully",
  "data": {
    "eventId": "wh_stuck_01",
    "status": "PROCESSED"
  }
}
```

