# Outbox Lifecycle & Publishing Engine

## Lifecycle State Machine

Every domain event persisted in HirrApp transitions through a deterministic state machine:

```mermaid
stateDiagram-v2
    [*] --> PENDING: Atomic Transaction Insert
    PENDING --> PROCESSING: Worker Lease Claim (claim_token, claim_until)
    PROCESSING --> PROCESSED: Transport Dispatch Success
    PROCESSING --> PENDING: Transient Failure (Exponential Backoff, attempts < 5)
    PROCESSING --> DEAD_LETTER: Retry Exhausted (attempts >= 5)
    PROCESSING --> PENDING: Expired Lease Recovery (Worker Crash)
    DEAD_LETTER --> PENDING: Manual Admin Retry / Replay
    PROCESSED --> [*]
```

### State Definitions
1. **`PENDING`**: Event has committed atomically with the business entity. It is waiting for the background publisher. Its `available_at` timestamp dictates when it becomes eligible for claiming.
2. **`PROCESSING`**: Claimed by a publisher worker. Secured by a unique `claim_token` (UUID) and a time-bounded lease (`claim_until = now + 30s`). Other workers cannot claim this event during the lease window.
3. **`PROCESSED`**: Successfully dispatched to transports (internal Spring `ApplicationEventPublisher`, `WebhookDeliveryEnqueuer`). `processed_at` is set, and claim tokens are cleared.
4. **`FAILED`**: Transient failure flag or intermediate error state.
5. **`DEAD_LETTER`**: Event has exceeded maximum retry attempts (default 5). Removed from normal automated polling. Alerts are raised and operational visibility is provided via Super Admin console for inspection and manual recovery.

---

## Concurrency & Lease Fencing

To support active-active multi-instance cluster deployments:
- Workers query pending events where `status = 'PENDING'` and `available_at <= now` and `claim_until IS NULL` (or expired).
- A bounded batch (default 25 events) is claimed atomically within a short transaction (`claimPendingBatch`).
- The actual event dispatching occurs **outside** database transactions.
- Once dispatch completes, the worker updates the outbox row matching both `event_id` and its specific `claim_token`. If the lease expired and another worker stole the event, the stale worker's update is discarded without corrupting state.
