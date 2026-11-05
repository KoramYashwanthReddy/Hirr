# Module 37: Prerequisite Audit & Existing Architecture Discovery

## 1. Executive Summary
This document records the foundational architectural audit performed for **Module 37: Central Search Authorization and Permission Enforcement** of the Hirr Unified Search Platform (HUSP). The objective is to identify existing authentication mechanisms, security filter configurations, role structures, tenant context representations, and search execution pathways across `hyrrapp-search-service` and core service contracts before implementing centralized authorization controls.

## 2. Audited Repository Components

### 2.1 Security & Authentication Foundation
* **`SearchSecurityConfiguration.java`** (`com.hyrrapp.search.security`):
  * Configures Spring Security filter chain with stateless session management (`SessionCreationPolicy.STATELESS`).
  * Enables method security via `@EnableMethodSecurity`.
  * Installs `SearchJwtAuthenticationFilter` and `InternalSearchAuthFilter` before `UsernamePasswordAuthenticationFilter`.
  * Public endpoints previously included `/api/v1/search`, `/api/v1/search/jobs`, `/api/v1/search/companies`, `/api/v1/search/facets`, `/api/v1/search/autocomplete`, and `/api/v1/search/popular`.
  * Restricted `/api/v1/search/candidates` to `hasAnyRole('RECRUITER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN', 'INTERNAL_SERVICE')`.
  * Restricted `/api/v1/search/admin/**` to `hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SUPERADMIN')`.
  * Restricted `/internal/**` to `hasRole('INTERNAL_SERVICE')`.
* **`SearchJwtAuthenticationFilter.java` & `SearchJwtTokenProvider.java`**:
  * Extracts Bearer tokens from incoming HTTP `Authorization` headers.
  * Validates HMAC-SHA signing keys and extracts claims: `userId` (Long), `email` (String), `role` (String), and `companyId` (Long).
  * Constructs an authenticated `SearchPrincipal` and sets it in Spring `SecurityContextHolder`.
* **`SearchPrincipal.java`**:
  * Implements Spring Security's `UserDetails`.
  * Holds canonical user identity (`id`), email, role string, company tenant association (`companyId`), and granted authorities (`ROLE_<ROLE>`).
* **`InternalSearchAuthFilter.java`**:
  * Authenticates trusted inter-service communication via `X-Internal-Service-Key` header, granting `ROLE_INTERNAL_SERVICE`.

### 2.2 Search Query and Retrieval Surfaces
* **`UnifiedSearchRequestValidator.java`** (`com.hyrrapp.search.api`):
  * Validates criteria bounds, Unicode normalization, canonical entity allowlists, and deep pagination window limits.
  * Previously contained isolated, duplicated authorization helper methods for domain and tenant checks.
* **`OpenSearchMultiFieldQueryBuilder.java`** (`com.hyrrapp.search.retrieval`):
  * Builds tenant-safe OpenSearch DSL queries with mandatory visibility and lifecycle eligibility filters.
  * Enforced document tenant isolation by checking if `criteria.getEffectiveTenantId() == null`.
* **`SearchAutocompleteEngine.java`** (`com.hyrrapp.search.autocomplete`):
  * Implements multi-domain typeahead retrieval across Jobs, Companies, Candidates, and Documents.
  * Contained duplicated domain authorization and tenant resolution logic.
* **`GlobalSearchController.java`** (`com.hyrrapp.search.controller`):
  * Primary HTTP controller for global search, domain-specific endpoints, facets, suggestions, and history.

## 3. Discovered Vulnerabilities & Inconsistencies Prior to Module 37
1. **Scattered Authorization Logic**: Authorization checks were replicated across the request validator, the query builder, the autocomplete engine, and individual controller methods without a single source of truth.
2. **Facet Data Leakage Risk**: `GET /api/v1/search/facets` accepted an unauthenticated, arbitrary `companyId` parameter, allowing unauthenticated callers or competitors to discover internal salary bands, department distributions, and hiring trends.
3. **Multi-Domain Omission vs. Failure Inconsistency**: In `GET /api/v1/search`, unauthenticated requests with `type=CANDIDATES` silently omitted the category rather than failing closed with HTTP 403 Forbidden.
4. **History State Protection Gaps**: Unauthenticated calls to `GET /api/v1/search/recent` returned an empty list instead of failing closed with HTTP 403/401.

## 4. Remediation Strategy for Module 37
* Design and implement `SearchAuthorizationService` as the single authoritative security boundary.
* Refactor `UnifiedSearchRequestValidator`, `OpenSearchMultiFieldQueryBuilder`, `SearchAutocompleteEngine`, `SearchServiceImpl`, and `GlobalSearchController` to delegate all domain, tenant, facet, and PII protection decisions to `SearchAuthorizationService`.
* Fail closed for any missing, invalid, or mismatched authorization context.

