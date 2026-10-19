# Module 14: Webhook Ingestion & Cryptographic Signature Verification

## 1. Overview
The Webhook Ingestion Engine guarantees that incoming payment provider webhooks (e.g., Razorpay, Stripe) are cryptographically validated, deduplicated, and durably persisted prior to acknowledging acceptance back to the payment provider.

---

## 2. Security Boundaries & Fail-Closed Design

### 2.1 Raw Request Byte Preservation
- Cryptographic HMAC-SHA256 digests depend strictly on the raw bytes sent by the provider.
- In `PaymentWebhookController`, incoming requests bind `@RequestBody String rawPayload` (or raw byte array) prior to any JSON deserialization or mapping.
- Re-serializing JSON or parsing into Jackson maps prior to signature calculation would alter key ordering, numeric precision, and whitespace, causing signature validation to fail or masking tampering.

### 2.2 Constant-Time Signature Comparison
- To prevent timing attacks (side-channel analysis of partial string matches), signature comparison is performed using `java.security.MessageDigest.isEqual(byte[] a, byte[] b)`.
- If either the signature or computed HMAC is null or different in length, comparison fails immediately in constant time.

### 2.3 Fail-Closed Webhook Secret & Signature Validation
- If the configured webhook secret is null, blank, or empty, the system **fails closed**:
  - Rejects the request with HTTP `400 Bad Request`.
  - Does not persist the event as a valid accepted event.
  - Logs a security alert without leaking secret configuration or raw cryptographic material.
- If the signature header (`X-Razorpay-Signature`, `Stripe-Signature`, etc.) is absent or empty:
  - Immediately returns HTTP `400 Bad Request`.
  - Webhook processing halts before any business transaction or state modification.

### 2.4 Payload Size Protection
- Webhook payloads are restricted to a maximum size of **256 KB** (`262,144 bytes`).
- Requests exceeding this boundary are rejected with HTTP `413 Payload Too Large` or `400 Bad Request` to prevent DoS attacks via unbounded memory consumption.

---

## 3. Supported Provider Protocols

### 3.1 Razorpay
- **Header**: `X-Razorpay-Signature`
- **Algorithm**: `HmacSHA256` computed over the exact raw body string using the configured `webhookSecret`.
- **Payload Schema**:
  - `event`: Event name (e.g., `payment.captured`, `payment.failed`, `refund.processed`).
  - `payload.payment.entity`: Payment entity object containing `id`, `order_id`, `amount` (in smallest currency unit / paise), `currency`, `status`.
- **Acknowledgement**: HTTP `200 OK` with JSON `{"status": "ok"}`.

### 3.2 Stripe
- **Header**: `Stripe-Signature` (format: `t=timestamp,v1=signature`)
- **Algorithm**: `HmacSHA256` computed over `${timestamp}.${rawBody}`.
- **Timestamp Tolerance**: Enforced with configurable clock-skew window (default 300 seconds) to prevent replay attacks.
- **Acknowledgement**: HTTP `200 OK`.

---

## 4. Ingestion Lifecycle Sequence

```mermaid
sequenceDiagram
    autonumber
    actor Provider as Payment Provider
    participant Ctrl as PaymentWebhookController
    participant Svc as WebhookIngestionService
    participant DB as PostgreSQL (billing_webhook_events)
    participant Worker as WebhookEventProcessingService

    Provider->>Ctrl: POST /api/v1/webhooks/payments/{provider} (Raw Body, Signature Header)
    Ctrl->>Svc: ingestWebhook(provider, rawPayload, headers)
    Svc->>Svc: Validate Payload Size (<= 256KB)
    Svc->>Svc: Verify Cryptographic Signature (Constant-Time HMAC-SHA256)
    alt Signature / Secret Invalid or Missing
        Svc-->>Ctrl: IngestionResult.rejected("INVALID_SIGNATURE")
        Ctrl-->>Provider: HTTP 400 Bad Request
    else Signature Valid
        Svc->>Svc: Parse & Extract Provider Event ID and Type
        Svc->>DB: Check & Insert Event (uq_billing_webhook_provider_event)
        alt Duplicate Event Found
            Svc-->>Ctrl: IngestionResult.duplicateAccepted(eventId)
            Ctrl-->>Provider: HTTP 200 OK (Idempotent Ack)
        else New Event Persisted
            DB-->>Svc: Persisted Record (status=ACCEPTED)
            Svc-->>Ctrl: IngestionResult.accepted(recordId)
            Ctrl-->>Provider: HTTP 200 OK (Durable Ack)
            Svc->>Worker: Trigger Async Event Processing (or Queue)
        end
    end
```
