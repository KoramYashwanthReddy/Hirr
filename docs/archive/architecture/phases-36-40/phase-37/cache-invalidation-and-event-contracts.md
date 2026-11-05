# Module 37 — Cache Invalidation and Event Contracts

## 1. Overview

Stale data in caches is primarily caused by two flaws in distributed systems:
1. **Premature Cache Eviction**: Evicting cache before the database transaction commits, allowing a concurrent read to load stale data before commit finishes, or causing spurious evictions on rollback.
2. **Missing Cross-Service Notifications**: Mutating state in Service A without notifying downstream Service B that holds cached aggregates.

This document details the PostgreSQL transaction-synchronized invalidation model and cross-service event contracts.

---

## 2. Transaction-Aware Invalidation Lifecycle

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant Service as Business Service
    participant DB as PostgreSQL (Canonical)
    participant SyncMgr as TransactionSynchronizationManager
    participant InvalSvc as CrossServiceCacheInvalidationService
    participant Redis as Redis Cluster

    Client->>Service: Update Entity (e.g. Publish Job)
    Service->>DB: Begin Transaction & UPDATE jobs
    Service->>InvalSvc: triggerInvalidation(request)
    InvalSvc->>DB: INSERT into distributed_cache_invalidation_events (status=PENDING)
    InvalSvc->>SyncMgr: registerSynchronization(afterCommit)
    Service->>DB: COMMIT Transaction
    SyncMgr->>InvalSvc: afterCommit() callback triggered
    InvalSvc->>Redis: deletePattern(hirr:recruitment:v1:tenant:org:job-101)
    alt Redis Success
        InvalSvc->>DB: UPDATE distributed_cache_invalidation_events (status=COMPLETED)
    else Redis Failure / Timeout
        InvalSvc->>DB: UPDATE distributed_cache_invalidation_events (status=FAILED, error_message=...)
        InvalSvc->>InvalSvc: Record failure in InvalidationFailureTracker ring buffer
    end
    Service-->>Client: 200 OK
```

---

## 3. Invalidation Event Data Contract

When invalidation needs to be broadcast across independent microservices via Outbox / Message Broker:

```json
{
  "eventId": "evt-inval-882194a2",
  "eventType": "CACHE_INVALIDATION_TRIGGERED",
  "sourceService": "recruitment-service",
  "occurredAt": "2026-10-31T20:15:00.000Z",
  "payload": {
    "invalidationId": "inv-9034",
    "namespace": "hirr:recruitment:v1",
    "cacheKeyPattern": "hirr:recruitment:v1:tenant:org-42:jobs:*",
    "tenantId": "org-42",
    "resourceType": "JOB",
    "resourceId": "job-101",
    "resourceVersion": 3,
    "reason": "Job status updated to PUBLISHED",
    "correlationId": "corr-f81d4fae"
  }
}
```

---

## 4. Invalidation Failure Table Schema

All invalidation events are audited in PostgreSQL:

```sql
CREATE TABLE distributed_cache_invalidation_events (
    id BIGSERIAL PRIMARY KEY,
    invalidation_id VARCHAR(64) NOT NULL UNIQUE,
    namespace VARCHAR(100) NOT NULL,
    cache_key_pattern VARCHAR(255) NOT NULL,
    tenant_id VARCHAR(128),
    resource_type VARCHAR(100),
    resource_id VARCHAR(100),
    resource_version BIGINT,
    reason VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    error_message TEXT,
    triggered_by VARCHAR(128) NOT NULL,
    correlation_id VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP WITHOUT TIME ZONE
);
```

Failed events remain in status `FAILED` and can be inspected via the Super Admin UI and retried via `POST /api/v1/admin/cache/distributed/invalidations/{id}/retry`.

