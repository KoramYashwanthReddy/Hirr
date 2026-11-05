# HUSP Module 47 — Ranking Regression Test Design

## 1. Executive Summary

This deliverable details the regression test design for ranking quality and ordering invariants across HUSP domains. The regression suite is structured to detect any degradation in ranking quality resulting from future code, configuration, or index mapping modifications.

---

## 2. Invariant Assertion Design

To avoid brittle tests that break upon minor internal floating-point score adjustments, tests assert **deterministic ordering invariants** rather than exact floating-point scores:

### 2.1 Exact Match Priority Invariant (Scope E1)
* **Rule**: When a user queries for an exact entity title (e.g., `Staff Backend Engineer`), the exact title match must be ranked higher than an entity with only partial title matches or tangential skill mentions.
* **Assertion**:
  ```java
  assertThat(ndcg).isGreaterThanOrEqualTo(0.95d);
  assertThat(mrr).isEqualTo(1.0d);
  assertThat(success1).isEqualTo(1.0d);
  ```

### 2.2 Typo Recovery Quality Invariant (Scope E2)
* **Rule**: Queries with slight typographical errors (e.g., `Stff Backnd Enginr`) must resolve to the intended canonical entities without severe degradation in relevance.
* **Assertion**:
  ```java
  assertThat(ndcg).isGreaterThanOrEqualTo(0.85d);
  assertThat(mrr).isEqualTo(1.0d);
  ```

### 2.3 Recency Boosting Invariant
* **Rule**: Between two job requisitions with identical titles and skill relevance, the more recently posted requisition (`postedAt`) must receive a higher recency score boost.

### 2.4 Duplicate Exclusion Invariant
* **Rule**: No query execution may emit duplicate canonical entity identifiers in the returned result list.
* **Assertion**:
  ```java
  assertThat(RankingMetrics.duplicateRate(blendedResults)).isEqualTo(0.00d);
  ```

---

## 3. Regression Test Suite Mapping

| Test Class | Target Subsystem | Regression Invariants Covered |
| :--- | :--- | :--- |
| `SearchRankingQualityAndRegressionTest` | `SearchRelevanceRankingEngine` & `BenchmarkEngine` | NDCG@3 $\ge 0.70$, MRR $\ge 0.80$, exact match priority, typo recovery, zero duplicates |
| `JobRankingRegressionTest` | `JobRelevanceRankingStrategy` | Title exact match vs partial match, recency weighting, salary range boosting |
| `CandidateRankingRegressionTest` | `CandidateRelevanceRankingStrategy` | Headline match, skill overlap ratio, verified profile boost |
| `CompanyAndDocumentRankingRegressionTest` | `CompanyRelevanceRankingStrategy`, `DocumentRelevanceRankingStrategy` | Corporate name exact match, document category matching, tenant scoping |
| `CrossDomainRankingRegressionTest` | `UniversalResultBlender` & `CrossDomainResultProcessor` | Cross-domain blending diversity, domain slot caps, score normalization |

