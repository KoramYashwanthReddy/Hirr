# HUSP Module 43 — Search Cache Policy Matrix

## 1. Overview

Different search operations possess distinct staleness tolerances, access profiles, and computational overheads. Module 43 defines explicit caching policies across every search operation and entity category.

---

## 2. Policy Matrix by Search Operation

| Operation | HTTP Endpoint | Cached? | Default TTL | Invalidation Triggers | Security Requirements |
| :--- | :--- | :---: | :---: | :--- | :--- |
| **Unified Search** | `POST /api/v1/search` | **Yes** | 300 seconds (5 min) | Entity CRUD, status change, policy change, admin eviction | Pre-read criteria validation, tenant check, authTier fingerprinting |
| **Search Facets** | `GET /api/v1/search/facets` | **Yes** | 600 seconds (10 min) | Any entity creation or status change in tenant scope | `assertFacetAccess(companyId, principal)` |
| **Autocomplete Typeahead** | `GET /api/v1/search/autocomplete` | **Yes** | 300 seconds (5 min) | Domain entity index updates | Public / User / Recruiter tier isolation |
| **Query Suggestions** | `GET /api/v1/search/suggestions` | **Yes** | 300 seconds (5 min) | Search history purge or ingestion updates | Tenant scope verification |
| **Recent Searches** | `GET /api/v1/search/recent` | **No** | 0s (Live Read) | N/A (Always Authoritative from Postgres DB) | Strict user authentication (`principal.getId()`) |
| **Save Recent Search** | `POST /api/v1/search/recent` | **No** | Mutation | User-level history insert | Strict user authentication |
| **Clear Recent Searches**| `DELETE /api/v1/search/recent`| **No** | Mutation | Purges user history records in Postgres | Strict user authentication |
| **Governance Policies** | `GET /api/v1/search/admin/governance/policies` | **No** | Live Read | N/A (Authoritative from Postgres/InMemory) | Platform Admin role (`ADMIN`, `SUPER_ADMIN`) |
| **Cache Metrics** | `GET /api/v1/search/admin/cache/metrics` | **No** | Live Read | N/A (Live atomic metric counters) | Platform Admin role (`ADMIN`, `SUPER_ADMIN`) |

---

## 3. Policy Matrix by Search Domain

| Domain | Entity Type Code | Partitioning Scope | Default TTL | CDC Topic Trigger | Invalidation Scope |
| :--- | :--- | :--- | :---: | :--- | :--- |
| **Job Requisitions** | `job` | Global & Tenant-partitioned | 300s | `husp.events.jobs.v1` | `evictByDomain("job", tenantId)` & `evictByTenant(tenantId)` |
| **Candidate Profiles** | `candidate` | Recruiter/Admin Tenant | 180s | `husp.events.candidates.v1` | `evictByDomain("candidate", tenantId)` & `evictByTenant(tenantId)` |
| **Companies** | `company` | Global & Tenant-partitioned | 600s | `husp.events.companies.v1` | `evictByDomain("company", tenantId)` |
| **Recruitment Documents** | `document` | Tenant-isolated | 300s | `husp.events.content.v1` | `evictByDomain("document", tenantId)` & `evictByTenant(tenantId)` |
| **Recruitment Content** | `content` | Tenant-isolated | 300s | `husp.events.content.v1` | `evictByDomain("content", tenantId)` & `evictByTenant(tenantId)` |

---

## 4. Authorization Tier Mapping

Each cache key partitions results into four distinct, non-overlapping authorization tiers:

1. **`PUBLIC`**: Unauthenticated public callers searching public jobs and companies.
2. **`USER`**: Authenticated job seekers or individual users accessing general searches.
3. **`RECRUITER`**: Recruiters, hiring managers, company administrators, and company owners accessing company-scoped candidates, applications, and documents.
4. **`ADMIN`**: Platform super-administrators accessing cross-tenant diagnostic queries, benchmarks, and platform-wide configurations.

