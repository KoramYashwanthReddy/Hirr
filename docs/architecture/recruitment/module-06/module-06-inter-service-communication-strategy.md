# HirrApp — Module 06 Deliverable 6: Inter-Service Communication Strategy

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 06 — Recruitment Microservices Architecture & Migration Strategy
- **Deliverable:** Deliverable 6 — Inter-Service Communication Strategy
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** Distributed Systems Specialist, Senior Messaging Engineer
- **Status:** APPROVED / CANONICAL MESSAGING ARCHITECTURE

### Executive Overview
This document specifies the inter-service communication protocols governing synchronous API requests and asynchronous event publication across HirrApp's recruitment architecture. 

To prevent cascading failures and network thread exhaustion, synchronous calls are strictly bounded by Resilience4j circuit breakers, timeouts, and bulkheads. Cross-domain side-effects are decoupled via asynchronous domain events published reliably through the **Transactional Outbox Pattern** and consumed with guaranteed idempotency.

---

## 2. Synchronous REST Communication & Fault Resilience

Synchronous HTTP communication is reserved strictly for operations that require immediate query responses (e.g. verifying company subscription entitlements during request authorization).

### 2.1 Fault Tolerance Policies (Resilience4j Integration)
| Policy Dimension | Standard Production Configuration | Architectural Justification |
| :--- | :--- | :--- |
| **Connection Timeout** | `1,500 ms` | Fails fast if target service container is unreachable. |
| **Response Timeout** | `3,000 ms` | Prevents upstream HTTP request threads from blocking indefinitely. |
| **Circuit Breaker** | Sliding window: 50 requests; 50% failure rate; 10s open state | Trips open during downstream service outages, shedding load immediately. |
| **Retry Policy** | Max 2 retries; 500ms initial backoff; 2.0 multiplier; jitter | Applies ONLY to idempotent `GET` queries. Retries are **STRICTLY FORBIDDEN** on non-idempotent `POST`/`PUT` requests. |
| **Bulkhead** | Max concurrent calls: 25 | Isolates failure domains, preventing one slow API from consuming all Tomcat worker threads. |

### 2.2 Distributed Correlation Tracing
Every inter-service HTTP request must propagate distributed tracing headers:
- `X-Correlation-ID`: Trace ID initiated by client or API gateway.
- `X-Request-ID`: Unique identifier for the individual network hop.
- `X-Tenant-ID`: The authoritative active `companyId` validated by the gateway.

---

## 3. Asynchronous Messaging & Event-Driven Architecture

### 3.1 Event Broker Technology Evaluation

| Message Broker Option | Delivery Guarantees | Operational Overhead | Ordering & Replay | Recommendation for HirrApp |
| :--- | :--- | :--- | :--- | :--- |
| **Option A: PostgreSQL Outbox Only** *(Current)* | Strict ACID, zero extra infra | Very low (uses existing DB) | Poller-based; limited streaming scale | **Baseline for Phase 1–3** |
| **Option B: Redis Streams** | At-least-once, consumer groups | Low (Redis 7 is already running on port 6379) | High-speed memory streaming; limited retention | **Recommended Intermediate Broker (Phase 4)** |
| **Option C: Apache Kafka** | At-least-once, persistent log | High (Requires Zookeeper/KRaft, JVM clusters) | Flawless partition ordering and durable multi-day replay | **Enterprise Target for Phase 6 (High Volume Scale)** |

### Strategic Recommendation: Staged Broker Evolution
1. **Phases 1–3:** All domain events persist to the `outbox_events` PostgreSQL table in the monolith's local transaction.
2. **Phase 4:** Background `ReliableOutboxEventPublisher` pushes outbox records to **Redis Streams** consumer groups for extracted Notification and Analytics workers.
3. **Phase 6:** Transition Redis Streams to **Apache Kafka** if event volumes exceed 10,000 events/second.

---

## 4. End-to-End Outbox & Idempotent Consumer Flow

```mermaid
sequenceDiagram
    autonumber
    participant AppSvc as Application Service
    participant PG_DB as PostgreSQL (outbox_events)
    participant OutboxPoller as ReliableOutboxPublisher
    participant Broker as Event Broker (Redis Streams / Kafka)
    participant Worker as Notification Worker Service
    participant DedupLedger as Consumer Deduplication Ledger

    AppSvc->>PG_DB: 1. Mutate Aggregate & INSERT outbox_events (Atomic ACID)
    PG_DB-->>AppSvc: 2. Commit OK
    OutboxPoller->>PG_DB: 3. Poll PENDING events (SELECT FOR UPDATE SKIP LOCKED)
    OutboxPoller->>Broker: 4. Publish Event Envelope
    Broker-->>Worker: 5. Deliver Event
    Worker->>DedupLedger: 6. Check eventId in consumer_dedup_ledger
    alt Event Already Processed
        DedupLedger-->>Worker: Duplicate Detected -> Acknowledge & Skip
    else New Event
        Worker->>Worker: 7. Execute Business Action (Send Email / Push Notification)
        Worker->>DedupLedger: 8. Record eventId as PROCESSED
        Worker-->>Broker: 9. Acknowledge Message Offset
        OutboxPoller->>PG_DB: 10. Mark outbox_events status = PUBLISHED
    end
```

---

## 5. Dead-Letter Queue (DLQ) & Quarantine Strategy

1. **Max Delivery Attempts:** Any event that fails consumption 3 times is moved to `outbox_dead_letters`.
2. **Quarantine Isolation:** Poison-pill messages are isolated immediately without blocking the consumer group partition.
3. **Operational Replay Tooling:** Support engineers can inspect quarantined payloads via `/api/admin/outbox/dead-letters` and trigger re-delivery after deploying code fixes.

