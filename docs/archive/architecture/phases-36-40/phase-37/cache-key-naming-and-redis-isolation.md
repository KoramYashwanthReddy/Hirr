# Module 37 — Cache Key Naming and Redis Isolation

## 1. Overview

In multi-tenant microservices architectures sharing a Redis cluster, unregulated key naming inevitably causes key collisions, data corruption across microservices, and catastrophic unintended evictions. This document standardizes the canonical key format and isolation guarantees across HirrApp.

---

## 2. Standardized Key Hierarchy

Every cache key generated in HirrApp MUST adhere to the canonical schema:

```text
hirr:{service}:{domain}:{version}:{tenantScope}:{resourceKey}
```

### Components Specification:
1. `hirr`: The immutable top-level application root prefix.
2. `{service}`: The owning microservice identifier (e.g. `recruitment`, `billing`, `auth`, `company`, `recommendation`).
3. `{domain}`: The bounded domain context (e.g. `jobs`, `applications`, `plans`, `tokens`).
4. `{version}`: The cache schema version tag (e.g. `v1`). Bumping this version instantly isolates new entity serialization layouts without deleting historical keys.
5. `{tenantScope}`: Tenant isolation boundary:
   - For tenant-specific data: `tenant:{tenantId}` (e.g. `tenant:org-42`).
   - For global/system-wide data: `global`.
6. `{resourceKey}`: The specific resource identifier, query hash, or composite entity ID.

### Examples:
- Tenant Job Details:
  `hirr:recruitment:jobs:v1:tenant:org-42:job-101`
- Global Subscription Catalog:
  `hirr:billing:plans:v1:global:published-catalog`
- Candidate Application Stage:
  `hirr:recruitment:applications:v1:tenant:org-42:app-9081`
- Recommendation Feed:
  `hirr:recommendation:feed:v1:tenant:org-42:user-884`

---

## 3. Redis Isolation and Safeguards

```mermaid
graph TD
    subgraph Shared Redis Cluster
        subgraph Logical DB 0
            PrefixRec[hirr:recruitment:v1:*]
            PrefixBill[hirr:billing:v1:*]
            PrefixAuth[hirr:auth:v1:*]
            PrefixRate[hirr:rate:*]
            PrefixLock[hirr:lock:*]
        end
    end
    
    ServiceRec[Recruitment Service] -->|Scoped SCAN / DEL| PrefixRec
    ServiceBill[Billing Service] -->|Scoped SCAN / DEL| PrefixBill
    ServiceAuth[Auth Service] -->|Scoped SCAN / DEL| PrefixAuth
```

### 3.1 Non-Blocking Pattern Scans
- Application code and administration tools **MUST NOT** execute the blocking `KEYS` command in production Redis environments.
- Pattern matching operations utilize cursor-based non-blocking scans (`SCAN` with `COUNT 100`) implemented in `RedisCacheService.deletePattern`.

### 3.2 Global Command Prohibition
- Commands that wipe the entire Redis database (`FLUSHALL`, `FLUSHDB`) are strictly prohibited in application code and administrative controllers.
- The `SuperAdminDistributedCacheController` validates all eviction requests, rewriting unrestricted wildcards (`*`) to the caller's target namespace.

