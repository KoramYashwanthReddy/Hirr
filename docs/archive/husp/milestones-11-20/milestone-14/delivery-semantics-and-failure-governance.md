# Module 14 — Delivery Semantics, Failure Governance, and Dead-Letter Routing

## 1. End-to-End Delivery Semantics

In distributed event systems bridging relational databases, message brokers, and search engines, true global "exactly-once" delivery across all three tiers is impossible without 2PC distributed transactions, which are undesirable due to locking, performance bottlenecks, and fragility.

HUSP achieves effective exactly-once state convergence via **At-Least-Once Transport + Idempotent Consumer Reconciliation**:

```
[PostgreSQL Local Transaction] 
         ↓ (Atomic Outbox Commit)
[Transactional Outbox Table] 
         ↓ (At-Least-Once Delivery via JobSearchOutboxPublisher)
[Apache Kafka Log (acks=all, enable.idempotence=true)] 
         ↓ (At-Least-Once Ingestion via Module 15 Workers)
[OpenSearch Index (Idempotent Upsert via external_version_gte)]
```

---

## 2. Producer Failure Scenarios and Guarantees

| Scenario | Behavior / Outcome | Recovery Mechanism |
| :--- | :--- | :--- |
| **Kafka Broker Down / Unreachable** | Publisher fails to receive ACK within `requestTimeoutMs`. Outbox record remains `PENDING`. | Retried automatically on subsequent poll cycles. Zero data loss. Business database remains completely unaffected. |
| **Transient Network Partition During ACK** | Broker wrote message, but ACK timed out. Publisher marks event retryable. | Next poll re-sends message. Kafka producer idempotence (`enable.idempotence=true`) drops duplicate batch at the broker level. |
| **Malformed Payload / Serialization Error** | Publisher fails before or during send. `retryCount` increments. | After 5 retries, transitions to `FAILED` and forwards to Dead-Letter Topic (`husp.events.jobs.v1.dlt`). |
| **Microservice Node Crash Mid-Flight** | Unfinished poll batch rolls back in-memory state. Outbox records remain `PENDING`. | Standby or restarted publisher node picks up pending records via `ORDER BY created_at ASC`. |

---

## 3. Dead-Letter Topic (DLT) Governance

### 3.1 DLT Routing Criteria
A message is forwarded to `husp.events.jobs.v1.dlt` only when:
1. Publisher exhausts maximum retry threshold (`retryCount >= 5`).
2. Payload unparseable or rejected by broker validation.

### 3.2 DLT Metadata Headers
Every message sent to DLT includes diagnostic audit headers:
* `X-DLT-Reason`: Truncated exception stack or reason code (e.g. `BrokerTimeout`, `SerializationFailure`).
* `X-Original-Topic`: The primary topic the event was destined for (`husp.events.jobs.v1`).
* `X-Event-ID`: Unique event UUIDv4.
* `X-Tenant-ID`: Company / tenant identifier.

### 3.3 Retention and Replay Protocol
* **Retention Window**: 14 days (1,209,600,000 ms).
* **Operational Replay**:
  * Operators investigate DLT messages via Prometheus / Grafana alerts and logs.
  * Once root cause is resolved (e.g. network restored or schema corrected), operators execute the administrative re-drive API to reset `status = 'PENDING'` and `retry_count = 0` in the outbox table.

