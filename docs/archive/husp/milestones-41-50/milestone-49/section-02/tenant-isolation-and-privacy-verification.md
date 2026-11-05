# Hirr Unified Search Platform (HUSP) — Module 49: Tenant Isolation and Privacy Verification

## 1. Multi-Tenant Threat Model

In an enterprise multi-tenant recruitment platform, tenant data leakage represents a critical vulnerability.
The HUSP multi-tenant security architecture enforces strict isolation at every layer:

```
[Incoming Request]
       │
       ▼
[JWT Token Filter] ──> Resolves authenticated tenant: companyId = 10
       │
       ▼
[UnifiedSearchRequestValidator]
       │
       ├─> Client requested tenantId = 20? ──> VIOLATION! (HTTP 403 Forbidden)
       ├─> Client provided filter companyId = 20? ──> VIOLATION! (HTTP 403 Forbidden)
       │
       ▼
[Server-Injected Tenant Scope] ──> tenantId locked to 10
       │
       ▼
[DualTierCache] ──> Cache key: "hyrrapp:search:*:t10:*"
       │
       ▼
[OpenSearch Engine] ──> Filter clause: `term: { tenantId: 10 }`
```

---

## 2. Tested Attack Vectors & Verification Outcomes

### Vector 1: Client Parameter Pollution / Explicit Tenant Override
- **Scenario**: An authenticated user belonging to Tenant 10 submits `UnifiedSearchRequest` with `"tenantId": 20` or query parameter `companyId=20`.
- **Enforcement**: `resolveEffectiveTenantId` detects discrepancy between `principal.companyId` (10) and `requestedTenantId` (20).
- **Result**: Immediate `AccessDeniedException` logged as security violation; request fails with **HTTP 403 Forbidden**.

### Vector 2: Cross-Company Facet Exfiltration
- **Scenario**: Recruiter from Tenant 10 requests facet counts for Tenant 20 via `GET /api/v1/search/facets?companyId=20`.
- **Enforcement**: `SearchAuthorizationService.assertFacetAccess(20L, principal)` checks principal ownership.
- **Result**: Fails closed with **HTTP 403 Forbidden**.

### Vector 3: Cache Infiltration / Cross-Tenant Cache Collisions
- **Scenario**: Tenant 10 executes a search query for `"react developer"`. Tenant 20 later executes the identical query string.
- **Enforcement**: `SearchCacheKeyBuilder` generates separate namespace keys containing tenant ID (`t10` vs `t20`) and auth tier (`RECRUITER` vs `USER`).
- **Result**: Strict cache partition; Tenant 20 can never receive cached hits or facets generated for Tenant 10.

### Vector 4: PII Masking and Snippet Redaction
- **Scenario**: Candidate documents or search results contain email addresses and phone numbers. An anonymous or unprivileged user queries a public domain.
- **Enforcement**: `DefaultSearchAuthorizationService.sanitizeSnippet` applies regex redaction patterns (`[REDACTED_EMAIL]`, `[REDACTED_PHONE]`) to unprivileged queries.
- **Result**: Contact PII is completely eliminated from public snippets.

