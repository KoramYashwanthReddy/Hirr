# Module 37: Role and Permission Matrix

## 1. Role Classifications

The Hirr Unified Search Platform defines three functional role categories:

1. **Public / Unauthenticated**:
   * Anonymous callers without a valid JWT or credentials.
2. **Standard User / Candidate**:
   * `ROLE_USER`, `ROLE_CANDIDATE`.
   * Authenticated end users, job seekers, and individual profile owners.
3. **Recruiter / Tenant Administrator**:
   * `ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_COMPANY_OWNER`.
   * Authorized representatives of a tenant company with hiring and talent management privileges.
4. **Platform Administrator / System**:
   * `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`, `ROLE_SUPERADMIN`, `ROLE_INTERNAL_SERVICE`.
   * System-level operators and automated background ingestion pipelines with cross-tenant administrative authority.

---

## 2. Domain Permission Matrix

| Search Domain | Anonymous / Public | Standard User (`ROLE_USER`, `ROLE_CANDIDATE`) | Recruiter (`ROLE_RECRUITER`, `COMPANY_ADMIN`, `OWNER`) | Platform Admin (`ADMIN`, `SUPER_ADMIN`, `INTERNAL_SERVICE`) | Enforcement Mechanism |
|---|---|---|---|---|---|
| **Jobs (`JOB`)** | **Permitted** (Public active jobs) | **Permitted** (Public active jobs) | **Permitted** (All tenant & public jobs) | **Permitted** (Full platform visibility) | Lifecycle filter (`status=ACTIVE`) |
| **Companies (`COMPANY`)** | **Permitted** (Public directory) | **Permitted** (Public directory) | **Permitted** (Public directory) | **Permitted** (Full platform visibility) | Verified company filter |
| **Candidates (`CANDIDATE`)** | **Denied** (403 Forbidden) | **Denied** (403 Forbidden) | **Permitted** (Searchable talent pool) | **Permitted** (Full platform talent pool) | `SearchAuthorizationService.assertDomainAccess` |
| **Documents (`DOCUMENT`)** | **Denied** (403 Forbidden) | **Denied** (403 Forbidden) | **Permitted** (Scoped strictly to `companyId`) | **Permitted** (Tenant-scoped or platform-wide) | `SearchAuthorizationService.resolveEffectiveTenantId` + Query filter |
| **Recruitment Content (`CONTENT`)** | **Permitted** (Public content) | **Permitted** (Public content) | **Permitted** (Public content) | **Permitted** (Full platform visibility) | Content publish state filter |

---

## 3. Metadata and Operations Matrix

| Operation / Surface | Anonymous / Public | Standard User | Recruiter | Platform Admin | Enforcement |
|---|---|---|---|---|---|
| **Global Facets (`companyId == null`)** | **Permitted** | **Permitted** | **Permitted** | **Permitted** | Public aggregation |
| **Company Facets (`companyId != null`)** | **Denied** (403 Forbidden) | **Denied** (unless own `companyId`) | **Permitted** (own `companyId` only) | **Permitted** (any `companyId`) | `SearchAuthorizationService.assertFacetAccess` |
| **Autocomplete (Job/Company)** | **Permitted** | **Permitted** | **Permitted** | **Permitted** | Domain allowlist |
| **Autocomplete (Candidate)** | **Denied / Omitted** | **Denied / Omitted** | **Permitted** | **Permitted** | Partitioned cache & domain filtering |
| **Recent Searches (History)** | **Denied** (403/401) | **Permitted** (own user ID) | **Permitted** (own user ID) | **Permitted** (own user ID) | `SearchAuthorizationService.assertAuthenticated` |
| **Popular Searches** | **Permitted** (Public) | **Permitted** (Public) | **Permitted** (Tenant-aggregated) | **Permitted** (Platform-aggregated) | Tenant-scoped aggregation |
| **Admin Ranking Config** | **Denied** (403) | **Denied** (403) | **Denied** (403) | **Permitted** | Method security `@PreAuthorize` |
| **Relevance Benchmarking** | **Denied** (403) | **Denied** (403) | **Denied** (403) | **Permitted** | Method security `@PreAuthorize` |
| **Internal Search Routing** | **Denied** (403) | **Denied** (403) | **Denied** (403) | **Permitted** (`INTERNAL_SERVICE`) | `InternalSearchAuthFilter` |

