# Module 16 — Reconciliation Architecture

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 16 — Index Reconciliation, Replay, and Recovery  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. High-Level Architecture Overview

HUSP follows an asynchronous, event-driven search indexing architecture. PostgreSQL serves as the authoritative transactional system of record, while OpenSearch serves as a derived, secondary read store optimized for fuzzy, full-text, and faceted retrieval.

Because event-driven pipelines can experience transient failures, partition rebalances, out-of-order deliveries, or poison pills, source-to-index drift can emerge. Module 16 implements **Search Reconciliation, Replay, and Recovery** to provide:
1. **Discrepancy Detection:** Non-intrusive comparison of authoritative PostgreSQL state against OpenSearch indices.
2. **Deterministic Classification:** Mapping differences into standardized discrepancy types (`MISSING_DOCUMENT`, `STALE_DOCUMENT`, `INELIGIBLE_DOCUMENT`, `ORPHANED_DOCUMENT`).
3. **Dry-Run Auditing:** Full discrepancy discovery without destructive or mutating side effects.
4. **Idempotent Repair:** Precise reconciliation actions (`INDEX_MISSING`, `UPDATE_STALE`, `DELETE_INELIGIBLE`) that converge OpenSearch to PostgreSQL without risking data corruption.
5. **Event Replay:** Targeted re-ingestion of unindexed or failed events from the `search_inbox_events` ledger.

```mermaid
flowchart TD
    subgraph Authoritative["PostgreSQL (Source of Truth)"]
        PG_DB[(Transactional Tables: jobs, candidates, companies, docs)]
        INBOX[(search_inbox_events)]
        CHECKPOINTS[(search_reconciliation_checkpoints)]
    end

    subgraph Reconciliation["HUSP Module 16 Engine"]
        ORCH[SearchReconciliationOrchestrator]
        EXTR[HistoricalDataExtractor Keyset Paginated]
        DISC[Discrepancy Inspector & Classifier]
        REPLAY[SearchEventReplayService]
        METRICS[ReconciliationMetrics]
    end

    subgraph OpenSearch["OpenSearch Cluster"]
        ALIASES[Write Aliases: jobs-write, candidates-write, etc.]
        DOCS[Search Documents: job:101, candidate:502, etc.]
    end

    PG_DB -->|Extract Bounded Batches| EXTR
    EXTR --> ORCH
    ORCH --> DISC
    ALIASES -.->|Get Document by ID| DISC
    DISC -->|Dry Run: Audit Only| CHECKPOINTS
    DISC -->|Repair Mode: Index / Delete| ALIASES
    REPLAY -->|Fetch Failed Events| INBOX
    REPLAY -->|Dispatch to Worker| ORCH
    ORCH --> METRICS
```

---

## 2. Core Components

1. **`SearchReconciliationOrchestrator`:**
   - Coordinates domain-specific batch processing.
   - Manages keyset pagination cursors (`lastProcessedId`) and persistence of checkpoints.
   - Evaluates eligibility and compares indexed documents against PostgreSQL source data.
   - Executes safe dry-run audits or bounded repairs.

2. **`HistoricalDataExtractor` (Reused from Module 12):**
   - Provides keyset-paginated extraction (`extractBatch(Long lastId, int batchSize)`).
   - Resolves entity identifiers (`extractId`).
   - Applies business eligibility logic (`isEligible`).
   - Constructs canonical search document envelopes (`mapToDocument`).

3. **`SearchEventReplayService`:**
   - Targets unindexed, stranded, or failed messages recorded in the inbox ledger.
   - Wraps raw events into synthetic Kafka `ConsumerRecord` instances.
   - Dispatches through `SearchIngestionWorker.processEvent(...)` ensuring identical validation and idempotency handling.

4. **`ReconciliationCheckpoint` & `ReconciliationCheckpointRepository`:**
   - Durably saves the progress, scan counts, discrepancy counts, repaired counts, and state of each reconciliation run in PostgreSQL.

5. **`ReconciliationMetrics`:**
   - Collects telemetry via Micrometer/Prometheus for run durations, discrepancies detected, and repairs executed.

