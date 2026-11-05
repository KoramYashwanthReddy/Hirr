# Module 29 — Payment Event Inbox and Idempotency

## 1. Executive Summary

Distributed payment gateways retry webhook deliveries aggressively when network congestion, timeouts, or server restarts delay an acknowledgment. If an application processes retried webhooks naively, it risks multiple activations, duplicate renewals, or race conditions.

Module 29 implements the **Transactional Inbox Pattern** coupled with **Multi-Level Idempotency Guards**:
1. Every validated webhook is persisted to `billing_webhook_events` before business processing begins.
2. A unique database constraint on `(provider, provider_event_id)` catches concurrent duplicates at the database engine level.
3. If an event has already been received, it is immediately acknowledged with HTTP 200 without repeating financial side effects or triggering duplicate outbox events.
4. Downstream state transitions verify prior transaction states (e.g., if a transaction is already `SUCCEEDED`, reprocessing exits cleanly).

---

## 2. Ingestion & Inbox Lifecycle

```mermaid
stateDiagram-v2
    [*] --> ACCEPTED: Webhook Validated & Ingested
    ACCEPTED --> PROCESSING: Worker Claims Event
    PROCESSING --> PROCESSED: Side Effects Applied Successfully
    PROCESSING --> RETRY_SCHEDULED: Transient Failure (DB Lock / Network Timeout)
    RETRY_SCHEDULED --> PROCESSING: Exponential Backoff Retry
    PROCESSING --> FAILED: Non-Retryable Error (Amount Mismatch / Malformed)
    RETRY_SCHEDULED --> DEAD_LETTERED: Retry Limit (5) Exhausted
    PROCESSING --> RECONCILIATION_REQUIRED: Dispute / Chargeback Investigation
    PROCESSING --> DUPLICATE: Repeated Delivery Detected
```

### 2.1 State Definitions

| Status | Description | Actionable Path |
|---|---|---|
| `ACCEPTED` | Cryptographically validated and durably persisted in inbox. | Ready for processing worker. |
| `PROCESSING` | Worker has claimed event with optimistic or pessimistic lock. | Under active execution. |
| `PROCESSED` | Financial updates, state transitions, cache invalidations, and outbox records committed. | Terminal success. |
| `RETRY_SCHEDULED`| Transient error encountered (e.g., optimistic lock exception). | Exponential backoff job will re-execute. |
| `FAILED` | Deterministic, non-retryable failure (e.g., currency mismatch, tampered payload). | Quarantined; manual review required. |
| `DEAD_LETTERED` | 5 retries exhausted without resolution. | Alert generated; operational runbook triage. |
| `RECONCILIATION_REQUIRED` | Provider dispute or chargeback event flagged. | Compliance operator review. |
| `DUPLICATE` | Identical `provider_event_id` received while prior is already processed/accepted. | Return 200 OK immediately. |

---

## 3. Idempotency Mechanisms

### 3.1 Tier 1: Gateway Ingress Deduplication (`provider_event_id`)
When Razorpay dispatches `evt_123456789`:
```java
Optional<BillingWebhookEventEntity> existing = webhookEventRepository
        .findByProviderAndProviderEventId(provider, providerEventId);

if (existing.isPresent()) {
    log.info("Duplicate webhook delivery detected for provider {} event {} (current status: {})",
            provider, providerEventId, existing.get().getStatus());
    return WebhookIngestionResult.duplicate(existing.get().getEventId(), providerEventId);
}
```
If two identical webhook requests arrive concurrently, the unique index `idx_billing_wh_provider_evt` on `(provider, provider_event_id)` forces one transaction to fail with a constraint violation, which is caught and gracefully mapped to `duplicate`.

### 3.2 Tier 2: Transaction State Idempotency
During event processing (`payment.captured`):
```java
if (tx.getStatus() == TransactionStatus.SUCCEEDED) {
    log.info("Transaction {} already SUCCEEDED. Idempotently completing webhook event without repeating activation.",
            tx.getTransactionNo());
    event.setStatus(WebhookProcessingStatus.PROCESSED);
    return event;
}
```
If an operator manually triggers a replay of an event whose transaction already succeeded, the system exits cleanly without re-billing, re-crediting, or extending subscription durations multiple times.

### 3.3 Tier 3: Outbox Deduplication (`eventId` / `correlationId`)
All outbox events produced by subscription transitions carry unique UUIDs and correlation IDs, enabling downstream event subscribers to detect duplicate messages using their own consumer inbox tables.

---

## 4. Replay Safety for Operations

Operators can manually replay stuck or failed webhook events via the admin API:
- Replay is only permitted for non-sensitive events or events in `FAILED` / `DEAD_LETTERED` status.
- Replaying an event creates a structured audit record in `billing_subscription_reconciliation_audits` capturing the operator ID, prior status, and correlation ID.
- Because all business handlers are idempotent, replaying an already completed event produces no side effects.

