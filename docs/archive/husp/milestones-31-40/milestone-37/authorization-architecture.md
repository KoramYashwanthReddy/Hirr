# Module 37: Central Search Authorization Architecture

## 1. Architectural Principles

### 1.1 Backend Authorization is the Sole Security Boundary
The client interface and UI components (e.g. search bars, dropdowns, toggle buttons) are strictly user interaction surfaces. Frontend visibility or filtering is never treated as a security control. Every search operation is fully validated, authorized, and scoped by the backend server runtime before any query execution or cache access occurs.

### 1.2 Fail-Closed Default
If an incoming request lacks authentication when accessing a protected search domain, attempts to specify an unauthorized tenant ID, or supplies unverified roles, the authorization boundary fails closed immediately. It issues an `org.springframework.security.access.AccessDeniedException`, resulting in an HTTP 403 Forbidden response.

### 1.3 Strict Metadata & Aggregation Shielding
Authorization boundaries encompass not only primary search document hits, but also all secondary metadata channels:
* Result count totals (`totalCount`, `total`)
* Facet buckets and terms (salary minimum/maximum ranges, departments, locations)
* Autocomplete suggestions and typeahead predictions
* Query suggestions and search history
* Snippets, highlights, and document previews

## 2. Core Components

```mermaid
flowchart TD
    Req[Incoming HTTP Request] --> SecFilter[SearchJwtAuthenticationFilter / InternalSearchAuthFilter]
    SecFilter --> SecCtx[SecurityContext / SearchPrincipal]
    SecCtx --> Ctrl[GlobalSearchController / AutocompleteController]
    Ctrl --> AuthSvc[SearchAuthorizationService\nDefaultSearchAuthorizationService]
    AuthSvc -->|Domain Check| PermDomains[Filter Permitted Domains / Assert Domain Access]
    AuthSvc -->|Tenant Anti-Spoofing| EffectiveTenant[Resolve Effective Tenant ID]
    AuthSvc -->|Facet Shielding| FacetGuard[Assert Facet Access]
    AuthSvc -->|PII Redaction| SnippetGuard[Sanitize Snippets]
    PermDomains --> Val[UnifiedSearchRequestValidator]
    EffectiveTenant --> QueryBuilder[OpenSearchMultiFieldQueryBuilder]
    QueryBuilder --> OS[(OpenSearch / Database)]
```

### 2.1 Interface: `SearchAuthorizationService`
The primary interface `com.hyrrapp.search.security.SearchAuthorizationService` exposes:
* `boolean hasDomainAccess(SearchEntityType domain, SearchPrincipal principal)`
* `void assertDomainAccess(SearchEntityType domain, SearchPrincipal principal)`
* `void assertDomainAccess(Collection<SearchEntityType> domains, SearchPrincipal principal)`
* `List<SearchEntityType> filterPermittedDomains(Collection<SearchEntityType> domains, SearchPrincipal principal)`
* `Long resolveEffectiveTenantId(Long clientRequestedTenantId, SearchPrincipal principal)`
* `void validateTenantFilterBoundaries(Map<String, Object> filterMap, Collection<SearchEntityType> entities, SearchPrincipal principal)`
* `void assertFacetAccess(Long requestedCompanyId, SearchPrincipal principal)`
* `void assertAuthenticated(SearchPrincipal principal, String operation)`
* `boolean isRecruiterOrAdmin(SearchPrincipal principal)`
* `boolean isPlatformAdmin(SearchPrincipal principal)`
* `String sanitizeSnippet(String snippet, SearchEntityType domain, SearchPrincipal principal)`

### 2.2 Implementation: `DefaultSearchAuthorizationService`
Centralized service implementing fail-closed evaluations, regular expression redaction for PII patterns, and security audit logging.

## 3. Integration Points
1. **`UnifiedSearchRequestValidator`**: Delegates domain authorization and tenant context validation during criterion compilation.
2. **`OpenSearchMultiFieldQueryBuilder`**: Injects server-side tenant filters and asserts tenant presence for document queries.
3. **`SearchAutocompleteEngine`**: Partitions cache keys by query, domain, effective tenant ID, and candidate access flag; filters suggestion domains according to caller permissions.
4. **`SearchServiceImpl`**: Enforces domain access for global and category-specific searches.
5. **`GlobalSearchController`**: Guards company-scoped facet queries and asserts authentication for personal search history.

