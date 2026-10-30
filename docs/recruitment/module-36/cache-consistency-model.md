# Cache Consistency Model and Staleness Guarantees

## 1. Consistency Model: Cache-Aside with Event-Driven Invalidation

Module 36 employs a bounded-staleness Cache-Aside pattern:

1. **Reads**:
   - Check Redis cache key.
   - If present (Hit) $\to$ return value.
   - If missing/error (Miss) $\to$ query PostgreSQL, store in Redis with jittered TTL, return value.
2. **Writes**:
   - Write to PostgreSQL transactional source of truth.
   - Publish domain event to transactional outbox.
   - Consumer asynchronously purges target cache entries within $< 50\text{ ms}$.

## 2. Staleness Bounds

- **Under Normal Operation**: Stale reads are bounded to $< 50\text{ ms}$ (the propagation time of outbox event dispatching).
- **Under Event Lag or Broker Disconnection**: Stale reads are strictly bounded by key TTL (maximum 60s to 180s depending on domain).
- **Authoritative Operations**: Mutating actions (e.g. state transitions, offer generation, approvals) **never** read from cache; they read directly from PostgreSQL under database row locks.

## 3. Recovery from Inconsistency

If an out-of-order event or partition occurs:
1. Short TTL guarantees self-healing within at most 180 seconds.
2. The manual reconciliation endpoint (`POST /api/v1/recruitment/analytics/reconcile`) immediately clears tenant cache and recalculates source metrics.

