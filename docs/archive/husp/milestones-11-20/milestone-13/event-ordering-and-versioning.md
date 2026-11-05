# Module 13 — Event Ordering and Versioning Architecture

## 1. Overview
In a distributed event-driven architecture feeding OpenSearch indices, events emitted across distributed nodes or concurrent transactions may arrive out of order, get duplicated, or experience variable network latencies. A pure timestamp-based ordering strategy is unsafe due to clock skew, concurrent transactions committing in different sequences than when timestamps were assigned, and NTP adjustments.

To ensure deterministic, consistent, and monotonic indexing without race conditions, Module 13 establishes a strict aggregate-versioning model using database-level optimistic locking.

---

## 2. Ordering Guarantees

### 2.1 The Inadequacy of Timestamps Alone
* **Clock Drift**: Distributed servers running application nodes experience drift up to tens or hundreds of milliseconds.
* **Transaction Commit Timing**: Transaction A may obtain a timestamp $T_1$ at `10:00:00.100` and commit at `10:00:00.500`. Transaction B on the same aggregate may obtain a timestamp $T_2$ at `10:00:00.200` and commit at `10:00:00.250`. A consumer reading by timestamp would observe $T_2$ before $T_1$, potentially overwriting newer state with stale data.
* **Network & Broker Reordering**: Kafka partitions guarantee total ordering within a single partition, but aggregate-level versioning is required by ingestion workers (Module 15) to perform monotonic state reconciliation.

### 2.2 Aggregate Version as Monotonic Sequence
The canonical outbox event contract captures `aggregateVersion`:
```json
{
  "aggregateId": "36",
  "aggregateType": "JOB_POSTING",
  "aggregateVersion": 2,
  "action": "STATUS_CHANGED",
  "occurredAt": "2026-11-01T21:45:00.000Z"
}
```
* **Source of Truth**: The aggregate root entity (`JobPosting`) maintains an explicit `@Version private Long version;` field managed by JPA/Hibernate.
* **Monotonic Increments**: Every write mutation (`createJob`, `updateJob`, `publishJob`, `archiveJob`) increments the version atomically during database commit.
* **Optimistic Locking Conflict Prevention**: If two concurrent transactions attempt to mutate the same aggregate concurrently, PostgreSQL and Hibernate enforce row-level locking or optimistic lock exception (`JobConcurrencyConflictException`), guaranteeing that only one transaction succeeds and versions are strictly contiguous.

---

## 3. Downstream Ingestion Consumption Semantics (Module 15 Pre-Alignment)
When workers consume outbox events published to Kafka (Modules 14 & 15):
1. **Partition Key**: Events for an aggregate are partitioned by `aggregateId` (or `tenantId:aggregateId`) ensuring all events for the same aggregate land on the same Kafka partition.
2. **Version Verification**: Downstream workers compare the incoming `aggregateVersion` against the OpenSearch document's indexed version (or external versioning in OpenSearch: `version_type=external_gte`).
3. **Stale Event Discard**: If an event with version $V \le V_{indexed}$ arrives, the worker safely ignores the stale mutation or logs a duplicate event, preventing regressions.

---

## 4. Verification Evidence
Automated integration test `JobSearchOutboxTransactionAtomicityTest.testUpdateAndPublishJob_atomicEvents` confirms that:
* Initial creation yields `aggregateVersion: 0`.
* Update yields `aggregateVersion: 1`.
* Status transition to `PUBLISHED` yields `aggregateVersion: 2`.
* Status transition to `ARCHIVED` yields `aggregateVersion: 3`.
All versions increment monotonically within transactional bounds.

