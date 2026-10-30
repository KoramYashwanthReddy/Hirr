# Outbox Verification: States, Atomicity & Failure Handling

## 1. Overview

The HirrApp recruitment platform employs the canonical **Transactional Outbox Pattern** (`TransactionalOutboxService`) to eliminate dual-write vulnerabilities across recruitment aggregates and message transports.

When a recruitment aggregate (such as `JobApplication`, `JobOffer`, or `Interview`) changes state, an `EventEnvelope<T>` is persisted directly to the `outbox_events` table within the **same ACID transaction**.

---

## 2. Outbox State Model

The lifecycle of an `OutboxEvent` progresses through the following states (`OutboxStatus`):

```
                        ┌──────────────┐
                        │   PENDING    │◄────────────────┐
                        └──────┬───────┘                 │
                               │ (Batch Claim)           │ (Transient Error & Backoff)
                               ▼                         │
                        ┌──────────────┐                 │
                        │  PROCESSING  ├─────────────────┘
                        └──┬───┬───┬───┘
                           │   │   │
          (Transport OK)   │   │   │ (Attempts >= 5)
         ┌─────────────────┘   │   └─────────────────┐
         ▼                     ▼                     ▼
   ┌───────────┐         ┌───────────┐         ┌─────────────┐
   │ PROCESSED │         │  FAILED   │         │ DEAD_LETTER │
   └───────────┘         └───────────┘         └──────┬──────┘
                                                      │
                                                      │ (Operator Replay)
                                                      └──────────────► PENDING
```

---

## 3. Verified Outbox Scenarios

### 3.1 Business Transaction & Outbox Atomicity
- **Verified In**: `test01_OutboxAtomicCommitWithBusinessTransaction()`
- **Behavior**: When an application submission succeeds, the `JobApplication` entity and the `OutboxEvent` are committed atomically.
- **Guarantee**: An outbox event is never created without its underlying business entity change.

### 3.2 Rollback Atomicity on Business Failure
- **Verified In**: `test02_OutboxAtomicRollbackOnBusinessTransactionFailure()`
- **Behavior**: When a business transaction encounters a runtime exception, both the business mutations and the outbox event are rolled back atomically.
- **Guarantee**: An outbox event is never committed independently if the business transaction aborts.

### 3.3 Transient Dispatch Failure & Exponential Backoff
- **Verified In**: `test03_OutboxDispatchFailureTransientRetryBackoff()`
- **Behavior**: If the transport (Kafka/EventBus) fails with a transient error (e.g., `SocketTimeoutException`, network disconnection), `recordPublicationOutcome` transitions the event back to `PENDING` with cleared claim tokens and sets `availableAt` into the future using exponential backoff ($2^{\text{attemptCount}}$ seconds with bounded jitter).

### 3.4 Acknowledgement Failure & At-Least-Once Delivery
- **Verified In**: `test04_PublicationAckFailureRedeliveryHandledIdempotently()`
- **Behavior**: If the transport delivers the message but the broker acknowledgement is lost before local status update, the event is re-claimed and redelivered. Downstream consumers leverage `DefaultConsumerInboxService` to detect the duplicate and skip business mutations.

### 3.5 Worker Crash & Expired Claim Reclamation
- **Verified In**: `test13_BackgroundWorkerInterruptionAndLeaseReclaim()`
- **Behavior**: If a publisher node crashes while holding a 30-second processing lease, `recoverExpiredClaims()` detects `claimUntil < now()`, resets the claim token, and restores the event to `PENDING` for another worker node to claim.

### 3.6 Retry Exhaustion & Operator Replay
- **Verified In**: `test14_15_RetryExhaustionToDeadLetterAndOperatorReplay()`
- **Behavior**: Once an event reaches 5 consecutive failures, it is moved to `DEAD_LETTER` to prevent blocking the dispatch queue. A SuperAdmin can call `replayPoisonedEvent(eventId, reason, operatorId)` to reset attempt count to 0 and re-queue the event for dispatch.

