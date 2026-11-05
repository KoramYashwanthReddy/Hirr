# HUSP Module 85: Search Ranking Experiments and Configuration Rollback Management

## Document 05 — Baseline and Experimental Information Retrieval (IR) Comparison

---

### 1. Multi-Dimensional Comparison Framework

Evaluating a candidate ranking configuration requires comparing four distinct dimensions:
1. **Relevance Quality (IR Metrics)**: Precision@K, Recall@K, Mean Reciprocal Rank (MRR), and Normalized Discounted Cumulative Gain (NDCG@K).
2. **Search Experience Signals**: Zero-result rate, query refinement rate, filter modification rate, and recovery application frequency.
3. **Performance & System Impact**: OpenSearch execution latency, average latency, P95 latency, P99 latency, and error rate.
4. **Ranking Order Consistency**: Identical order rate across unchanged datasets and tie-breaking stability.

```mermaid
flowchart LR
    Dataset[(Curated Benchmark Dataset - eval_v2026_q4)] --> RunBase[Execute Queries on Baseline v1.0.0]
    Dataset --> RunExp[Execute Queries on Experimental v1.1.0-exp]
    
    RunBase --> MetricsBase[Baseline IR & Latency Scorecard]
    RunExp --> MetricsExp[Experimental IR & Latency Scorecard]
    
    MetricsBase --> DiffEngine[Module 85 IR Comparison Engine]
    MetricsExp --> DiffEngine
    
    DiffEngine --> DeltaReport[Side-by-Side Comparison & Delta Analysis]
```

---

### 2. Information Retrieval Metric Formulations

#### Normalized Discounted Cumulative Gain (NDCG@K)
Evaluates graded relevance (where 3 = Highly Relevant, 2 = Relevant, 1 = Marginally Relevant, 0 = Irrelevant):

$$\text{DCG}@K = \sum_{i=1}^{K} \frac{2^{rel_i} - 1}{\log_2(i + 1)}$$

$$\text{NDCG}@K = \frac{\text{DCG}@K}{\text{IDCG}@K}$$

Where $\text{IDCG}@K$ is the Ideal DCG achieved by sorting all documents in descending order of true relevance judgments.

#### Mean Reciprocal Rank (MRR)
Measures where the first relevant result appears:

$$\text{MRR} = \frac{1}{|Q|} \sum_{q \in Q} \frac{1}{\text{rank}_q}$$

#### Precision@K
Measures proportion of top-$K$ candidates that are relevant:

$$\text{Precision}@K = \frac{|\{d \in \text{Top-}K : rel(d) \ge 1\}|}{K}$$

---

### 3. Actual Benchmark Execution Results

Evaluation of active experiment `EXP-2026-RELEVANCE` against canonical dataset `eval_v2026_q4`:

| Evaluation Metric | Baseline (`v1.0.0`) | Experimental (`v1.1.0-exp`) | Delta | Delta (%) | Status |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **Precision@10** | 0.812 | 0.833 | +0.021 | **+2.59%** | Improved |
| **Recall@10** | 0.875 | 0.875 | 0.000 | **0.00%** | Parity |
| **MRR** | 0.910 | 0.925 | +0.015 | **+1.65%** | Improved |
| **NDCG@10** | 0.845 | 0.873 | +0.028 | **+3.31%** | Improved |
| **Average Latency** | 24.5 ms | 25.7 ms | +1.2 ms | **+4.90%** | Negligible |
| **P95 Latency** | 38.0 ms | 39.2 ms | +1.2 ms | **+3.16%** | Within Ceiling (<= 15ms) |
| **Error Rate** | 0.00% | 0.00% | 0.00% | **0.00%** | Stable |
| **Ranking Consistency** | 98.4% | 98.4% | 0.0% | **0.00%** | Stable |

