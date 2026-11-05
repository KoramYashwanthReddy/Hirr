# HUSP Module 83: Search Index Freshness and Data Quality Monitoring

## Document 06 — Versioning, Event Ordering, and Idempotency Guarantees

---

### 1. The Distributed Out-of-Order Conundrum

In an asynchronous distributed architecture with multiple parallel Kafka partitions and concurrent consumers, events for a single entity may arrive out of order:
1. $t_1$: Recruiter updates candidate location from "New York" to "San Francisco" (Commit Version: 14).
2. $t_2$: Recruiter adds "Kubernetes" skill (Commit Version: 15).
3. Due to partition rebalancing or transient network delays, Event 15 arrives and indexes first, followed 200ms later by Event 14.
4. Without version fencing, Event 14 would overwrite Event 15, causing the candidate's skills to revert to the older state and creating an undetected stale index state.

---

### 2. Version Fencing via OpenSearch External Versioning

To guarantee deterministic, monotonic state transitions, HUSP leverages OpenSearch's native **External Versioning** (`version_type=external`):

```mermaid
sequenceDiagram
    autonumber
    participant Event as Ingestion Event
    participant Consumer as Sync Consumer
    participant OS as OpenSearch Cluster

    Note over Event: Event contains sourceVersion = 14
    Consumer->>OS: PUT /people_v1/_doc/cand_101?version=14&version_type=external
    OS-->>Consumer: 200 OK (Document created with version 14)

    Note over Event: Event arrives with sourceVersion = 15
    Consumer->>OS: PUT /people_v1/_doc/cand_101?version=15&version_type=external
    OS-->>Consumer: 200 OK (Document updated to version 15)

    Note over Event: Delayed Event arrives with sourceVersion = 14
    Consumer->>OS: PUT /people_v1/_doc/cand_101?version=14&version_type=external
    OS-->>Consumer: 409 Conflict (version [14] is less than or equal to current [15])
    Consumer->>Consumer: Safely discard obsolete event (Idempotent Ignore)
```

#### Invariant:
$$\forall \text{ updates } u, \quad v_{\text{new}} > v_{\text{current}} \implies \text{Accepted}, \quad v_{\text{new}} \le v_{\text{current}} \implies 409 \text{ VersionConflictException (Discarded)}$$

---

### 3. Tombstone & Soft-Delete Semantics

When a business entity is soft-deleted or archived in PostgreSQL:
1. PostgreSQL sets `deleted_at = NOW()` and increments `version = version + 1`.
2. CDC outbox captures a `CANDIDATE_DELETED` or `JOB_DELETED` event carrying the tombstone version.
3. OpenSearch receives `DELETE /people_v1/_doc/cand_101?version=16&version_type=external`.
4. OpenSearch removes the document from active search queries while recording the tombstone version to prevent older delayed update events from resurrecting the deleted entity.

---

### 4. Idempotent State Reconstruction

If any doubt exists regarding whether an indexed document is in parity with PostgreSQL, the system executes an **Idempotent State Reconstruction**:
1. Read the latest authoritative committed row directly from PostgreSQL (`SELECT * FROM entity WHERE id = :id FOR SHARE`).
2. Construct the exact canonical search document projection.
3. Index the document into OpenSearch using `version_type=external_gte` or direct overwrite with the current source version.
4. If multiple reindex requests for the same entity arrive simultaneously, all converge on the exact same authoritative PostgreSQL state.

