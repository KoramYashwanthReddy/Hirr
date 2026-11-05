# Module 17 — Validation Execution and Reporting

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 17 — Search Data Validation and Source-to-Index Consistency  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Execution Controls & Keyset Pagination

Validation runs are initiated via `ValidationBatchRequest`:
- **`runId`:** Deterministic or generated run identifier.
- **`domain`:** Target `IndexFamily` (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`), or `null` for all domains.
- **`tenantId`:** Optional company/tenant filter.
- **`batchSize`:** Bounded pagination size (default: 100, clamped 1–1000).
- **`maxRecords`:** Bounded scan limit to prevent runaway memory usage on high-volume indices.
- **`dryRun`:** Read-only execution safety invariant.

Progress is durably saved in PostgreSQL table `search_validation_checkpoints` using keyset pagination (`last_processed_id`).

---

## 2. Structured Report Breakdown

`ValidationExecutionReport` aggregates findings and provides clear classification:

- **`VALID`:** Record or domain passed all executed checks successfully.
- **`INVALID`:** Concrete discrepancy, privacy violation, or schema defect established.
- **`UNRESOLVED`:** Evidence was insufficient (e.g. cluster offline in simulation mode).
- **`SKIPPED`:** Record was outside requested tenant scope or excluded by rule.
- **`ERROR`:** Execution failed due to unexpected infrastructure exception.

### Telemetry Integration
`ValidationMetrics` registers Micrometer counters and timers:
- `husp.search.validation.runs.started`
- `husp.search.validation.runs.completed`
- `husp.search.validation.records.evaluated`
- `husp.search.validation.findings` (tagged by `domain`, `severity`, `category`)
- `husp.search.validation.duration`

