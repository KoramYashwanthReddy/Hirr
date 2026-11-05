# Module 24 — Internal Execution Plan

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 24 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-02  

---

## 1. `SearchExecutionPlan` Structure

`SearchExecutionPlan` (`com.hyrrapp.search.planning.SearchExecutionPlan`) is an immutable server-generated structure containing:
- `correlationId`: Request correlation identifier.
- `strategy`: Selected `QueryExecutionStrategy` (`SINGLE_DOMAIN_FOCUSED`, `SINGLE_DOMAIN_EXPANDED`, `MULTI_DOMAIN_SELECTIVE`, `MULTI_DOMAIN_BOUNDED_EXPANSION`).
- `validatedCriteria`: Immutable `ValidatedSearchCriteria`.
- `complexityEstimate`: Immutable `QueryComplexityEstimate`.
- `domainPlans`: Unmodifiable `List<DomainExecutionPlan>` ordered by canonical `domainPriority ASC`.
- `eligibleDomainCount`, `executableDomainCount`, `skippedDomainCount`.
- `totalFacetAggregationsPlanned`, `boundedExpansionCount`.
- `perDomainTimeoutMs`, `totalOrchestrationBudgetMs`.
- `diagnostics`: Safe, non-sensitive `SearchQueryPlanDiagnosticsDto`.

---

## 2. `DomainExecutionPlan` Structure

Each `DomainExecutionPlan` encapsulates per-domain execution parameters:
- `entityType` & `domainPriority` (`JOB=1`, `COMPANY=2`, `CANDIDATE=3`, `DOCUMENT=4`).
- `executable` (`boolean`) and `skipReason` (`String`).
- `resolvedReadAlias`: Server-resolved read alias (`hirrapp_jobs_read`, etc.), never client-supplied.
- `applicableFilters`: Unmodifiable list of `SearchFilterCriterion` supported by this specific domain.
- `applicableFacets`: Unmodifiable list of facet keys supported by this specific domain.
- `boundedSynonymAlternatives` & `boundedTypoCandidates`: Capped to `maxExpansionClauses`.
- `candidateRetrievalLimit` & `timeoutMs`.
- `mandatoryTenantFilterRequired` & `effectiveTenantId`.

