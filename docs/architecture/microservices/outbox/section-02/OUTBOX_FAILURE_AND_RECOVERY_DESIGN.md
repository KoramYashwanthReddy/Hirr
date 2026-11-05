# OUTBOX FAILURE & RECOVERY DESIGN

## Module 18: Fault Tolerance, Rollback Semantics & Recovery Scenarios

---

## 1. Failure Modes & Behavioral Guarantees

```
+-------------------------------------+---------------------------------------------------------------+
| Failure Mode                        | Architectural Guarantee & Recovery Behavior                   |
+-------------------------------------+---------------------------------------------------------------+
| 1. DB Outage during Business Tx     | Tx fails immediately. Neither entity nor outbox row commits.  |
| 2. Outbox Table Constraint Error    | Tx rolls back. Calling service returns HTTP 500 error.        |
| 3. Application Crash after Commit   | State and Outbox event are durable in Postgres. Relay recovers|
|                                     | event upon restart (Module 19).                               |
| 4. Kafka Unavailable                | No impact on business Tx. Event remains PENDING in outbox.    |
| 5. Concurrent Relay Worker Clashes  | Solved by SELECT ... FOR UPDATE or claim_token leasing.       |
| 6. Stale / Abandoned Worker Lease   | Reclaimed when claim_until < NOW().                           |
+-------------------------------------+---------------------------------------------------------------+
```

---

## 2. Crash Recovery & Resumption

When the application or database crashes:
1. **Uncommitted Transactions:** PostgreSQL WAL automatically rolls back uncommitted transactions. No orphaned business state or ghost events exist.
2. **Committed Transactions:** Any event with `status = 'PENDING'` will be selected by the polling relay once the database restarts.
3. **Lease Expiration:** If a relay worker dies while processing an event (`status = 'PROCESSING'`), the lease expires (`claim_until < NOW()`). A peer worker automatically claims the event and retries publication.

---

## 3. Idempotency on Publishing & Consumption

Because a transactional outbox delivers **at-least-once** guarantees, network drops between the relay and Kafka can cause duplicate messages. 
- Module 19 handles publisher retries with bounded exponential backoff.
- Module 21 establishes the **Consumer Inbox** using `outbox_consumer_inbox` with unique constraint `(event_id, consumer_name)` to guarantee idempotent processing.\n