# Module 29: Delivery Semantics & Duplicate Publication Management

## 1. At-Least-Once Delivery Guarantees
In distributed computing, guaranteed delivery over unreliable networks mandates **at-least-once delivery semantics**:
- The outbox publisher ensures every committed domain event is delivered to the messaging fabric.
- If a crash occurs after network transmission but before updating `status = 'PROCESSED'`, the message will be republished upon lease expiry.
- Consequently, downstream consumers MUST be idempotent.

## 2. Stable Event Identity & Deduplication
To facilitate downstream deduplication:
1. **Stable UUID `eventId`**: Generated at entity mutation time, stored in `outbox_events.event_id`, and embedded in the Kafka message envelope.
2. **Deterministic Partition Keys**: Partition keys are derived from the aggregate root ID (`aggregateId`), guaranteeing that duplicate deliveries arrive on the same topic partition.
3. **Consumer Inbox Integration**: Consumers utilize the Module 16 `ConsumerInbox` deduplication engine:
   - L1: Redis atomic key verification (`SETNX` with TTL).
   - L2: In-Memory LRU cache.
   - L3: PostgreSQL `consumer_inbox` table with `UNIQUE(event_id, consumer_name)`.

