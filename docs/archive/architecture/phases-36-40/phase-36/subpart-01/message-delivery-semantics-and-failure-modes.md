# Module 36 — Message Delivery Semantics & Failure Modes

## 1. Overview

Asynchronous messaging in distributed recruitment platforms involves complex network boundaries, asynchronous worker processes, external email gateways, and payment service providers. This document analyzes the end-to-end delivery guarantees and concrete failure modes handled by Module 36.

---

## 2. Delivery Guarantees

HirrApp implements **At-Least-Once Delivery with Idempotent Consumer Processing**:
1. **Producer Side (Transactional Outbox)**:
   - Application services never publish domain events over the network inside an active business database transaction.
   - Events are inserted into `outbox_events` within the same database transaction that updates business entities.
   - If the business transaction commits, the outbox record commits. If the transaction rolls back, the outbox record rolls back.
2. **Transport Side (Poller & Broker)**:
   - Worker threads acquire events from `outbox_events` using durable leases (`claim_token` and `claim_until`).
   - Network dispatch to the broker occurs outside database transactions.
   - If a worker crashes while publishing, the lease expires and the event is safely claimed by another worker.
3. **Consumer Side (Consumer Inbox)**:
   - Incoming messages are validated against `outbox_consumer_inbox` by `(event_id, consumer_name)`.
   - If already recorded as `PROCESSED`, consumer processing is skipped without running business logic.
   - If new, the consumer executes business logic and commits the inbox record atomically.

---

## 3. Failure Modes & Mitigations

| Failure Mode | Root Cause | Impact | Module 36 Mitigation |
| :--- | :--- | :--- | :--- |
| **Worker Node Crash** | OOM or process termination during message dispatch. | Event left in `PROCESSING` status with claimed token. | Lease timeout (`claim_until`). Reconciliation engine detects expired claims and reclaims lease to `PENDING`. |
| **Poison Message** | Malformed JSON or unsupported event version. | Worker continuously crashes on deserialization. | Transient vs permanent classification. Permanent failure moves record directly to `dead_letter_messages` with status `DEAD_LETTERED`. |
| **Downstream Dependency Outage** | External SMTP, SMS, or Payment gateway unavailable. | Repeated worker retry failures exhausting thread pools. | Exponential backoff with jitter. Backpressure service pauses the affected consumer group until dependency heals. |
| **Database Pool Starvation** | Surge in concurrent event consumers holding JDBC connections. | Application HTTP requests experience latency degradation. | Concurrency limiter throttles active in-flight messages when saturation exceeds 85%. Circuit breaker trips if database connection probe fails. |
| **Duplicate Message Replay** | Operator replays a message that already produced side effects. | Duplicate payment charge or repeated customer email. | Automated side-effect detector flags financial/notification risks. Operator dry-run preview is evaluated before live execution. |

