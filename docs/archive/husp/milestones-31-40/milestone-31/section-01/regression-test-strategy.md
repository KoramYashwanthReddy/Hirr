# HUSP Module 31 — Regression Test Strategy

## 1. Testing Architecture

The HUSP relevance evaluation framework provides multi-tiered automated regression testing spanning unit testing, domain strategy testing, cross-domain blending, configuration toggling, and privileged administrative API testing.

```
+-----------------------------------------------------------------------------------+
|               SearchRelevanceBenchmarkAdminApiIntegrationTest                     |
|           (/api/v1/search/admin/ranking/benchmark/run & /latest)                  |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|                        SearchRelevanceBenchmarkEngine                             |
|          (Executes HUSP_EVAL_DATASET_V1 against synthetic fixtures)                |
+-----------------------------------------------------------------------------------+
       |                    |                    |                   |
       v                    v                    v                   v
+--------------+   +-----------------+   +---------------+   +--------------------+
|  Candidate   |   |       Job       |   |   Company &   |   |    Cross-Domain    |
|  Regression  |   |   Regression    |   |   Document    |   |     Regression     |
+--------------+   +-----------------+   +---------------+   +--------------------+
       |                    |                    |                   |
       +--------------------+--------------------+-------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|                      ConfigurationRankingRegressionTest                           |
|        (Feature flags: candidate/job kill-switches, diversification, dedup)       |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|                        RankingMetrics Pure Function Tests                         |
|             (Precision@K, Recall@K, MRR, NDCG@K, IDCG@K, DuplicateRate)           |
+-----------------------------------------------------------------------------------+
```

---

## 2. Test Suite Inventory

| Test Class | Scope / Target | Invariants Verified |
| :--- | :--- | :--- |
| `RankingMetricsTest` | Pure mathematical functions | Zero division guards, exponential gain scaling, boundary condition handling ($K=0$, $K > N$), empty judgment sets. |
| `EvaluationDatasetTest` | Evaluation dataset schema & catalog | Version non-null, queries non-empty, graded judgments within [0, 2], query ID uniqueness. |
| `CandidateRankingRegressionTest` | Module 26 Candidate Ranking | Top-1 expectation matching, verification badge boost, skill match supremacy, NDCG@3 $\ge 0.85$, MRR $= 1.0$. |
| `JobRankingRegressionTest` | Module 27 Job Ranking | Exact title matching over prefix match, skill coverage impact, freshness boost, NDCG@3 $\ge 0.85$, MRR $= 1.0$. |
| `CompanyAndDocumentRankingRegressionTest` | Module 28 Company & Document Ranking | Verified company boost, active jobs signal, document title matching, tenant isolation guard (`effectiveTenantId`). |
| `CrossDomainRankingRegressionTest` | Module 29 Blending & Diversification | Canonical ID deduplication across domains, burst dampening prevention, explicit sort order preservation. |
| `ConfigurationRankingRegressionTest` | Module 30 Configuration & Flags | Domain kill switch fallback (`FEATURE_FLAG_DISABLED`), diversification skip, deduplication toggle retention. |
| `SearchRelevanceBenchmarkEngineTest` | Benchmark execution engine | `executeCanonicalBenchmark()` meets all quality thresholds, domain summary metrics, caching behavior in `getLatestReport()`. |
| `SearchRelevanceBenchmarkAdminApiIntegrationTest` | Administrative REST controller | End-to-end security enforcement (403 for unauthorized/recruiter, 200 for ADMIN/SUPERADMIN), JSON payload validation. |

---

## 3. Deterministic Synthetic Fixture Design

To guarantee complete hermetic isolation in CI/CD without requiring external OpenSearch clusters:
1. Synthetic domain candidates are created in memory with known attribute values (skills, verification, timestamps).
2. The search execution criteria (query terms, sort option, effective tenant ID) are injected directly into ranking strategies and the relevance engine.
3. Actual ranked output order is compared against independently documented ground truth judgments in `HUSP_EVAL_DATASET_V1`.
4. Automated assertions verify that both query-level and suite-level metrics satisfy predefined threshold minimums.

