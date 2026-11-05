# Module 20 — Tenant, Visibility, and Privacy Safeguards

## 1. Server-Side Tenant Isolation (`AC-09`)
- `ValidatedSearchCriteria.effectiveTenantId` is derived exclusively from `SearchPrincipal.getCompanyId()` (or an authorized platform administrator override).
- For `SearchEntityType.DOCUMENT` (`IndexFamily.DOCUMENT`, `tenantScoped = true`):
  - `OpenSearchMultiFieldQueryBuilder` enforces that non-platform-admin callers have a non-null `effectiveTenantId` (throwing `AccessDeniedException` -> HTTP `403 Forbidden` if missing).
  - Appends a mandatory `term` filter `companyId = String.valueOf(effectiveTenantId)` to the OpenSearch query.
  - `OpenSearchHitResultMapper.mapDocumentHits(...)` enforces a secondary post-retrieval check discarding any hit whose `doc.getCompanyId()` does not match `requiredTenantId`.

## 2. Visibility and Eligibility Filters (`AC-10`)
- **All Domains**: `must_not` filter excludes `visibility = "DELETED"`.
- **`JOB`**: Enforces `visibility = "PUBLIC"` and `attributes.status = "active"`.
- **`COMPANY`**: Enforces `visibility = "PUBLIC"` and `attributes.status = "active"`.
- **`CANDIDATE`**: Requires recruiter/admin role (`ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, `ROLE_INTERNAL_SERVICE`) and enforces `visibility = "PUBLIC"`, `attributes.searchable = true`, and `attributes.publicProfile = true` both in the OpenSearch filter clause and in `OpenSearchHitResultMapper.mapCandidateHits(...)`.
- **`DOCUMENT`**: Requires recruiter/admin role + matching tenant `companyId`, and enforces `attributes.isActive = true` and `visibility IN ["PUBLIC", "COMPANY_INTERNAL"]`.

## 3. Privacy & `_source` Minimization (`AC-11`, `AC-15`)
- `SearchRequest.source(...)` restricts returned fields to `SearchableFieldCatalog.getSourceIncludes(entityType)`.
- Internal attributes (`attributes.fileChecksum`, `attributes.ownerId`), raw `SearchDocumentEnvelope` metadata, and physical OpenSearch index names (`hirrapp_*_v1`) are never exposed in public result DTOs or error payloads.

