# Module 16 — Discrepancy Classification

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 16 — Index Reconciliation, Replay, and Recovery  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Discrepancy Taxonomy

HUSP classifies every source-to-index anomaly into a deterministic taxonomy defined in `DiscrepancyType.java`:

| Discrepancy Type | Description | Source State | Index State | Intended Action |
| :--- | :--- | :--- | :--- | :--- |
| **`MISSING_DOCUMENT`** | An authoritative record in PostgreSQL is eligible for search indexing, but no corresponding document exists in OpenSearch. | Eligible (`isEligible() == true`) | Absent (404 Not Found) | `INDEX_MISSING` |
| **`STALE_DOCUMENT`** | The document exists in OpenSearch, but its indexed payload or version is older than the source entity in PostgreSQL. | Updated (version > indexedVersion) | Stale (older version/hash) | `UPDATE_STALE` |
| **`INELIGIBLE_DOCUMENT`** | The document is present in OpenSearch, but the authoritative record in PostgreSQL is now ineligible (e.g. `ARCHIVED`, `DRAFT`, `DELETED`, `PRIVATE`). | Ineligible (`isEligible() == false`) | Present in index | `DELETE_INELIGIBLE` |
| **`ORPHANED_DOCUMENT`** | A document exists in OpenSearch, but no source record exists in PostgreSQL (e.g. hard delete in DB or dangling test data). | Non-existent in DB | Present in index | `DELETE_ORPHAN` |
| **`CONFLICT_STATE`** | Metadata or version conflicts prevent deterministic resolution without operator intervention. | Ambiguous / Invalid | Invalid schema | `SKIP_INELIGIBLE` / Manual Review |

---

## 2. Decision Logic Matrix

For every record scanned from the authoritative PostgreSQL database:

```
               +--------------------------------------+
               | Is PostgreSQL Record Eligible?       |
               +-------------------+------------------+
                                   |
                  +----------------+---------------+
                  |                                |
                YES                               NO
                  |                                |
         +--------+--------+              +--------+--------+
         | Exists in Index?|              | Exists in Index?|
         +---+---------+---+              +---+---------+---+
             |         |                      |         |
            YES        NO                    YES        NO
             |         |                      |         |
      +------+---+     |                      |         |
      | Is Stale?|     v                      v         v
      +---+---+--+  MISSING_DOCUMENT     INELIGIBLE   SKIP_INELIGIBLE
          |   |     (INDEX_MISSING)      DOCUMENT     (No Discrepancy)
         YES  NO                         (DELETE)
          |   |
          |   +---> SKIP_UP_TO_DATE (No Discrepancy)
          v
      STALE_DOCUMENT
      (UPDATE_STALE)
```

---

## 3. Audit Item Structure (`DiscrepancyItem`)

Every detected discrepancy is captured as an immutable audit record:
- **`docId`**: Canonical OpenSearch document identifier (e.g. `job:101`).
- **`entityType`**: Domain entity category (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`).
- **`sourceId`**: Authoritative primary key ID in PostgreSQL.
- **`tenantId`**: Tenant / company identifier for isolation verification.
- **`discrepancyType`**: Classification enum (`MISSING_DOCUMENT`, `INELIGIBLE_DOCUMENT`, etc.).
- **`intendedAction`**: Corrective action planned or taken (`INDEX_MISSING`, `DELETE_INELIGIBLE`).
- **`details`**: Human-readable explanation of why the discrepancy was detected.
- **`repaired`**: Boolean indicating whether repair was executed (`true` in repair mode, `false` in dry-run mode).

