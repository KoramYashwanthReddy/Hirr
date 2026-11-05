# Module 45 — Indexing, Cache, and Ingestion Observability

## 1. Overview

This document details the operational monitoring metrics and telemetry instrumentation implemented across background data synchronization paths in HUSP: Kafka event ingestion, OpenSearch indexing, multi-tier cache lifecycle, and anti-resurrection deletion workflows.

## 2. Ingestion Pipeline Observability

```mermaid
flowchart LR
    Kafka[Kafka Topics] -->|Consume Record| Consumer[SearchIngestionWorker]
    Consumer --> InboxCheck{Idempotency Check<br/>search_inbox_events}
    InboxCheck -->|Already Processed| Ack[Acknowledge & Skip]
    InboxCheck -->|New Event| TombstoneCheck{Anti-Resurrection<br/>search_tombstones}
    TombstoneCheck -->|Tombstone Active| TombstoneLog[Suppress Indexing<br/>Record Tombstone Hit]
    TombstoneCheck -->|Eligible| Indexer[Update Projections & OpenSearch]
    Indexer --> CacheEvict[Evict Multi-Tier Cache]
    Consumer -->|Failure| DLTRoute[Route to Dead-Letter Topic]

    Consumer -.->|Emit Metrics| Metrics[SearchOperationMetrics]
```

### 2.1 Ingestion Counters and Timers
- **Processed Events**: Tracked via `SearchInboxEventRepository.count()` and emitted in operational summaries.
- **Tombstone Hits**: If an inbound Kafka event matches an active tombstone in `search_tombstones` with a version less than or equal to the tombstoned version, the event is safely suppressed and an anti-resurrection event is logged.
- **Dead-Letter Routing**: When poison pills or malformed JSON payloads are encountered, `SearchIngestionWorker` routes the record to the dead-letter topic (`husp-search-dlt`) and records an ingestion error metric.

## 3. Cache Tier Observability

Multi-tier caching involves local L1 (in-memory) and distributed L2 (Redis). Detailed observability is provided to track efficiency and detect degradation:

### 3.1 Cache Telemetry Metrics
1. **L1 Hits**: Incremented when a valid entry is retrieved from the in-memory map before expiration.
2. **L2 Hits**: Incremented when an entry misses L1 but is successfully loaded from Redis and backfilled into L1.
3. **Cache Misses**: Incremented when an entry is not present in either L1 or L2, requiring a backend query.
4. **Hit Ratio**: Dynamically computed as:
   $$\text{HitRatio} = \frac{\text{Hits}}{\text{Hits} + \text{Misses}}$$
5. **Fallback Counter**: Incremented whenever a Redis network timeout, connection refusal, or cluster failover occurs, indicating that L1 local fallback absorbed the traffic.
6. **L1 Size Gauge**: Reflects the active number of entries currently stored in the in-memory cache.
7. **Serialization Errors**: Incremented if JSON serialization of cache envelopes fails, alerting engineers to payload contract discrepancies.

## 4. Deletion and Privacy Observability

Data deletion operations (Module 44) are monitored via dedicated Micrometer timers and counters:

| Operation Type | Metric Tag `op` | Monitored Activities |
|---|---|---|
| Entity Deletion | `delete_entity` | Tombstone creation, database projection removal, OpenSearch deletion, cache eviction |
| User GDPR Erasure | `purge_user` | Recent search history deletion, candidate projection deletion, OpenSearch purge, cache eviction |
| Tenant Teardown | `purge_tenant` | Bulk deletion of all tenant jobs, recruitment documents, company projections, and popular searches |
| Tombstone Pruning | `prune_tombstones` | Scheduled removal of expired anti-resurrection records |

