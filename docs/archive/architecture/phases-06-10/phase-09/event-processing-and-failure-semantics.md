# Module 09 — Event Processing, Failure Semantics & Delivery Guarantees

## 1. Publication Timing & Transactional Safety

A primary risk in distributed architectures is premature event publication: publishing an event to a message broker *before* the enclosing database transaction has committed. If the database transaction subsequently rolls back due to a constraint violation or connection failure, downstream consumers will have already processed a "phantom" business event.

### 1.1 Post-Commit Publishing via Transaction Synchronization
To eliminate phantom events, [`EnterpriseEventBus.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/event/EnterpriseEventBus.java) integrates directly with Spring's `TransactionSynchronizationManager`:

```java
    @Override
    public void publishPostCommit(EventEnvelope<?> envelope) {
        EventEnvelope<?> prepared = prepareEnvelope(envelope);
        assertValidEnvelope(prepared);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        dispatchInternal(prepared);
                    } catch (Exception ex) {
                        log.error("Post-commit event publishing failed for eventId={}: {}",
                                prepared.getEventId(), ex.getMessage(), ex);
                    }
                }
            });
            log.debug("Registered post-commit transaction synchronization for event [{}]", prepared.getEventType());
        } else {
            // Not in an active transaction; dispatch immediately
            dispatchInternal(prepared);
        }
    }
```

---

## 2. Delivery Guarantees & The Crash-Window Limitation

### 2.1 The Two-Phase Publication Problem
While `afterCommit` guarantees that events are only published if the database transaction committed, it introduces an inherent **Crash Window**:

```text
[1. Begin DB Tx] ──> [2. Write DB Rows] ──> [3. Commit DB Tx] ──> [CRASH WINDOW] ──> [4. Publish Event to Broker]
```

If the JVM terminates, the host crashes, or the network to the broker fails *between steps 3 and 4*:
- The database transaction **has committed**.
- The event **is lost and never sent to the broker**.

### 2.2 Formal Delivery Guarantee Classification
- **Current Module 09 Guarantee**: **At-Least-Once** under normal operation, but **At-Most-Once** during catastrophic JVM termination in the post-commit window.
- **No Fictitious Exactly-Once Guarantee**: HirrApp explicitly rejects the claim of "atomically guaranteed exactly-once publication" in Module 09.
- **Future Outbox Requirement (Module 13)**: To eliminate the crash window entirely, **Module 13 will introduce the Transactional Outbox Pattern**. In Module 13, the event is written to an `outbox_events` table inside the *same* PostgreSQL transaction as the domain entity, guaranteeing atomic persistence before an asynchronous relay worker publishes it to Kafka.

---

## 3. Consumer Acknowledgement & Duplicate-Delivery Handling

### 3.1 Idempotency Guard (`EventIdempotencyGuard`)
Because distributed brokers operate under **At-Least-Once delivery**, consumers must anticipate receiving the same event multiple times (e.g. during network rebalances, consumer crashes, or broker redeliveries).

HirrApp enforces consumer idempotency via [`DefaultEventIdempotencyGuard.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/event/DefaultEventIdempotencyGuard.java):
1. **Deduplication Key**: Formed by combining `consumerName` and the envelope's unique `eventId`: `hyrrapp:idemp:<consumerName>:<eventId>`.
2. **Atomic Lock / Set-NX**: Records the key in Redis (or in-memory bounded concurrent cache) with a sliding TTL window (default: 60 seconds).
3. **Execution Guard**: If the key already exists, the event is skipped with an `IDEMPOTENCY SKIP` log warning, preventing duplicate side effects.

---

## 4. Failure Modes & Quarantine (Dead-Letter) Handling

When a consumer encounters an exception during message processing:

```mermaid
flowchart TD
    REC[Receive Event Envelope] --> PROC[Execute Consumer Handler]
    PROC -- Success --> ACK[Acknowledge Message / Commit Offset]
    PROC -- Exception --> RETRY{Attempt < MaxAttempts?\n(Default: 3)}
    RETRY -- Yes --> BACKOFF[Exponential Backoff + Jitter] --> PROC
    RETRY -- No (Exhausted) --> QUAR[Record in EventQuarantineRegistry\nPublish to .dlq Topic]
    QUAR --> ACK2[Acknowledge Poison Message\nto Prevent Consumer Hang]
    QUAR --> METRIC[Increment Dead-Letter Metric\nTrigger SRE Alert]
```

### 4.1 Poison Message Isolation
- If an event is permanently malformed or downstream processing fails after 3 attempts, the message is quarantined into [`DefaultEventQuarantineRegistry`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/event/DefaultEventQuarantineRegistry.java).
- The failed offset is acknowledged to prevent the consumer thread from entering an infinite loop that halts all subsequent topic partition traffic.
- SREs inspect quarantined events via administrative endpoints and trigger replays after resolving underlying defects.

