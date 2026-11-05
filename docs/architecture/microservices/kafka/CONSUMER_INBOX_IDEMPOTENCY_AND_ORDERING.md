# MODULE 21 — CONSUMER INBOX, IDEMPOTENCY & ORDERING

## HirrApp | Production-Grade Microservices Migration

**Module:** 21 of 50  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Primary Objective:** Implement reliable, idempotent Kafka event consumption with durable inbox records, safe retry and acknowledgment behavior, concurrency protection, and explicit event-ordering guarantees.  
**Prerequisites:** Module 03 (API & Event Contract Registry), Module 18 (Transactional Outbox Schema & Repository), Module 19 (Outbox Relay, Retry & Poison-Event Handling), Module 20 (Kafka Platform & Topic Governance).  
**Next Module:** Module 22 — Domain Event Catalog & Contract Tests.  

---

## 1. Executive Summary

Module 21 establishes the authoritative, enterprise-grade **Consumer Inbox and Idempotency Architecture** for HirrApp. In a distributed microservices environment, Kafka delivers events **at-least-once**. Transient network timeouts, consumer worker crashes, or Kafka rebalances can result in redeliveries of already committed events.

Without a durable consumer inbox:
1. Redelivered billing events could double-charge or create duplicate subscriptions.
2. Redelivered application events could spam candidates with multiple email alerts.
3. Concurrent consumers competing for the same message could race and execute duplicate database mutations.
4. Out-of-order events could overwrite newer aggregate state with older snapshot data.

Module 21 solves these challenges through:
- **Durable Per-Service Consumer Inboxes:** Isolated `outbox_consumer_inbox` in monolith and dedicated inboxes in extracted microservices (`notification_consumer_inbox`, `billing_consumer_inbox`).
- **Atomic Local Database Transactions:** The business entity mutation and consumer inbox success record share the exact same database transaction (`@Transactional(propagation = Propagation.REQUIRED)`).
- **Database-Enforced Uniqueness:** Unique constraint `UNIQUE (event_id, consumer_name)` eliminates race conditions between concurrent consumer threads.
- **Time-Bounded Lease Claiming (`PROCESSING`):** Workers claim records with an expiring lease (e.g., 5 minutes) and safe crash recovery (`recoverStaleProcessingClaims`).
- **Strict Acknowledgment Semantics:** Offsets are acknowledged **only after** the local database transaction commits or verified DLQ handoff succeeds. Acknowledgment is **strictly refused** if DLQ publication fails.
- **Per-Aggregate Causal Ordering:** `AggregateOrderingGuard` enforces contiguous monotonic versions per aggregate (`Job`, `Application`, `Subscription`), rejecting stale duplicates and detecting sequence gaps.

---

## 2. Architecture & Processing Flow

```
+----------------------------------------------------------------------------------------------------+
|                                    KAFKA BROKER / CLUSTER (KRaft)                                  |
|   Topic: hyrrapp.notification.event.v1 | Key: recipientId | Partition: P                                  |
+----------------------------------------------------------------------------------------------------+
                                                  |
                                                  v  (Consumer Poll: AckMode.MANUAL_IMMEDIATE)
+----------------------------------------------------------------------------------------------------+
|                       RELIABLE KAFKA CONSUMER ADAPTER (Module 21 Coordinator)                       |
|                                                                                                    |
|  1. Validate EventEnvelope & Metadata (eventId, aggregateId, version)                              |
|  2. Check Monotonic Aggregate Sequence via AggregateOrderingGuard                                  |
|     - If DUPLICATE_STALE: Skip mutation, acknowledge offset safely.                                |
|     - If SEQUENCE_GAP: Log error, pause/throw, refuse invalid out-of-order state.                 |
+----------------------------------------------------------------------------------------------------+
                                                  |
                                                  v  (executeTransactional)
+----------------------------------------------------------------------------------------------------+
|                                ATOMIC DATABASE TRANSACTION BOUNDARY                                |
|                                                                                                    |
|  Step A: Claim Inbox Record (DefaultConsumerInboxService.claimExecution)                           |
|          - Check existsByEventIdAndConsumerName                                                    |
|          - If PROCESSED: return ALREADY_PROCESSED -> Skip mutation.                               |
|          - If active lease in PROCESSING: return CONCURRENT_ACTIVE -> Suppress duplicate.          |
|          - If new / RETRY_PENDING: INSERT into outbox_consumer_inbox with lease_until = now + 5m   |
|          - Concurrent insert race caught by uk_consumer_inbox_event_consumer constraint.          |
|                                                                                                    |
|  Step B: Execute Business Logic Mutation (e.g., createNotification, activateSubscription)          |
|                                                                                                    |
|  Step C: Mark Inbox Record PROCESSED (status = 'PROCESSED', processed_at = now, lease_until = null)|
|                                                                                                    |
|  Step D: COMMIT Database Transaction Atomically (Mutation + Inbox PROCESSED)                       |
+----------------------------------------------------------------------------------------------------+
                                                  |
         +----------------------------------------+---------------------------------------+
         | (On DB Commit Success)                                                         | (On Processing Failure)
         v                                                                                v
+--------------------------------------------------+  +----------------------------------------------------+
|               OFFSET ACKNOWLEDGMENT              |  |                DEAD LETTER HANDOFF                 |
|  acknowledgment.acknowledge()                    |  |  attempts >= maxRetries or poison event:           |
|  - Offset committed to Kafka broker              |  |  - deadLetterPublisher.publishToDeadLetterTopic()  |
|  - Consumer advances to next message             |  |  - IF DLQ succeeds -> acknowledgment.acknowledge()|
+--------------------------------------------------+  |  - IF DLQ fails -> REFUSE acknowledgment!         |
                                                      +----------------------------------------------------+
```

---

## 3. Crash Recovery Matrix

| Failure Point | Durable DB Result | Possible Kafka Behavior | Required Recovery Outcome |
|---|---|---|---|
| **Before processing starts** | No database changes. | Message redelivered on rebalance or restart. | Processed normally as a new delivery. |
| **Before DB transaction commits** | Database transaction rolls back completely (no mutation, no PROCESSED state). | Message redelivered by Kafka. | Re-attempted normally; inbox claims new attempt. |
| **After DB commit, before offset commit** | Business mutation and inbox PROCESSED state committed durably. | Kafka redelivers duplicate message. | Inbox detects PROCESSED status, suppresses business logic, and acknowledges offset safely. |
| **During concurrent duplicate delivery** | Database unique constraint `(event_id, consumer_name)` blocks one worker. | Multiple deliveries arrive concurrently. | Winning worker processes; losing worker catches constraint, suppresses duplicate execution. |
| **Worker crashes during PROCESSING** | Inbox record left in `PROCESSING` with timestamp. | Message redelivered after consumer restart or rebalance. | `recoverStaleProcessingClaims` reclaims record to `RETRY_PENDING` once lease expires. |
| **During transient downstream failure** | Transaction rolls back; inbox marked `RETRY_PENDING`. | Message rescheduled or redelivered. | Bounded exponential backoff retry. |
| **During DLQ publication failure** | Original event not safely handed off to DLQ. | Message remains unacknowledged in Kafka. | Consumer strictly refuses offset acknowledgment to prevent silent message loss. |
| **During sequence gap** | Transaction rolls back; no invalid state committed. | Message held or quarantined. | Sequence gap detected; predecessor must be committed first. |
| **During consumer rebalance** | Committed work remains durable in DB. | Message redelivered to new consumer instance. | Inbox detects duplicate, skips mutation, acknowledges cleanly. |

---

## 4. Verification & Certification

Module 21 is certified through **18 / 18 passing tests** in `Module21ConsumerInboxArchitectureTest` and **18 / 18 passing regression tests** in `TransactionalOutboxAndInboxReliabilityTest`:
- Group A: Inbox Persistence & Uniqueness (4 tests PASS)
- Group B: Idempotent Execution & Deduplication (4 tests PASS)
- Group C: Transactional Boundaries & Crash Recovery (3 tests PASS)
- Group D: Per-Aggregate Sequential Ordering (4 tests PASS)
- Group E: Bounded Retries, DLQ & Replay (2 tests PASS)
- Group G: Database Safety Gate (Port 5432) (1 test PASS)
