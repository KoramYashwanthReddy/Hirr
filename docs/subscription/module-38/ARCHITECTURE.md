# HirrApp Module 38 — Transactional Outbox & Reliable Domain Event Publishing Engine

## Architecture Specification

### 1. Overview & Business Problem
In enterprise SaaS systems handling financial operations, billing subscriptions, invoices, and refunds, updating business state while publishing external notifications or events presents the **Dual-Write Problem**:
- If the database commits but the event publishing network call fails, downstream consumers and webhooks are never notified.
- If the event is published first but the local database transaction rolls back, downstream systems react to phantom state changes that never committed.

Module 38 solves this by implementing the **Transactional Outbox Pattern**:
1. Within the active business database transaction, both the entity state change and the domain event record are written to PostgreSQL.
2. If the transaction commits, both the entity state change and the `outbox_events` record commit together atomically.
3. If the transaction rolls back, both are discarded together.
4. A dedicated asynchronous background publisher (`ReliableOutboxEventPublisher`) polls eligible pending outbox records, claims them using concurrency-safe lease tokens, and dispatches them outside database transaction boundaries.
5. Delivery provides **at-least-once** guarantees with durable stable event IDs. Downstream consumers utilize the **Consumer Inbox Pattern** (`OutboxConsumerDeduplicationService`) to guarantee idempotent processing.

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant BusinessService as Billing/Subscription Service
    participant Database as PostgreSQL (Entities + outbox_events)
    participant Publisher as ReliableOutboxEventPublisher
    participant EventBus as Internal Event Bus / Webhook Engine
    participant Consumer as Downstream Consumer / Inbox

    Client->>BusinessService: Execute Business Command (e.g. Activate Subscription)
    BusinessService->>Database: BEGIN TRANSACTION
    BusinessService->>Database: UPDATE billing_subscriptions SET status = 'ACTIVE'
    BusinessService->>Database: INSERT INTO outbox_events (status = 'PENDING', event_id = 'evt-123', ...)
    BusinessService->>Database: COMMIT TRANSACTION
    Database-->>BusinessService: Success (Atomically Persisted)

    Note over Publisher,Database: Asynchronous Polling Cycle
    Publisher->>Database: Claim Pending Batch (status = 'PROCESSING', claim_token = 'tok-abc', claim_until = now + 30s)
    Database-->>Publisher: Return Claimed Batch

    Publisher->>EventBus: Dispatch Domain Event (evt-123)
    EventBus->>Consumer: Deliver Event (evt-123)
    Consumer->>Database: Check & Record in outbox_consumer_inbox (evt-123)
    Consumer-->>EventBus: Business Effect Applied Idempotently

    Publisher->>Database: Record Publication Outcome (status = 'PROCESSED', processed_at = now)
```

---

### 2. Core Components
- **`TransactionalOutboxService`**: Participates in active caller transactions (`Propagation.REQUIRED`) to atomically serialize and insert `OutboxEvent` records.
- **`ReliableOutboxEventPublisher`**: Scheduled background engine running batch claims, external dispatching without holding database locks, exponential backoff with jitter on transient failures, dead-letter routing on retry exhaustion, and automatic claim recovery for crashed workers.
- **`OutboxConsumerDeduplicationService`**: Enforces consumer inbox deduplication to guarantee at-most-once business side effects even under repeated at-least-once outbox deliveries.
- **`SuperAdminOutboxController`**: REST management API for live operational metrics, paginated event inspection, manual retry scheduling, and administrative replay.
- **`schema.sql` (Section 78)**: Database migration adding envelope fields (`tenant_id`, `correlation_id`, `causation_id`, `event_version`, `aggregate_version`), consumer inbox table (`outbox_consumer_inbox`), and operational indexes.
