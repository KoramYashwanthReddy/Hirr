# Module 15 — Offset Acknowledgment and Commit Semantics

## 1. Offset Commitment Invariant
The fundamental guarantee of Module 15 is:
> **A Kafka record must NEVER be acknowledged as successfully processed before its required indexing outcome is safely complete, or before a permitted permanent-failure outcome has been durably quarantined to the Dead-Letter Topic.**

---

## 2. Spring Kafka Container Acknowledgment Mode

### 2.1 Why `AckMode.MANUAL_IMMEDIATE`?
Default Kafka configurations often use `enable.auto.commit=true` or `AckMode.BATCH`, committing offsets on a timer or at the end of a record poll batch regardless of whether individual records succeeded. This causes silent data loss when a consumer crashes midway through a batch.

HUSP enforces:
```java
factory.getContainerProperties().setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
```
With `MANUAL_IMMEDIATE`:
1. `SearchIngestionKafkaListener` receives the explicit `Acknowledgment acknowledgment` handle.
2. `acknowledgment.acknowledge()` is called **only** when `SearchIngestionWorker.processEvent(record)` returns without error.
3. If an exception is thrown, `acknowledge()` is skipped.

---

## 3. Crash Recovery and Edge-Case Analysis

| Failure Timing Window | Ingestion State | Recovery on Consumer Restart |
| :--- | :--- | :--- |
| **Crash before OpenSearch write** | PostgreSQL unchanged, OpenSearch unchanged, Offset not committed | Kafka re-delivers message. Full processing executes normally. |
| **Crash during OpenSearch request** | OpenSearch state unknown (transient network loss), Offset not committed | Kafka re-delivers message. Idempotent document upsert overwrites/converges to correct document state. |
| **Crash after OpenSearch succeeds but before offset commit** | OpenSearch updated, Offset not committed | Kafka re-delivers message. Worker detects existing document or idempotency record, converges safely, and commits offset. Zero duplicate documents created. |
| **Transient OpenSearch 503 / Timeout** | OpenSearch write failed, Offset not committed | Exception propagates to `DefaultErrorHandler`. Retry backoff executes. If still failing, offset remains uncommitted for operator alerting. |
| **Poison Pill (Malformed JSON)** | Quarantined to DLT, Offset committed | Offset is acknowledged **only after** `template.send(dltRecord)` completes, preventing poison pills from blocking the consumer loop. |

---

## 4. Concurrency and Ordering Guarantees
* **Single-Threaded Partition Consumption**: Within each topic partition, Kafka assigns a single consumer thread. Because events for a given aggregate are keyed by `tenantId:aggregateId`, all events for that aggregate arrive sequentially on that single thread.
* **No Out-of-Order Offset Skipping**: Because records within a partition are processed sequentially, manual offset commits advance the partition high watermark monotonically without jumping ahead of uncompleted records.

