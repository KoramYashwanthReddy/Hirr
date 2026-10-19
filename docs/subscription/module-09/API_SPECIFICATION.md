# REST API Specification — Module 09

## Plan Upgrade, Downgrade & Proration Endpoints

All customer endpoints are rooted at `/api/v1/billing/subscriptions/{subscriptionId}/plan-change` and require authentication. Access is strictly scoped to the billing account owner via `BillingOwnershipGuard`.

---

### 1. Preview Plan Change
**`POST /api/v1/billing/subscriptions/{subscriptionId}/plan-change/preview`**

Generates a side-effect-free, read-only proration and adjustment preview.

#### Request Body
```json
{
  "targetPlanId": 2,
  "targetPlanVersionId": 1,
  "timing": "IMMEDIATE" // Optional: "IMMEDIATE" or "SCHEDULED_AT_RENEWAL"
}
```

#### Response (200 OK)
```json
{
  "success": true,
  "preview": {
    "subscriptionId": 10,
    "currentPlanId": 1,
    "currentPlanName": "Starter",
    "currentPrice": 1000.00,
    "targetPlanId": 2,
    "targetPlanName": "Professional",
    "targetPrice": 2000.00,
    "currency": "INR",
    "changeType": "UPGRADE",
    "timing": "IMMEDIATE",
    "currentPeriodStart": "2026-10-01T00:00:00",
    "currentPeriodEnd": "2026-11-01T00:00:00",
    "effectiveDate": "2026-10-16T12:00:00",
    "totalPeriodSeconds": 2678400,
    "remainingPeriodSeconds": 1339200,
    "remainingFraction": 0.50000000,
    "proratedUnusedAmount": 500.00,
    "proratedChargeAmount": 1000.00,
    "netAmountDue": 500.00,
    "creditAmount": 0.00,
    "paymentRequired": true,
    "previewTimestamp": "2026-10-16T12:00:00"
  }
}
```

---

### 2. Confirm Plan Change
**`POST /api/v1/billing/subscriptions/{subscriptionId}/plan-change/confirm`**

Confirms and executes the requested plan change. Enforces the Zero Fake Payments rule: if `netAmountDue > 0`, a valid `providerPaymentId` must be supplied.

#### Request Body
```json
{
  "targetPlanId": 2,
  "timing": "IMMEDIATE",
  "providerPaymentId": "pay_rzp_mock_123456",
  "providerOrderId": "order_rzp_mock_654321",
  "idempotencyKey": "idem_pc_98765"
}
```

#### Response (200 OK)
```json
{
  "success": true,
  "message": "Plan change successfully executed immediately",
  "result": {
    "operationKey": "PCO-E8F7A12C",
    "subscriptionId": 10,
    "previousPlanId": 1,
    "targetPlanId": 2,
    "targetPlanName": "Professional",
    "changeType": "UPGRADE",
    "changeTiming": "IMMEDIATE",
    "status": "COMPLETED",
    "currency": "INR",
    "previousPlanPrice": 1000.00,
    "targetPlanPrice": 2000.00,
    "proratedUnusedAmount": 500.00,
    "proratedChargeAmount": 1000.00,
    "netAmountDue": 500.00,
    "creditAmount": 0.00,
    "effectiveDate": "2026-10-16T12:00:00",
    "transactionId": 888,
    "invoiceId": 999,
    "completedAt": "2026-10-16T12:00:00",
    "message": "Plan change successfully executed immediately"
  }
}
```

---

### 3. Retrieve Pending Scheduled Change
**`GET /api/v1/billing/subscriptions/{subscriptionId}/plan-change/pending`**

Returns the pending scheduled change, or empty object if none exists.

---

### 4. Cancel Pending Scheduled Change
**`DELETE /api/v1/billing/subscriptions/{subscriptionId}/plan-change/pending`**

Cancels an active scheduled change, reverting pending fields on the subscription.

---

### 5. Plan Change Audit History
**`GET /api/v1/billing/subscriptions/{subscriptionId}/plan-change/history`**

Returns chronological history of all plan changes on the subscription.
