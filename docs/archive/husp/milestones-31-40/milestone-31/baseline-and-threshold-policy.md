# HUSP Module 31 — Baseline & Threshold Policy

## 1. Quality Threshold Requirements

In accordance with enterprise Information Retrieval governance for the Hirr Unified Search Platform (HUSP), the relevance benchmarking harness enforces strict, non-negotiable regression gates:

| Metric | Target Minimum | Alert / Warning Threshold | Failure Action |
| :--- | :--- | :--- | :--- |
| **NDCG@3** | $\ge 0.85$ | $< 0.80$ | CI/CD build fails (`allExpectationsMet = false`) |
| **NDCG@5** | $\ge 0.85$ | $< 0.80$ | CI/CD build fails (`allExpectationsMet = false`) |
| **MRR (Mean Reciprocal Rank)** | $\ge 0.85$ | $< 0.80$ | CI/CD build fails (`allExpectationsMet = false`) |
| **Top-1 Relevant Match** | $100\%$ | $< 100\%$ | Logged in `failedQueryIds`; build fails |
| **Duplicate Rate** | $0.00\%$ | $> 0.00\%$ | Pipeline alerts on deduplication leak |
| **Precision@3** | $\ge 0.60$ | $< 0.50$ | Operational warning flag |
| **Recall@3** | $\ge 0.60$ | $< 0.50$ | Operational warning flag |

---

## 2. Threshold Justification

1. **Top-1 Relevant Match**:
   - In recruitment search, recruiters rarely navigate beyond the first 3 items when executing targeted queries. If the top-ranked item is irrelevant ($0$), searcher trust drops precipitously.
2. **Mean NDCG@3 $\ge 0.80$**:
   - Ensures that the most relevant documents appear at the very top of the list, respecting graded differences (highly relevant vs. partially relevant).
3. **Zero Duplicate Rate**:
   - Cross-domain blending across Candidate, Job, Company, and Document indexes must never surface duplicate entities to the end-user. The deduplication stage in `UniversalResultBlender` guarantees unique canonical IDs.

---

## 3. Degradation & Alerting Procedure

If any query in the evaluation suite experiences a drop below threshold:
1. The query ID is recorded in `BenchmarkSuiteEvaluationReport.getFailedQueryIds()`.
2. The overall suite status `allExpectationsMet` is flagged as `false`.
3. Administrative alerts are emitted via SLF4J structured logs.
4. If a regression occurs during runtime configuration updates via `SearchRankingAdminController`, the change should be reverted using `/api/v1/search/admin/ranking/config/reset`.

