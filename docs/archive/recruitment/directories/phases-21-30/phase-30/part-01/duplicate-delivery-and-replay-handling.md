# Module 30 — Duplicate Delivery & Replay Handling

## 1. Causes of Duplicate Delivery in Distributed Recruitment

In enterprise recruitment systems, duplicate event delivery is inevitable due to:
1. **Network Packet Loss & Acknowledgment Timeouts**: Kafka broker successfully commits message, but ACK packet drops over WAN, causing producer retry.
2. **Consumer Worker Crash**: Worker instance processes event, but crashes before acknowledging Kafka offset; partition rebalance assigns offset to new worker.
3. **Kafka Consumer Group Rebalances**: Long-running processing triggers consumer group heartbeat timeout (`max.poll.interval.ms`), prompting reassignment.
4. **Manual Operator Replay**: Administrators intentionally re-dispatching events after bug fixes or configuration remediation.

---

## 2. Duplicate Detection & Suppression Mechanics

When a duplicate message arrives:
1. **L1 Cache / In-Memory Check**: The consumer coordinator queries `isAlreadyProcessed(eventId, consumerName)`. If found, execution halts in sub-millisecond time.
2. **L2 Database Registry Check**: If not in L1 cache, coordinator queries `outbox_consumer_inbox` on the unique index `uk_consumer_inbox_event_consumer`.
3. **Suppression Outcome**:
   - The coordinator logs: `Consumer Inbox duplicate suppressed: eventId=..., consumer=...`.
   - Metrics counter `recordDuplicate(consumerName, "already_processed")` increments.
   - Return value `false` is propagated to caller.
   - The transport offset is immediately acknowledged to Kafka to clear the queue without duplicate business side effects.

---

## 3. Operator-Initiated Replay Workflow

When an event is quarantined due to a downstream bug or temporary infrastructure outage, operators can re-dispatch it through the operational API:

1. **Operator Identifies Quarantined Event**:
   `GET /api/v1/recruiter/consumer-inbox/quarantined?tenantId=500`
2. **Operator Triggers Replay**:
   `POST /api/v1/recruiter/consumer-inbox/replay/{id}`
3. **System State Transition**:
   - Entity status transitions from `QUARANTINED` to `RETRY_PENDING`.
   - `leaseUntil` is cleared to allow immediate claiming.
   - `lastError` is appended with audit note: `Replay triggered by operator at <timestamp>`.
4. **Re-Execution**:
   - Next polling cycle or immediate dispatcher triggers the consumer coordinator.
   - Event executes cleanly and advances to `PROCESSED`.
