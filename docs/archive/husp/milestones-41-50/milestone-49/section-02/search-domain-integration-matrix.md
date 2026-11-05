# Hirr Unified Search Platform (HUSP) — Module 49: Search Domain Integration Matrix

## 1. Domain Coverage Overview
HUSP coordinates search retrieval across 4 canonical search domains:
1. **JOB (`job`)**: Job listings, openings, employment attributes, compensation, requirements, and locations.
2. **COMPANY (`company`)**: Verified organizational profiles, industries, sizes, headquarters, and reputation signals.
3. **CANDIDATE (`candidate`)**: Verified applicant profiles, anonymized skill summaries, experience tiers, and candidate metadata.
4. **DOCUMENT (`document`)**: Internal recruitment documents, resumes, job specifications, and compliance records.

---

## 2. Cross-Domain Matrix

| Capability / Attribute | `JOB` Domain | `COMPANY` Domain | `CANDIDATE` Domain | `DOCUMENT` Domain |
|---|---|---|---|---|
| **Authoritative Source** | PostgreSQL `jobs` | PostgreSQL `companies` | PostgreSQL `candidates` | PostgreSQL `documents` |
| **Kafka CDC Topic** | `hyrrapp.search.cdc.jobs` | `hyrrapp.search.cdc.companies` | `hyrrapp.search.cdc.candidates` | `hyrrapp.search.cdc.documents` |
| **OpenSearch Index Alias** | `husp-job-search-v1` | `husp-company-search-v1` | `husp-candidate-search-v1` | `husp-document-search-v1` |
| **Index Sharding / Routing** | Global Sharded | Global Sharded | Tenant Routed (`routing=companyId`) | Tenant Routed (`routing=companyId`) |
| **Publicly Searchable?** | **YES** (`permitAll()`) | **YES** (`permitAll()`) | **NO** (Strictly RBAC & Tenant Gated) | **NO** (Strictly RBAC & Tenant Gated) |
| **Allowed Roles** | All Roles + Anonymous | All Roles + Anonymous | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN` | `RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN` |
| **Tenant Scope Enforcement** | Optional (Public jobs cross-tenant) | None (Public directory) | **Mandatory** (`tenantId = principal.companyId`) | **Mandatory** (`tenantId = principal.companyId`) |
| **Ranking Strategy** | `JobRelevanceRankingStrategy` | `CompanyRelevanceRankingStrategy` | `CandidateRelevanceRankingStrategy` | `DocumentRelevanceRankingStrategy` |
| **Autocomplete Allowed?** | **YES** (Public typeahead) | **YES** (Public typeahead) | Authenticated Recruiters Only | Authenticated Recruiters Only |
| **PII Redaction Level** | None (Public posting) | None (Public entity) | Strict Phone/Email Anonymization until unlocked | Full access-controlled content |

---

## 3. Cross-Domain Score Normalization and Deduplication
When multi-domain queries are executed via `POST /api/v1/search` (e.g. querying across both `JOB` and `COMPANY`):
1. **Raw Score Normalization**: OpenSearch BM25 scores vary significantly by index length and field weights. The `CrossDomainResultProcessor` normalizes BM25 scores to a bounded `[0.0, 1.0]` scale.
2. **Diversity Injection**: Prevents one domain with large document frequency from starving other domains. The diversifier ensures representation from all requested matching domains.
3. **Cross-Domain Deduplication**: Identical company IDs or job references across composite result sets are merged using authoritative canonical entity keys.

