# HUSP Module 54 — Background Processing Scalability

## 1. Background Workload Components

HUSP executes several heavy background tasks that run asynchronously alongside interactive search traffic:
1. **Real-time Kafka Event Ingestion** (`SearchIngestionWorker`).
2. **Historical Projection Backfill** (`SearchBackfillOrchestrator`).
3. **Zero-Downtime Index Reindexing** (`SearchIndexMigrationService`).
4. **Disaster Recovery Reconstruction** (`SearchDisasterRecoveryService`).
5. **Periodic Reconciliation & Tombstone Pruning** (`SearchDataDeletionService`).

---

## 2. Resource Protection & Throttling Controls

Background jobs have the potential to exhaust database connections, saturate OpenSearch write queues, and cause latency spikes for interactive recruiters. HUSP applies strict resource boundaries:

### 1. Bounded Batch Sizes:
- Kafka consumer polls max 50 records per batch (`max-poll-records: 50`).
- Relational backfill queries use keyset pagination in chunks of 500–1,000 entities.

### 2. Bulk Indexing Settings During Migrations:
- Physical index provisioning temporarily sets `index.refresh_interval = -1` and `index.number_of_replicas = 0`.
- Once bulk population completes, settings are restored to `refresh_interval = 1s` and `number_of_replicas = 1`.

### 3. Backfill Worker Isolation:
- Background backfill tasks use dedicated thread pools and independent database sessions.
- Ingestion workers do not block the Spring Web MVC Tomcat thread pool.

---

## 3. Worker Scaling Across Multiple Instances

When multiple pods run in parallel:
- **Kafka Consumers**: Automatically scale up to the number of topic partitions (3 pods max for `jobs`/`candidates`).
- **Administrative Migration / DR**: Guarded by in-memory and persisted state machines (`SearchIndexMigrationPlanRepository` and `SearchRecoveryPlanRepository`). Concurrent duplicate runs on the same index family are rejected with `IllegalStateException`.

