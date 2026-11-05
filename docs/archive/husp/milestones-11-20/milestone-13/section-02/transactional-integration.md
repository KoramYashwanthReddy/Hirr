# Module 13: Transactional Integration

## 1. Overview
Transactional integration ensures that a business entity change and its corresponding outbox record are committed atomically. This guarantees zero lost updates and eliminates the dual-write hazard between PostgreSQL and downstream messaging systems.

## 2. Transaction Boundary Analysis
In `services/hyrrapp-jobs-service`, all mutation endpoints route through `JobServiceImpl`:

```
Client HTTP Request
       │
       ▼
JobController (@RestController)
       │
       ▼
JobServiceImpl (@Service, @Transactional)
       │
       ├─► 1. Enforce quotas & validations
       ├─► 2. Mutate JobPosting (jobRepository.save)
       ├─► 3. Mutate JobAuditEvent (auditEventRepository.save)
       ├─► 4. Record Outbox Event (jobSearchOutboxService.recordJobEvent)
       │       └── Persists JobSearchOutboxEvent (Propagation.REQUIRED)
       ▼
Transaction Commit (PostgreSQL)
  ├── job_postings: INSERT / UPDATE
  ├── job_audit_events: INSERT
  └── job_search_outbox_events: INSERT
```

## 3. Atomicity Invariants
1. **Shared JDBC Connection**: Both `jobRepository.save()` and `outboxRepository.save()` execute against the same JDBC connection under the same Spring transaction synchronization manager.
2. **Rollback Safety**:
   - If an exception is thrown after `jobRepository.save()` (e.g., an unhandled runtime error or quota violation), the outbox event rolls back along with the job posting.
   - If `outboxRepository.save()` fails (e.g. database constraint violation, disk error), the exception propagates out of `@Transactional`, causing the job mutation to roll back immediately.
3. **No Premature External Calls**:
   - Neither Kafka nor OpenSearch are invoked during the database transaction.
   - Outbox records remain in `PENDING` state until the dedicated outbox publisher (Module 14) asynchronously processes them.

