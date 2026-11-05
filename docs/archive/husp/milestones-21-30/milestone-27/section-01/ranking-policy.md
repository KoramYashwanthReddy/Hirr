# HUSP Module 27 — Job Relevance Ranking Policy

**Module:** 27 of 60  
**Phase:** 5 — Enterprise Relevance and Ranking  

---

## 1. Policy Identifier

- **Policy ID**: `JOB_QUERY_RELEVANCE_V1`
- **Target Domain**: `SearchEntityType.JOB` (`code = "job"`)

---

## 2. Composite Scoring Formula

For any eligible `ACTIVE` job requisition $j$ with a valid retrieval score $S_{\text{base}}(j) \in [0.0, 10000.0]$:

$$S_{\text{composite}}(j) = \min\Big(10000.0,\; S_{\text{base}}(j) + B_{\text{title}}(j) + B_{\text{skills}}(j) + B_{\text{context}}(j) + B_{\text{desc}}(j)\Big)$$

rounded deterministically to 4 decimal places (`Math.round(raw * 10000.0d) / 10000.0d`).

### Signal Breakdown

1. **Title Match Boost ($B_{\text{title}} \in [0.0, 2.50]$)**:
   - Full normalized query phrase match in word-bounded `title`: `+2.50`
   - Primary query token match in word-bounded `title`: $\min(2.00,\; 1.00 \times N_{\text{title\_tokens}})$
   - Synonym alternative match in word-bounded `title`: `+0.75`
2. **Required Skills Match Boost ($B_{\text{skills}} \in [0.0, 4.50]$)**:
   - $B_{\text{skills}}(j) = \min(4.50,\; 1.50 \times N_{\text{primary\_skills}} + 0.75 \times N_{\text{synonym\_skills}})$
3. **Contextual Attribute Alignment Boost ($B_{\text{context}} \in [0.0, 1.25]$)**:
   - `+0.75` when a primary query token aligns with `department`
   - `+0.50` when a primary query token aligns with `location`, `workMode`, `employmentType`, or `experienceLevel`
4. **Description Match Boost ($B_{\text{desc}} \in \{0.00, 0.50\}$)**:
   - `+0.50` when `description` is populated and matches at least one primary query token.

---

## 3. Match Quality Tiers (`JobMatchQualityTier`)

- **`STRONG_QUERY_MATCH`**: Valid retrieval score and ($B_{\text{title}} \ge 2.00$ or $B_{\text{skills}} \ge 1.50$).
- **`PARTIAL_QUERY_MATCH`**: Valid retrieval score and ($B_{\text{title}} + B_{\text{skills}} + B_{\text{context}} + B_{\text{desc}} > 0.0$) below the `STRONG_QUERY_MATCH` threshold.
- **`WEAK_OR_BROAD_MATCH`**: Valid retrieval score ($\ge 0.0$) with no additional structured DTO field boost.
- **`MISSING_OR_UNUSABLE_SCORE`**: Missing (`null`), `NaN`, `Infinity`, negative score, or non-`ACTIVE` job status; `compositeScore` remains `null` (never fabricated).

