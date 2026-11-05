# Module 17 — OpenSearch Mapping Validation

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 17 — Search Data Validation and Source-to-Index Consistency  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Mapping Validation Architecture

The OpenSearch mapping validator is implemented in `OpenSearchMappingValidator.java`. It cross-references index definitions against `CanonicalIndexRegistry` and cluster state:

1. **Registry Verification:**
   - Verifies that target write aliases (`hirrapp_jobs_write`, `hirrapp_candidates_write`, `hirrapp_companies_write`, `hirrapp_documents_write`) and read aliases are registered.
   - Verifies schema version matches canonical expectations.

2. **Cluster Mapping Inspection:**
   - Inspects cluster state via `client.indices().getAlias(...)` and `client.indices().getMapping(...)`.
   - Confirms that the write alias points to an active physical index.
   - Validates that mapping properties are populated and not empty.

3. **Safe Discrepancy Reporting:**
   - Module 17 **never alters, mutates, or recreates** mappings automatically upon finding a discrepancy.
   - It captures mapping issues as `ValidationFinding` records with actionable diagnostic advice. Broad migrations and zero-downtime reindexing are reserved for Module 51.

---

## 2. Diagnostic Codes

| Rule Identifier | Failure Condition | Severity | Category |
| :--- | :--- | :--- | :--- |
| **`RULE_MAPPING_INVALID_SCHEMA_VERSION`** | Registered schema version is `< 1` | `MEDIUM` | `MAPPING` |
| **`RULE_MAPPING_MISSING_ALIAS`** | Canonical write alias does not exist in cluster | `HIGH` | `MAPPING` |
| **`RULE_MAPPING_EMPTY_MAPPING`** | Target index mapping definition is empty | `HIGH` | `MAPPING` |
| **`RULE_MAPPING_CLUSTER_INSPECTION_FAILED`** | Cluster unreachable or query rejected | `LOW` | `MAPPING` |

