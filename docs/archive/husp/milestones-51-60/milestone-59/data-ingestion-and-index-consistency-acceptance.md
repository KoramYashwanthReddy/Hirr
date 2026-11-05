# Data Ingestion and Index Consistency Acceptance Report

## 1. Ingestion Lifecycle Overview
HUSP relies on an event-driven ingestion pipeline to synchronize PostgreSQL business records into OpenSearch search indices:
```
[PostgreSQL Authoritative Tables]
            │ (Debezium CDC Engine)
            ▼
   [Kafka Event Topics]
            │ (Consumer Group: SearchIngestionWorker)
            ▼
 [Search Ingestion Pipeline]
            │ (Idempotent Bulk Upsert)
            ▼
  [OpenSearch Derived Indices]
```

## 2. Ingestion Defense & Resilience Controls
1. **Idempotent Document Upserts**:
   * Every indexed document uses its canonical PostgreSQL primary key as the OpenSearch document ID (`_id = {entityType}_{id}`).
   * Duplicate CDC events or replays overwrite identical states without duplicate creation or corrupted counts.
2. **Dead-Letter Topic (DLT) Poison-Pill Quarantine**:
   * Deserialization failures, schema mismatches, or malformed JSON payloads are isolated and routed immediately to `hyrrapp.search.cdc.dlt`.
   * Prevents head-of-line blocking in consumer groups.
3. **Automated Reconciliation**:
   * `SearchDataValidationOrchestrator` scans batches across PostgreSQL and OpenSearch to detect orphan documents or missing records.
   * Reconciliation repairs discrepancies idempotently.
4. **Tombstone Lifecycle & Soft-Deletion**:
   * Entities marked deleted or with active tombstones are purged or filtered from search results within the synchronization loop.

## 3. Data Ingestion Acceptance Verdict
* **Gates G-03 & G-04 Status**: **PASS**
* Data ingestion is resilient, idempotent, and maintains source-to-index consistency with verified DLT recovery mechanisms.

