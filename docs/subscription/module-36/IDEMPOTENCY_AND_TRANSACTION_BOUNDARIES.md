# Module 36: Idempotency & Transaction Boundaries Specification

## 1. Transaction Boundaries Architecture

### Principles:
1. **No External I/O Inside Active Transactions**:
   - Webhook callback consumption, provider API handshakes (Razorpay/Stripe), SMS/Email dispatches, and Redis locking occur *outside* transactional boundaries where possible.
   - Prevents database connection pool exhaustion caused by external network latency.

2. **Propagation Matrix**:
   - `executeConcurrencySafeRenewal`: `@Transactional(isolation = Isolation.READ_COMMITTED, propagation = Propagation.REQUIRED)`
   - `executeConcurrencySafeRefund`: `@Transactional(isolation = Isolation.READ_COMMITTED, propagation = Propagation.REQUIRED)`
   - `executeOptimisticSubscriptionUpdate`: Outer retry loop orchestrates inner atomic attempt via `@Transactional(propagation = Propagation.REQUIRES_NEW)`
   - `executeConcurrencySafeSeatAllocation`: `@Transactional(isolation = Isolation.READ_COMMITTED, propagation = Propagation.REQUIRED)`

---

## 2. Idempotency Coordination

### Refund Idempotency Protection:
- Any incoming refund request carrying an `idempotencyKey` triggers a deduplication check against `billing_refunds.idempotency_key`.
- If an operation with the same key was previously committed, the service detects the replay, increments the `idempotencyReplaysCount` metric, and short-circuits safely without duplicating financial side-effects.

### Webhook & Provider Idempotency:
- `billing_webhook_events` enforces `uq_billing_webhook_provider_event (provider, provider_event_id)`.
- Replayed webhook events from payment providers are recorded as idempotent acknowledgments, preventing duplicate subscription activations or multiple invoices.
