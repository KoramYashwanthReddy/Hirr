# Data Ingestion and Index Synchronization Report

## 1. Synchronization Architecture
Data flows asynchronously from the authoritative PostgreSQL database to OpenSearch search indices:
```
[PostgreSQL Authoritative DB]
         │ (WAL / Change Data Capture)
         ▼
[Debezium Connector]
         │ (Topic: hyrrapp.cdc.events)
         ▼
[Kafka Event Cluster]
         │ (Consumer Group: search-ingestion)
         ▼
[SearchIngestionWorker]
  ├── Validates schema version
  ├── Checks tombstone status
  ├── Formats canonical document
  └── Idempotent Bulk Upsert
         │
         ▼
[OpenSearch Derived Indices]
```

## 2. Ingestion Robustness Controls
1. **Idempotence**:
   * OpenSearch document IDs are derived directly from PostgreSQL entity IDs: `{entityType}_{id}`.
   * Duplicate event delivery or replaying historical offsets produces identical document state without document duplication.
2. **Dead-Letter Topic (DLT) Poison-Pill Quarantine**:
   * Corrupted JSON payloads, invalid character encodings, or missing required headers are caught and routed to `hyrrapp.search.cdc.dlt`.
   * Consumer offset advances safely, preventing pipeline halts.
3. **Automated Reconciliation**:
   * `SearchDataValidationOrchestrator` periodically scans batches across PostgreSQL and OpenSearch to detect orphan or missing documents and triggers corrective backfills.
4. **Soft Deletion & Tombstones**:
   * Entities marked deleted or with active privacy erasure requests are suppressed from search results within milliseconds of event receipt.

## 3. Ingestion Verification Verdict
* **Status**: **PASS**
* The ingestion pipeline maintains source-to-index consistency, resilience against poison-pill events, and zero authoritative data loss.

