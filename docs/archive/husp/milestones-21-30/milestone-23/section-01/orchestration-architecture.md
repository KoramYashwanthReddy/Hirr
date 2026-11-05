# Module 23 — Universal Search Orchestration Architecture

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 23 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Orchestration Flow

```
POST /api/v1/search (UnifiedSearchController)
  │
  ├──► UnifiedSearchRequestValidator
  │      ├─ Resolves participating SearchEntityType domains
  │      ├─ Enforces role-based domain eligibility & tenant isolation (HTTP 403 on violation)
  │      ├─ Normalizes query (Module 19), interprets synonyms/typos (Module 21)
  │      └─ Validates pagination, sort, filters, and facet keys (Module 22)
  │
  └──► DefaultUnifiedSearchExecutionAdapter (Universal Orchestrator)
         ├─ Iterates participating domains with per-domain timing & failure isolation
         ├─ Resolves read alias via SearchIndexAliasResolver (when OpenSearch active)
         ├─ Executes domain retrieval (OpenSearchMultiFieldRetrievalEngine or Local Projection)
         ├─ Records DomainExecutionSummary (SUCCESS, SUCCESS_EMPTY, FAILED, TIMED_OUT, SKIPPED_UNSUPPORTED)
         ├─ Normalizes domain hits into UniversalSearchHitDto via UniversalResultBlender
         ├─ Deduplicates strictly on canonicalId (entityType:entityId)
         ├─ Blends deterministically across domains (rank-priority interleaving or shared field sort)
         └─ Returns UnifiedSearchResponse (SUCCESS or PARTIAL_SUCCESS, or HTTP 503 if all domains failed)
```

---

## 2. Architectural Invariants

1. **PostgreSQL Authority Preserved:** Universal search orchestration is strictly read-only against OpenSearch read aliases or local read projections.
2. **Deterministic Execution-Order Independence:** Blending order depends strictly on `(domainRank, domainPriority, canonicalId)` or shared sort field values — never on the order in which domains are requested or completed.
3. **Strict Failure Classification:** Security (`AccessDeniedException`) and request validation (`SearchRequestValidationException`) exceptions are never masked as partial results.

