# Module 37 — Security, Privacy, and Tenant Isolation

## 1. Overview

In a multi-tenant SaaS recruitment platform, preventing cross-tenant data leakage is paramount. A single cache key error could expose confidential candidate resumes, job applications, or billing details across competitors.

This document describes the multi-tenant isolation barriers, key scoping rules, and PII protection mechanisms enforced in Module 37.

---

## 2. Multi-Tenant Cache Isolation Architecture

```mermaid
flowchart TD
    Request[Tenant Request (Org A)] --> AuthCheck[Tenant Security Context Verification]
    AuthCheck --> BuildKey[Build Key with tenant:org-A Prefix]
    BuildKey --> FetchCache[Read Redis]
    FetchCache --> TenantGuard[TenantDataIsolationGuard]
    TenantGuard --> MatchCheck{Cached Company ID == Requester Org A?}
    MatchCheck -- YES --> ReturnData[Serve Data to Org A]
    MatchCheck -- NO --> SecurityAlert[SECURITY ALERT: Cross-Tenant Breach Intercepted]
    SecurityAlert --> EvictKey[Evict Corrupt Key & Throw AccessDeniedException]
```

### 2.1 Enforced Tenant Scoping
Every tenant-specific cache policy specifies `tenantIsolated: true`.
The cache key generator formats tenant keys strictly as:
```text
{namespace}:tenant:{tenantId}:{resourceKey}
```
Example:
`hirr:recruitment:v1:tenant:org-42:job-101`

### 2.2 Dual-Layer Tenant Barrier (`TenantDataIsolationGuard`)
Even if a key is retrieved from Redis, `CacheAsideService` inspects the underlying payload:
- Verifies that `resourceCompanyId == currentTenantContext.getTenantId()`.
- If a mismatch is detected, the entry is immediately evicted and an alert is logged.

---

## 3. Privacy and Data Redaction

1. **Audit Logs Redaction**:
   - Invalidation event reasons and error logs are sanitized before persistence.
   - Raw emails, tokens, and candidate phone numbers are stripped from cache event records.
2. **Key Security Assertions**:
   - `DistributedCacheManagerServiceImpl.assertKeySecurity(key)` scans all incoming cache keys.
   - Throws `SecurityException` if a key contains `password`, `secret`, `private_key`, or `token:bearer`.

