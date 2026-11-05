# Module 13 — Outbox State Machine and Operational Lifecycle

## 1. Outbox Lifecycle States

The outbox table tracks publication state across three canonical states:

```mermaid
stateDiagram-v2
    [*] --> PENDING: Atomic creation with business mutation
    PENDING --> PUBLISHED: Acknowledged Kafka publish (Module 14)
    PENDING --> FAILED: Exhausted retries or fatal error
    FAILED --> PENDING: Operator re-drive / manual replay
    PUBLISHED --> [*]: Purged after retention window (Module 13 retention job)
```

### 1.1 State Definitions
* **`PENDING`**: Initial state assigned when `JobSearchOutboxService.recordEvent` commits. Denotes that business state has persisted and the event is queued for asynchronous relay.
* **`PUBLISHED`**: Successfully published to the designated Kafka event backbone (Module 14) and acknowledged by Kafka broker `acks=all`.
* **`FAILED`**: Failed delivery after exceeding maximum publisher retry attempts or experiencing serialization/routing errors. A failure reason is recorded in `error_message`.

---

## 2. Ownership Boundaries

* **Business Transaction Boundary (`JobServiceImpl`)**:
  * Exclusive ownership of transitioning from non-existent to `PENDING`.
  * **Strict Invariant**: Under NO circumstances does the business transaction mark the row as `PUBLISHED` or attempt external I/O (Kafka/OpenSearch).
* **Outbox Poller / CDC Relay (Module 14)**:
  * Reads `PENDING` records in FIFO order (`ORDER BY created_at ASC LIMIT batch_size FOR UPDATE SKIP LOCKED`).
  * Emits event to Kafka.
  * Transitions status from `PENDING` to `PUBLISHED` upon broker ACK, updating `published_at` timestamp.
  * Transitions status to `FAILED` if retry budget is exhausted.
* **Operations / Admin**:
  * Can query `FAILED` records and trigger batch re-drive (`UPDATE ... SET status = 'PENDING', retry_count = 0 WHERE status = 'FAILED'`).

---

## 3. Concurrency and Polling Patterns

When outbox polling is introduced in Module 14:
* **Table Scans Prevented**: The composite index `idx_job_search_outbox_status_created` on `(status, created_at)` ensures $O(\log N)$ point lookups for `status = 'PENDING'`.
* **Lock Contention Avoidance**: Multiple relay worker nodes execute:
  ```sql
  SELECT id FROM job_search_outbox_events
  WHERE status = 'PENDING'
  ORDER BY created_at ASC
  LIMIT 50
  FOR UPDATE SKIP LOCKED;
  ```
  This guarantees parallel workers never block or contend on the same row.

---

## 4. Telemetry and Operational Monitoring Metrics
1. **Outbox Queue Depth (Pending Lag)**: `COUNT(*) WHERE status = 'PENDING'`. High count indicates publisher outage or slow broker response.
2. **Failure Rate**: `COUNT(*) WHERE status = 'FAILED'`. Non-zero count raises operational alerts for investigation.
3. **Oldest Pending Event Age**: `NOW() - MIN(created_at) WHERE status = 'PENDING'`. Measures end-to-end event delay prior to queue dispatch.

