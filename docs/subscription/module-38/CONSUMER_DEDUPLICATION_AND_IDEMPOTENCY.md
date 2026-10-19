# Consumer Deduplication & Idempotency Engine

## 1. The Consumer Inbox Pattern

At-least-once outbox delivery guarantees that no event is lost, but network retries or publisher restarts mean consumers **will** receive duplicate deliveries.

Module 38 implements the **Consumer Inbox Pattern** via `OutboxConsumerDeduplicationService` and the `outbox_consumer_inbox` table:

```mermaid
flowchart TD
    A[Event Delivered: eventId = evt-123] --> B{Exists in outbox_consumer_inbox<br/>for this consumer?}
    B -- Yes (Duplicate) --> C[Log Duplicate Warning]
    C --> D[Skip Business Action & Return Idempotently]
    B -- No (First Delivery) --> E[Execute Business Action]
    E --> F[Insert into outbox_consumer_inbox<br/>uk_consumer_inbox_event_consumer]
    F --> G[Commit Transaction]
```

---

## 2. Concurrency Safety & Unique Constraints

If multiple worker nodes deliver the same event concurrently:
- PostgreSQL enforces a unique constraint:
  ```sql
  CONSTRAINT uk_consumer_inbox_event_consumer UNIQUE (event_id, consumer_name)
  ```
- The second concurrent execution attempts to insert into `outbox_consumer_inbox` and triggers a `DataIntegrityViolationException`.
- `OutboxConsumerDeduplicationService` catches this violation and handles it cleanly as a concurrent duplicate, preventing double charging, repeated subscription activations, or duplicate invoice emissions.

---

## 3. Atomic Coordination with Business Effects

When the consumer's business effect (e.g. updating an account balance or recording an audit log) runs in PostgreSQL:
- The business effect and the `ConsumerInboxEntity` insertion participate in the **same database transaction** (`@Transactional(propagation = Propagation.REQUIRED)`).
- If the business effect fails, the inbox entry is rolled back, allowing subsequent retries to re-attempt the business action safely.
- If the business effect succeeds, the inbox entry is committed atomically alongside it.
