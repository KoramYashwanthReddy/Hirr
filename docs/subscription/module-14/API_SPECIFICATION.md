# Module 14: API Specification

## 1. Webhook Ingestion Endpoints (Public / Provider-Facing)

### 1.1 Ingest Payment Webhook
- **Method**: `POST`
- **Paths**:
  - `/api/v1/webhooks/payments/{provider}`
  - `/api/webhooks/payments/{provider}` (backward compatibility)
- **Security**: Public route with cryptographic HMAC-SHA256 signature verification.
- **Headers**:
  - `Content-Type: application/json`
  - `X-Razorpay-Signature: <hmac_hex>` (for Razorpay)
  - `Stripe-Signature: t=<timestamp>,v1=<hmac_hex>` (for Stripe)
- **Request Body**: Raw JSON payload (Max 256 KB).
- **Responses**:
  - `200 OK`:
    ```json
    {
      "status": "ok",
      "eventId": "evt_1234567890",
      "state": "ACCEPTED"
    }
    ```
  - `400 Bad Request`: When signature is invalid, signature header is missing, or payload is malformed / exceeds 256KB:
    ```json
    {
      "error": "BAD_REQUEST",
      "message": "Invalid webhook signature or secret not configured"
    }
    ```

---

## 2. Super Admin Operational Webhook Endpoints

All admin endpoints require `ROLE_SUPER_ADMIN` authorization.

### 2.1 List Webhook Events (Paginated & Filtered)
- **Method**: `GET`
- **Path**: `/api/super-admin/billing/webhooks`
- **Query Parameters**:
  - `provider` (optional): Filter by provider name (e.g., `RAZORPAY`, `STRIPE`)
  - `status` (optional): Filter by `ACCEPTED`, `PROCESSING`, `PROCESSED`, `FAILED`, `RETRY_SCHEDULED`, `DEAD_LETTERED`, `IGNORED_UNSUPPORTED`
  - `page` (optional, default `0`): Page index
  - `size` (optional, default `20`): Page size
- **Response `200 OK`**:
  ```json
  {
    "content": [
      {
        "id": 101,
        "provider": "RAZORPAY",
        "providerEventId": "evt_0987654321",
        "eventType": "payment.captured",
        "status": "PROCESSED",
        "providerOrderId": "order_HirrApp9988",
        "providerPaymentId": "pay_HirrApp9988",
        "paymentTransactionId": "TXN-9023",
        "attemptCount": 1,
        "maxAttempts": 5,
        "lastAttemptAt": "2026-10-18T00:50:00Z",
        "nextRetryAt": null,
        "processedAt": "2026-10-18T00:50:02Z",
        "errorCategory": null,
        "errorMessage": null,
        "receivedAt": "2026-10-18T00:49:58Z"
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 1,
    "totalPages": 1
  }
  ```

### 2.2 Get Webhook Event Details
- **Method**: `GET`
- **Path**: `/api/super-admin/billing/webhooks/{id}`
- **Response `200 OK`**: Full detail object including redacted payload preview and complete error traces.

### 2.3 Manual Retry / Re-process Webhook Event
- **Method**: `POST`
- **Path**: `/api/super-admin/billing/webhooks/{id}/retry`
- **Response `200 OK`**:
  ```json
  {
    "id": 101,
    "status": "ACCEPTED",
    "message": "Webhook event scheduled for immediate re-processing"
  }
  ```

### 2.4 Live Webhook Ingestion & Processing Statistics
- **Method**: `GET`
- **Path**: `/api/super-admin/billing/webhooks/stats`
- **Response `200 OK`**:
  ```json
  {
    "totalReceived": 1420,
    "processed": 1385,
    "retrying": 15,
    "deadLettered": 8,
    "failed": 12
  }
  ```
