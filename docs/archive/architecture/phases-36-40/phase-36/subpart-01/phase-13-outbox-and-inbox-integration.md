# Module 36 — Integration with Module 13 Transactional Outbox & Consumer Inbox

## 1. Overview

Module 36 directly interfaces with the transactional outbox (`outbox_events`) and consumer inbox (`outbox_consumer_inbox`) introduced in Module 13. Rather than replacing or bifurcating the messaging pipeline, Module 36 wraps these primitives with reliability safeguards, dead-letter storage, and reconciliation.

---

## 2. Interaction Points

### 1. Poller Lease Reclamation
- Module 13 introduced `claim_token` and `claim_until` on `OutboxEvent` to ensure distributed workers claim events safely.
- Module 36's `EventReconciliationService` queries `outboxEventRepository.findByStatusAndClaimUntilBefore(OutboxStatus.PROCESSING, now)` to detect abandoned claims when worker processes die, resetting `status = PENDING` and clearing tokens.

### 2. Dead-Letter Routing
- Previously, when `ReliableOutboxEventPublisher` exceeded `DEFAULT_MAX_ATTEMPTS` (5 attempts), it marked the event `OutboxStatus.DEAD_LETTER` and stored it in an in-memory quarantine queue.
- Module 36 persists this event into the durable `dead_letter_messages` table via `DeadLetterQueueService.recordDeadLetter(...)`, capturing the exception stack trace and scrubbed payload.

### 3. Replay Enqueuing
- Replaying a dead letter in Module 36 re-enqueues the event into `outbox_events` via `TransactionalOutboxService` or by resetting the existing record to `PENDING` with `available_at = now()` and clear claim tokens.
- Downstream `ReliableOutboxEventPublisher` then picks up the replayed record during its normal scheduled execution.

### 4. Consumer Inbox Deduplication
- Module 13's `OutboxConsumerDeduplicationService` records incoming events in `outbox_consumer_inbox`.
- Module 36's reconciliation scans `findByStatusAndLeaseUntilBefore("PROCESSING", now)` to detect hung consumer workers and reset expired consumer claims.

