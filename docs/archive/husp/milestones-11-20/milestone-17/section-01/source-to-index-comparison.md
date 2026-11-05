# Module 17 — Source-to-Index Consistency

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 17 — Search Data Validation and Source-to-Index Consistency  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Comparison Workflow

Source-to-index consistency verification determines whether derived OpenSearch documents accurately reflect the authoritative PostgreSQL database:

```mermaid
sequenceDiagram
    participant Orch as SearchDataValidationOrchestrator
    participant Extr as HistoricalDataExtractor
    participant PG as PostgreSQL (Authoritative Source)
    participant OS as OpenSearch (Derived Index)
    participant Rep as ValidationExecutionReport

    Orch->>Extr: extractBatch(lastId, batchSize)
    Extr->>PG: SELECT * WHERE id > lastId ORDER BY id ASC LIMIT batchSize
    PG-->>Extr: Return Authoritative Rows
    Extr-->>Orch: Return Entity Batch
    
    loop For each Record
        Orch->>Extr: isEligible(record)
        Orch->>Extr: mapToDocument(record)
        Orch->>OS: GET /index/_doc/entity:id
        alt Document Found in OpenSearch
            alt Source Record is INELIGIBLE
                Orch->>Rep: Record Finding: RULE_ELIGIBILITY_INELIGIBLE_DOCUMENT_INDEXED (HIGH)
            else Source Record is ELIGIBLE
                Orch->>Orch: Compare Canonical Fields (title, companyId, version)
                opt Field Mismatch
                    Orch->>Rep: Record Finding: RULE_CONSISTENCY_FIELD_MISMATCH (HIGH)
                end
            end
        else Document Absent (404 Not Found)
            alt Source Record is ELIGIBLE
                Orch->>Rep: Record Finding: RULE_CONSISTENCY_MISSING_DOCUMENT (HIGH)
            else Source Record is INELIGIBLE
                Note over Orch: Record is correctly absent (VALID)
            end
        end
    end
```

---

## 2. Compared Fields and Normalization

- **Document ID:** Canonical format `SearchDocumentId.of(entityType, sourceId)` is compared against index `_id`.
- **Searchable Title:** Authoritative `title` is trimmed and compared case-insensitively with indexed `title`.
- **Tenant Scope (`companyId`):** Verified to match authoritative source for tenant-scoped entities.
- **Version Tracking:** Where available, compares `version` attribute to detect stale writes.

