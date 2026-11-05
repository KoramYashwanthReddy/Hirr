# HirrApp Unified Search Platform (HUSP) — Module 42
## Authorization Consistency and Cross-Surface Architectural Review

### 1. Architectural Philosophy: Defense in Depth

The Hirr Unified Search Platform (HUSP) rejects brittle single-point authorization. Instead, search access security is enforced across three sequential, mutually independent architectural layers:

```
[ HTTP Inbound Request ]
         │
         ▼
[ Layer 1: Spring Security Filter Chain (SearchSecurityConfiguration) ]
   • URL pattern matching & HTTP method restrictions
   • JWT extraction & signature verification (SearchJwtAuthenticationFilter)
   • Internal service token verification (InternalSearchAuthFilter)
         │
         ▼
[ Layer 2: Request Validation & Domain Enforcement (UnifiedSearchRequestValidator) ]
   • enforceDomainAuthorization(requestedEntities, principal)
   • resolveAndValidateTenantContext(requestedTenantId, filters, principal)
   • Query normalizer & OpenSearch DSL injection neutralization
         │
         ▼
[ Layer 3: Query Execution & Storage Adapter (DefaultSearchQueryPlanner / Adapter) ]
   • Mandatory tenant filter injection on tenant-isolated domains
   • Snippet & highlight PII sanitization (DefaultSearchAuthorizationService)
   • Storage-level candidate & document repository tenant isolation
```

---

### 2. Consistency Across 10 Search Access Surfaces

HUSP maintains 10 search surfaces. Consistency across all 10 was audited and verified in Module 42:

1. **Unified Search (`POST /api/v1/search`)**:
   - Accepts multi-domain requests. Validates caller authorization against all requested entity types. If any requested entity is restricted (e.g. `CANDIDATE` or `DOCUMENT`) and caller lacks required role, request fails closed with HTTP 403.
2. **Domain Search (`GET /api/v1/search/candidates`)**:
   - Protected by Spring Security URL rule `.hasAnyRole("RECRUITER", "COMPANY_ADMIN", "COMPANY_OWNER", "ADMIN", "SUPER_ADMIN", "INTERNAL_SERVICE")`. All unprivileged roles fail with HTTP 403 before controller dispatch.
3. **Public Domain Search (`GET /api/v1/search/jobs`, `/companies`)**:
   - Publicly accessible to unauthenticated callers and all roles.
4. **Autocomplete & Typeahead (`GET /api/v1/search/autocomplete`)**:
   - Domain filter validated against caller privileges. Unauthenticated/unprivileged requests for `candidate` domain throw HTTP 403. Omitted domain requests filter out candidate and document suggestions server-side.
5. **Facets & Aggregations (`GET /api/v1/search/facets`)**:
   - Global facets are public. Company-specific facets (`?companyId=XYZ`) strictly require caller membership or platform admin role; cross-company requests return HTTP 403.
6. **Query Suggestions & Popular Searches (`/api/v1/search/popular`, `/query-suggestions`)**:
   - Aggregations only index sanitized, public queries. No PII or internal company keywords are leaked.
7. **Search History (`GET /api/v1/search/recent`)**:
   - Requires valid JWT. Results are isolated strictly by `userId`.
8. **Snippets & Highlights (`sanitizeSnippet`)**:
   - Contact PII (email, phone) is redacted with `[REDACTED_EMAIL]` and `[REDACTED_PHONE]` for public and unprivileged callers. Preserved only for verified recruiters and platform administrators.
9. **Requisition Management & Navigation URL Routing**:
   - Frontend and backend agree on role-tailored links: Company Owner to `/app/company-owner/...`, Company Admin to `/app/company-admin/...`, Recruiter to `/app/recruiter/...`.
10. **Platform Governance Administration (`/api/v1/search/admin/governance/**`)**:
    - Protected by both Spring Security matcher `.hasAnyRole("ADMIN", "SUPER_ADMIN", "SUPERADMIN")` and `@PreAuthorize`. All other roles receive HTTP 403.

---

### 3. Fail-Closed Guarantees
* When in doubt, HUSP fails closed:
  - If a token is expired, corrupted, or unsigned: Treated as unauthenticated; restricted endpoints return 401/403.
  - If `principal` is null on a restricted operation: Returns 403 immediately.
  - If `companyId` is missing for document domain search: Returns 403 immediately.
  - If `tenantId` is spoofed in payload: Returns 403 immediately.
  - If an unexpected error occurs during authorization checks: Spring Security denies access.

