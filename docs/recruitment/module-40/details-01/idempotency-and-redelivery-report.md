# Idempotency and Redelivery Report

## 1. Overview

In distributed recruitment environments, network partitions and delayed broker acknowledgements inevitably trigger duplicate message deliveries.

HirrApp implements a **3-tier deduplication engine** within `DefaultConsumerInboxService` to enforce effectively-once business semantics across all recruitment consumers.

---

## 2. 3-Tier Deduplication Architecture

1. **L1 Tier: Redis Distributed Cache / Fast Cache Filter**
   - High-throughput deduplication filter using Redis `SET key value NX EX 3600`.
   - Quickly intercepts duplicate events within the active sliding deduplication window.

2. **L2 Tier: In-Memory Bounded Deque Cache**
   - Fallback when Redis is disabled or degraded.
   - Automatically maintains a memory-efficient LRU window of recent event identifiers.

3. **L3 Tier: PostgreSQL Consumer Inbox Entity Table**
   - Canonical, persistent source of truth (`consumer_inbox`).
   - Hard database unique constraint: `CONSTRAINT uk_consumer_inbox_event_consumer UNIQUE (event_id, consumer_name)`.
   - Prevents duplicate execution even across distributed cluster nodes racing simultaneously.

---

## 3. Duplicate Delivery Scenarios Verified

### 3.1 Consecutive Duplicate Delivery
- **Behavior**: An event is successfully processed and marked `PROCESSED`. If the same event arrives later (e.g. from a redelivering broker), `consumerInboxService.claimExecution` returns `IdempotencyClaimResult.alreadyProcessed()`.
- **Guarantee**: Business side effects (e.g. status advancement, onboarding package creation) are executed exactly once.

### 3.2 Concurrent Delivery Race Condition
- **Behavior**: Two cluster workers receive duplicate messages simultaneously and race to claim processing.
- **Resolution**:
  - Worker 1 successfully saves a new `ConsumerInboxEntity` in `PROCESSING` state with an unexpired lease.
  - Worker 2's insert collides with the unique constraint `uk_consumer_inbox_event_consumer`, throwing `DataIntegrityViolationException`.
  - The exception is caught by `DefaultConsumerInboxService`, which inspects the active lease and returns `CONCURRENT_PROCESSING_ACTIVE`, safely causing Worker 2 to yield.

### 3.3 Redelivery After Worker Failure
- **Behavior**: If Worker 1 claims an event but fails before committing the business transaction, it calls `markFailure(..., isTransient=true)`.
- **Recovery**: The inbox status transitions to `RETRY_PENDING`, allowing Worker 2 to re-claim (`RETRY_CLAIMED`) and complete the workflow without deadlocking.

