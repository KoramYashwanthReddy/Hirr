# HUSP Module 83: Search Index Freshness and Data Quality Monitoring

## Document 07 — Controlled Reconciliation Workflows & Repair Operations

---

### 1. Controlled Reconciliation Taxonomy

Reconciliation in Module 83 is strictly auditable, idempotent, and non-destructive to PostgreSQL. The following standard repair actions are supported:

| Repair Action | Target Entity | Mechanism | Invariant Guaranteed |
| :--- | :--- | :--- | :--- |
| `REINDEX_DOCUMENT` | Single Entity | Fetches latest canonical row from PostgreSQL, builds projection, and writes to OpenSearch with external versioning. | Restores parity for missing, stale, or field-mismatched documents. |
| `REMOVE_OBSOLETE_DOCUMENT` | Single Orphan | Issues OpenSearch deletion for the specific document ID with tombstone check. | Purges unexpected or duplicate ghost entries from search results. |
| `REPROCESS_FAILED_EVENT` | DLQ Entry | Re-submits dead-letter queue payload to ingestion consumer after transient error resolution. | Clears accumulated sync failures and updates document state. |
| `REBUILD_CATEGORY_INDEX` | Entire Index Family | Executes zero-downtime blue/green index rebuild using read/write aliases. | Recovers from deep corruption or major schema mapping migrations. |

---

### 2. Reconciliation Execution Flow

```mermaid
sequenceDiagram
    autonumber
    actor Admin as SuperAdmin / Governance Operator
    participant Controller as SearchIndexFreshnessController
    participant Service as SearchIndexFreshnessService
    participant Engine as SearchIndexFreshnessEngine
    participant PG as PostgreSQL (Source of Truth)
    participant OS as OpenSearch Cluster
    participant Audit as Governance Audit Trail

    Admin->>Controller: POST /api/v1/search/governance/freshness/reconcile
    Controller->>Service: executeReconciliation(ReconciliationActionDto)
    Service->>Audit: Record intent with actor, documentId, reason, timestamp
    Service->>Engine: executeReconciliation(category, documentId, repairType)

    alt Repair Type: REINDEX_DOCUMENT
        Engine->>PG: SELECT * FROM entity WHERE id = :documentId
        PG-->>Engine: Canonical Entity Record
        Engine->>OS: PUT /{category}_v1/_doc/{documentId}?version_type=external_gte
        OS-->>Engine: Indexing Success Acknowledgment
    else Repair Type: REMOVE_OBSOLETE_DOCUMENT
        Engine->>OS: DELETE /{category}_v1/_doc/{documentId}
        OS-->>Engine: Deletion Success Acknowledgment
    end

    Engine-->>Service: ReconciliationResultDto (SUCCESS, durationMs, timestamp)
    Service->>Audit: Update audit record status: COMPLETED
    Service-->>Controller: ApiResponse.success(result)
    Controller-->>Admin: 200 OK JSON
```

---

### 3. Safety Guardrails & Access Control

1. **Role-Based Authorization**:
   * Standard recruiters have read-only access to spot comparisons (`compareDocument`).
   * Reconciliation execution (`/reconcile`) requires `SUPER_ADMIN` or `ADMIN` roles.
2. **Audit Mandatory Reason**:
   * Every reconciliation action requires an explicit human-readable `reason` string logged to the platform governance audit trail.
3. **No PostgreSQL Modification**:
   * The reconciliation engine holds no write permissions or update queries against authoritative business tables (`UserProfile`, `JobPosting`, `Company`, `Skill`). PostgreSQL is strictly read.
4. **Rate Limiting & Throttling**:
   * Reindex workflows enforce concurrency limits (max 5 parallel reindex threads per tenant) to prevent resource starvation on live search query threads.

