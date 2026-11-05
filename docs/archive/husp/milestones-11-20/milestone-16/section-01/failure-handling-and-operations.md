# Module 16 — Failure Handling and Operations

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 16 — Index Reconciliation, Replay, and Recovery  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Failure Domains & Handling Strategy

| Failure Scenario | Impact | Orchestrator Response |
| :--- | :--- | :--- |
| **OpenSearch Cluster Down / Unreachable** | Cannot query or write search documents | Catches transport exception, records error in report, marks run `COMPLETED_WITH_ERRORS` or `FAILED`, flushes checkpoint with `errorMessage`. |
| **PostgreSQL Connection Lost** | Cannot read batch or persist checkpoint | Transaction aborts cleanly. On resumption, orchestrator restarts from last successfully persisted checkpoint cursor. |
| **Malformed Document in DB** | `mapToDocument` fails | Increments `failed` counter, logs warning with `recordId`, continues processing remaining batch items. |
| **Concurrent Pod Collision** | Multiple pods attempt same runId | Unique constraint on `(run_id, domain)` rejects second runner. |

---

## 2. Metrics & Observability

`ReconciliationMetrics` registers Prometheus / Micrometer counters and timers:
- `husp.search.reconciliation.runs.started` (tags: `domain`, `dryRun`)
- `husp.search.reconciliation.runs.completed` (tags: `domain`, `status`)
- `husp.search.reconciliation.discrepancies` (tags: `domain`, `type`)
- `husp.search.reconciliation.repairs` (tags: `domain`, `action`)
- `husp.search.reconciliation.duration` (tags: `domain`)

