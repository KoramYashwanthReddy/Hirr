# Role-Based Access Control and Tenant Isolation Acceptance Report

## 1. Multi-Tenant Boundary Model
In HirrApp, multi-tenancy is enforced on the server side using the principle of **Zero Trust in Client Parameters**:
* The client's authenticated identity (`SearchPrincipal`) provides the authoritative `companyId`.
* Query parameters such as `?tenantId=...` or `?companyId=...` submitted by clients are validated against `principal.getCompanyId()`.
* Any discrepancy triggers an immediate `AccessDeniedException` and security warning log.

## 2. Role-Based Search Matrix
| Role | Job Search | Company Search | Candidate Search | Document Search | Facet Inspection |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Anonymous / Public** | Allowed | Allowed | Denied (401) | Denied (401) | Global facets only |
| **Candidate / Jobseeker** | Allowed | Allowed | Denied (403) | Denied (403) | Global facets only |
| **Recruiter / Hiring Manager** | Allowed | Allowed | Allowed | Allowed (Own Tenant) | Own tenant facets |
| **Company Admin / Owner** | Allowed | Allowed | Allowed | Allowed (Own Tenant) | Own tenant facets |
| **Platform Administrator** | Allowed | Allowed | Allowed | Allowed (Any Tenant) | Multi-tenant inspection |

## 3. Negative Security Testing Results
1. **Cross-Tenant Facet Aggregation**:
   * Recruiter belonging to Company 100 requests facets for Company 200: **BLOCKED with 403 Forbidden** (`TC-58-04`).
2. **Tenant Parameter Spoofing**:
   * Recruiter with Company ID 50 supplies `tenantId=999` in request payload: **BLOCKED with 403 Forbidden** (`TC-58-03`).
3. **Document Filter Override**:
   * Recruiter supplies filter parameter `companyId: 999` while belonging to Company 20: **BLOCKED with 403 Forbidden** (`TC-58-05`).
4. **Candidate Domain Probe**:
   * Unauthenticated client or candidate role queries candidate search: **BLOCKED with 401 / 403** (`TC-58-01`, `TC-58-02`).

## 4. Tenant Isolation Acceptance Verdict
* **Gate G-06 Status**: **PASS**
* Multi-tenant boundaries and role-based permissions are enforced strictly on the backend across all search endpoints, queries, facets, and caches.

