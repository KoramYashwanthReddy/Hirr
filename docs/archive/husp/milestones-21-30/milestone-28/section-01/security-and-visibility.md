# HUSP Module 28 — Security and Visibility Report

## 1. Multi-Tenant Isolation Controls

### 1.1 Document Multi-Tenant Boundary Enforcement
Recruitment documents contain sensitive organizational assets (e.g. candidate resumes, internal evaluation matrices, offer letter templates, internal compliance policies).

Enforcement operates at three independent layers:
1. **Query Construction (`OpenSearchMultiFieldQueryBuilder`)**:
   Mandates server-side `effectiveTenantId` filter (`term("companyId", tenantId)`). If no valid tenant context is supplied, document retrieval is rejected with `AccessDeniedException`.
2. **Hit Mapping (`OpenSearchHitResultMapper`)**:
   Validates each OpenSearch hit against `requiredTenantId`. Cross-tenant hits are logged and omitted from mapped DTO lists.
3. **Relevance Strategy (`DocumentRelevanceRankingStrategy`)**:
   Before scoring, verifies `criteria.getEffectiveTenantId().equals(dto.getCompanyId())`. Any mismatched document receives a `null` composite score and `MISSING_OR_UNUSABLE_SCORE` tier, preventing cross-tenant information leakage or rank inflation.

---

## 2. Commercial Neutrality Guarantees

In accordance with HirrApp HUSP principles, search rankings represent organic query relevance:
* **No Sponsored Results**: There are no paid placements or sponsored listings.
* **No Tier-Based Boosts**: Premium subscription tiers (e.g. Enterprise, Scale) do not boost company or document ranking.
* **No Verified Badge Boost**: Verification status indicates identity authenticity, not search priority.
* **No Popularity Bias**: `activeJobsCount` is excluded from relevance score computation.

---

## 3. Candidate Privacy Guarantees

When recruitment documents reference candidates (e.g. attached CVs):
* Candidate personal identifying information (PII) is not utilized for ranking boosts.
* Candidate identifiers (`candidateId`) are excluded from query-matching algorithms.
* Document access requires verified recruiter/admin authority for the tenant.

