# Module 37: Tenant Isolation and Anti-Spoofing Design

## 1. Multi-Tenancy Security Model

HirrApp operates as a multi-tenant platform where corporate entities (companies) possess private recruitment documents, hiring pipelines, and tenant-specific configurations. Cross-tenant data contamination or unauthorized cross-tenant intelligence gathering represents a catastrophic security violation.

## 2. Server-Side Anti-Spoofing Boundary

### 2.1 The Problem
In loosely secured search architectures, clients often pass a `tenantId` or `companyId` query parameter or JSON property. If the backend blindly uses client-supplied values to build search filters, any malicious caller can modify the parameter to exfiltrate other companies' confidential documents or aggregate data.

### 2.2 The Solution: Authoritative Context Resolution
All tenant contexts are resolved through `SearchAuthorizationService.resolveEffectiveTenantId(...)`:

```
                    ┌────────────────────────┐
                    │ Client HTTP Request    │
                    │ (tenantId = 999)       │
                    └───────────┬────────────┘
                                │
                                ▼
                    ┌────────────────────────┐
                    │ SearchPrincipal from   │
                    │ Verified JWT Claims    │
                    │ (companyId = 100)      │
                    └───────────┬────────────┘
                                │
                                ▼
                 ┌──────────────────────────────┐
                 │ SearchAuthorizationService   │
                 └──────────────┬───────────────┘
                                │
        ┌───────────────────────┴───────────────────────┐
        ▼                                               ▼
[Is Platform Admin?]                            [Is Standard User / Recruiter?]
        │                                               │
   YES ──► Return requested (999)                  Does requested == companyId?
                                                        ├── YES ──► Return 100
                                                        └── NO  ──► THROW AccessDeniedException!
                                                                    (HTTP 403 Forbidden)
```

## 3. Filter Tampering Defense

Even if the top-level request `tenantId` is omitted, an attacker might inject a filter such as:
```json
{
  "filters": [
    { "field": "companyId", "operator": "EQ", "value": 999 }
  ]
}
```
`SearchAuthorizationService.validateTenantFilterBoundaries(...)` intercepts all filter maps before OpenSearch query translation. For tenant-isolated domains (`DOCUMENT`):
* If the user is not a platform admin, any filter value for `companyId` that differs from `principal.getCompanyId()` throws an `AccessDeniedException`.
* If a collection of IDs is passed (`IN` operator), every single element is checked against `principal.getCompanyId()`.

## 4. OpenSearch Query-Level Invariant
During query generation in `OpenSearchMultiFieldQueryBuilder.java`, mandatory tenant filters are unconditionally added to the AST:
```java
if (entityType == SearchEntityType.DOCUMENT) {
    Long effectiveTenantId = criteria.getEffectiveTenantId();
    if (effectiveTenantId == null && !isPlatformAdmin(principal)) {
        throw new AccessDeniedException("Access denied: trusted server-side tenant context (companyId) is required to search documents");
    }
    if (effectiveTenantId != null) {
        bool.filter(termFilter("tenantId", String.valueOf(effectiveTenantId)));
    }
}
```
This ensures OpenSearch never executes a query or aggregation for documents without the tenant clause.

