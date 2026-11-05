# Module 24 — OpenSearch Query Optimization

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 24 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-02  

---

## 1. Verified OpenSearch Query Optimizations Implemented

1. **Elimination of Redundant Read-Alias Resolution:**
   - Prior to Module 24, `SearchIndexAliasResolver.resolveReadAlias(entityType)` was invoked in `DefaultUnifiedSearchExecutionAdapter` and then invoked a second time inside `OpenSearchMultiFieldQueryBuilder.buildSearchRequest(...)`.
   - `DomainExecutionPlan` now carries the resolved read alias (`resolvedReadAlias`), and `OpenSearchMultiFieldQueryBuilder.buildSearchRequest(entityType, criteria, domainPlan)` reuses it directly (`verify(aliasResolver, never()).resolveReadAlias(any())` inside `buildSearchRequest` when pre-resolved).
2. **Pre-Computed Field Catalog Partitions and Boosted Field Expressions:**
   - `SearchableFieldCatalog` now pre-computes `analyzedTextFieldsByEntity`, `keywordAndRawFieldsByEntity`, and `boostedAnalyzedFieldExpressionsByEntity` (`List<String>`) at startup, replacing per-request stream filtering and string concatenation with `O(1)` immutable `EnumMap` lookups.
3. **Domain-Scoped Filter & Facet Pruning Before OpenSearch Request Construction:**
   - `DefaultSearchQueryPlanner` pre-computes `applicableFilters` and `applicableFacets` for each participating domain so `OpenSearchMultiFieldQueryBuilder` only builds filter clauses and `terms` aggregations supported by that domain's index mapping.
4. **Bounded Expansion Clauses & Per-Domain Timeout Enforcement:**
   - Synonym and typo-recovery clauses are bounded by `maxExpansionClauses` (`default = 6`), preventing runaway boolean `should` clause fan-out.
   - Each OpenSearch `SearchRequest` sets `.timeout(plannedTimeout + "ms")`, `.trackTotalHits(t -> t.count(10_000))`, and `_source` field allowlist projection (`fieldCatalog.getSourceIncludes(entityType)`).

