# Module 37: Endpoint Authorization Matrix

## 1. Overview
This matrix details all active HTTP endpoints in `hyrrapp-search-service`, their required authentication context, role constraints, tenant evaluation rules, and verification evidence.

## 2. Endpoint Security Mapping

| Endpoint | Method | Required Roles | Tenant Scoping | Unauthenticated Behavior | Tested Status |
|---|---|---|---|---|---|
| `/api/v1/search` | POST | None (for public entities); Recruiter/Admin for CANDIDATE, DOCUMENT | Principal's `companyId` strictly enforced; client override fails closed | 200 OK for Job/Company; 403 Forbidden for Candidate/Document | **VERIFIED** |
| `/api/v1/search` | GET | None (for public entities); Recruiter/Admin for CANDIDATE | Excludes candidates for non-recruiters; 403 if category=CANDIDATES | 200 OK (candidates omitted from data & grand total); 403 if category=CANDIDATES | **VERIFIED** |
| `/api/v1/search/jobs` | GET | None (Public) | Optional public company filter | 200 OK | **VERIFIED** |
| `/api/v1/search/companies` | GET | None (Public) | None | 200 OK | **VERIFIED** |
| `/api/v1/search/candidates` | GET | `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`, `SUPER_ADMIN`, `INTERNAL_SERVICE` | Candidate talent pool | 403 Forbidden | **VERIFIED** |
| `/api/v1/search/facets` | GET | None if `companyId` is null; Matching company or Platform Admin if `companyId` is set | Scoped to requested company | 200 OK (global facets); 403 Forbidden if `companyId` specified | **VERIFIED** |
| `/api/v1/search/autocomplete` | GET | None (for Job/Company); Recruiter/Admin for Candidate; Tenant-scoped for Document | Autocomplete cache partitioned by tenant & candidate access | 200 OK (Job/Company only); 403 Forbidden if domain=candidate | **VERIFIED** |
| `/api/v1/search/suggestions` | GET | None | Candidate suggestions omitted for non-recruiters | 200 OK (Candidate suggestions excluded) | **VERIFIED** |
| `/api/v1/search/recent` | GET | Authenticated User | Scoped strictly to authenticated `principal.id` | 403 Forbidden (Spring Security + Controller fail-closed) | **VERIFIED** |
| `/api/v1/search/recent` | POST | Authenticated User | Scoped to authenticated user and tenant | 403 Forbidden | **VERIFIED** |
| `/api/v1/search/recent/{id}` | DELETE | Authenticated User | Must match `principal.id` (IDOR defense) | 401/403 Forbidden | **VERIFIED** |
| `/api/v1/search/recent` | DELETE | Authenticated User | Clears only authenticated user's history | 403 Forbidden | **VERIFIED** |
| `/api/v1/search/popular` | GET | None | Tenant-scoped if authenticated; platform global if null | 200 OK | **VERIFIED** |
| `/api/v1/search/query-suggestions` | GET | None | Blends user-scoped recent, tenant-popular, and public queries | 200 OK | **VERIFIED** |
| `/api/v1/search/admin/ranking/**` | ANY | `ADMIN`, `SUPER_ADMIN`, `SUPERADMIN` | Platform administration | 403 Forbidden | **VERIFIED** |
| `/api/v1/search/admin/ranking/benchmark/**` | ANY | `ADMIN`, `SUPER_ADMIN`, `SUPERADMIN` | Platform administration | 403 Forbidden | **VERIFIED** |
| `/internal/v1/search/**` | ANY | `ROLE_INTERNAL_SERVICE` | Internal service key (`X-Internal-Service-Key`) | 403 Forbidden | **VERIFIED** |

