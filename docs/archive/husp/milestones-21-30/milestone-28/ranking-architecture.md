# HUSP Module 28 — Ranking Architecture Report

## 1. Architectural Placement

Module 28 plugs into Phase 5 (Enterprise Relevance and Ranking) by implementing domain-specific ranking strategies for:
1. `SearchEntityType.COMPANY` -> `CompanyRelevanceRankingStrategy`
2. `SearchEntityType.DOCUMENT` -> `DocumentRelevanceRankingStrategy`

Both strategies implement the shared `DomainRankingStrategy` SPI established in Module 25 and interact seamlessly with `SearchRelevanceRankingEngine`.

```
ValidatedSearchCriteria
       │
       ▼
SearchRelevanceRankingEngine
       │
  ┌────┴────────────────────────┬────────────────────────┐
  ▼                             ▼                        ▼
CandidateRankingStrategy    CompanyRankingStrategy   DocumentRankingStrategy
(Module 26: CANDIDATE)      (Module 28: COMPANY)     (Module 28: DOCUMENT)
                                │                        │
                       CompanyScoreBreakdown    DocumentScoreBreakdown
                                │                        │
                                └───────────┬────────────┘
                                            ▼
                             RankedDomainResult<T>
                             (with deterministic tie-break: id ASC)
```

---

## 2. Company Ranking Architecture

* **Policy ID**: `COMPANY_QUERY_RELEVANCE_V1`
* **Scoring Pipeline**:
  1. **Lifecycle Eligibility Guard**: Verify `status == "ACTIVE"`. Non-active companies immediately return `MISSING_OR_UNUSABLE_SCORE` with null composite score.
  2. **Retrieval Score Sanitization**: Validate base BM25 retrieval score. Negative, NaN, infinite, or null scores return `MISSING_OR_UNUSABLE_SCORE` with null composite score.
  3. **Name Match Evaluation**: Exact phrase match awards $+2.50d$. Partial token matches award $+1.00d$ per token. Synonyms award $+0.75d$. Total name boost is bounded at $2.50d$.
  4. **Industry Sector Evaluation**: Primary token matches against industry award $+1.50d$. Synonym matches award $+0.75d$. Total industry boost bounded at $2.25d$.
  5. **Location Alignment**: Token matches against location award $+0.50d$.
  6. **Description Match**: Token matches against public description award $+0.50d$.
  7. **Composite Score & Bounding**: $S_{\text{composite}} = \min(10000.0, S_{\text{base}} + B_{\text{name}} + B_{\text{industry}} + B_{\text{location}} + B_{\text{desc}})$.
  8. **Match Quality Tiering**:
     - `STRONG_QUERY_MATCH`: Name boost $\ge 2.00$ or industry boost $\ge 1.50$.
     - `PARTIAL_QUERY_MATCH`: Any boost $> 0.0$.
     - `WEAK_OR_BROAD_MATCH`: Valid base score without additional boost.

---

## 3. Document Ranking Architecture

* **Policy ID**: `DOCUMENT_QUERY_RELEVANCE_V1`
* **Scoring Pipeline**:
  1. **Tenant Isolation Guard**: Verify `companyId == effectiveTenantId`. Cross-tenant hits return `MISSING_OR_UNUSABLE_SCORE` with null composite score.
  2. **Lifecycle Eligibility Guard**: Verify `isActive == true`. Inactive documents return `MISSING_OR_UNUSABLE_SCORE` with null composite score.
  3. **Retrieval Score Sanitization**: Base score validated. Missing/invalid scores return null composite score.
  4. **Title Match Evaluation**: Exact phrase match awards $+2.50d$. Token match awards $+1.00d$ per token. Synonym awards $+0.75d$. Bounded at $2.50d$.
  5. **Category Match Evaluation**: Token or synonym match against `documentCategory` awards $+1.50d$.
  6. **Filename Match Evaluation**: Token match against `originalFilename` awards $+1.00d$.
  7. **Composite Score & Bounding**: $S_{\text{composite}} = \min(10000.0, S_{\text{base}} + B_{\text{title}} + B_{\text{category}} + B_{\text{filename}})$.
  8. **Match Quality Tiering**:
     - `STRONG_QUERY_MATCH`: Title boost $\ge 2.00$ or category boost $\ge 1.50$.
     - `PARTIAL_QUERY_MATCH`: Any boost $> 0.0$.
     - `WEAK_OR_BROAD_MATCH`: Valid base score without additional boost.

---

## 4. Deterministic Tie-Breaking & Explicit Sort Preservation

* When sorting by `relevance` (or default): Equal composite scores tie-break deterministically using `id ASC`.
* When an explicit user sort is selected (e.g. `active_jobs_desc`, `title_asc`, `date_desc`, `file_size_desc`):
  `SearchRelevanceRankingEngine` records `explicitSortPreserved = true` and preserves the order established by the underlying comparator.

