# HUSP Module 48 — Asynchronous Processing and Recovery

## 1. Executive Summary

Asynchronous ingestion in HUSP processes Change Data Capture (CDC) events emitted from authoritative services via Apache Kafka topics (`hyrrapp.search.cdc.jobs`, `companies`, `candidates`, etc.). Because asynchronous ingestion runs disconnected from HTTP user requests, unhandled errors can stall consumer partitions or cause infinite poison-pill redelivery loops. This document specifies the reliability mechanisms implemented in `SearchIngestionWorker`.

---

## 2. Ingestion Resilience Workflow

```mermaid
flowchart TD
    Consume["Kafka Consumer Record"] --> Deser{"Valid JSON Object?"}
    Deser -- No --> DLT["Forward to Topic.dlt<br/>Reason: MalformedJson<br/>Commit Offset"]
    Deser -- Yes --> MetaCheck{"Mandatory Headers Present?<br/>eventId, tenantId, aggregateId, action"}
    MetaCheck -- No --> DLT2["Forward to Topic.dlt<br/>Reason: MissingRequiredMetadata<br/>Commit Offset"]
    MetaCheck -- Yes --> ParseFields{"Action & IDs Parseable?"}
    ParseFields -- No --> DLT3["Forward to Topic.dlt<br/>Reason: InvalidFieldFormats<br/>Commit Offset"]
    ParseFields -- Yes --> InboxCheck{"Event ID in SearchInboxEvent?"}
    InboxCheck -- Duplicate --> SkipDup["Log Duplicate & Commit Offset"]
    InboxCheck -- New --> TombstoneCheck{"Entity Tombstoned in<br/>SearchTombstoneRepository?"}
    TombstoneCheck -- Tombstoned --> SuppressZombies["Suppress Zombie Event<br/>Return SUCCESS_SKIPPED_DUPLICATE"]
    TombstoneCheck -- Active --> OpenSearchExec["Execute OpenSearch Mutation<br/>with Bounded Retry Policy"]
    OpenSearchExec --> CacheEvict["Trigger Cache Invalidation<br/>by Domain and Tenant"]
    CacheEvict --> RecordInbox["Save PROCESSED in SearchInboxEvent"]
```

---

## 3. Poison-Pill Quarantine (Dead-Letter Topic Routing)

When an unparseable payload, corrupted schema, or invalid action string is consumed:
1. `SearchIngestionWorker.routeToDeadLetterTopic()` is invoked.
2. The record is copied into `<original-topic>.dlt` with error diagnostic headers:
   - `X-DLT-Reason`: Precise diagnostic description (e.g. `MalformedJson`, `InvalidFieldFormats`).
   - `X-Original-Topic`: The source partition topic.
   - `X-Original-Partition`: Source partition index.
   - `X-Original-Offset`: Source event offset.
3. Telemetry metric `husp.search.ingestion.quarantine` is recorded.
4. Outcome `SearchIngestionResult.FAILED_POISON_QUARANTINED` is returned.
5. The consumer offset is committed, **preventing consumer partition lockup and infinite redelivery loops**.

---

## 4. Anti-Resurrection Tombstones & Stale Event Suppression

When a candidate, job, or company is authoritatively deleted (e.g. GDPR Right to Be Forgotten, candidate deletion):
1. An immutable tombstone is recorded in `SearchTombstoneRepository` with the deletion version and TTL.
2. If delayed, out-of-order, or replayed Kafka events arrive containing older versions of the deleted entity:
   ```java
   if (action != SearchOutboxAction.DELETED && deletionService != null
           && deletionService.isTombstoned(entityType, aggregateId, aggregateVersion)) {
       log.info("Suppressed stale event for tombstoned entity {} (id={}, version={})",
               entityType, aggregateId, aggregateVersion);
       return SearchIngestionResult.SUCCESS_SKIPPED_DUPLICATE;
   }
   ```
3. Invariant: Deleted entities can **never be resurrected** in OpenSearch or search cache by delayed event queues.

---

## 5. Bounded Indexing Retries in Ingestion Worker

Transient OpenSearch indexing errors during Kafka consumption are executed via `SearchRetryExecutor`:
- Retries transient timeouts with exponential backoff and jitter (`BoundedRetryPolicy`).
- If retries are exhausted, the transaction rolls back so the message can be redelivered or routed after configured consumer max-poll limits.

