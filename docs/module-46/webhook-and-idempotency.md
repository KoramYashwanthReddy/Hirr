# MODULE 46: PAYMENT WEBHOOKS & DURABLE IDEMPOTENCY SPECIFICATION

**System:** HirrApp Billing Platform  
**Components:** `PaymentWebhookController`, `WebhookIngestionServiceImpl`, `WebhookEventProcessingServiceImpl`, `IdempotencyService`  
**Status:** Production-Grade Specification  

---

## 1. Webhook Ingestion Architecture

Payment gateway webhooks (e.g. Razorpay, Stripe) deliver asynchronous, critical financial signals. HirrApp enforces a fail-closed, durable ingestion architecture:

```mermaid
sequenceDiagram
    autonumber
    actor Gateway as Payment Gateway
    participant Ctl as PaymentWebhookController
    participant Ingest as WebhookIngestionServiceImpl
    participant DB as BillingWebhookEventRepository
    participant Worker as WebhookEventProcessingServiceImpl
    participant Sub as SubscriptionActivationGuard

    Gateway->>Ctl: POST /api/v1/webhooks/payments/{provider}
    Ctl->>Ingest: ingestWebhook(provider, rawBody, signature, eventId)
    
    alt Payload > 256KB or Empty
        Ingest-->>Ctl: HTTP 400 Bad Request (Payload size limit exceeded)
    else Missing / Blank Signature
        Ingest-->>Ctl: HTTP 400 Bad Request (Missing signature)
    else Missing Webhook Secret
        Ingest-->>Ctl: HTTP 400 Bad Request (FAIL-CLOSED: Secret unconfigured)
    else Invalid HMAC SHA256 Signature
        Ingest-->>Ctl: HTTP 400 Bad Request (Invalid signature)
    else Cryptographically Verified
        Ingest->>DB: findByProviderEventId(effectiveProviderEventId)
        alt Duplicate Event ID
            DB-->>Ingest: Existing Event Found
            Ingest-->>Ctl: HTTP 200 OK (DUPLICATE_IGNORED)
        else Fresh Event
            Ingest->>DB: save(BillingWebhookEventEntity - RECEIVED)
            Ingest-->>Ctl: HTTP 200 OK (ACCEPTED)
            Ctl-->>Gateway: HTTP 200 OK
            
            Note over Ingest,Worker: Asynchronous / Event Worker Processing
            Worker->>DB: Claim Event (PROCESSING)
            Worker->>Sub: Verify & Activate / Transition State
            Worker->>DB: Update Status (PROCESSED)
        end
    end
```

---

## 2. Ingestion Defense Safeguards

1. **Fail-Closed Secret Enforcement:**
   - If `resolveWebhookSecret(provider)` returns null or blank, webhook processing is strictly blocked. An event is never processed without authenticating against a configured secret.
2. **Payload Size Guard (256 KB):**
   - Webhook payloads exceeding 262,144 bytes are rejected immediately to protect against denial-of-service (DoS) memory exhaustion.
3. **Cryptographic Signature Verification:**
   - Evaluated using standard HMAC SHA256 over raw unparsed request bytes (`StandardCharsets.UTF_8`).
4. **Durable Receipting Before Acknowledgment:**
   - A unique database index on `billing_webhook_events(provider_event_id)` ensures deduplication at the storage layer.

---

## 3. Idempotency Mechanisms Across Financial Workflows

| Operation | Idempotency Key Location | Storage Model | Failure Behavior |
|---|---|---|---|
| Checkout Order Creation | Request header / body `idempotencyKey` | `CheckoutSessionEntity` (`idempotency_key` unique) | Returns existing active session and provider order ID. |
| Webhook Event Delivery | Provider header `X-Razorpay-Event-Id` / JSON payload `id` | `BillingWebhookEventEntity` (`provider_event_id` unique) | Returns HTTP 200 with duplicate flag; suppresses double activation. |
| Customer Plan Switch | Request DTO `idempotencyKey` | `IdempotentRequestEntity` / Audit Ledger | Returns cached `PlanChangeResultDto`. |
| Refund Initiation | Request DTO `idempotencyKey` | `RefundEntity` (`idempotency_key` unique) | Returns existing refund record and current gateway status. |
| Quota Consumption | Workspace request `idempotencyKey` | `UsageRecordEntity` (`idempotency_key` unique) | Prevents double-deduction of recruiter seats or posting credits. |
