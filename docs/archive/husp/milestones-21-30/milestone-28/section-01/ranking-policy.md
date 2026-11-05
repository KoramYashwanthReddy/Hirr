# HUSP Module 28 — Ranking Policy Report

## 1. Company Relevance Ranking Policy (`COMPANY_QUERY_RELEVANCE_V1`)

### 1.1 Mathematical Formulation

$$S_{\text{composite}} = \min\left(10000.0, S_{\text{base}} + B_{\text{name}} + B_{\text{industry}} + B_{\text{location}} + B_{\text{desc}}\right)$$

Where:
* $S_{\text{base}} \in [0.0, 10000.0]$ is the sanitized OpenSearch BM25 retrieval score.
* $B_{\text{name}} = \min(2.50, \text{phraseMatch} \times 2.50 + \text{matchedTokens} \times 1.00 + \text{matchedSynonyms} \times 0.75)$.
* $B_{\text{industry}} = \min(2.25, \text{matchedPrimaryTokens} \times 1.50 + \text{matchedSynonyms} \times 0.75)$.
* $B_{\text{location}} = \begin{cases} 0.50 & \text{if location matches query term} \\ 0.0 & \text{otherwise} \end{cases}$.
* $B_{\text{desc}} = \begin{cases} 0.50 & \text{if description matches query term} \\ 0.0 & \text{otherwise} \end{cases}$.

### 1.2 Eligibility & Quality Tiers
* If `status != "ACTIVE"` -> Composite score is `null`, tier = `MISSING_OR_UNUSABLE_SCORE`.
* If $S_{\text{base}}$ is missing or non-finite -> Composite score is `null`, tier = `MISSING_OR_UNUSABLE_SCORE`.
* If $B_{\text{name}} \ge 2.00$ or $B_{\text{industry}} \ge 1.50$ -> Tier = `STRONG_QUERY_MATCH`.
* If any boost $> 0.0$ -> Tier = `PARTIAL_QUERY_MATCH`.
* Otherwise -> Tier = `WEAK_OR_BROAD_MATCH`.

---

## 2. Document Relevance Ranking Policy (`DOCUMENT_QUERY_RELEVANCE_V1`)

### 2.1 Mathematical Formulation

$$S_{\text{composite}} = \min\left(10000.0, S_{\text{base}} + B_{\text{title}} + B_{\text{category}} + B_{\text{filename}}\right)$$

Where:
* $S_{\text{base}} \in [0.0, 10000.0]$ is the sanitized OpenSearch BM25 retrieval score.
* $B_{\text{title}} = \min(2.50, \text{phraseMatch} \times 2.50 + \text{matchedTokens} \times 1.00 + \text{matchedSynonyms} \times 0.75)$.
* $B_{\text{category}} = \begin{cases} 1.50 & \text{if category matches query term or synonym} \\ 0.0 & \text{otherwise} \end{cases}$.
* $B_{\text{filename}} = \begin{cases} 1.00 & \text{if filename matches query term} \\ 0.0 & \text{otherwise} \end{cases}$.

### 2.2 Eligibility & Quality Tiers
* If `effectiveTenantId != companyId` -> Composite score is `null`, tier = `MISSING_OR_UNUSABLE_SCORE`.
* If `isActive == false` -> Composite score is `null`, tier = `MISSING_OR_UNUSABLE_SCORE`.
* If $S_{\text{base}}$ is missing or non-finite -> Composite score is `null`, tier = `MISSING_OR_UNUSABLE_SCORE`.
* If $B_{\text{title}} \ge 2.00$ or $B_{\text{category}} \ge 1.50$ -> Tier = `STRONG_QUERY_MATCH`.
* If any boost $> 0.0$ -> Tier = `PARTIAL_QUERY_MATCH`.
* Otherwise -> Tier = `WEAK_OR_BROAD_MATCH`.

