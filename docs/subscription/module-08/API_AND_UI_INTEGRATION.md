# Module 08 — REST API & UI Integration

## 1. Customer REST API (`/api/v1/billing/trials`)

Enforces Spring Security authentication and tenant isolation via `BillingOwnershipGuard`.

### Endpoint Inventory

| Method | Endpoint | Authorization | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/billing/trials/eligibility?planId={id}` | `isAuthenticated()` | Pre-flight check evaluating trial eligibility for current user or company on the specified plan. |
| `POST` | `/api/v1/billing/trials/start` | `isAuthenticated()` | Initiates an eligible free trial with atomic duplicate prevention. |
| `GET` | `/api/v1/billing/trials/current` | `isAuthenticated()` | Retrieves the active trial status, days remaining, and plan terms for the current user/company. |
| `GET` | `/api/v1/billing/trials/status/{subscriptionId}` | `isAuthenticated()` | Retrieves trial status for a specific subscription with server-side IDOR ownership checks. |
| `POST` | `/api/v1/billing/trials/convert` | `isAuthenticated()` | Converts a trialing or expired subscription to active paid with verified third-party payment confirmation. |
| `POST` | `/api/v1/billing/trials/cancel/{subscriptionId}` | `isAuthenticated()` | Cancels an active trial before expiration, preventing future conversion or charges. |

---

## 2. SuperAdmin REST API (`/api/super-admin/billing`)

Enforces `hasAnyRole('ADMIN', 'SUPER_ADMIN')` authorization.

| Method | Endpoint | Authorization | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/super-admin/billing/trials/process-expirations` | `SUPER_ADMIN` / `ADMIN` | Background/scheduled processor scanning and transitioning expired trials to `EXPIRED`. |

---

## 3. Request & Response Payload Examples

### Start Trial Request (`POST /api/v1/billing/trials/start`)
```json
{
  "planId": 1,
  "planVersionId": 1,
  "billingAccountId": null
}
```

### Start Trial Response
```json
{
  "success": true,
  "message": "Trial started successfully",
  "trialStatus": {
    "subscriptionId": 500,
    "billingAccountId": 88,
    "userId": 101,
    "companyId": null,
    "planId": 1,
    "planName": "Candidate Pro",
    "trialStatus": "ACTIVE",
    "trialStartDate": "2026-10-17T21:40:00",
    "trialEndDate": "2026-10-31T21:40:00",
    "remainingDays": 14,
    "expired": false,
    "converted": false,
    "regularPlanPrice": 499.00,
    "currency": "INR"
  }
}
```

### Convert Trial Request (`POST /api/v1/billing/trials/convert`)
```json
{
  "subscriptionId": 500,
  "targetPlanId": 1,
  "paymentMethod": "CARD",
  "providerOrderId": "order_conv_500",
  "providerPaymentId": "pay_razorpay_verified_999888"
}
```

### Convert Trial Response
```json
{
  "success": true,
  "message": "Trial converted successfully to active paid subscription",
  "result": {
    "subscriptionId": 500,
    "status": "ACTIVE",
    "transactionNo": "TX-CONV-A1B2C3D4",
    "amountPaid": 499.00,
    "currency": "INR",
    "paidPeriodStart": "2026-10-17T21:45:00",
    "paidPeriodEnd": "2026-11-17T21:45:00",
    "success": true,
    "message": "Trial successfully converted to paid subscription"
  }
}
```
