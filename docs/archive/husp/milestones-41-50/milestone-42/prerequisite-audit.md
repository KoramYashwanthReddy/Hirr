# HirrApp Unified Search Platform (HUSP) — Module 42 Prerequisite Audit
## Cross-Role Search Permissions and Tenant Isolation Verification

### 1. Executive Summary

This prerequisite audit establishes the baseline security posture, role definitions, tenant-isolation mechanisms, and search entry points across the HirrApp Unified Search Platform (HUSP) prior to executing the comprehensive cross-role verification suite for Module 42.

Module 42 verifies that all authenticated roles receive strictly authorized search visibility, that organizational tenant boundaries are impervious to client manipulation, and that search metadata (totals, pagination, facets, autocomplete, suggestions, snippets, and history) does not leak confidential data across role or tenant perimeters.

---

### 2. Repository & Git Status

- **Repository Root**: `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`
- **Active Branch**: Verified working branch with Modules 1 through 41 completed and verified.
- **Technology Baseline**: Java 21 LTS, Spring Boot 3.4.1, Spring Security 6, Maven multi-module architecture, Vanilla ES modules frontend.
- **Microservices Evaluated**:
  - `services/hyrrapp-search-service`: Unified search query planning, autocomplete, indexing, ranking configuration, validation, and centralized authorization (`DefaultSearchAuthorizationService`).
  - `services/hyrrapp-company-service`: Company membership, roles (`CompanyRole`), organization tenancy.
  - `services/hyrrapp-interview-service`: Interview evaluator access guards (`InterviewAccessGuard`).
  - `services/hyrrapp-gateway`: Gateway route definitions for `/api/v1/search/**`.
  - `frontend/app/`: Role-specific workspaces (`user`, `recruiter`, `hiring-manager`, `interviewer`, `company-admin`, `company-owner`, `superadmin`).

---

### 3. Review of Preceding Module Reports (Modules 1–41)

The audit verified implementation evidence and test results across key preceding modules:

1. **Module 1 (Repository Audit & Architecture Discovery)**:
   - Established that PostgreSQL is authoritative for business entities, ownership, and memberships. OpenSearch is a derived index representation. Redis is ephemeral.
2. **Module 6 & 11 (Search Document Models & Multi-Tenant Index Lifecycle)**:
   - Defined 4 canonical index families: `CANDIDATE`, `JOB`, `COMPANY`, `DOCUMENT`.
   - Verified that `JOB` and `DOCUMENT` are tenant-scoped (`shared_tenant_aware`), while `COMPANY` and `CANDIDATE` have global public discovery flags with tenant-scoped private fields.
3. **Module 17 (Search Data Validation & Consistency)**:
   - Confirmed `TenantIsolationValidator` verifying that indexed documents carry valid `tenantId` and `companyId` attributes matching authoritative DB state.
4. **Module 18, 22, 23 (Unified Search API, Pagination, Sorting, Facets, Blending)**:
   - Standardized `POST /api/v1/search` with `UnifiedSearchRequestValidator` validating filters, entity allowlists, and deep-pagination limits.
5. **Module 32 & 33 (Autocomplete, Recent Searches, Popular Queries, Suggestions)**:
   - Verified `SearchAutocompleteEngine` delegating to `DefaultSearchAuthorizationService` for candidate domain checks.
   - Verified user-isolated search history in `DefaultSearchHistoryService`.
6. **Module 37 (Central Search Authorization and Permission Enforcement)**:
   - Delivered `DefaultSearchAuthorizationService`:
     - `assertDomainAccess(domain, principal)`
     - `resolveEffectiveTenantId(clientRequestedTenantId, principal)`
     - `validateTenantFilterBoundaries(filterMap, entities, principal)`
     - `assertFacetAccess(requestedCompanyId, principal)`
     - `sanitizeSnippet(snippet, domain, principal)`
7. **Modules 38, 39, 40 (Role-Aware Search Experiences)**:
   - Module 38: Candidate & General User discovery (public jobs/companies; 403 on candidate pool).
   - Module 39: Recruiter & Hiring Manager experience (candidate search, shortlisting, match score pills).
   - Module 40: Interviewer, Company Admin, and Company Owner experience (Interviewer assigned interview search; Company Admin/Owner full tenant talent search; requisition URL resolution).
8. **Module 41 (Platform Administration, Audit, and Search Governance)**:
   - Secured `/api/v1/search/admin/**` for `ROLE_ADMIN`, `ROLE_SUPERADMIN`, and `ROLE_SUPER_ADMIN`; verified that company-level roles receive HTTP 403 Forbidden.

---

### 4. Actual Roles and Authorities Inventory

Through inspection of `CompanyRole.java`, `SearchPrincipal.java`, and `DefaultSearchAuthorizationService.java`:

| Role Identifier | Authority String | Organization Relationship | Permitted Search Domains | Administrative Privileges |
|---|---|---|---|---|
| **Anonymous / Unauthenticated** | `null` | None | `JOB` (Public), `COMPANY` (Public) | None |
| **Candidate / General User** | `ROLE_USER`, `ROLE_CANDIDATE` | Individual account | `JOB` (Public), `COMPANY` (Public) | None |
| **Interviewer** | `ROLE_INTERVIEWER` | Company Member (`companyId`) | `JOB` (Public), `COMPANY` (Public), Assigned Interviews (via interview service) | None (Talent & Document search forbidden) |
| **Recruiter** | `ROLE_RECRUITER` | Company Member (`companyId`) | `JOB`, `COMPANY`, `CANDIDATE` (Tenant), `DOCUMENT` (Own tenant) | Recruiter workspace sourcing & shortlisting |
| **Hiring Manager** | `ROLE_HIRING_MANAGER` | Company Member (`companyId`) | `JOB`, `COMPANY`, `CANDIDATE` (Tenant), `DOCUMENT` (Own tenant) | Departmental requisition review |
| **Company Administrator** | `ROLE_COMPANY_ADMIN` | Company Admin (`companyId`) | `JOB`, `COMPANY`, `CANDIDATE` (Tenant), `DOCUMENT` (Own tenant) | Company requisition & candidate management |
| **Company Owner** | `ROLE_COMPANY_OWNER` | Company Owner (`companyId`) | `JOB`, `COMPANY`, `CANDIDATE` (Tenant), `DOCUMENT` (Own tenant) | Full organization oversight & billing |
| **Platform Administrator** | `ROLE_ADMIN`, `ROLE_SUPERADMIN` | Platform Scope (`companyId = null`) | `JOB`, `COMPANY`, `CANDIDATE` (Global), `DOCUMENT` (Global) | Platform governance, index provisioning, policy reset, audit logs |

---

### 5. Existing Search Surfaces Inventory

1. **Unified Search Boundary**: `POST /api/v1/search`
2. **Legacy & Global Discovery**: `GET /api/v1/search` (`?category=jobs|companies|candidates`)
3. **Domain-Specific Discovery Endpoints**:
   - `GET /api/v1/search/jobs` (Public)
   - `GET /api/v1/search/companies` (Public)
   - `GET /api/v1/search/candidates` (Protected by `@PreAuthorize`)
4. **Autocomplete & Typeahead**: `GET /api/v1/search/autocomplete` (`?q=...&domain=...`)
5. **Faceted Filtering & Aggregations**: `GET /api/v1/search/facets` (`?companyId=...`)
6. **Query Suggestions & Popular Queries**:
   - `GET /api/v1/search/popular`
   - `GET /api/v1/search/suggestions`
   - `GET /api/v1/search/query-suggestions`
7. **Search History**:
   - `GET /api/v1/search/recent`
   - `POST /api/v1/search/recent`
   - `DELETE /api/v1/search/recent`
   - `DELETE /api/v1/search/recent/{id}`
8. **Platform Governance Administration**:
   - `GET /api/v1/search/admin/governance/overview`
   - `GET /api/v1/search/admin/governance/policies`
   - `PUT /api/v1/search/admin/governance/policies`
   - `GET /api/v1/search/admin/governance/indices`
   - `POST /api/v1/search/admin/governance/indices/provision`
   - `POST /api/v1/search/admin/governance/policies/reset`
   - `GET /api/v1/search/admin/governance/audit-log`
9. **Ranking Administration**:
   - `GET /api/v1/search/admin/ranking/config`
   - `PUT /api/v1/search/admin/ranking/config`
   - `GET /api/v1/search/admin/ranking/feature-flags`
   - `PUT /api/v1/search/admin/ranking/feature-flags/{flagKey}`
   - `POST /api/v1/search/admin/ranking/reset`
   - `GET /api/v1/search/admin/ranking/audit-log`
10. **Relevance Benchmark Administration**:
    - `POST /api/v1/search/admin/ranking/benchmark/run`
    - `GET /api/v1/search/admin/ranking/benchmark/latest`
    - `GET /api/v1/search/admin/ranking/benchmark/history`

---

### 6. Authorization Enforcement Request Flow

```
1. HTTP Request arrives at Gateway / Controller
2. SearchJwtAuthenticationFilter validates JWT token and resolves SearchPrincipal
3. SearchSecurityConfiguration evaluates URL pattern rules (.requestMatchers)
4. Controller method security evaluates @PreAuthorize annotations
5. UnifiedSearchRequestValidator executes:
   - enforceDomainAuthorization: calls authorizationService.assertDomainAccess(entities, principal)
   - resolveAndValidateTenantContext:
       - calls authorizationService.resolveEffectiveTenantId(requestedTenantId, principal)
       - calls authorizationService.validateTenantFilterBoundaries(filterMap, entities, principal)
6. DefaultSearchQueryPlanner checks isPrivilegedRole for candidate entity query planning
7. OpenSearch / LocalProjectionSearchEngine applies mandatory tenant filter (term: companyId = effectiveTenantId)
8. Facet extraction calls authorizationService.assertFacetAccess(requestedCompanyId, principal)
9. Snippet generation calls authorizationService.sanitizeSnippet(snippet, domain, principal)
10. Final ApiResponse<T> returned to client
```

---

### 7. Planned Module 42 Verification Approach

1. **Cross-Role Matrix Documentation (`cross-role-permission-matrix.md`)**:
   - Map all 7 role personas against all 4 search domains and all 10 search surfaces.
2. **Tenant Isolation Verification (`tenant-isolation-review.md`)**:
   - Document cross-tenant attack scenarios, client tenant spoofing rejection, and filter boundary validation.
3. **Search Metadata Security Review (`search-metadata-security-review.md`)**:
   - Document verification of counts, facets, autocomplete, suggestions, snippets, and history isolation.
4. **Authorization Consistency Review (`authorization-consistency-review.md`)**:
   - Compare strong vs. weak search surfaces (e.g. unified search vs. domain endpoints vs. autocomplete vs. facets).
5. **Comprehensive Integration Testing**:
   - Implement `CrossRoleSearchAuthorizationIntegrationTest.java` in `hyrrapp-search-service` testing the full matrix.
   - Implement `module42-cross-role-search-verification.test.mjs` in frontend test suite.
   - Verify all existing and new tests pass with 0 regressions.

