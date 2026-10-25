# Module 48 — Transactional Outbox, Event Consistency & Consumer Idempotency

**Project:** HirrApp Enterprise Job Management & Recruitment Platform  
**Module:** 48 — Service Data Isolation, Event Consistency & Migration Recovery  

---

## 1. Event Consistency Architecture Overview

In HirrApp, asynchronous domain events communicate state transitions across domain boundaries. To eliminate dual-write data inconsistencies (where a database mutation succeeds but broker publish fails, or vice versa), HirrApp employs the **Transactional Outbox Pattern** on the publishing side and the **Consumer Inbox Pattern** on the receiving side.

```
+--------------------------------------------------------------------------------+
|                          PRODUCER DOMAIN TRANSACTION                           |
|                                                                                |
|  1. Business Mutation (e.g. JobApplication saved)                              |
|  2. OutboxEvent persisted (status = PENDING)                                   |
|  ------------------------------------------------------------- COMMIT          |
+--------------------------------------------------------------------------------+
                                       |
                                       v (Polled via ReliableOutboxEventPublisher)
+--------------------------------------------------------------------------------+
|                         ASYNC BROKER DISPATCH (KAFKA)                          |
|                                                                                |
|  3. Safe Lease Claim (status = PROCESSING, leaseUntil = now + 30s)             |
|  4. Broker Publish with ACK timeout (Duration.ofSeconds(5))                    |
|  5. Success: status = PROCESSED | Failure: Exponential backoff or DEAD_LETTER   |
+--------------------------------------------------------------------------------+
                                       |
                                       v
+--------------------------------------------------------------------------------+
|                         CONSUMER INBOX EXECUTION                               |
|                                                                                |
|  6. Evaluate Monotonic Aggregate Sequence (AggregateOrderingGuard)             |
|  7. Idempotent Lease Claim (unique constraint on event_id + consumer_name)     |
|  8. Atomic Business Action Execution + Inbox Success Mark (status = PROCESSED) |
+--------------------------------------------------------------------------------+
```

---

## 2. Transactional Outbox Implementation

### 2.1 Atomic Recording
- Implemented in [`TransactionalOutboxService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/TransactionalOutboxService.java).
- Uses Spring `@Transactional(propagation = Propagation.REQUIRED)` to bind the insertion of `OutboxEvent` into the active Hibernate/JPA transaction.
- If the business mutation rolls back, the outbox record rolls back. If the business transaction commits, the outbox record commits.

### 2.2 Event Envelope Contracts
Standardized envelope fields include:
- `eventId`: Stable UUID v4 string.
- `eventType`: Canonical domain event enum (e.g. `JOB_POSTING_PUBLISHED`, `PAYMENT_FAILED`).
- `aggregateType` and `aggregateId`: Entity identifier for aggregate-level partitioning.
- `tenantId`: Tenant context string for multi-tenant isolation.
- `correlationId` and `causationId`: Distributed tracing identifiers passed into HTTP and Kafka headers (`X-Correlation-ID`, `X-Causation-ID`, `traceparent`).
- `payload`: Serialized JSON domain data.
- `eventVersion` and `aggregateVersion`: Schema and causal sequence identifiers.

### 2.3 Broker Relay & Error Handling
- Implemented in [`ReliableOutboxEventPublisher.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/ReliableOutboxEventPublisher.java).
- **Concurrency Protection**: Bounded batch polling (`claimPendingBatch`) using time-bounded lease tokens (`claimToken`, `claimUntil`).
- **Network Decoupling**: Transport dispatch (Kafka / Spring Application Events / Webhooks) executes strictly *outside* database transactions to prevent connection pool exhaustion.
- **Error Classification**:
  - `TRANSIENT_RETRYABLE`: Network timeouts, broker disconnects, transient deadlocks -> rescheduled with exponential backoff and randomized jitter (`calculateBackoffSeconds`).
  - `NON_TRANSIENT / POISON`: Serialization failures, invalid payloads, unmapped topics -> routed directly to `DEAD_LETTER` to prevent queue head-of-line blocking.
- **Stale Claim Recovery**: `recoverExpiredClaims` periodically reclaims events left in `PROCESSING` if a publisher worker crashes.
- **Operator Replay**: `replayPoisonedEvent` allows authorized administrators to re-queue dead-lettered events while preserving the original immutable `eventId`.

---

## 3. Consumer Inbox & Deduplication Guarantees

### 3.1 Idempotency Mechanics
- Implemented in [`DefaultConsumerInboxService.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/inbox/DefaultConsumerInboxService.java).
- Backed by database unique constraint `uk_consumer_inbox_event_consumer` on `(event_id, consumer_name)`.
- Concurrent delivery races are resolved by database constraint violation handling, returning `concurrentActive` or suppressing with `ALREADY_PROCESSED`.
- Business mutations and inbox success marks are committed atomically in the same local transaction.

### 3.2 Monotonic Aggregate Ordering
- Implemented in [`AggregateOrderingGuard.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/inbox/AggregateOrderingGuard.java).
- Enforces sequential causal ordering when event contracts supply `aggregateVersion`:
  - `CONTIGUOUS_VALID`: Inbound version is exactly `highestProcessedVersion + 1`. Permitted.
  - `DUPLICATE_STALE`: Inbound version is `<= highestProcessedVersion`. Suppressed safely without re-applying business side-effects.
  - `SEQUENCE_GAP_DETECTED`: Inbound version is `> highestProcessedVersion + 1`. Fails closed to avoid executing out-of-order mutations before preceding events arrive.

---

## 4. Verification Evidence

The entire event consistency lifecycle was validated via automated unit and integration tests:
- `testTransactionalOutboxRecording`: Confirms stable UUID, correlationId, causationId, and status.
- `testOutboxFailureClassification`: Validates transient vs non-transient classification.
- `testPoisonedEventReplay`: Confirms controlled operator replay of poisoned events.
- `testMonotonicAggregateOrdering`: Confirms contiguous valid, duplicate stale, and sequence gap detection.
- `TransactionalOutboxAndInboxReliabilityTest`: 70 passing regression tests.
