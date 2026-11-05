# Module 51 — Historical Data Backfill Design (Scope C)

## 1. Overview and Architecture

Historical backfill populates the newly provisioned replacement physical index (`v2`) from the authoritative PostgreSQL database without degrading live transactional workloads or saturating cluster resources.

---

## 2. Keyset Pagination & Bounded Batching

Backfill leverages the established `SearchBackfillOrchestrator` and `HistoricalDataExtractor` components:
- **Keyset Cursor Traversal**: Instead of offset-based pagination (`OFFSET N`), the backfill queries by primary key cursor:
  ```sql
  SELECT * FROM jobs WHERE id > :lastProcessedId ORDER BY id ASC LIMIT :batchSize;
  ```
  This eliminates `OFFSET` degradation on million-row tables.
- **Batch Size Controls**:
  - Default batch size: `100` records per bulk operation.
  - Configurable between `50` and `1,000` via `BackfillBatchRequest.batchSize`.
  - Max record caps (`maxRecords`) allow canary testing and small-batch verification.

---

## 3. Direct Target Index Routing

In standard operation, backfill writes to the family's canonical write alias (`family.getWriteAlias()`). During index migration:
- `BackfillBatchRequest.targetIndex` is explicitly populated with the replacement physical index name (e.g. `hirrapp_jobs_v2`).
- `HistoricalBatchIndexer.indexBatch(family, targetIndex, envelopes, dryRun)` directs OpenSearch bulk requests directly to the unaliased target index:
  ```java
  bulkBuilder.operations(op -> op
      .index(idx -> idx
          .index(targetIndex)
          .id(doc.getId())
          .document(doc)
      )
  );
  ```
- Active production reads and writes continue pointing to `hirrapp_jobs_v1` untouched.

---

## 4. Checkpointing and Restartability

The backfill records progress at the end of each batch into `BackfillCheckpointRepository`:
- Records `runId`, `domain`, `lastProcessedId`, `discoveredCount`, `eligibleCount`, `indexedCount`, `skippedCount`, and `failedCount`.
- If a migration is interrupted (network timeout, deployment restart), `resumeBackfill(runId)` automatically resumes from the highest `lastProcessedId` without reprocessing previously indexed batches.

