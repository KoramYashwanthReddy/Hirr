# CONSUMER IDEMPOTENCY & DEDUPLICATION POLICY

## HirrApp | Production-Grade Microservices Migration

**Document:** Operational Policy  
**Module:** 21 — Consumer Inbox, Idempotency & Ordering  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  

---

## 1. Policy Principles

1. **At-Least-Once Transport Reality:** Apache Kafka guarantees at-least-once message delivery. Network glitches, TCP resets, consumer worker rebalances, and broker leader elections inherently cause duplicate deliveries.
2. **Effectively-Once Business Semantics:** HirrApp guarantees **effectively-once** business execution by enforcing transactional consumer inbox deduplication at the database persistence layer.
3. **Multi-Layered Deduplication Architecture:**
   - **L1 (Distributed Cache):** Redis distributed key check (`hirr:event:idempotency:{consumer}:{eventId}`) for sub-millisecond hot-path rejection.
   - **L2 (Local Memory):** High-performance bounded `ConcurrentHashMap` cache (50,000 entries) for intra-process deduplication.
   - **L3 (Authoritative DB):** PostgreSQL Consumer Inbox unique constraint `UNIQUE (event_id, consumer_name)` as the non-negotiable source of truth.

---

## 2. Idempotency State Machine

```
                      +-------------------+
                      |     RECEIVED      |
                      +-------------------+
                                |
                                v (claimExecution: acquire lease)
                      +-------------------+
                      |    PROCESSING     | <-------------------------+
                      +-------------------+                           |
                        /               \                             |
       (Business Success)               (Transient Failure)           |
                      /                   \                           |
                     v                     v                          |
           +-------------------+   +-------------------+              |
           |     PROCESSED     |   |   RETRY_PENDING   | -------------+
           | (Terminal Success)|   +-------------------+ (Retry Claim / Lease Recovery)
           +-------------------+             |
                                             v (Attempts >= MaxRetries)
                                   +-------------------+
                                   |    DEAD_LETTER    |
                                   | (Terminal Failure)|
                                   +-------------------+
```

---

## 3. Processing Claim Contract

```java
public record IdempotencyClaimResult(
        Status status,
        ConsumerInboxEntity existingEntity,
        String reason
) {
    public enum Status {
        NEW_CLAIMED,                  // Proceed with business mutation
        ALREADY_PROCESSED,            // Skip mutation, acknowledge offset
        CONCURRENT_PROCESSING_ACTIVE, // Another thread has active lease; suppress
        RETRY_CLAIMED                 // Previous failure reclaimed; re-attempt
    }
}
```

### 3.1 Handling First Delivery
1. Consumer checks inbox table for `(event_id, consumer_name)`.
2. If absent, inserts record with `status = 'PROCESSING'` and `lease_until = now + 5 minutes`.
3. Worker proceeds to execute the domain business logic within the same transaction.
4. On success, sets `status = 'PROCESSED'` and commits atomically.

### 3.2 Handling Duplicate Delivery
1. Consumer queries inbox table.
2. If record is found with `status = 'PROCESSED'`:
   - Domain business logic is **skipped**.
   - Metric `hyrrapp.inbox.duplicate.total{outcome="already_processed"}` is incremented.
   - Kafka offset is acknowledged immediately. Zero duplicate business side-effects occur.

### 3.3 Handling Concurrent Duplicate Deliveries (Race Condition)
1. Two consumer threads receive the same `eventId` concurrently.
2. Both attempt to insert into `outbox_consumer_inbox`.
3. The database uniqueness constraint `uk_consumer_inbox_event_consumer` permits exactly **one** insert.
4. The second worker catches `DataIntegrityViolationException`, recognizes the concurrent claim, suppresses business execution, and exits safely without corrupting data.
