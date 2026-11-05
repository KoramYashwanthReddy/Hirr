# Module 36 — Message Broker Reliability, Dead-Letter Queues, Safe Replay, Backpressure & Event Reconciliation Architecture

## 1. Executive Summary

Module 36 establishes enterprise-grade message delivery reliability, durable dead-letter isolation, audited replay mechanics, consumer backpressure throttling, and continuous cross-layer event reconciliation across HirrApp's asynchronous messaging infrastructure.

The platform employs a **Hybrid Dual-Layer Messaging System**:
1. **Durable Transactional Outbox & Consumer Inbox**: ACID-backed event staging (`outbox_events`) guaranteeing at-least-once cross-service event generation, coupled with consumer inbox deduplication (`outbox_consumer_inbox`).
2. **Distributed Cross-Service Broker**: Kafka/in-memory event bus transporting domain event envelopes across distributed worker threads and consumer clusters.

Module 36 formalizes the missing reliability pillars:
- **Durable Dead-Letter Messages (`dead_letter_messages`)**: Isolates poisoned, corrupted, or repeatedly failing messages away from active worker polling queues without data loss.
- **Controlled Replay Engine**: Multi-mode replay (Dry-Run Preview, Single Event, Bounded Batch) guarded by mandatory operational justification, Super Admin authorization, and automated side-effect detection.
- **Consumer Backpressure Control**: Real-time concurrency tracking, individual consumer group pause/resume switches, load factor monitoring, and circuit breakers for database pool and Redis health.
- **Event Reconciliation Engine (`event_reconciliation_runs`, `event_reconciliation_items`)**: Automated scans detecting state divergence across Outbox, Inbox, and DLQ with automated self-healing for expired leases and stuck pending records.

---

## 2. Architectural Topology

```
+----------------------------------------------------------------------------------------------------+
|                                      HIRRAPP RECRUITMENT DOMAIN                                    |
|                                                                                                    |
|  [Business Operations] ---> [Transactional Outbox Service] ---> (Transactional ACID Commit)       |
|                                         |                                  |                       |
|                                         v                                  v                       |
|                              [outbox_events Table]             [PostgreSQL Database]               |
+-----------------------------------------+----------------------------------+-----------------------+
                                          |
                                          v  (Worker Leases with Durable Claims)
                          [ReliableOutboxEventPublisher]
                                          |
                +-------------------------+-------------------------+
                |                                                   |
                v (Normal Flow)                                     v (Exhausted Retries / Poison)
       [Distributed Broker / Kafka]                        [Dead-Letter Queue Service]
                |                                                   |
                v (At-Least-Once Delivery)                          v
     [Consumer Inbox Deduplication]                       [dead_letter_messages Table]
     [outbox_consumer_inbox Table]                                  |
                |                                                   v
                v (Business Execution)                     [Super Admin Replay Studio]
     [Downstream Service Handlers]                                  |
                                                                    +---> [Dry-Run Preview]
                                                                    +---> [Side-Effect Detection]
                                                                    +---> [Audited Re-enqueue]
                                                                                   |
                                                                                   v
                                                                        [outbox_events Table]
```

---

## 3. Core Architectural Invariants

1. **At-Least-Once Delivery with Exactly-Once Processing**: Events are published through transactional outbox records and deduplicated at consumers via the consumer inbox pattern.
2. **Zero In-Memory Data Loss**: Dead-letter messages are stored durably in PostgreSQL with complete metadata, failure category, stack traces, and redacted payload snapshots.
3. **Replay Idempotency & Safety**: Replay never bypasses deduplication silently. Every replay requires operational justification, records the actor email, and checks for external financial or notification side effects before execution.
4. **Adaptive Backpressure**: Consumers throttle or pause when worker saturation exceeds 85% or when underlying storage dependencies (PostgreSQL connection pool, Redis) degrade.
5. **Continuous Reconciliation**: An automated engine audits outbox events, consumer inboxes, and DLQ records to detect stuck pending events, orphaned claims, and missed syncs, auto-repairing safe discrepancies without operator intervention.

