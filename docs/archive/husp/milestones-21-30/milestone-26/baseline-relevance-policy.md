# HUSP Module 26 — Baseline Candidate Relevance Policy

**Module:** 26 of 60  
**Phase:** 4 — Query Processing and Search Experience  

---

## 1. Policy Identifier

- **Policy ID**: `CANDIDATE_QUERY_RELEVANCE_V1`
- **Target Domain**: `SearchEntityType.CANDIDATE` (`code = "candidate"`)

---

## 2. Query-to-Candidate Match Quality Tiers (`CandidateMatchQualityTier`)

1. **`STRONG_MATCH`**:
   - Candidate has a valid finite non-negative retrieval score (`baseRetrievalScore >= 0.0`) **and** either:
     - `skillMatchBoost >= 1.50` (at least one primary query skill matched or two synonym skills matched), **or**
     - `headlineMatchBoost >= 1.50` (full query phrase or at least two query tokens matched in `headline`).
2. **`PARTIAL_MATCH`**:
   - Candidate has a valid finite non-negative retrieval score **and** at least one positive structured boost (`skillMatchBoost > 0.0`, `headlineMatchBoost > 0.0`, or `locationMatchBoost > 0.0`) below the `STRONG_MATCH` threshold.
3. **`WEAK_OR_BROAD_MATCH`**:
   - Candidate has a valid finite non-negative retrieval score (`>= 0.0`), such as a broad text match in `content` or `currentCompany`, with `0.0` additional structured boost across `skills`, `headline`, and `location`.
4. **`MISSING_OR_UNUSABLE_MATCH`**:
   - Candidate's incoming retrieval score is `null`, `NaN`, `Infinity`, or `< 0.0`. No numeric relevance score is fabricated (`compositeScore = null`), and the candidate is ordered after valid-score candidates in deterministic `retrievalOrderIndex ASC -> id ASC` order.

