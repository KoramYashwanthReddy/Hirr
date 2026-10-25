# KAFKA OFFSET COMMIT & FAILURE HANDLING POLICY

## HirrApp | Production-Grade Microservices Migration

**Document:** Platform Standards  
**Module:** 21 — Consumer Inbox, Idempotency & Ordering  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  

---

## 1. Offset Commitment Standard

1. **Auto-Commit Strictly Forbidden:** `enable.auto.commit=false` is enforced across all HirrApp consumers. Auto-commit can acknowledge records before business processing completes, causing silent data loss on consumer crash.
2. **Manual Immediate Acknowledgment:** `ContainerProperties.AckMode.MANUAL_IMMEDIATE` is the enterprise standard. Offsets are committed explicitly via `ConsumerAcknowledgment.acknowledge()`.
3. **Commit Gate:** Acknowledgment is permitted **only** when the event reaches a durably persisted outcome:
   - Case A: Local database transaction successfully commits (Mutation + Inbox PROCESSED).
   - Case B: Event is recognized as an already processed duplicate (Safe no-op + Ack).
   - Case C: Event is successfully published and durably accepted by the paired Dead Letter Topic (`.dlq`).

---

## 2. The Durable Handoff Rule

> **CRITICAL RELIABILITY DIRECTIVE:**  
> If an event fails processing and must be routed to a Dead Letter Topic (`.dlq`), the consumer **must verify** that the DLQ broker has acknowledged receipt of the message **before** acknowledging the original topic offset.
> 
> If DLQ publication fails (e.g., broker disconnect, disk quota full):
> - The consumer **must refuse to acknowledge the offset**.
> - The consumer throws an exception, pausing the container or requesting redelivery.
> - Under **no circumstances** may a failed message be silently discarded.

---

## 3. Failure Classification & Actions

| Failure Classification | Example | Recovery Action | Offset Ack Policy |
|---|---|---|---|
| **Transient Downstream Error** | DB lock timeout, temporary network blip | Backoff retry up to `maxAttempts=3`. Inbox marked `RETRY_PENDING`. | Do not ack; retry in-flight. |
| **Malformed Envelope / Bad Schema** | JSON parsing error, missing `eventId` | Poison message: immediate handoff to paired `.dlq` topic. | Ack only after DLQ broker confirms write. |
| **Retry Exhaustion** | 3 successive attempts failed | Transition to `DEAD_LETTER` in inbox; publish to `.dlq` topic. | Ack only after DLQ broker confirms write. |
| **Sequence Gap Detected** | Aggregate v4 received before v3 committed | Halt/quarantine; await predecessor or trigger reconciliation. | Do not ack; pause partition. |
| **DLQ Broker Outage** | Kafka DLQ topic unreachable | Log critical alarm; container enters degraded mode. | **STRICTLY REFUSE ACKNOWLEDGMENT.** |
