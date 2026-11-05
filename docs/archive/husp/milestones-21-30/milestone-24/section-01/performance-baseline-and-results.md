# Module 24 — Performance Baseline and Results

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 24 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-02  

---

## 1. Algorithmic & Structural Efficiency Improvements (Verified in Unit & Component Tests)

| Metric / Operation | Before Module 24 | After Module 24 | Verification Evidence |
|---|---|---|---|
| **Read-Alias Resolutions per Domain Query** | `2` calls (`DefaultUnifiedSearchExecutionAdapter` + `OpenSearchMultiFieldQueryBuilder`) | `1` call (resolved once and reused from `DomainExecutionPlan.resolvedReadAlias`) | `SearchQueryPlannerTest.testQueryBuilderReusesPreResolvedAliasAndPreComputedFieldCatalog` |
| **Field Catalog Stream & Boosted String Allocations per Query** | Re-streamed & allocated on every domain query | `0` per-query stream allocations (pre-computed in immutable `EnumMap` at startup) | `SearchableFieldCatalog.getBoostedAnalyzedFieldExpressions(...)` |
| **Unsupported Facet Aggregations Planned in Multi-Domain Queries** | Evaluated at query build time per domain | Pre-pruned during planning (`applicableFacets`) | `SearchQueryPlanningApiIntegrationTest.testMultiDomainBoundedExpansionAndDomainScopedFacetPlanning` |
| **Synonym & Typo Expansion Clauses per Domain** | Uncapped across combined synonym + typo lists | Bounded by `maxExpansionClauses` (`default = 6`) | `SearchQueryPlannerTest.testExpansionClausesAreBoundedByPlannerConfiguration` |

---

## 2. Live OpenSearch Cluster Benchmark Status

- **Deterministic Component & MockMvc Verification:** **PASS** (`309` automated tests in `hyrrapp-search-service`).
- **Live Multi-Node OpenSearch Cluster Load/Latency Benchmarking:** **UNVERIFIED / DEFERRED** — No live multi-node OpenSearch cluster is running in the local CI/test environment (`hyrrapp.search.opensearch.enabled=false` in test profile). Broad capacity and p95 latency benchmarking against a live OpenSearch cluster is scheduled for **Module 46 — Performance, Load, and Capacity Testing**.

