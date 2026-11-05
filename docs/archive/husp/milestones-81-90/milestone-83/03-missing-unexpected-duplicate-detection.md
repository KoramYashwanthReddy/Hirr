# HUSP Module 83: Search Index Freshness and Data Quality Monitoring

## Document 03 — Missing, Unexpected, and Duplicate Document Detection

---

### 1. Inconsistency Taxonomy

Module 83 categorizes structural discrepancies between authoritative business records and search indices into discrete, deterministic types:

```mermaid
classDiagram
    class InconsistencyType {
        <<enumeration>>
        STALE_DOCUMENT
        MISSING_DOCUMENT
        UNEXPECTED_DOCUMENT
        DUPLICATE_DOCUMENT
        FIELD_MISMATCH
    }

    class DetectionRule {
        +evaluate(sourceRecord, indexDoc)
        +determineSeverity()
        +suggestRepairWorkflow()
    }

    DetectionRule --> InconsistencyType
```

#### Taxonomy Breakdown:

1. **MISSING_DOCUMENT**:
   * *Condition*: Entity is active, committed, and flagged `searchable = true` in PostgreSQL, but does NOT exist in OpenSearch.
   * *Root Causes*: Dropped change data capture (CDC) message, consumer crash before commit, ingestion filter misconfiguration, or unindexed new entity.
   * *Impact*: Candidate or Job posting is completely invisible to recruiters searching the platform.
   * *Severity*: **HIGH / CRITICAL**.

2. **UNEXPECTED_DOCUMENT (Orphan)**:
   * *Condition*: Document exists in OpenSearch, but corresponding primary key in PostgreSQL is soft-deleted (`deleted_at IS NOT NULL`), status is inactive (`ARCHIVED` / `CLOSED`), or record does not exist at all.
   * *Root Causes*: Deletion propagation event failed, Kafka consumer dropped tombstone record, or race condition between delete and update events.
   * *Impact*: Ghost profiles or expired requisitions appear in search results; clicking causes 404 or authorization failures.
   * *Severity*: **HIGH**.

3. **DUPLICATE_DOCUMENT**:
   * *Condition*: Multiple distinct document IDs in OpenSearch correspond to the same canonical business primary key.
   * *Root Causes*: Routing key modification, shard migration without old document purge, or index aliasing pointing to multiple physical indices simultaneously.
   * *Impact*: Recruiter sees the same candidate twice with identical or slightly divergent scores; skews NDCG and search metrics.
   * *Severity*: **MEDIUM / HIGH**.

4. **STALE_DOCUMENT**:
   * *Condition*: Document exists in both stores, but `source.updated_at > index.indexed_at` or `source.version > index.version`.
   * *Root Causes*: Synchronization backlog, downstream consumer queue latency, or out-of-order message processing.
   * *Impact*: Search queries match outdated qualifications, previous locations, or obsolete compensation bands.
   * *Severity*: **MEDIUM**.

---

### 2. High-Watermark Detection Algorithm

```mermaid
flowchart TD
    Start([Run Incremental Parity Scan]) --> QueryPG[Fetch PostgreSQL Records where updated_at > HighWatermark]
    QueryPG --> BatchLoop{More Batches?}
    BatchLoop -- Yes --> BatchFetchOS[Fetch Batch from OpenSearch using MGET or Terms Query]
    BatchFetchOS --> Compare[For each entity: Compare Existence, Version, and Timestamp]
    Compare --> FlagMissing{Missing in OpenSearch?}
    FlagMissing -- Yes --> RecordMissing[Emit Finding: MISSING_DOCUMENT]
    FlagMissing -- No --> FlagStale{source.version > index.version?}
    FlagStale -- Yes --> RecordStale[Emit Finding: STALE_DOCUMENT]
    FlagStale -- No --> CheckFields[Perform Deep Field Comparison]
    CheckFields --> Advance[Advance HighWatermark]
    RecordMissing --> Advance
    RecordStale --> Advance
    Advance --> BatchLoop
    BatchLoop -- No --> Complete([Complete Scan])
```

---

### 3. Orphan & Duplicate Detection via Projection Sweeper

Detecting unexpected/orphan and duplicate documents requires scanning the OpenSearch index:
1. **Scroll / Search After**: Stream indexed documents in chunks of 1,000 ordered by `_id`.
2. **PostgreSQL Bulk Verification**: Query `SELECT id, status, deleted_at FROM entities WHERE id IN (:ids)`.
3. **Orphan Identification**: If entity `status = 'DELETED'` or row absent, emit `UNEXPECTED_DOCUMENT`.
4. **Duplicate Key Grouping**: Maintain an in-flight bloom filter and hash accumulator to detect duplicate primary keys across indices.

