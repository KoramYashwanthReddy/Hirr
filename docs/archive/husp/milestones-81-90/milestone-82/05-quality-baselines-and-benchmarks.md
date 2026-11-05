# HUSP Module 82: Search Quality Baselines and Benchmarks

## 1. Established Quality Baselines

Module 82 defines authoritative quality baselines established across the primary recruitment search categories:

| Search Category | Baseline P@10 | Baseline NDCG@10 | Baseline MRR | Benchmark Evaluation Queries |
| :--- | :--- | :--- | :--- | :--- |
| **PEOPLE (Candidates)** | 0.800 | 0.850 | 0.920 | Senior Java, React Lead, Data Engineer |
| **JOB (Opportunities)** | 0.750 | 0.820 | 0.880 | Backend Engineer, Product Manager |
| **SKILL (Competencies)** | 0.780 | 0.830 | 0.900 | Kubernetes, Cloud Architecture |
| **ALL (System-Wide)** | **0.776** | **0.833** | **0.900** | Blended cross-category queries |

## 2. Comparing Current Performance to Baselines

Every continuous evaluation run calculates percentage deltas against the established baseline:

$$\Delta\% = \frac{\text{Observed} - \text{Baseline}}{\text{Baseline}} \times 100\%$$

- **Positive Delta ($\ge +1.0\%$)**: Indicates measurable relevance improvement resulting from updated text analyzers, synonym expansions, or ranking factor adjustments.
- **Normal Variation ($-4.9\%$ to $+0.9\%$)**: Standard variance within statistical tolerance.
- **Negative Delta ($\le -5.0\%$)**: Triggers automated regression investigation.

