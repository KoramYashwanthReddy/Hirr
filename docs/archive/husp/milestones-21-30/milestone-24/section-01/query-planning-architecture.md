# Module 24 — Query Planning Architecture

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 24 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-02  

---

## 1. End-to-End Query Planning & Execution Flow

```
POST /api/v1/search (UnifiedSearchController)
  │
  ├──► UnifiedSearchRequestValidator (Modules 18–22)
  │      ├─ Resolves principal & server-side effectiveTenantId
  │      ├─ Normalizes query (Module 19) & interprets synonyms/typos (Module 21)
  │      └─ Validates pagination, sort, filters, and facet keys (Module 22)
  │
  └──► DefaultUnifiedSearchExecutionAdapter (Orchestrator)
         │
         ├──► SearchQueryPlanner / DefaultSearchQueryPlanner (Module 24)
         │      ├─ Re-verifies mandatory role & tenant isolation invariants
         │      ├─ Orders participating domains by canonical priority (JOB -> COMPANY -> CANDIDATE -> DOCUMENT)
         │      ├─ Pre-filters applicableFilters and applicableFacets per domain
         │      ├─ Bounds synonym & typo-recovery clauses to maxExpansionClauses
         │      ├─ Computes QueryComplexityEstimate and enforces complexity/resource limits
         │      └─ Selects QueryExecutionStrategy & builds immutable SearchExecutionPlan
         │
         ├──► Per-Domain Execution Loop (with Total Orchestration Budget Enforcement)
         │      ├─ Resolves read alias once per domain & attaches to DomainExecutionPlan
         │      ├─ OpenSearchMultiFieldRetrievalEngine / OpenSearchMultiFieldQueryBuilder
         │      └─ Records DomainExecutionSummary
         │
         └──► UniversalResultBlender (Module 23)
                └─ Returns UnifiedSearchResponse (with safe SearchQueryPlanDiagnosticsDto)
```

---

## 2. Separation of Responsibilities

- **`DefaultSearchQueryPlanner`** plans, bounds, orders, and scopes domain execution using existing registries (`SearchableFieldCatalog`, `SearchFilterFieldRegistry`, `SearchFacetRegistry`) without duplicating query normalization, interpretation, retrieval, or result blending.

