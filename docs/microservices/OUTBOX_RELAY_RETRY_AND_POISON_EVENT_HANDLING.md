# MODULE 19 — OUTBOX RELAY, RETRY & POISON-EVENT HANDLING

## Production-Grade Microservices Migration | Phase D: Data Ownership & Reliable Event Infrastructure

**Module:** 19 of 50  
**Phase:** Phase D — Data Ownership & Reliable Event Infrastructure  
**Status:** PASS  
**Primary Objective:** Implement a production-grade outbox relay that reliably publishes committed outbox records to Kafka, recovers from transient failures, isolates poison events, and supports safe concurrent processing and operational recovery.  
**Prerequisite:** Module 18 — Transactional Outbox Schema & Repository (PASS)  
**Next Module:** Module 20 — Kafka Platform & Topic Governance  

---

## 1. Executive Summary

Module 19 establishes the asynchronous delivery engine for HirrApp's Transactional Outbox. While Module 18 ensures that domain aggregate updates and outbox events commit atomically to PostgreSQL within the same database transaction, Module 19 guarantees that committed outbox events are reliably transmitted to Kafka without holding database transaction locks across the network.

### Core Architectural Guarantees:
1. **At-Least-Once Delivery:** Events are published to Kafka only after their local database record is committed. If a worker crashes after Kafka broker confirmation but before database outcome recording, the event is re-delivered upon recovery; consumers deduplicate on the stable `eventId` (Module 21).
2. **Safe Multi-Instance Concurrency:** Polling uses bounded batch sizes (`batchSize = 25`, max 100) and short-lived lease tokens (`claim_token`, `claim_until = now() + 30s`). Stale workers whose leases expire or are claimed by peer nodes are strictly fenced off from corrupting newer state.
3. **Transient vs. Permanent Failure Classification:** Transient network or broker drops trigger bounded exponential backoff with randomized jitter. Permanent failures (such as unmapped event types or serialization anomalies) immediately route to `DEAD_LETTER` (poison-event quarantine) without blocking subsequent events.
4. **Controlled Operator Replay:** Poisoned events remain durable and can be safely re-queued for delivery via authorized administrative replay with full audit metadata.

---

## 2. Relay State Machine & Lifecycle Transitions

```
+-----------------------------------------------------------------------------------+
|                                 OUTBOX LIFECYCLE                                  |
|                                                                                   |
|        [Transactional Commit (Module 18)]                                         |
|                       |                                                           |
|                       v                                                           |
|                  +---------+                                                      |
|   +------------> | PENDING | <--------------------------------+                   |
|   |              +---------+                                  |                   |
|   |                   |                                       |                   |
|   |         Claim batch with lease                            |                   |
|   |                   v                                       |                   |
|   |             +------------+                                |                   |
|   |  +--------> | PROCESSING |                                |                   |
|   |  |          +------------+                                |                   |
|   |  |                |                                       |                   |
|   |  |                +---- Send to Kafka Transport           |                   |
|   |  |                                                        |                   |
|   |  |                ├─ Broker Ack Confirmed --------------->+                   |
|   |  |                |                                       |                   |
|   |  |                |                                       v                   |
|   |  |                |                                 +-----------+             |
|   |  |                |                                 | PROCESSED | (Terminal)  |
|   |  |                |                                 +-----------+             |
|   |  |                |                                                           |
|   |  |                ├─ Transient Error & Attempts < 5 ------> [Reschedule]      |
|   |  |                |                                           |               |
|   |  |                |                                           v               |
|   |  |                |                                  (available_at = now+d)   |
|   |  |                |                                           |               |
|   |  |                |                                           +---------------+
|   |  |                |                                                           |
|   |  |                ├─ Permanent Error OR Attempts >= 5 ----> [Poison Route]    |
|   |  |                |                                           |               |
|   |  |                |                                           v               |
|   |  |                |                                   +-------------+         |
|   |  |                |                                   | DEAD_LETTER | (Quarantine)
|   |  |                |                                   +-------------+         |
|   |  |                |                                           |               |
|   |  |                |                                   Operator Replay         |
|   |  |                |                                           |               |
|   |  |                |                                           +---------------+
|   |  |                v                                                           |
|   |  +-- Lease expired & worker died: recoverExpiredClaims() ---------------------+
+---+
```

---

## 3. Core Relay Components

1. **Relay Engine:** `com.hyrrapp.modules.automation.service.ReliableOutboxEventPublisher`
   - Bounded batch polling: `claimPendingBatch(int batchSize)`
   - Network dispatch outside DB tx: `dispatchToTransport(OutboxEvent)`
   - Outcome persistence: `recordPublicationOutcome(eventId, claimToken, success, errorMsg, isTransient)`
   - Worker crash recovery: `recoverExpiredClaims()`
   - Operator replay: `replayPoisonedEvent(eventId, reason, operatorId)`
   - Safe retention purge: `purgeCompletedOutboxEvents(int retentionDays)`
2. **Topic Resolver:** `com.hyrrapp.modules.automation.service.OutboxTopicResolver`
   - Canonical contract mappings grounded in Module 03 (`EVENT_CONTRACT_REGISTRY.md`)
   - Partition key extraction from `aggregateId` ensuring per-aggregate ordering
   - Strict `UnmappedEventTopicException` to prevent silent misrouting
3. **Kafka Transport & Ack:** `com.hyrrapp.modules.automation.service.OutboxKafkaPublisher` & `DefaultOutboxKafkaPublisher`
   - Bounded timeout send
   - Broker acknowledgement verification (`KafkaPublishResult.acknowledged()`)
   - Offset and partition tracking\n