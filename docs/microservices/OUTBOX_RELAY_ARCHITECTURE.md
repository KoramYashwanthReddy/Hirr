# OUTBOX RELAY ARCHITECTURE

## Module 19: Asynchronous Transport, Safe Claiming & Concurrency Model

---

## 1. Concurrency Model & Worker Fencing

When multiple application replicas run in Kubernetes or a distributed cluster, each instance runs a background `ReliableOutboxEventPublisher` worker. To prevent multiple workers from duplicating publication:

### Phase 1: Atomic Claim (`REQUIRES_NEW`)
* A worker begins a brief database transaction.
* Selects candidate records: `status = 'PENDING' AND available_at <= NOW() AND claim_until IS NULL ORDER BY available_at ASC LIMIT batchSize`.
* Atomically generates a unique `claim_token = UUID.randomUUID()` and sets `claim_until = NOW() + 30s`, `status = 'PROCESSING'`, and `attempt_count = attempt_count + 1`.
* Commits the transaction immediately. **Database locks are NOT held across the network.**

### Phase 2: Transport Dispatch (Outside Database Transaction)
* The worker serializes the CloudEvents envelope and resolves the canonical topic via `OutboxTopicResolver`.
* The message is sent to Kafka with partition key `aggregateId`.
* The worker waits for broker send acknowledgement within a bounded 5-second timeout.

### Phase 3: Outcome Recording (`REQUIRES_NEW`)
* A new brief database transaction queries: `SELECT * FROM outbox_events WHERE event_id = :eventId AND claim_token = :claimToken`.
* **Fencing Guarantee:** If the query returns empty, the worker's claim expired or was recovered by another node. The stale worker's result is safely rejected, preventing state overwrites.
* If confirmed:
  - Success: marks `status = 'PROCESSED'`, records `processed_at`, clears claim tokens.
  - Failure: evaluates transient vs permanent error, applies backoff, or moves to `DEAD_LETTER`.\n