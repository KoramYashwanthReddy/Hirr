# HirrApp Unified Search Platform (HUSP) — Module 42
## Tenant Isolation and Multi-Tenant Security Architecture Review

### 1. Architectural Scope & Mandate

The Hirr Unified Search Platform (HUSP) provides unified multi-domain retrieval across four primary business entities: `JOB`, `COMPANY`, `CANDIDATE`, and `DOCUMENT`. Because HirrApp operates as an enterprise multi-tenant recruitment platform, tenant data separation is a tier-0 security requirement.

Module 42 systematically audits and verifies the tenant isolation controls governing search query submission, index routing, facet calculation, candidate retrieval, and recruitment document access.

---

### 2. Tenant Context Resolution & Boundary Enforcement

#### 2.1 Principal Authority as Sole Source of Truth
In HUSP, client-provided tenant identifiers (e.g. `tenantId` in request bodies or query parameters) are **never trusted implicitly**. The authoritative server-side boundary is resolved by `DefaultSearchAuthorizationService.resolveEffectiveTenantId`:

1. **Unauthenticated Requests**:
   - If `clientRequestedTenantId != null`: **Rejected immediately** with `AccessDeniedException` (HTTP 403 Forbidden). Unauthenticated clients cannot assert or request any tenant context.
   - If `clientRequestedTenantId == null`: Permitted to execute public domain queries (`JOB`, `COMPANY`) with global visibility.
2. **Authenticated Tenant Members (Recruiter, Hiring Manager, Company Admin, Company Owner, Interviewer)**:
   - The user's authenticated `companyId` (extracted directly from the signed JWT subject claims) is binding.
   - If `clientRequestedTenantId != null` and does not match `principal.getCompanyId()`: **Rejected immediately** with `AccessDeniedException` (HTTP 403 Forbidden). Client spoofing attempts are logged as security violations.
   - The effective tenant ID is deterministically set to `principal.getCompanyId()`.
3. **Platform Administrators (`ROLE_ADMIN`, `ROLE_SUPERADMIN`, `ROLE_SUPER_ADMIN`)**:
   - Administrators may inspect or query specific tenant contexts by passing `tenantId`.
   - If omitted, platform administrators operate across all permitted tenants or global scope.

---

### 3. Domain Isolation Model

| Domain | Isolation Model | Enforcement Mechanism | Failure Mode |
| :--- | :--- | :--- | :--- |
| **JOB** | Public / Global with Optional Tenant Filter | Read alias `hyrrapp_jobs_read_v1`. Public requisitions visible globally; company-specific jobs filterable. | Publicly readable |
| **COMPANY** | Public / Global Directory | Read alias `hyrrapp_companies_read_v1`. Public verified employer profiles. | Publicly readable |
| **CANDIDATE** | Platform Talent Pool (Privileged Access) | Read alias `hyrrapp_candidates_read_v1`. Accessible only by authorized recruitment roles (`RECRUITER`, `HIRING_MANAGER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN`). | HTTP 403 Forbidden |
| **DOCUMENT** | Strict Tenant-Isolated | Read alias `hyrrapp_documents_read_v1`. Mandatory server-side tenant filter `attributes.tenantId` injected by query planner. Cross-tenant filter injection rejected. | HTTP 403 Forbidden |

---

### 4. Attack Scenarios and Verified Defenses

#### 4.1 Attack Scenario 1: Tenant ID Spoofing in Request Payload
* **Vector**: Recruiter belonging to Company 10 passes `POST /api/v1/search` with body `{"query": "architect", "tenantId": 999}`.
* **Defense**: `UnifiedSearchRequestValidator` invokes `authorizationService.resolveEffectiveTenantId(request.getTenantId(), principal)`.
* **Verification Outcome**: Mismatch between `principalCompanyId (10)` and `clientRequestedTenantId (999)` throws `AccessDeniedException("Access denied: client-supplied tenantId cannot override authenticated server-side tenant context")`. Returns HTTP 403 Forbidden.

#### 4.2 Attack Scenario 2: Unauthenticated Tenant Injection
* **Vector**: Unauthenticated caller issues `POST /api/v1/search` with body `{"query": "manager", "tenantId": 10}`.
* **Defense**: `authorizationService.resolveEffectiveTenantId` detects `principal == null` while `clientRequestedTenantId != null`.
* **Verification Outcome**: Throws `AccessDeniedException("Access denied: unauthenticated requests cannot specify a tenant context")`. Returns HTTP 403 Forbidden.

#### 4.3 Attack Scenario 3: Cross-Tenant Document Filter Injection
* **Vector**: Recruiter from Company 10 issues document search with explicit filter `{"field": "companyId", "operator": "EQ", "value": 999}`.
* **Defense**: `UnifiedSearchRequestValidator` executes `authorizationService.validateTenantFilterBoundaries(normalizedFilterMap, entities, principal)`.
* **Verification Outcome**: Detects filter `companyId=999` differs from `principalCompanyId=10`. Throws `AccessDeniedException("Access denied: filter companyId cannot override authenticated tenant boundary")`. Returns HTTP 403 Forbidden.

#### 4.4 Attack Scenario 4: Cross-Tenant Facet Aggregation Snooping
* **Vector**: Recruiter from Company 10 calls `GET /api/v1/search/facets?companyId=999` to probe salary bands, internal titles, and department distribution of a competing tenant.
* **Defense**: `GlobalSearchController` invokes `authorizationService.assertFacetAccess(companyId, principal)`.
* **Verification Outcome**: Evaluates `userCompanyId (10) != requestedCompanyId (999)` for non-platform-admin. Throws `AccessDeniedException("Access denied: insufficient permissions to access facets for company 999")`. Returns HTTP 403 Forbidden.

---

### 5. Conclusion
HUSP tenant isolation implements a strict **fail-closed, server-side validated** architecture. No client parameter can bypass the authenticated JWT context, and cross-tenant leakage across search hits, facet aggregations, typeahead suggestions, and document indexes is provably prevented.

