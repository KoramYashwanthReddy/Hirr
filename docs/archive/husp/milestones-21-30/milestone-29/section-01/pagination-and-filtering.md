# HUSP Module 29 — Pagination and Filtering Report

## 1. Execution Order & Pipeline Semantics

The HUSP search pipeline executes in the following sequence:

```
1. Request Validation (Module 18)
2. Normalization & Analysis (Module 19)
3. Interpretation & Typo Recovery (Module 21)
4. Query Planning & Resource Bounding (Module 24)
5. Domain Multi-Field Retrieval (Module 20)
6. Domain Filtering & Facet Aggregation (Module 22)
7. Domain-Specific Relevance Ranking (Modules 25–28)
8. Universal Cross-Domain Deduplication & Diversification (Module 29)
9. Response Assembly & Diagnostics (Modules 18, 23, 29)
```

---

## 2. Interaction with Filtering and Facets

* **Filtering Precedence**:
  Structured filters (e.g., location, department, industry, salary ranges) are applied during domain retrieval and local projection filtering before hits enter the cross-domain pipeline.
* **Facet Preservation**:
  Facet groups and counts are aggregated per domain directly from filtered hits, guaranteeing that cross-domain reordering does not alter faceted search metrics.

---

## 3. Pagination Semantics & Duplicate Removal Effects

* **Domain-Level Pagination**:
  Each category under `categories` (e.g. `categories.jobs`) maintains its own `total`, `page`, `size`, `totalPages`, and `hasMore` flags.
* **Blended Result Pagination**:
  `blendedResults` returns a bounded window of top deduplicated and diversified hits across participating domains (`maxBlendedResults = min(MAX_BLENDED_RESULTS, max(size, domainCount * size))`).
* **Short Page Protection**:
  Because deduplication occurs on candidate hits retrieved per domain, removing duplicates can slightly reduce `blendedResultCount` relative to raw hit inputs; the exact count is honestly reported in `blendedResultCount`.

