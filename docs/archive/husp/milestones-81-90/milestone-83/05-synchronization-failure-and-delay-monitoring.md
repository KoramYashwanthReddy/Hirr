# HUSP Module 83: Search Index Freshness and Data Quality Monitoring

## Document 05 — Synchronization Failure and Delay Monitoring (DLQ & Telemetry)

---

### 1. Synchronization Architecture & Failure Points

```mermaid
flowchart TD
    subgraph PostgreSQL [PostgreSQL Cluster]
        WriteTX[Business Transaction Commit]
        OutboxTable[outbox_events table]
        WriteTX -->|Atomic Write| OutboxTable
    end

    subgraph KafkaBroker [Event Broker Layer]
        Relay[Outbox Publisher / Debezium]
        Topic[topic: search-index-sync]
        OutboxTable --> Relay
        Relay --> Topic
    end

    subgraph ConsumerGroup [OpenSearch Ingestion Service]
        IngestWorker[Ingestion Consumer Worker]
        Topic --> IngestWorker
        BulkQueue[Bulk Indexing Queue]
        IngestWorker --> BulkQueue
    end

    subgraph OpenSearchCluster [OpenSearch Cluster]
        BulkAPI[POST /_bulk]
        BulkQueue --> BulkAPI
    end

    subgraph FailureHandling [Failure Management & Dead-Letter Queue]
        RetryHandler[Exponential Backoff Retry Worker]
        DLQTable[index_sync_failures / Dead-Letter Queue]
        BulkAPI -.->|Failure: 429 Too Many Requests| RetryHandler
        BulkAPI -.->|Failure: Schema / Mapping Conflict| DLQTable
        RetryHandler -.->|Retries Exhausted| DLQTable
    end
```

---

### 2. Failure Classification Matrix

| Error Type | Root Cause | Retry Policy | Administrator Intervention |
| :--- | :--- | :--- | :--- |
| `OPENSEARCH_TIMEOUT` | Cluster busy, high search load, GC pause | Exponential backoff (1s, 2s, 4s), max 3 retries | Automatic; if persistent, scale OpenSearch data nodes. |
| `CIRCUIT_BREAKER_TRIGGERED` | JVM memory pressure or fielddata limit reached | Linear backoff with jitter, wait for memory clearance | SuperAdmin alert; check query memory allocations. |
| `MAPPING_CONFLICT` | Field type mismatch (e.g. object expected, array sent) | Non-retryable without transformation update | Immediate notification; requires index mapping review. |
| `DOCUMENT_VERSION_CONFLICT` | Newer version already indexed; older event arrived late | Discard safely (idempotent ignore) | None; verified safe out-of-order resolution. |
| `CLUSTER_UNAVAILABLE` | Network partition, DNS resolution failure | Retry with circuit breaker | Infrastructure alert to SRE team. |

---

### 3. Sync Latency Telemetry & Percentile Calculation

Module 83 continuously aggregates synchronization delay timestamps from indexing confirmation events using a sliding window of 10,000 samples:

* **P50 (Median) Synchronization Latency**:
  $$\text{Target} \le 150\text{ ms}$$
* **P95 Synchronization Latency**:
  $$\text{Target} \le 500\text{ ms}$$
* **P99 Synchronization Latency**:
  $$\text{Target} \le 1,200\text{ ms}$$
* **Maximum Observed Latency**:
  Identifies isolated long-tail delays caused by massive profile payloads or resume text re-parsing.

When P95 exceeds $1,000\text{ ms}$ for 3 consecutive 1-minute collection windows, the platform marks the Freshness Health Status as `WARNING` and surfaces an operational notification in the SuperAdmin governance console.

