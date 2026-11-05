# HUSP Module 31 — Ranking Metrics Formulation

## 1. Metric Mathematical Definitions

HUSP Module 31 implements pure, mathematically rigorous, zero-dependency functions in `RankingMetrics` for evaluating Information Retrieval (IR) quality.

### 1. Precision at K ($P@K$)
Measures the proportion of relevant documents in the top $K$ results:
$$P@K = \frac{|\{d \in \text{Results}[1..K] : \text{grade}(d) \ge \text{minRelevantGrade}\}|}{K}$$
- If $K \le 0$ or results are empty, $P@K = 0.0$.
- By default, $\text{minRelevantGrade} = 1$ (`PARTIALLY_RELEVANT`).

### 2. Recall at K ($R@K$)
Measures the proportion of all known relevant documents retrieved in the top $K$ results:
$$R@K = \frac{|\{d \in \text{Results}[1..K] : \text{grade}(d) \ge \text{minRelevantGrade}\}|}{\text{Total Relevant in Judgments}}$$
- If total relevant in judgments is $0$, $R@K = 1.0$ (trivially satisfied).

### 3. Mean Reciprocal Rank (MRR)
Measures how high the first relevant document appears in the ranked list:
$$\text{RR} = \frac{1}{\text{rank}_1}$$
where $\text{rank}_1$ is the 1-based index of the first document with $\text{grade}(d) \ge \text{minRelevantGrade}$.
- If no relevant document appears in the results, $\text{RR} = 0.0$.
- Across multiple queries, $\text{MRR} = \frac{1}{|Q|} \sum_{q \in Q} \text{RR}_q$.

### 4. Normalized Discounted Cumulative Gain at K ($NDCG@K$)
Measures ranking quality with graded relevance, discounting relevant documents that appear lower in the list:

**Discounted Cumulative Gain (DCG@K)** using standard exponential formulation:
$$\text{DCG}@K = \sum_{i=1}^{\min(K, |\text{Results}|)} \frac{2^{\text{grade}(d_i)} - 1}{\log_2(i + 1)}$$

**Ideal DCG@K (IDCG@K)**:
$$\text{IDCG}@K = \sum_{i=1}^{\min(K, |\text{IdealSortedJudgments}|)} \frac{2^{\text{grade}^*(d_i)} - 1}{\log_2(i + 1)}$$
where $\text{grade}^*$ denotes relevance grades sorted in descending order.

**Normalized DCG@K**:
$$\text{NDCG}@K = \begin{cases} 1.0 & \text{if } \text{IDCG}@K = 0 \text{ and } \text{DCG}@K = 0 \\ 0.0 & \text{if } \text{IDCG}@K = 0 \text{ and } \text{DCG}@K > 0 \\ \frac{\text{DCG}@K}{\text{IDCG}@K} & \text{otherwise} \end{cases}$$

### 5. Duplicate Rate
Measures the proportion of duplicate entities in the result list:
$$\text{DuplicateRate} = \frac{|\text{Results}| - |\text{Unique}(\text{Results})|}{|\text{Results}|}$$
- Target in unified search is strictly $0.00$.

---

## 2. Statistical Invariants & Boundary Handling

1. **Empty Result Handling**: If a search returns empty results, $P@K = 0.0$, $\text{RR} = 0.0$, $\text{DCG}@K = 0.0$, $\text{DuplicateRate} = 0.0$.
2. **K Exceeding Result Size**: If $K > |\text{Results}|$, the loop evaluates available results up to $|\text{Results}|$, but the denominator for $P@K$ remains $K$.
3. **Log Base 2 Invariant**: $\log_2(i + 1) = \frac{\ln(i + 1)}{\ln(2.0)}$. At rank 1 ($i=1$), $\log_2(2) = 1.0$, meaning no discount is applied to top hit.

