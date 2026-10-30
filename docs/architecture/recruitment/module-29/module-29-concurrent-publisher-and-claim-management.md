# Module 29: Concurrent Publisher & Claim Management

## 1. Multi-Instance Safe Claiming
When multiple application instances run concurrently in a clustered deployment, race conditions on outbox records are eliminated through durable lease tokens:

1. **Batch Claim Query (`claimPendingBatch`)**:
   ```sql
   UPDATE outbox_events
   SET claim_token = :claimToken,
       claim_until = :leaseExpiration,
       status = 'PROCESSING',
       attempt_count = attempt_count + 1
   WHERE id IN (
       SELECT id FROM outbox_events
       WHERE status = 'PENDING'
         AND available_at <= :now
         AND (claim_until IS NULL OR claim_until < :now)
       ORDER BY available_at ASC
       LIMIT :batchSize
       FOR UPDATE SKIP LOCKED
   );
   ```
2. **`FOR UPDATE SKIP LOCKED`**:
   - Competing worker instances immediately skip rows that other workers are actively claiming without blocking.
   - Prevents double-claiming while achieving near-linear horizontal scaling across multiple publisher nodes.

## 2. Lease Fencing & Stale Worker Protection
- Each claimed event is bound to a unique `UUID` claim token and expiration time (`now() + 30s`).
- When recording publication outcome, the update query verifies `WHERE event_id = :id AND claim_token = :token`.
- If a slow worker experiences a long GC pause and its lease expires, a new worker can claim the row. When the stale worker resumes, its update is rejected (`0 rows updated`), fencing off ghost writes.

