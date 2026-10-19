# Module 13: API Specification

## 1. Customer Verification Endpoints

### 1.1 Complete Payment & Verification
- **Path**: `POST /api/billing/checkout/{sessionId}/complete`
- **Security**: Authenticated user (must own the checkout session's billing account).
- **Request Body**:
  ```json
  {
    "providerPaymentId": "pay_TEST1234567890",
    "providerOrderId": "order_TEST1234567890",
    "signature": "a1b2c3d4e5f6...",
    "idempotencyKey": "idem_123"
  }
  ```
- **Responses**:
  - `200 OK`:
    ```json
    {
      "checkoutSessionId": "chk_session_123",
      "paymentStatus": "SUCCEEDED",
      "verificationOutcome": "VERIFIED_SUCCESS",
      "verificationMethod": "RAZORPAY_HMAC_SHA256",
      "subscriptionStatus": "ACTIVE",
      "verifiedAt": "2026-10-18T00:50:00Z"
    }
    ```
  - `400 Bad Request`: When signature is invalid, secret is missing, or amount/currency mismatches:
    ```json
    {
      "timestamp": "2026-10-18T00:50:00Z",
      "status": 400,
      "error": "Bad Request",
      "message": "Payment signature verification failed: INVALID_SIGNATURE - Signature does not match calculated HMAC"
    }
    ```

---

## 2. Super Admin Verification Operations

### 2.1 Fetch Payment Verification Audit Details
- **Path**: `GET /api/super-admin/billing/payments/{orderId}/verification`
- **Security**: `ROLE_SUPER_ADMIN`
- **Response `200 OK`**:
  ```json
  {
    "transactionId": "TXN-9023",
    "provider": "RAZORPAY",
    "providerOrderId": "order_HirrApp9988",
    "providerPaymentId": "pay_HirrApp9988",
    "amount": 2999.00,
    "currency": "INR",
    "status": "SUCCEEDED",
    "verificationOutcome": "VERIFIED_SUCCESS",
    "verificationMethod": "RAZORPAY_HMAC_SHA256",
    "verificationDiscrepancy": null,
    "verifiedAt": "2026-10-18T00:45:12Z",
    "verifiedBy": "system-razorpay-callback",
    "createdAt": "2026-10-18T00:44:00Z"
  }
  ```

### 2.2 Re-verify Payment with Provider
- **Path**: `POST /api/super-admin/billing/payments/{id}/reverify`
- **Security**: `ROLE_SUPER_ADMIN`
- **Request Parameters / Body**: Optional `reason` query param or JSON payload.
- **Response `200 OK`**:
  ```json
  {
    "transactionId": "TXN-9023",
    "status": "SUCCEEDED",
    "verificationOutcome": "VERIFIED_SUCCESS",
    "verificationMethod": "SERVER_TO_SERVER_API",
    "verifiedAt": "2026-10-18T00:55:00Z",
    "message": "Payment successfully re-verified against provider"
  }
  ```
