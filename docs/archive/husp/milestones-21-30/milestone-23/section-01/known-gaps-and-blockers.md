# Module 23 — Known Gaps and Blockers

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 23 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Known Architectural Boundaries & Non-Blocking Items

1. **`RECRUITMENT_CONTENT` (`content`) Domain:**
   - Reserved in `SearchEntityType` (`priority = 5`) for future phase modules. Requests targeting only `content` return `HTTP 503 SEARCH_EXECUTION_UNAVAILABLE`; multi-domain requests including `content` alongside active domains report `SKIPPED_UNSUPPORTED` in `domainOutcomes` and `PARTIAL_SUCCESS`.
2. **Document Domain in Local JPA Fallback Mode:**
   - `DOCUMENT` (`hirrapp_documents_read`) is fully supported when OpenSearch retrieval (`husp.search.retrieval.opensearch-enabled=true`) is active. In local H2/JPA test fallback mode (`opensearch-enabled=false`), `DOCUMENT` has no local JPA projection table and is recorded as `SKIPPED_UNSUPPORTED` in multi-domain requests.
3. **Query Execution Planning & Cost Optimization:**
   - Adaptive query execution planning, parallel fan-out budgeting, and shard-level cost optimization belong to **Module 24 — Search Query Planning and Execution Optimization** and are intentionally deferred to preserve strict module boundaries.

