# Module 29: Outbox Architecture & Transaction Boundaries

## 1. Architectural Topology & Transaction Boundary Model
The Transactional Outbox pattern guarantees that a state change and its corresponding event publication occur atomically. If the business entity mutation succeeds, the outbox record is persisted. If the business transaction fails, the outbox record rolls back.

```
┌────────────────────────────────────────────────────────────────────────┐
│                        PostgreSQL Transaction                          │
│                                                                        │
│   1. Business Entity Mutation         2. Outbox Event Persistence      │
│      INSERT/UPDATE hiring_decisions       INSERT outbox_events         │
│      INSERT/UPDATE job_offers             (status='PENDING',           │
│      INSERT/UPDATE pre_hire_workflows      claim_token=NULL,           │
│      INSERT/UPDATE recruitment_comms       attempt_count=0)            │
└───────────────────────────────────┬────────────────────────────────────┘
                                    │ COMMIT
                                    ▼
┌────────────────────────────────────────────────────────────────────────┐
│                Asynchronous Outbox Publisher (Background)              │
│                                                                        │
│   Step A: Claim Batch (UPDATE outbox_events SET claim_token=...,       │
│           claim_until=now()+30s WHERE status='PENDING')               │
│                                                                        │
│   Step B: Network Transport Dispatch (OUTSIDE DB TRANSACTION)          │
│           Kafka Producer -> Destination Topic (by aggregate partition) │
│                                                                        │
│   Step C: Record Outcome                                               │
│           Success: status='PROCESSED', processed_at=now()              │
│           Failure: status='PENDING' (backoff) or 'DEAD_LETTER'         │
└────────────────────────────────────────────────────────────────────────┘
```

## 2. Strict Separation of Concerns
1. **Transaction Boundary**:
   - `TransactionalOutboxService.recordEvent(...)` participates in the caller's `@Transactional(propagation = Propagation.REQUIRED)`.
   - Never calls external networks, brokers, or webhooks while inside the business transaction.
   - Saves strictly local rows in `outbox_events`.
2. **Relay Boundary**:
   - `ReliableOutboxEventPublisher` operates asynchronously on a schedule (`@Scheduled`).
   - Leases pending records using optimistic claiming tokens.
   - Dispatches payloads over Kafka/Transport outside any database lock, preventing network delays from locking database connections.
   - Atomically updates outbox row status post-dispatch.

