# HUSP Module 27 — Lifecycle, Visibility, and Security

**Module:** 27 of 60  
**Phase:** 5 — Enterprise Relevance and Ranking  

---

## 1. Verified Job Lifecycle States and Eligibility Rules

- **Authoritative Lifecycle States (`JobSearchProjection.status` / `attributes.status`)**:
  - `ACTIVE`: Eligible for public job search retrieval and relevance ranking.
  - `CLOSED` / `INACTIVE` / `DRAFT`: Ineligible for public job search results.
- **Defense-in-Depth Enforcement**:
  1. **Retrieval Layer**: `OpenSearchMultiFieldQueryBuilder` enforces `visibility == "PUBLIC"`, `attributes.status == "active"`, and `visibility != "DELETED"`; `LocalProjectionSearchEngine.searchJobs` queries `jobRepository.findByStatus("ACTIVE")`.
  2. **Ranking Layer (`JobRelevanceRankingStrategy`)**: Explicitly verifies `dto.getStatus()`; if a non-blank status is anything other than `"ACTIVE"`, `evaluateJob` returns `compositeScore = null` (`MISSING_OR_UNUSABLE_SCORE`) so an ineligible job can never receive a relevance boost.

---

## 2. Authorization, Tenant Isolation, and Commercial Neutrality

- **Tenant Isolation**: When a `companyId` filter or tenant scope is active, filtering occurs in the retrieval layer prior to ranking. Client-supplied parameters cannot override server-side security principals.
- **Commercial Neutrality**: Zero monetized, subscription-tier, sponsored, or paid-promotion signals exist or are permitted in `JobRelevanceRankingStrategy`.
- **Candidate Privacy**: Job ranking operates strictly on the user's search query and the job requisition document — never on private candidate profiles or demographic characteristics.

