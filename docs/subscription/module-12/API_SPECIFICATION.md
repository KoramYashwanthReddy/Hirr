# Module 12 — Secure Checkout Engine API Specification

## 1. Customer Checkout Endpoints

### 1.1. Create Checkout Session
- **Path**: `POST /api/v1/billing/checkouts`
- **Security**: Authenticated (`USER`, `RECRUITER`, `COMPANY_ADMIN`, `SUPER_ADMIN`)
- **Request Body**:
```json
{
  "planId": 2,
  "billingInterval": "MONTHLY",
  "couponCode": "SAVE30",
  "operationType": "NEW_SUBSCRIPTION",
  "idempotencyKey": "chk_unique_idempotency_123"
}
```
- **Response (200 OK)**:
```json
{
  "success": true,
  "message": "Checkout session created successfully",
  "data": {
    "id": 15,
    "checkoutReference": "CHK-1729210000000-8F2A",
    "billingAccountId": 500,
    "operationType": "NEW_SUBSCRIPTION",
    "planId": 2,
    "planCode": "PRO_TIER",
    "planName": "Professional Plan",
    "billingInterval": "MONTHLY",
    "status": "CREATED",
    "currency": "INR",
    "baseAmount": 2999.00,
    "discountAmount": 899.70,
    "prorationAmount": 0.00,
    "taxAmount": 0.00,
    "payableAmount": 2099.30,
    "couponCode": "SAVE30",
    "provider": "RAZORPAY",
    "expiresAt": "2026-10-18T00:50:00Z",
    "zeroPaymentRequired": false,
    "retryEligible": false,
    "cancellable": true,
    "pricingSnapshot": {
      "basePrice": 2999.00,
      "baseAmount": 2999.00,
      "couponCode": "SAVE30",
      "discountAmount": 899.70,
      "payableAmount": 2099.30,
      "effectiveAt": "2026-10-18T00:20:00Z"
    }
  }
}
```

---

### 1.2. Initiate Payment Order
- **Path**: `POST /api/v1/billing/checkouts/{checkoutReference}/payment`
- **Security**: Authenticated (Owner of session billing account)
- **Request Body**:
```json
{
  "provider": "RAZORPAY",
  "idempotencyKey": "pay_idem_123"
}
```
- **Response (200 OK)**:
```json
{
  "success": true,
  "message": "Payment order initiated successfully",
  "data": {
    "checkoutReference": "CHK-1729210000000-8F2A",
    "paymentTransactionId": 88,
    "transactionNo": "TXN-1729210000000-C3D4",
    "provider": "RAZORPAY",
    "providerOrderId": "order_rzp_987654321",
    "checkoutKeyId": "rzp_test_1DP5mmOlF5G5ag",
    "payableAmount": 2099.30,
    "currency": "INR",
    "status": "PAYMENT_PENDING",
    "zeroPaymentRequired": false,
    "expiresAt": "2026-10-18T00:50:00Z"
  }
}
```

---

### 1.3. Cryptographically Complete Checkout (SEC-01)
- **Path**: `POST /api/v1/billing/checkouts/{checkoutReference}/complete`
- **Security**: Authenticated
- **Request Body**:
```json
{
  "providerOrderId": "order_rzp_987654321",
  "providerPaymentId": "pay_O7dKsd82910kd",
  "providerSignature": "c5f5906e5797669d0d3b66cb4b27606774fb1db6b3d11b33946ca829d5a7d65b"
}
```
- **Response (200 OK)**:
```json
{
  "success": true,
  "message": "Checkout completed successfully",
  "data": {
    "checkoutReference": "CHK-1729210000000-8F2A",
    "checkoutStatus": "COMPLETED",
    "verified": true,
    "subscriptionId": 42,
    "subscriptionStatus": "ACTIVE",
    "paymentTransactionId": 88,
    "transactionNo": "TXN-1729210000000-C3D4",
    "providerPaymentId": "pay_O7dKsd82910kd",
    "invoiceId": 777,
    "invoiceNumber": "INV-2026-TEST-001",
    "amountPaid": 2099.30,
    "currency": "INR",
    "completedAt": "2026-10-18T00:22:00Z"
  }
}
```

---

### 1.4. Cancel Checkout Session
- **Path**: `POST /api/v1/billing/checkouts/{checkoutReference}/cancel`
- **Security**: Authenticated
- **Request Body**:
```json
{
  "reason": "Customer opted for different tier"
}
```

---

### 1.5. Retry Checkout Session
- **Path**: `POST /api/v1/billing/checkouts/{checkoutReference}/retry`
- **Security**: Authenticated

---

## 2. Super Admin Checkout Endpoints

- `GET /api/v1/admin/billing/checkouts` (and `/api/super-admin/billing/checkouts`): Lists all sessions across tenants with pagination and filtering.
- `GET /api/v1/admin/billing/checkouts/{id}`: Detailed inspection of a specific checkout session.
- `POST /api/v1/admin/billing/checkouts/expire-sweeper`: Manually triggers background expiration sweep.
- `POST /api/v1/admin/billing/checkouts/{id}/expire`: Manually expires an individual checkout session.
