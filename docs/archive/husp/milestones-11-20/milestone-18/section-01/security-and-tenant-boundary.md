# Module 18 — Security and Tenant Boundary

## 1. Authentication Context (`SearchPrincipal`)
Every request to `POST /api/v1/search` passes through `SearchJwtAuthenticationFilter`.
- **Authenticated callers**: JWT claims (`userId`, `email`, `companyId`, `roles`) are extracted into an immutable `SearchPrincipal` stored in `SecurityContextHolder`.
- **Anonymous callers**: Allowed on `/api/v1/search` for public discovery of `JOB` and `COMPANY` entities (`SearchPrincipal.anonymous()`).

## 2. Role-Based Entity Type Access Control
`UnifiedSearchRequestValidator.enforceAuthorizationAndTenantBoundary(...)` enforces role-based access before any query execution:
- **Publicly searchable entity types**: `JOB`, `COMPANY`, `RECRUITMENT_CONTENT` (when public).
- **Restricted entity types**: `CANDIDATE` and `DOCUMENT`.
  - Require an authenticated `SearchPrincipal` with at least one privileged role: `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, or `ROLE_INTERNAL_SERVICE`.
  - Anonymous users or `ROLE_CANDIDATE` users requesting `CANDIDATE` or `DOCUMENT` receive HTTP `403 Forbidden` (`ACCESS_DENIED`).
- **Default Entity Types by Role**:
  - When `entityTypes` is omitted, anonymous and candidate callers default to `["job", "company"]`.
  - Privileged recruiter/admin callers default to `["job", "company", "candidate"]`.

## 3. Server-Side Tenant Isolation Boundary
- **Authoritative Tenant**: `ValidatedSearchCriteria.effectiveTenantId` is derived exclusively from `SearchPrincipal.getCompanyId()`.
- **Anti-Spoofing Enforcement**:
  - If an anonymous caller or a caller without a server-side `companyId` supplies `tenantId` in `UnifiedSearchRequest`, `UnifiedSearchRequestValidator` throws `AccessDeniedException` (HTTP `403 Forbidden`) unless the caller holds `ROLE_SUPER_ADMIN`, `ROLE_ADMIN`, or `ROLE_INTERNAL_SERVICE`.
  - If an authenticated tenant caller (`companyId = 42`) supplies a mismatched `tenantId` (e.g., `tenantId = 99`), `UnifiedSearchRequestValidator` immediately throws `AccessDeniedException` (HTTP `403 Forbidden`).
- **Index Abstraction**:
  - Clients can only specify logical entity codes (`job`, `company`, `candidate`, `document`, `content`). Physical OpenSearch index names (`hirrapp_jobs_v1`) and write aliases (`hirrapp_jobs_write`) are rejected by `UnifiedSearchRequestValidator`.

