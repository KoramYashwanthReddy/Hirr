# Module 29: Transactional Atomicity & Failure Semantics

## 1. Dual-Write Problem Elimination
In traditional microservices architectures, updating a database and publishing to a message broker (e.g., Kafka) within the same logical operation suffers from the dual-write problem:
- If the broker publish fails after the DB commit, downstream systems never learn of the state change (data loss / drift).
- If the broker publish precedes the DB commit and the DB transaction rolls back, downstream systems process phantom state (ghost updates).

HirrApp solves this problem via Module 29:
All recruitment mutations write their state changes AND their outbox event records into the same PostgreSQL transaction boundary. Both succeed or both roll back together.

## 2. Atomicity & Rollback Guarantees
1. **Transaction Propagation**: `TransactionalOutboxService.recordEvent(...)` executes under `Propagation.REQUIRED`.
2. **Rollback Semantics**:
   - If validation fails, or an optimistic locking exception occurs, or a unique constraint is violated during the recruitment workflow, the transaction aborts.
   - The corresponding `outbox_events` row is rolled back with the business record.
   - Zero phantom events are ever emitted.
3. **Commit Semantics**:
   - When the PostgreSQL transaction commits, the outbox record is permanently written in `PENDING` status.
   - The asynchronous publisher discovers the committed record on its subsequent polling tick.

