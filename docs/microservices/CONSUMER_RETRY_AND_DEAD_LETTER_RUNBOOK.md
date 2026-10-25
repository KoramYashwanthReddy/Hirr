# CONSUMER RETRY & DEAD LETTER RUNBOOK

## HirrApp | Production-Grade Microservices Migration

**Document:** Operational Runbook  
**Module:** 21 — Consumer Inbox, Idempotency & Ordering  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  

---

## 1. Retry Strategy & Backoff Intervals

1. **Transient Failures:** Database connection timeout, lock contention, external service 503.
2. **Retry Ceiling:** `maxAttempts = 3`.
3. **Exponential Backoff:**
   - Attempt 1: Immediate retry / 1 second backoff.
   - Attempt 2: 2 seconds backoff.
   - Attempt 3: 4 seconds backoff.
4. **State Transition:** During retry intervals, the inbox status is updated to `RETRY_PENDING` with `last_error` populated.

---

## 2. Dead Letter Topic Routing

When attempts exceed `maxAttempts` or an unrecoverable poison message is detected:
1. Target topic is resolved: `KafkaTopicRegistry.resolveDlqTopic(originalTopic)`.
   - E.g., `hyrrapp.notification.event.v1` -> `hyrrapp.notification.event.v1.dlq`.
2. Message envelope is serialized with diagnostics and published to `.dlq`.
3. Inbox status is transitioned to `DEAD_LETTER`.
4. Original topic offset is acknowledged **strictly after** the DLQ broker acks the write.

---

## 3. Operator Replay Procedure

When the underlying issue (bug fix, downstream system recovery) has been resolved:
1. **Audit DLQ:**
   ```bash
   kafka-console-consumer --bootstrap-server localhost:9094 --topic hyrrapp.notification.event.v1.dlq --from-beginning --max-messages 10
   ```
2. **Replay via CLI / Tooling:**
   The operator triggers replay of the event to the primary topic `hyrrapp.notification.event.v1`.
3. **Idempotency Guard During Replay:**
   - The replayed event preserves its original `eventId`.
   - Normal validation, sequence checks, and inbox claim logic execute.
   - If already `PROCESSED`, the replay cleanly suppresses duplicate mutations.
   - If in `DEAD_LETTER`, the operator resets the status to `RETRY_PENDING`, allowing the worker to re-attempt processing.
