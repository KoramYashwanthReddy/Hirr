# HUSP Module 25 — Baseline Relevance Scoring

**Module:** 25 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Baseline Policy (`BASELINE_RETRIEVAL_SCORE_V1`)

The default baseline ranking policy in Module 25 is `BASELINE_RETRIEVAL_SCORE_V1`. It uses verified retrieval signals already grounded in the repository without inventing unverified business features:

1. **OpenSearch Retrieval Mode (`OpenSearchMultiFieldRetrievalEngine`)**:
   - Uses the OpenSearch multi-field BM25 relevance score (`hit.score()`) computed from the domain's configured `DomainFieldWeightProfile` (Module 20) and bounded synonym/typo interpretation boosts (Module 21).
   - Filter-only queries (`ConstantScoreQuery` with boost `1.0f`) produce a deterministic finite score of `1.0`.
   - Explicit non-relevance sort queries (`date_desc`, `salary_desc`, `title_asc`, etc.) produce `hit.score() == null` in OpenSearch and are preserved in their explicit sort order (`EXPLICIT_SORT_PRESERVED`).

2. **Local PostgreSQL Projection Mode (`SearchService`)**:
   - Uses the deterministic field-match score computed by `SearchService.calculateJobScore`, `calculateCompanyScore`, and `calculateCandidateScore` from verified projection columns.

---

## 2. Baseline Score Bounds

- All valid scores are finite and non-negative (`0.0 <= score <= maxBoundedScore`, default `10,000.0`).
- Scores exceeding `maxBoundedScore` are clamped to `maxBoundedScore` (`ScoreValidityState.CLAMPED`) so extreme score outliers cannot cause arithmetic overflow in downstream strategies.

