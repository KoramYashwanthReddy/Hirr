# Module 11 — Payment Provider Integration API Specification

## 1. Customer Checkout Endpoints

### 1.1. Create Checkout Payment Order
- **Path**: `POST /api/v1/billing/checkout/payment-order`
- **Security**: Authenticated (`USER`, `RECRUITER`, `COMPANY_ADMIN`, `SUPER_ADMIN`)
- **Headers**:
  - `Idempotency-Key` (Optional): Unique string for duplicate request suppression.
- **Request Body**:
```json
{
  "planId": 2,
  "billingInterval": "MONTHLY",
  "couponCode": "SAVE50",
  "provider": "RAZORPAY",
  "notes": "HirrApp Pro Subscription"
}
```
- **Success Response (200 OK)**:
```json
{
  "transactionId": 105,
  "orderId": "order_HirrApp105_712839",
  "provider": "RAZORPAY",
  "amount": 1499.50,
  "originalAmount": 2999.00,
  "discountAmount": 1499.50,
  "currency": "INR",
  "keyId": "rzp_test_1DP5mmOlF5G5ag",
  "status": "ORDER_PENDING",
  "planCode": "PRO_TIER",
  "billingInterval": "MONTHLY"
}
```

---

### 1.2. Cryptographic Payment Verification & Activation
- **Path**: `POST /api/v1/billing/checkout/verify`
- **Security**: Authenticated
- **Request Body**:
```json
{
  "transactionId": 105,
  "providerOrderId": "order_HirrApp105_712839",
  "providerPaymentId": "pay_O7dKsd82910kd",
  "signature": "c5f5906e5797669d0d3b66cb4b27606774fb1db6b3d11b33946ca829d5a7d65b"
}
```
- **Success Response (200 OK)**:
```json
{
  "transactionId": 105,
  "subscriptionId": 42,
  "status": "ACTIVE",
  "invoiceNumber": "INV-2026-10042",
  "activatedAt": "2026-10-18T00:15:00Z",
  "message": "Payment verified and subscription activated successfully."
}
```
- **Error Response (400 Bad Request / 402 Payment Required)**:
```json
{
  "timestamp": "2026-10-18T00:15:00.123Z",
  "status": 402,
  "error": "Payment Required",
  "message": "Payment signature verification failed. Untrusted payment assertion rejected.",
  "path": "/api/v1/billing/checkout/verify"
}
```

---

### 1.3. Get Transaction Status
- **Path**: `GET /api/v1/billing/checkout/payments/{transactionId}`
- **Security**: Authenticated (Enforces ownership guard)
- **Success Response (200 OK)**:
```json
{
  "id": 105,
  "provider": "RAZORPAY",
  "providerOrderId": "order_HirrApp105_712839",
  "providerPaymentId": "pay_O7dKsd82910kd",
  "amount": 1499.50,
  "currency": "INR",
  "status": "SUCCEEDED",
  "normalizedStatus": "SUCCEEDED",
  "createdAt": "2026-10-18T00:14:00Z"
}
```

---

### 1.4. Retry Checkout Payment Order
- **Path**: `POST /api/v1/billing/checkout/payments/{transactionId}/retry`
- **Security**: Authenticated (Enforces ownership guard)
- **Success Response (200 OK)**: Returns refreshed `PaymentOrderResponse`.

---

## 2. Super Admin & Platform Management Endpoints

### 2.1. List Configured Providers
- **Path**: `GET /api/v1/admin/billing/providers` (and `/api/super-admin/billing/providers`)
- **Security**: Requires `ROLE_SUPER_ADMIN`
- **Success Response (200 OK)**:
```json
[
  {
    "providerIdentifier": "RAZORPAY",
    "name": "Razorpay Payment Gateway",
    "enabled": true,
    "defaultProvider": true,
    "environmentMode": "TEST",
    "keyId": "rzp_test_1DP5mmOlF5G5ag",
    "maskedSecret": "rzp_test_****",
    "supportedCurrencies": ["INR", "USD"],
    "supportedPaymentMethods": ["CARD", "UPI", "NETBANKING", "WALLET"],
    "supportsRefunds": true,
    "healthy": true
  }
]
```

---

### 2.2. Provider Health Check
- **Path**: `GET /api/v1/admin/billing/providers/{providerId}/health`
- **Security**: Requires `ROLE_SUPER_ADMIN`
- **Success Response (200 OK)**:
```json
{
  "providerIdentifier": "RAZORPAY",
  "healthy": true,
  "message": "Razorpay API adapter healthy and credentials configured.",
  "latencyMs": 14,
  "checkedAt": "2026-10-18T00:15:30Z"
}
```

---

### 2.3. Refresh Transaction Status from Provider
- **Path**: `POST /api/v1/admin/billing/providers/transactions/{transactionId}/refresh`
- **Security**: Requires `ROLE_SUPER_ADMIN`
- **Success Response (200 OK)**:
```json
{
  "id": 105,
  "provider": "RAZORPAY",
  "providerOrderId": "order_HirrApp105_712839",
  "providerPaymentId": "pay_O7dKsd82910kd",
  "amount": 1499.50,
  "currency": "INR",
  "status": "SUCCEEDED",
  "normalizedStatus": "SUCCEEDED",
  "lastStatusCheckAt": "2026-10-18T00:15:45Z"
}
```
