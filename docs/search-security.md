# MODULE 39 — SEARCH SERVICE SECURITY, RBAC & PRIVACY BOUNDARIES

## 1. Authentication & Identity Propagation

`hyrrapp-search-service` enforces stateless authentication using HMAC-SHA256 JWT tokens issued by the Identity Service.
* **Public Search Surface**:
  * `GET /api/v1/search`
  * `GET /api/v1/search/jobs`
  * `GET /api/v1/search/companies`
  * `GET /api/v1/search/facets`
  * `GET /api/v1/search/suggestions`
  * Public requests execute without requiring a bearer token. They receive only public, active jobs and verified company profiles.
* **Talent Discovery Surface**:
  * `GET /api/v1/search/candidates` requires an authenticated JWT principal bearing one of:
    * `ROLE_RECRUITER`
    * `ROLE_COMPANY_ADMIN`
    * `ROLE_COMPANY_OWNER`
    * `ROLE_ADMIN`
    * `ROLE_SUPER_ADMIN`
    * `ROLE_INTERNAL_SERVICE`
  * Candidate users or unauthenticated callers receive `403 Forbidden`.
* **Recent Search History**:
  * `GET /api/v1/search/recent`, `POST /api/v1/search/recent`, `DELETE /api/v1/search/recent` require an authenticated caller.
  * Queries and history entries are strictly isolated by `userId` derived from the verified JWT claims, preventing cross-user history leakage.
* **Internal Ingestion & Admin Operations**:
  * `/internal/v1/search/**` requires `X-Internal-Service-Key` header with `ROLE_INTERNAL_SERVICE` authorization. Direct public exposure is blocked at the API Gateway.

---

## 2. Candidate Privacy & Data Minimization

1. **Profile Privacy Flag Filtering**:
   * Search queries for candidates enforce `searchable = true` and `public_profile = true`.
   * Candidates who mark their profiles as stealth/private or disable recruiter discovery are omitted from search results and autocomplete suggestions.
2. **Zero Sensitive Document Exposure**:
   * Resumes, CVs, portfolio documents, and uploaded files managed by Document Storage (Module 47) are **never** indexed in search projections.
   * Search responses return only structured summary metadata (e.g. `fullName`, `headline`, `location`, `skills`, `experienceYears`).
   * Access to complete candidate resumes requires an explicit candidate-authorized application workflow through the Applications Service.
3. **No Private Contact Leakage**:
   * Personal phone numbers, home addresses, compensation expectations, and confidential recruiter evaluation notes are excluded from search projections.

---

## 3. Query Injection & Denial-of-Service Defenses

* **DSL Injection Prevention**:
  * The search service does not accept arbitrary Elasticsearch DSL or SQL fragments from untrusted clients.
  * All user input parameters (`q`, `workMode`, `employmentType`, `location`, etc.) are validated, normalized, and bound to controlled query builder methods.
* **Bounded Pagination**:
  * Requested page sizes are clamped to `maxPageSize = 50` (default: `20`).
  * Unbounded scroll or deep pagination offsets are capped to prevent memory exhaustion.
* **Gateway Edge Rate Limiting**:
  * Configured in `hyrrapp-gateway` under the dedicated `search` tier: 30 requests/minute, burst limit of 45.
