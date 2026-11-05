# Module 24 — Query Complexity and Resource Limits

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 24 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-02  

---

## 1. Measurable Complexity Signals (`QueryComplexityEstimate`)

`DefaultSearchQueryPlanner` computes a deterministic complexity score from verified signals:
- **Participating Domains (`D`):** `10` points per domain (`maxParticipatingDomains = 4`).
- **Normalized Query Tokens (`T`):** `2` points per token (`maxQueryTokens = 16`).
- **Bounded Expansion Clauses (`E`):** `4` points per expansion per executable domain (`maxExpansionClauses = 6`).
- **Structured Filter Criteria (`F`):** `2` points per filter (`maxFilterCriteria = 10`).
- **Requested Facets (`A`):** `5` points per requested facet (`maxRequestedFacets = 5`).
- **Deep Pagination Offset Penalty (`P`):** `min(15, paginationWindowDepth / 500)` when `(page + 1) * size > 1000`.

```
computedComplexityScore = (D * 10) + (T * 2) + (E * max(1, E_dom) * 4) + (F * 2) + (A * 5) + P
```

---

## 2. Configured Resource & Timeout Controls (`SearchQueryPlanningProperties`)

| Property (`hyrrapp.search.planning.*`) | Default | Validated Range | Purpose |
|---|---|---|---|
| `enabled` | `true` | `boolean` | Enables complexity gating |
| `max-participating-domains` | `4` | `1..5` | Caps multi-domain fan-out |
| `max-query-tokens` | `16` | `1..32` | Caps normalized token fan-out |
| `max-filter-criteria` | `10` | `1..20` | Caps structured filter clauses |
| `max-requested-facets` | `5` | `1..8` | Caps requested facet keys |
| `max-expansion-clauses` | `6` | `0..12` | Caps synonym + typo recovery clauses per domain |
| `max-complexity-score` | `120` | `10..500` | Caps composite query complexity score |
| `per-domain-timeout-ms` | `2500` | `250..10000` | Per-domain OpenSearch query timeout |
| `total-orchestration-budget-ms` | `6000` | `500..30000` | Total multi-domain orchestration budget |
| `max-candidate-window-per-domain` | `1000` | `50..10000` | Caps local/candidate scan window per domain |

