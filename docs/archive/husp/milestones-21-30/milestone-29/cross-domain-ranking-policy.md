# HUSP Module 29 — Cross-Domain Ranking Policy Report

## 1. Score Comparability Assessment

In information retrieval, combining search hits from disparate index families (e.g. jobs, candidate profiles, company records, and recruitment documents) presents a fundamental scoring challenge:
* **Index Disparity**: Each index has different document lengths, average term frequencies, inverse document frequencies (IDF), and field weights.
* **Score Meaning**: A BM25 score of $12.5$ in the `jobs` index is not numerically equivalent to a BM25 score of $12.5$ in the `companies` index.
* **Finding**: The HirrApp repository does not provide an empirically calibrated global score normalizer or unified vector space model.
* **Policy Decision**: Rather than fabricating artificial domain multipliers (which would violate commercial neutrality and query fairness), HUSP explicitly identifies the score comparability status as:
  `HETEROGENEOUS_UNNORMALIZED_RAW_SCORES`

---

## 2. Cross-Domain Ordering Policy (`CROSS_DOMAIN_RANK_PRIORITY_INTERLEAVING_V1`)

### 2.1 Relevance Query Ordering
For universal cross-domain relevance queries (`sort: "relevance"` or default), results are ordered using **Deterministic Round-Robin Rank-Priority Interleaving (RPI)**:

1. **Intra-Domain Rank (`domainRank ASC`)**:
   Preserves each domain's authoritative domain-specific relevance ranking (calculated by Modules 26–28). All rank-0 hits are placed first, followed by all rank-1 hits, all rank-2 hits, etc.
2. **Canonical Domain Priority (`domainPriority ASC`)**:
   Breaks ties between hits having identical `domainRank`:
   - `JOB` (Priority 1)
   - `COMPANY` (Priority 2)
   - `CANDIDATE` (Priority 3)
   - `DOCUMENT` (Priority 4)
   - `RECRUITMENT_CONTENT` (Priority 5)
3. **Deterministic Identity Tie-Breaker (`canonicalId ASC`)**:
   Breaks any remaining ties using the canonical string identifier (e.g. `job:101`).

### 2.2 Shared-Field Sort Ordering
When an explicit shared-field sort is selected (e.g. `title_asc`, `title_desc`, `date_desc`, `date_asc`):
1. Items are ordered across domains directly by the shared field value.
2. Ties are broken deterministically by `domainPriority ASC`, then `domainRank ASC`, then `canonicalId ASC`.

---

## 3. Preservation of Domain Ranking

The individual category results under `UnifiedSearchResponse.getCategories()` retain their exact domain-specific relevance ranking, raw scores, and internal pagination. Cross-domain interleaving governs only the aggregated `blendedResults` list.

