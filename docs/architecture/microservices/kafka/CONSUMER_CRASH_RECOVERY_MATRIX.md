# CONSUMER CRASH RECOVERY MATRIX

## HirrApp | Production-Grade Microservices Migration

**Document:** Operational Reference  
**Module:** 21 — Consumer Inbox, Idempotency & Ordering  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  

---

## Comprehensive Failure & Recovery Matrix

| Scenario # | Failure Point | Durable Database State | Kafka Offset Status | Consumer & Inbox Recovery Action | Data Integrity Guarantee |
|---|---|---|---|---|---|
| **1** | Crash before processing begins | Zero changes in database. | Uncommitted. | Kafka redelivers message to another consumer instance on partition rebalance. | 100% — Normal first delivery processing. |
| **2** | Crash during business mutation (before DB commit) | Local database transaction rolls back. No mutation, no PROCESSED state. | Uncommitted. | Kafka redelivers message. Next worker claims delivery and re-attempts execution. | 100% — Zero partial state or phantom mutations. |
| **3** | Crash after DB commit, before offset commit | Business mutation and inbox `PROCESSED` record are durably committed. | Uncommitted. | Kafka redelivers message. Consumer inbox detects `PROCESSED` status, suppresses mutation, and commits offset. | 100% — Effectively-once business execution preserved. |
| **4** | Concurrent duplicate deliveries (Worker race) | One worker acquires unique insert claim `(event_id, consumer_name)`. | Both uncommitted. | Winning worker processes mutation; losing worker catches `DataIntegrityViolationException` and suppresses duplicate execution. | 100% — Zero race-condition duplicate side-effects. |
| **5** | Worker crashes during active `PROCESSING` | Record remains in `PROCESSING` with timestamp. | Uncommitted. | `recoverStaleProcessingClaims` identifies records where `lease_until < now` and resets them to `RETRY_PENDING`. | 100% — No permanently stranded records. |
| **6** | Transient downstream outage (HTTP 503 / DB lock) | Transaction rolls back; record marked `RETRY_PENDING`. | Uncommitted. | Worker backs off and retries up to `maxAttempts=3`. | 100% — Self-healing with exponential backoff. |
| **7** | Retry exhaustion (3 successive failures) | Record marked `DEAD_LETTER`; error diagnostic recorded. | Uncommitted until DLQ succeeds. | Message routed to paired `.dlq` topic. Offset committed **only after** DLQ write succeeds. | 100% — Poison messages isolated without blocking partitions. |
| **8** | DLQ publication failure (Kafka outage) | Record remains in `PROCESSING` or `DEAD_LETTER`. | Uncommitted. | Consumer **strictly refuses to acknowledge offset**. Message remains in Kafka for recovery. | 100% — Zero silent message loss. |
| **9** | Sequence gap detected (v4 before v3) | Zero changes committed. | Uncommitted. | `AggregateOrderingGuard` halts execution; partition held or event quarantined until v3 commits. | 100% — No out-of-order state overwrites. |
| **10** | Replay of previously processed event | Record already in `PROCESSED` state. | Committed. | Replayed message enters deduplication guard, is identified as duplicate, and skipped. | 100% — Safe operator replays without side-effects. |
