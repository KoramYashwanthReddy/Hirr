# OUTBOX ORDERING & DUPLICATE DELIVERY POLICY

## Module 19: Stable Identities, Partition Keys & At-Least-Once Delivery

---

## 1. At-Least-Once Delivery Contract

The Transactional Outbox Relay provides **reliable at-least-once delivery**. HirrApp strictly avoids claiming unsupported exactly-once delivery across distributed broker networks. 

Downstream microservice consumers MUST implement idempotent message processing using the Consumer Inbox pattern (Module 21) using unique constraint `(event_id, consumer_name)`.

---

## 2. Event Identity Stability

* `eventId`: Immutable UUID v4 generated during the original business transaction.
* Retries, lease reclaims, and operator replays **NEVER generate a new event ID**. The event ID remains strictly stable across its entire lifecycle to enable consumer-side deduplication.

---

## 3. Per-Aggregate Ordering Guarantees

* **Kafka Partition Key:** The relay extracts `aggregateId` as the Kafka message key.
* **Deterministic Sequencing:** All events for a specific domain aggregate (e.g., `JobApplication #8812`) map to the exact same Kafka partition and are dispatched in causal FIFO order (`available_at ASC`).\n