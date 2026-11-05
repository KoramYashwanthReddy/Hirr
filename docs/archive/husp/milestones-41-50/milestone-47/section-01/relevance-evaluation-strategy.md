# HUSP Module 47 — Relevance Evaluation Strategy

## 1. Objectives and Methodology

The primary objective of HUSP Module 47 is to establish a rigorous, reproducible, automated search-quality evaluation framework.

Search quality is evaluated across two distinct operational boundaries:
1. **Retrieval Correctness (Scope C & G)**: Ensures the system retrieves all relevant records and strictly excludes forbidden or non-matching records, verifying multi-attribute filtering, sorting directions, pagination stability, and zero-match handling.
2. **Ranking Quality & Regression (Scope D, E, F, H, I)**: Measures whether retrieved results are ordered according to relevance principles (exact matches ranked above partial matches, recency signals, salary boosts, cross-domain blending diversity, autocomplete suggestion precision, and tenant data isolation).

---

## 2. Supported Search Domains & Capabilities Matrix

| Search Domain | Supported Query Types | Searchable Fields | Available Filters | Supported Sorting | Authorization Rules |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Jobs (`job`)** | Exact, partial, multi-term, skill, typo recovery | title, description, skills, department, companyName | department, location, workMode, employmentType, experienceLevel, salaryMin, salaryMax | relevance, date (postedAt DESC), salary (salaryMax DESC) | Public can view ACTIVE jobs only; DRAFT/CLOSED excluded |
| **Candidates (`candidate`)** | Skill, role, location | fullName, headline, skills, location, currentCompany | location, skills, minExperience | relevance, experience | Restricted to RECRUITER, COMPANY_ADMIN, ADMIN; 403 for CANDIDATE |
| **Companies (`company`)** | Corporate brand name, industry | name, description, industry, location | industry, location | relevance, name ASC | Public can view ACTIVE companies |
| **Documents (`document`)** | Policy guidelines, handbook | title, documentCategory, originalFilename | documentCategory | relevance, date | Scoped strictly to caller's tenant; cross-tenant access forbidden |
| **Unified Search** | Universal cross-domain multi-term | All domain searchable fields | entityTypes, domain-specific filters | relevance, date | Multi-domain blending with tenant enforcement prior to blending |
| **Autocomplete** | Prefix (>= 2 chars), case-normalized | title, name, fullName | domain | prefix match quality, frequency | Domain gating enforced (candidate domain forbidden for public) |

---

## 3. Evaluation Metric Definitions

All metrics are calculated using deterministic formulas in `com.hyrrapp.search.ranking.benchmark.RankingMetrics`:

* **Precision@K**:
  $$\text{Precision@K} = \frac{|\{d \in \text{Top-K} : \text{grade}(d) \ge \text{minRelevantGrade}\}|}{K}$$
* **Recall@K**:
  $$\text{Recall@K} = \frac{|\{d \in \text{Top-K} : \text{grade}(d) \ge \text{minRelevantGrade}\}|}{|\{d \in \text{Judgments} : \text{grade}(d) \ge \text{minRelevantGrade}\}|}$$
* **Mean Reciprocal Rank (MRR)**:
  $$\text{RR} = \frac{1}{\text{rank of first relevant item}}, \quad \text{MRR} = \frac{1}{|Q|} \sum_{q \in Q} \text{RR}(q)$$
* **Normalized Discounted Cumulative Gain (NDCG@K)**:
  $$\text{DCG@K} = \sum_{i=1}^{\min(K, |results|)} \frac{2^{\text{grade}(d_i)} - 1}{\log_2(i + 2)}, \quad \text{NDCG@K} = \frac{\text{DCG@K}}{\text{IDCG@K}}$$
* **Success@K**:
  $$\text{Success@K} = \begin{cases} 1.0 & \text{if at least one relevant result appears in top K} \\ 0.0 & \text{otherwise} \end{cases}$$
* **Zero-Result Rate**:
  $$\text{ZeroResultRate} = \frac{|\{q \in Q : |\text{results}(q)| = 0\}|}{|Q|}$$
* **Duplicate Rate**:
  $$\text{DuplicateRate} = \frac{|results| - |\text{unique}(results)|}{|results|}$$

---

## 4. Test Suite Organization

```
services/hyrrapp-search-service/src/test/java/com/hyrrapp/search/
├── ranking/benchmark/
│   ├── RankingMetricsTest.java                       <- Mathematical correctness unit tests
│   ├── SearchRelevanceBenchmarkEngineTest.java       <- In-memory benchmark evaluation test
│   └── JobRankingRegressionTest.java                 <- Domain ranking regression tests
└── quality/
    ├── SearchQualityEvaluationDataset.java           <- Synthetic evaluation dataset & ground truth
    ├── RetrievalCorrectnessAndFilteringQualityTest.java <- Scope C & Scope G (Retrieval & Filtering)
    ├── SearchRankingQualityAndRegressionTest.java    <- Scope D, E, F (Ranking, Regressions & Blending)
    ├── AutocompleteAndSuggestionQualityTest.java     <- Scope H (Autocomplete & Suggestion Quality)
    └── RoleAndTenantQualityVerificationTest.java     <- Scope I (Role-aware & Tenant-isolation Quality)
```

