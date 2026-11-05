# Module 16 — Dry-Run and Repair Policy

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 16 — Index Reconciliation, Replay, and Recovery  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Safety Principles & Dry-Run Default

To eliminate the danger of accidental data corruption or unexpected cluster load:

1. **`dryRun` Defaults to `true`:**
   - Any reconciliation execution that does not explicitly specify `dryRun = false` will run in read-only audit mode.
   - In dry-run mode, OpenSearch is queried for comparison, discrepancies are logged and persisted in checkpoints, but **zero index write or delete operations are dispatched**.

2. **Source-of-Truth Non-Interference:**
   - Reconciliation **never modifies PostgreSQL business tables**.
   - PostgreSQL is strictly read to determine authoritative state.
   - The only tables written to are `search_reconciliation_checkpoints` (for operational tracking) and OpenSearch index aliases.

3. **Rate Limiting and Bounded Execution:**
   - Reconciliation runs in configurable batch sizes (default: 100, max: 1000).
   - Execution can be bounded using `maxRecords` to prevent runaway memory consumption or CPU throttling on high-volume indices.

---

## 2. Repair Actions & Invariants

When `dryRun = false` and `autoRepair = true`, `SearchReconciliationOrchestrator` applies the following repair policies:

| Action | Target Engine | Triggering Condition | Repair Mechanism |
| :--- | :--- | :--- | :--- |
| **`INDEX_MISSING`** | OpenSearch | Eligible PostgreSQL record has no document in OpenSearch | Maps entity using `HistoricalDataExtractor.mapToDocument` and executes idempotent `client.index(...)`. |
| **`UPDATE_STALE`** | OpenSearch | Indexed document version or content hash lags PostgreSQL | Re-indexes latest mapped document payload using `client.index(...)`. |
| **`DELETE_INELIGIBLE`** | OpenSearch | Record exists in OpenSearch but PostgreSQL entity status is `ARCHIVED`, `DRAFT`, or `DELETED` | Dispatches `client.delete(docId)` to remove the obsolete document from the search index. |
| **`DELETE_ORPHAN`** | OpenSearch | Document exists in index but primary key no longer exists in PostgreSQL | Dispatches `client.delete(docId)`. |

---

## 3. Optimistic Version Guarding

During repair indexing, to prevent clobbering concurrent real-time ingestion updates:
- OpenSearch updates use document versioning or compare timestamps.
- If a newer version of the document was already indexed by live Kafka workers during the reconciliation batch processing, the worker update takes precedence.

