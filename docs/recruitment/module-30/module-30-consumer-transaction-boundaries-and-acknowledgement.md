# Module 30 — Consumer Transaction Boundaries & Acknowledgement

## 1. Transactional Atomicity Principles

A fundamental requirement of enterprise recruitment reliability is that business state mutations must NEVER drift from messaging acknowledgement. HirrApp enforces strict transactional atomicity:

```
┌─────────────────────────────────────────────────────────────┐
│               Spring @Transactional Boundary                │
│                                                             │
│   1. Claim Inbox Record (outbox_consumer_inbox)             │
│   2. Execute Recruitment Business Mutations (JobApplication)│
│   3. Stage Onboarding Prerequisite (PreHireWorkflow)        │
│   4. Record Communication History                           │
│   5. Update Inbox Status to PROCESSED                       │
│                                                             │
│   ───► ATOMIC COMMIT / ROLLBACK TO POSTGRESQL ◄───          │
└─────────────────────────────────────────────────────────────┘
                               │
               (Commit Succeeds │ or Fails)
                               ▼
┌─────────────────────────────────────────────────────────────┐
│ Transport Acknowledgement (Manual Kafka Offset Ack)         │
│ - Ack ONLY after database commit is confirmed.              │
│ - If DB rollback occurs, offset is NOT acknowledged.        │
└─────────────────────────────────────────────────────────────┘
```

---

## 2. Spring Transaction Propagation Policies

HirrApp configures explicit transaction propagation rules across consumer components:

1. **`claimExecution` (`Propagation.REQUIRED`)**: Runs within the caller's active database transaction.
2. **`markSuccess` (`Propagation.REQUIRED`)**: Commits together with business mutations. If any exception occurs before commit, both business mutations and the inbox status update roll back completely.
3. **`recoverStaleProcessingClaims` (`Propagation.REQUIRES_NEW`)**: Independent transaction ensuring recovery sweeps commit immediately without locking caller transactions.
4. **`purgeCompletedInboxRecords` (`Propagation.REQUIRES_NEW`)**: Isolated batch transaction for clean retention pruning.

---

## 3. Failure Rollback Semantics

When business logic throws an unhandled exception:
1. The surrounding database transaction rolls back all pending inserts and updates.
2. The consumer coordinator catches the exception and invokes `markFailure`.
3. If classified as transient, the inbox record status is updated to `RETRY_PENDING` with an incremented attempt counter.
4. If classified as permanent or poison pill, the record is transitioned to `QUARANTINED`.
5. The Kafka offset is acknowledged ONLY IF the event has been safely routed to the dead-letter topic; otherwise, acknowledgement is withheld to allow container-level retries.
