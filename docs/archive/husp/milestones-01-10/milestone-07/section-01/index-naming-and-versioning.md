# MODULE 07: INDEX NAMING AND VERSIONING

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 07 — People and Candidate Search Index  
**Date**: November 2026  

---

## 1. Index Naming Governance

HUSP establishes immutable physical index naming coupled with stable logical aliases:

* **Physical Index Name**: `hirrapp_candidates_v1`
* **Read Alias**: `hirrapp_candidates_read`
* **Write Alias**: `hirrapp_candidates_write`

---

## 2. Alias Routing and Rotation Strategy

1. **Decoupled Client Code**: Search APIs and indexing workers never reference the physical index name `hirrapp_candidates_v1` directly.
   - Search read queries target `hirrapp_candidates_read`.
   - Ingestion document writes target `hirrapp_candidates_write`.
2. **Zero-Downtime Re-indexing**:
   - When a major schema evolution or re-indexing is required (e.g. `hirrapp_candidates_v2`), the new physical index is created and populated in the background.
   - Once backfill and validation pass, the aliases are atomically switched using the OpenSearch `_aliases` API:
     ```json
     {
       "actions": [
         { "remove": { "index": "hirrapp_candidates_v1", "alias": "hirrapp_candidates_read" } },
         { "add":    { "index": "hirrapp_candidates_v2", "alias": "hirrapp_candidates_read" } },
         { "remove": { "index": "hirrapp_candidates_v1", "alias": "hirrapp_candidates_write" } },
         { "add":    { "index": "hirrapp_candidates_v2", "alias": "hirrapp_candidates_write" } }
       ]
     }
     ```
   - Zero application restarts or query downtime are incurred.

---

## 3. Schema Versioning Protocol

* **Current Baseline Version**: `1`
* **Additive Changes**: Adding new optional attribute fields to the mapping and `SearchDocumentEnvelope` without modifying existing field types maintains `schemaVersion = 1`.
* **Incompatible Changes**: Any modification to existing analyzers, normalizers, tokenizers, or field types requires incrementing the physical index version (`v2`) and initiating an alias cutover workflow.

