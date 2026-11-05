# HUSP Module 83: Search Index Freshness and Data Quality Monitoring

## Document 02 — Source-to-Index Consistency Verification & Mathematical Parity Models

---

### 1. Parity Mathematical Model

To evaluate search index health rigorously across hundreds of thousands of candidate profiles and job requisitions, Module 83 calculates the **Index Parity Rate** $\mathcal{P}$:

$$\mathcal{P} = 1.0 - \frac{\sum (N_{\text{stale}} + N_{\text{missing}} + N_{\text{unexpected}} + N_{\text{duplicate}} + N_{\text{mismatch}})}{\max(N_{\text{source}}, N_{\text{index}})}$$

Where:
* $N_{\text{source}}$: Total authoritative active records in PostgreSQL.
* $N_{\text{index}}$: Total indexed documents in OpenSearch.
* $N_{\text{stale}}$: Documents where indexed version or timestamp lags behind source.
* $N_{\text{missing}}$: Active source records completely missing from OpenSearch.
* $N_{\text{unexpected}}$: OpenSearch documents corresponding to soft-deleted or non-existent source records (orphans).
* $N_{\text{duplicate}}$: Multiple OpenSearch documents referring to the same source primary key.
* $N_{\text{mismatch}}$: Documents present in both stores with divergent critical field values.

---

### 2. Operational Health State Classification

| Health Status | Parity Threshold | P95 Sync Latency | System Action |
| :--- | :--- | :--- | :--- |
| **HEALTHY** | $\mathcal{P} \ge 99.5\%$ | $\le 500\text{ ms}$ | Normal operation; continuous incremental verification. |
| **WARNING** | $98.0\% \le \mathcal{P} < 99.5\%$ | $500\text{ ms} < t \le 2000\text{ ms}$ | Alert generated in Governance dashboard; background reconciliation worker scaled. |
| **DEGRADED** | $95.0\% \le \mathcal{P} < 98.0\%$ | $2000\text{ ms} < t \le 10000\text{ ms}$ | High-priority alerting; automatic rate limiting on bulk non-critical search tasks. |
| **CRITICAL** | $\mathcal{P} < 95.0\%$ | $> 10000\text{ ms}$ or DLQ spikes | Page on-call engineers; cluster re-sync initiated under administrator supervision. |

---

### 3. Comparison Lifecycle: Single Document Verification

When investigating specific candidate discrepancies or user feedback (e.g., "candidate updated title 10 minutes ago but doesn't show up when searching"), the system executes a real-time **Spot Comparison**:

```mermaid
sequenceDiagram
    autonumber
    actor Admin as Recruiter / SuperAdmin
    participant API as SearchIndexFreshnessController
    participant Engine as SearchIndexFreshnessEngine
    participant PG as PostgreSQL (Authoritative)
    participant OS as OpenSearch (Index)

    Admin->>API: GET /api/v1/search/governance/freshness/compare/{category}/{docId}
    API->>Engine: compareDocument(category, docId)
    Engine->>PG: SELECT updated_at, version, payload FROM entities WHERE id = docId
    PG-->>Engine: SourceRecord (t_source, v_source, fields)
    Engine->>OS: GET /people_v1/_doc/docId
    OS-->>Engine: IndexDocument (t_indexed, v_indexed, fields)
    
    Engine->>Engine: Compute Synchronization Delay: t_indexed - t_source
    Engine->>Engine: Compare Versions: v_source vs v_indexed
    Engine->>Engine: Perform Field-Level Discrepancy Diff
    Engine-->>API: SourceToIndexComparisonDto (parityStatus, syncDelayMs, diffs)
    API-->>Admin: 200 OK JSON
```

### 4. Synchronization Delay Calculation

$$\Delta t_{\text{sync}} = t_{\text{indexed}} - t_{\text{sourceUpdatedAt}}$$

* **Negative Delay** ($t_{\text{sourceUpdatedAt}} > t_{\text{indexed}}$): Stale projection. The source was updated after the index document was created/updated.
* **Positive Delay**: Normal forward progression. Indicates the latency elapsed between source commit and OpenSearch indexing acknowledgment.

