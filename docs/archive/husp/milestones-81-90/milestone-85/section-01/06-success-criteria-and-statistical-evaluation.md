# HUSP Module 85: Search Ranking Experiments and Configuration Rollback Management

## Document 06 — Success Criteria, Evidence Requirements & Statistical Evaluation

---

### 1. Predefined Success Criteria vs Post-Hoc Rationalization

A frequent pitfall in search experimentation is "metric shopping" or post-hoc rationalization: when an experimental configuration fails on primary relevance metrics, operators search for any secondary metric that increased and use it to justify promotion.

To prevent this, HUSP mandates **pre-registration of explicit success criteria** before an experiment transitions from `DRAFT` to `APPROVED`:

```json
{
  "minNdcgDeltaPercent": 2.0,
  "minMrrDeltaPercent": 1.0,
  "minPrecisionDeltaPercent": 1.5,
  "maxLatencyIncreaseMs": 15.0,
  "maxZeroResultIncreasePercent": 0.5,
  "minRankingConsistencyScore": 95.0,
  "minSampleSize": 10
}
```

---

### 2. Multi-Criterion Decision Matrix

For an experiment outcome to be classified as `SUCCEEDED`, all of the following conditions must be satisfied simultaneously:

```mermaid
flowchart TD
    Eval[Completed Experiment Evaluation] --> C1{NDCG Delta >= +2.0%?}
    C1 -->|No| Fail[Outcome: FAILED -> Recommendation: REVISE_CONFIG]
    C1 -->|Yes| C2{MRR Delta >= +1.0%?}
    C2 -->|No| Fail
    C2 -->|Yes| C3{Precision@10 Delta >= +1.5%?}
    C3 -->|No| Fail
    C3 -->|Yes| C4{Latency Overhead <= +15.0ms?}
    C4 -->|No| Fail
    C4 -->|Yes| C5{Sample Size >= 10 Benchmark Queries?}
    C5 -->|No| Insufficient[Outcome: INSUFFICIENT_DATA -> Recommendation: EXTEND_EXPERIMENT]
    C5 -->|Yes| Success[Outcome: SUCCEEDED -> Recommendation: PROMOTE]
```

---

### 3. Minimum Sample Size & Uncertainty Handling

1. **Sample Size Floor**:
   - The evaluation engine enforces a minimum query sample size (e.g. $N \ge 10$ benchmark queries with graded relevance judgments, or $N \ge 500$ live searches).
   - If an evaluation is executed with fewer queries, the system assigns status `INSUFFICIENT_DATA` and prohibits promotion.

2. **Noisy Metric Rejection**:
   - Individual user clicks are treated as noisy behavioral indicators, never definitive proof of relevance. Graded relevance judgments from verified benchmark sets (`eval_v2026_q4`) serve as the primary authority.

3. **Multi-Category Disaggregation**:
   - Overall metric gains must not mask severe regressions in specific categories. If candidate search improves by $+5\%$ but job requisition search degrades by $-8\%$, the experiment is flagged with a warning requiring domain disaggregation.

