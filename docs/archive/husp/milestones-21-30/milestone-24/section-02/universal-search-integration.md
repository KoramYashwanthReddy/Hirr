# Module 24 — Universal Search Integration

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 24 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-02  

---

## 1. Integration with Module 23 Universal Orchestration

`DefaultUnifiedSearchExecutionAdapter` integrates `SearchQueryPlanner` (`DefaultSearchQueryPlanner`) directly into the `POST /api/v1/search` execution pipeline:

1. **Canonical Priority Domain Execution Order:**
   - Regardless of the order in which a client passes `entityTypes` (e.g., `["candidate", "company", "job"]`), `DefaultSearchQueryPlanner` orders `domainPlans` by canonical priority (`JOB=1`, `COMPANY=2`, `CANDIDATE=3`, `DOCUMENT=4`).
   - High-priority domains always execute first, ensuring that if the total orchestration budget (`totalOrchestrationBudgetMs`) is exhausted under heavy load, primary domains (`JOB`, `COMPANY`) have already completed.
2. **Total Orchestration Time Budget Protection:**
   - Before dispatching each subsequent domain, `DefaultUnifiedSearchExecutionAdapter` checks elapsed orchestration time against `executionPlan.getTotalOrchestrationBudgetMs()`. If the budget is exceeded after at least one domain has succeeded, remaining domains are recorded as `TIMED_OUT` in `domainOutcomes` and the response returns `PARTIAL_SUCCESS` (`partialResults = true`, `countExact = false`).
3. **Preservation of Deterministic Blending & Partial-Failure Semantics:**
   - `UniversalResultBlender` blending, `canonicalId` deduplication, `PARTIAL_SUCCESS` reporting, and `HTTP 503` all-domain failure semantics from Module 23 are 100% preserved.
   - `UnifiedSearchResponse.planDiagnostics` exposes safe, non-sensitive planning metadata (`strategy`, `complexityScore`, `plannedDomainOrder`, `executableDomains`, `skippedDomains`, `plannedFacetAggregations`, `boundedExpansionClauses`).

