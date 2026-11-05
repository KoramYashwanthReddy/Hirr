# Module 24 — Pagination and Facet Cost Controls

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 24 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-02  

---

## 1. Pagination Cost Controls

1. **Bounded Page Size & Deep-Pagination Safeguards:**
   - `MAX_PAGE_SIZE = 50` and `MAX_RESULT_WINDOW = 10,000` (`(page + 1) * size <= 10,000`) are enforced both in `UnifiedSearchRequestValidator` and `DefaultSearchQueryPlanner`.
   - Deep offsets (`(page + 1) * size > 1000`) incur a complexity penalty (`min(15, paginationWindowDepth / 500)`) in `QueryComplexityEstimate` so deep pagination combined with high domain/facet/expansion fan-out cannot exceed the complexity budget.
2. **Bounded Candidate Retrieval Window (`maxCandidateWindowPerDomain`):**
   - Each `DomainExecutionPlan` bounds candidate retrieval (`requestedSize` in OpenSearch mode; `maxCandidateWindowPerDomain = 1000` in local projection mode).

---

## 2. Facet & Aggregation Cost Controls

1. **Zero Unrequested Aggregations:**
   - When `facets` is empty or omitted, `plannedFacetAggregations == 0` and no OpenSearch `aggregations` block is constructed.
2. **Domain-Scoped Facet Pruning:**
   - In multi-domain searches (e.g., `entityTypes: ["company", "job"]`, `facets: ["workMode"]`), `DefaultSearchQueryPlanner` assigns `workMode` only to `JOB` (`applicableFacets = ["workMode"]`) and assigns `applicableFacets = []` to `COMPANY`, avoiding unnecessary or invalid aggregations on non-supporting domains.
3. **Bounded Bucket Cardinality:**
   - Every facet aggregation remains capped at `min(def.getMaxBuckets(), 25)` buckets (`SearchFacetRegistry.MAX_BUCKETS_PER_FACET`).

