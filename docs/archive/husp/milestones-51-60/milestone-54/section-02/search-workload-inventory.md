# HUSP Module 54 — Search Workload Inventory

## 1. Search Workload Taxonomy

HUSP search operations are partitioned into three distinct operational profiles: **Interactive Workloads**, **Background Workloads**, and **Operational Workloads**.

```
+------------------------------------------------------------------------+
|                          HUSP Search Workloads                         |
+------------------------------------------------------------------------+
| 1. INTERACTIVE WORKLOADS           | 2. BACKGROUND WORKLOADS           |
|    - Unified Multi-Domain Search   |    - Real-Time CDC Ingestion      |
|    - Candidate & Talent Search     |    - Historical Projection Rebuild|
|    - Job Requisition Search        |    - Index Migration Shadow Build |
|    - Autocomplete & Typeahead      |    - Reconciliation Batch Replay  |
|    - Query Suggestions & Popular   |    - Disaster Recovery Backfill   |
+------------------------------------+-----------------------------------+
| 3. OPERATIONAL WORKLOADS                                               |
|    - Health Probes (Liveness & Readiness)                              |
|    - Capacity Assessment Reporting                                     |
|    - Shard & Lifecycle Status Audits                                   |
+------------------------------------------------------------------------+
```

---

## 2. Workload Characteristics Matrix

| Workload Category | Specific Operation | Invocation Frequency | Resource Intensity | Latency Target (p95) | Contention Surface |
| :--- | :--- | :--- | :--- | :---: | :--- |
| **Interactive** | `POST /api/v1/search` (Unified) | High (Recruiters, Users) | CPU (Ranking, Highlighting) | < 250 ms | OpenSearch search threadpool, Redis L2 |
| **Interactive** | `GET /api/v1/search/autocomplete` | Very High (Keystroke-driven) | Low (Prefix queries, cached) | < 50 ms | Redis L2 near-cache, JVM socket pool |
| **Interactive** | `GET /api/v1/search/candidates` | Moderate (Authorized Recruiters)| High (Access checks, PII mask) | < 200 ms | PostgreSQL JPA projections, OpenSearch |
| **Interactive** | `GET /api/v1/search/facets` | Moderate (Filter UI expansion) | Moderate (Aggregations) | < 150 ms | OpenSearch aggregation cache |
| **Background** | Kafka CDC Ingestion | Event-driven (Writes, updates) | Moderate (I/O, Bulk indexing) | < 1,000 ms lag | OpenSearch write threadpool, Kafka broker |
| **Background** | Reindexing & Backfill | Periodic / Migration triggered | Very High (Full DB scan, bulk) | Bounded | PostgreSQL read locks, OpenSearch merge |
| **Operational** | `/actuator/health` | Periodic (Every 10s by K8s/LB) | Very Low | < 10 ms | Internal health indicators |
| **Operational** | `/api/v1/search/admin/capacity`| On-demand (SRE / Admin) | Low | < 50 ms | JVM runtime MBeans |

---

## 3. Workload Resource Competition & Isolation

- **Search vs. Indexing Contention**: Heavy backfill indexing saturates OpenSearch Lucene segment merging and write queues, competing with interactive search threads.
  - *Mitigation*: Bounded bulk indexing batches (1,000 records) and refresh interval tuning (`refresh_interval = -1` during migrations).
- **Interactive Bursts vs. Database Pool**: In degraded continuity mode, search traffic falls back to PostgreSQL projections (`LocalProjectionSearchEngine`).
  - *Mitigation*: Strict HikariCP connection pool bounds (`maximum-pool-size: 10`) protect PostgreSQL from connection exhaustion.

