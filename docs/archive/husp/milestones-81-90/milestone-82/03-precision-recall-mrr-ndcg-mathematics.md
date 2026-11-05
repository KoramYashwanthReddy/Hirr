# HUSP Module 82: Precision, Recall, MRR, and NDCG Mathematics

## 1. Mathematical Formulas and Implementations

### A. Precision@K

$$\text{Precision}@K = \frac{|\text{Retrieved}_{1..K} \cap \text{Relevant}|}{K}$$

- Handled safely when $K \le 0$ or retrieved documents are empty:
```java
if (retrievedDocIds == null || retrievedDocIds.isEmpty() || k <= 0) return 0.0;
int effectiveK = Math.min(k, retrievedDocIds.size());
long relevantCount = retrievedDocIds.subList(0, effectiveK).stream().filter(relevantDocIds::contains).count();
return Math.round(((double) relevantCount / k) * 1000.0) / 1000.0;
```

### B. Recall@K

$$\text{Recall}@K = \frac{|\text{Retrieved}_{1..K} \cap \text{Relevant}|}{|\text{Relevant}|}$$

- Handled safely when $|\text{Relevant}| == 0$:
```java
if (relevantDocIds == null || relevantDocIds.isEmpty()) return 0.0;
```

### C. Mean Reciprocal Rank (MRR)

$$\text{MRR} = \frac{1}{|Q|} \sum_{q \in Q} \frac{1}{\text{rank}_q}$$

Where $\text{rank}_q$ is the 1-indexed position of the first relevant document retrieved for query $q$. If no relevant document is retrieved, the reciprocal rank is $0.0$.

### D. Discounted Cumulative Gain (DCG) & NDCG@K

$$\text{DCG}@K = \sum_{i=1}^{\min(K, N)} \frac{2^{\text{rel}_i} - 1}{\log_2(i + 1)}$$

$$\text{IDCG}@K = \sum_{i=1}^{\min(K, |R|)} \frac{2^{\text{rel}^*_i} - 1}{\log_2(i + 1)}$$

$$\text{NDCG}@K = \frac{\text{DCG}@K}{\text{IDCG}@K}$$

Where $\text{rel}^*_i$ represents the $i$-th element of known graded judgments sorted in descending order of relevance.

### Zero-Division Safety
If $\text{IDCG}@K = 0.0$ (e.g., query has no relevant documents with grade $> 0.0$), $\text{NDCG}@K$ strictly evaluates to $0.0$ without throwing arithmetic exceptions.

