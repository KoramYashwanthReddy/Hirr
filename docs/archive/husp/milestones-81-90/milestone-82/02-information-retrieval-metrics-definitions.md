# HUSP Module 82: Information Retrieval Metrics Definitions

## 1. Primary Relevance Evaluation Metrics

Module 82 implements formal Information Retrieval (IR) evaluation metrics over versioned benchmark query datasets:

| Metric Name | Formal Definition | Target Range | Purpose |
| :--- | :--- | :--- | :--- |
| **Precision@5** | Proportion of the top 5 retrieved documents judged relevant ($rel \ge 1.0$) | 0.0 to 1.0 (Target: $\ge 0.80$) | Measures immediate top-of-page precision |
| **Precision@10** | Proportion of the top 10 retrieved documents judged relevant | 0.0 to 1.0 (Target: $\ge 0.75$) | Evaluates first-page recruitment relevance |
| **Recall@10** | Proportion of all known relevant documents in the evaluation dataset retrieved in top 10 | 0.0 to 1.0 (Target: $\ge 0.70$) | Measures candidate pool coverage |
| **MRR** | Mean Reciprocal Rank: $1 / \text{rank}$ of the first relevant document | 0.0 to 1.0 (Target: $\ge 0.88$) | Evaluates how quickly recruiters find a match |
| **NDCG@5** | Normalized Discounted Cumulative Gain at rank 5 using graded judgments | 0.0 to 1.0 (Target: $\ge 0.85$) | Evaluates graded relevance ranking quality |
| **NDCG@10** | Normalized Discounted Cumulative Gain at rank 10 using graded judgments | 0.0 to 1.0 (Target: $\ge 0.82$) | Primary ranking quality evaluation benchmark |

## 2. Graded Relevance Judgment Scale

Relevance grades are assigned to evaluation document candidates using a 4-tier utility scale:

* **Grade 3.0 (Highly Relevant)**: Perfect candidate or job match satisfying all mandatory and preferred criteria (e.g. Senior Java Engineer with Spring Boot and PostgreSQL).
* **Grade 2.0 (Relevant)**: Strong match meeting all mandatory criteria with minor preference gaps (e.g. Java Engineer with microservices experience, lacking AWS).
* **Grade 1.0 (Marginally Relevant)**: Partial match with adjacent skills or lower seniority (e.g. Junior Java developer for senior role).
* **Grade 0.0 (Not Relevant)**: Irrelevant profile or distinct domain (e.g. Python/Django developer for a Java role).

## 3. Disclaimers on Behavioral Signals vs Ground Truth

* **Clicks and Opens**: User interactions (result opens, profile views) indicate recruiter interest or curiosity. They do **not** represent verified ground-truth relevance judgments.
* **Evaluation Integrity**: IR metrics are calculated exclusively against controlled, versioned evaluation datasets with reviewed judgments, never from raw unverified clickstreams.

