# Module 16 — Checkpointing and Resumability

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 16 — Index Reconciliation, Replay, and Recovery  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Durable Checkpoint Storage

Reconciliation runs persist their state in the PostgreSQL table `search_reconciliation_checkpoints`:

```sql
CREATE TABLE IF NOT EXISTS search_reconciliation_checkpoints (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(100) NOT NULL,
    domain VARCHAR(50) NOT NULL,
    last_processed_id BIGINT NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_STARTED',
    dry_run BOOLEAN NOT NULL DEFAULT true,
    scanned_count BIGINT NOT NULL DEFAULT 0,
    missing_count BIGINT NOT NULL DEFAULT 0,
    stale_count BIGINT NOT NULL DEFAULT 0,
    orphaned_count BIGINT NOT NULL DEFAULT 0,
    ineligible_count BIGINT NOT NULL DEFAULT 0,
    repaired_count BIGINT NOT NULL DEFAULT 0,
    skipped_count BIGINT NOT NULL DEFAULT 0,
    failed_count BIGINT NOT NULL DEFAULT 0,
    error_message TEXT,
    started_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_search_reconciliation_run_domain UNIQUE (run_id, domain)
);
```

---

## 2. Keyset Pagination and Resumability

1. **Deterministic Cursor (`last_processed_id`):**
   - Keyset pagination selects rows where `id > :lastProcessedId ORDER BY id ASC LIMIT :batchSize`.
   - After each batch is evaluated and repaired, `last_processed_id` and cumulative discrepancy counters are flushed to PostgreSQL in an isolated transaction (`@Transactional(propagation = Propagation.REQUIRES_NEW)`).
   
2. **Crash Recovery & Resumption:**
   - If a pod crashes or is terminated midway through reconciling a million-row table, restarting the run with the same `runId` picks up exactly where the last committed batch left off.
   - It does not rescan or duplicate work from previously completed batches.

3. **Status Transitions:**
   - `NOT_STARTED` -> `RUNNING` -> `COMPLETED` / `COMPLETED_WITH_ERRORS` / `FAILED`.

